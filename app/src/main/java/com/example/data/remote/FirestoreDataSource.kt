package com.example.data.remote

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import com.example.R
import com.example.data.local.JournalEntryEntity
import com.example.data.local.MilestoneEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.TaskEntity
import com.example.data.local.UserProfileEntity
import com.example.data.local.UserSettingsEntity
import com.example.data.model.AppUpdateInfo
import com.example.data.model.FirestoreAppVersionConfig
import com.example.data.model.FirestoreJournalEntry
import com.example.data.model.FirestoreMilestone
import com.example.data.model.FirestoreProject
import com.example.data.model.FirestoreTask
import com.example.data.model.FirestoreUserProfile
import com.example.data.model.FirestoreUserSettings
import com.example.data.model.ProjectStatus
import com.example.data.model.SyncStatus
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.data.model.ThemeMode
import com.example.data.model.buildOptionalDeleteOrValue
import com.example.data.model.sanitizeFirestoreId
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

data class CloudUserSnapshot(
    val profile: UserProfileEntity?,
    val settings: UserSettingsEntity?,
    val projects: List<ProjectEntity>,
    val tasks: List<TaskEntity>,
    val milestones: List<MilestoneEntity>,
    val journals: List<JournalEntryEntity>
)

class FirestoreDataSource(
    private val dbProvider: () -> FirebaseFirestore,
    private val authProvider: () -> FirebaseAuth = { Firebase.auth }
) {
    constructor(
        db: FirebaseFirestore,
        auth: FirebaseAuth = Firebase.auth
    ) : this(
        dbProvider = { db },
        authProvider = { auth }
    )

    constructor(context: Context) : this(
        dbProvider = {
            FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            )
        }
    )

    private val db: FirebaseFirestore by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { dbProvider() }
    private val auth: FirebaseAuth by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { authProvider() }

    private fun requireActiveUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(uid == expectedUserId) { "Signed-in user mismatch; refusing cross-user cloud operation." }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    suspend fun upsertUserProfile(profile: UserProfileEntity): Result<Unit> {
        val path = "users/${profile.userId}"
        return try {
            val uid = requireActiveUserId(profile.userId)
            val docRef = userDoc(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to profile.displayName.take(100).ifBlank { "User" },
                    "email" to profile.email.take(200),
                    "lastLoginAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                profile.photoUrl?.take(1000)?.takeIf { it.isNotBlank() }?.let { payload["photoUrl"] = it }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to profile.displayName.take(100).ifBlank { "User" },
                    "email" to profile.email.take(200),
                    "lastLoginAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "photoUrl" to buildOptionalDeleteOrValue(profile.photoUrl?.take(1000)?.takeIf { it.isNotBlank() })
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushSettings(settings: UserSettingsEntity): Result<Unit> {
        val path = "users/${settings.userId}/settings/preferences"
        return try {
            val uid = requireActiveUserId(settings.userId)
            val docRef = userDoc(uid).collection("settings").document("preferences")
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "themeMode" to ThemeMode.fromRaw(settings.themeMode).name,
                    "notificationsEnabled" to settings.notificationsEnabled,
                    "defaultReminderMinutesBefore" to settings.defaultReminderMinutesBefore.coerceIn(0, 1440).toLong(),
                    "autoBackupReminder" to settings.autoBackupReminder,
                    "version" to settings.version.coerceAtLeast(1L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "themeMode" to ThemeMode.fromRaw(settings.themeMode).name,
                    "notificationsEnabled" to settings.notificationsEnabled,
                    "defaultReminderMinutesBefore" to settings.defaultReminderMinutesBefore.coerceIn(0, 1440).toLong(),
                    "autoBackupReminder" to settings.autoBackupReminder,
                    "version" to settings.version.coerceAtLeast(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun getRemoteTask(userId: String, taskId: String): Result<FirestoreTask?> {
        val path = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireActiveUserId(userId)
            val snap = userDoc(uid).collection("tasks").document(taskId).get().await()
            val task = if (snap.exists()) snap.toObject(FirestoreTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) else null
            Result.success(task)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun pushTask(task: TaskEntity): Result<Unit> {
        val path = "users/${task.userId}/tasks/${task.id}"
        return try {
            val uid = requireActiveUserId(task.userId)
            val docRef = userDoc(uid).collection("tasks").document(task.id)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "title" to task.title.trim().take(160).ifBlank { "Untitled task" },
                    "description" to task.description.take(2000),
                    "dueDate" to task.dueDate,
                    "priority" to TaskPriority.fromRaw(task.priority).name,
                    "status" to TaskStatus.fromRaw(task.status).name,
                    "version" to task.version.coerceAtLeast(1L),
                    "clientUpdatedAtMillis" to task.updatedAtMillis.coerceAtLeast(0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                task.deadlineMillis?.takeIf { it >= 0L }?.let { payload["deadlineMillis"] = it }
                task.reminderAtMillis?.takeIf { it >= 0L }?.let { payload["reminderAtMillis"] = it }
                task.projectId?.takeIf { it.isNotBlank() }?.let { payload["projectId"] = sanitizeFirestoreId(it) }
                task.completedAtMillis?.takeIf { it >= 0L }?.let { payload["completedAtMillis"] = it }
                docRef.set(payload).await()
            } else {
                val updates = mapOf<String, Any>(
                    "title" to task.title.trim().take(160).ifBlank { "Untitled task" },
                    "description" to task.description.take(2000),
                    "dueDate" to task.dueDate,
                    "deadlineMillis" to buildOptionalDeleteOrValue(task.deadlineMillis?.takeIf { it >= 0L }),
                    "priority" to TaskPriority.fromRaw(task.priority).name,
                    "status" to TaskStatus.fromRaw(task.status).name,
                    "reminderAtMillis" to buildOptionalDeleteOrValue(task.reminderAtMillis?.takeIf { it >= 0L }),
                    "projectId" to buildOptionalDeleteOrValue(task.projectId?.takeIf { it.isNotBlank() }?.let { sanitizeFirestoreId(it) }),
                    "completedAtMillis" to buildOptionalDeleteOrValue(task.completedAtMillis?.takeIf { it >= 0L }),
                    "version" to task.version.coerceAtLeast(1L),
                    "clientUpdatedAtMillis" to task.updatedAtMillis.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(userId: String, taskId: String): Result<Unit> {
        val path = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireActiveUserId(userId)
            userDoc(uid).collection("tasks").document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun getRemoteProject(userId: String, projectId: String): Result<FirestoreProject?> {
        val path = "users/$userId/projects/$projectId"
        return try {
            val uid = requireActiveUserId(userId)
            val snap = userDoc(uid).collection("projects").document(projectId).get().await()
            val proj = if (snap.exists()) snap.toObject(FirestoreProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) else null
            Result.success(proj)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun pushProject(project: ProjectEntity): Result<Unit> {
        val path = "users/${project.userId}/projects/${project.id}"
        return try {
            val uid = requireActiveUserId(project.userId)
            val docRef = userDoc(uid).collection("projects").document(project.id)
            val existing = docRef.get().await()
            val safeColor = if (project.colorHex.matches(Regex("^#[0-9A-Fa-f]{6}$"))) project.colorHex else "#8B72FF"
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "name" to project.name.trim().take(140).ifBlank { "Untitled Project" },
                    "description" to project.description.take(2000),
                    "startDate" to project.startDate,
                    "targetDate" to project.targetDate,
                    "status" to ProjectStatus.fromRaw(project.status).name,
                    "colorHex" to safeColor,
                    "version" to project.version.coerceAtLeast(1L),
                    "clientUpdatedAtMillis" to project.updatedAtMillis.coerceAtLeast(0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "name" to project.name.trim().take(140).ifBlank { "Untitled Project" },
                    "description" to project.description.take(2000),
                    "startDate" to project.startDate,
                    "targetDate" to project.targetDate,
                    "status" to ProjectStatus.fromRaw(project.status).name,
                    "colorHex" to safeColor,
                    "version" to project.version.coerceAtLeast(1L),
                    "clientUpdatedAtMillis" to project.updatedAtMillis.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(userId: String, projectId: String): Result<Unit> {
        val path = "users/$userId/projects/$projectId"
        return try {
            val uid = requireActiveUserId(userId)
            userDoc(uid).collection("projects").document(projectId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun getRemoteMilestone(userId: String, milestoneId: String): Result<FirestoreMilestone?> {
        val path = "users/$userId/milestones/$milestoneId"
        return try {
            val uid = requireActiveUserId(userId)
            val snap = userDoc(uid).collection("milestones").document(milestoneId).get().await()
            val m = if (snap.exists()) snap.toObject(FirestoreMilestone::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) else null
            Result.success(m)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun pushMilestone(milestone: MilestoneEntity): Result<Unit> {
        val path = "users/${milestone.userId}/milestones/${milestone.id}"
        return try {
            val uid = requireActiveUserId(milestone.userId)
            val docRef = userDoc(uid).collection("milestones").document(milestone.id)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "projectId" to sanitizeFirestoreId(milestone.projectId),
                    "title" to milestone.title.trim().take(160).ifBlank { "Milestone" },
                    "description" to milestone.description.take(1000),
                    "completed" to milestone.completed,
                    "sortOrder" to milestone.sortOrder.coerceAtLeast(0).toLong(),
                    "version" to milestone.version.coerceAtLeast(1L),
                    "clientUpdatedAtMillis" to milestone.updatedAtMillis.coerceAtLeast(0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                milestone.completedAtMillis?.takeIf { it >= 0L }?.let { payload["completedAtMillis"] = it }
                docRef.set(payload).await()
            } else {
                val updates = mapOf<String, Any>(
                    "title" to milestone.title.trim().take(160).ifBlank { "Milestone" },
                    "description" to milestone.description.take(1000),
                    "completed" to milestone.completed,
                    "completedAtMillis" to buildOptionalDeleteOrValue(milestone.completedAtMillis?.takeIf { it >= 0L }),
                    "sortOrder" to milestone.sortOrder.coerceAtLeast(0).toLong(),
                    "version" to milestone.version.coerceAtLeast(1L),
                    "clientUpdatedAtMillis" to milestone.updatedAtMillis.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMilestone(userId: String, milestoneId: String): Result<Unit> {
        val path = "users/$userId/milestones/$milestoneId"
        return try {
            val uid = requireActiveUserId(userId)
            userDoc(uid).collection("milestones").document(milestoneId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun getRemoteJournal(userId: String, entryId: String): Result<FirestoreJournalEntry?> {
        val path = "users/$userId/journalEntries/$entryId"
        return try {
            val uid = requireActiveUserId(userId)
            val snap = userDoc(uid).collection("journalEntries").document(entryId).get().await()
            val entry = if (snap.exists()) snap.toObject(FirestoreJournalEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) else null
            Result.success(entry)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun pushJournal(entry: JournalEntryEntity): Result<Unit> {
        val path = "users/${entry.userId}/journalEntries/${entry.id}"
        return try {
            val uid = requireActiveUserId(entry.userId)
            val docRef = userDoc(uid).collection("journalEntries").document(entry.id)
            val existing = docRef.get().await()
            val safeHours = entry.hoursSpent.coerceIn(0.0, 24.0)
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "projectId" to sanitizeFirestoreId(entry.projectId),
                    "activityDate" to entry.activityDate,
                    "workDescription" to entry.workDescription.trim().take(4000).ifBlank { "Work log" },
                    "hoursSpent" to safeHours,
                    "notes" to entry.notes.take(2000),
                    "blockers" to entry.blockers.take(2000),
                    "version" to entry.version.coerceAtLeast(1L),
                    "clientUpdatedAtMillis" to entry.updatedAtMillis.coerceAtLeast(0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "activityDate" to entry.activityDate,
                    "workDescription" to entry.workDescription.trim().take(4000).ifBlank { "Work log" },
                    "hoursSpent" to safeHours,
                    "notes" to entry.notes.take(2000),
                    "blockers" to entry.blockers.take(2000),
                    "version" to entry.version.coerceAtLeast(1L),
                    "clientUpdatedAtMillis" to entry.updatedAtMillis.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteJournal(userId: String, entryId: String): Result<Unit> {
        val path = "users/$userId/journalEntries/$entryId"
        return try {
            val uid = requireActiveUserId(userId)
            userDoc(uid).collection("journalEntries").document(entryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun pushSyncMetadata(userId: String, lastSyncedAtMillis: Long): Result<Unit> {
        val deviceId = sanitizeFirestoreId("${Build.MANUFACTURER}_${Build.MODEL}")
        val path = "users/$userId/syncMetadata/$deviceId"
        return try {
            val uid = requireActiveUserId(userId)
            val docRef = userDoc(uid).collection("syncMetadata").document(deviceId)
            val existing = docRef.get().await()
            val deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(120).ifBlank { "Android Device" }
            if (!existing.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "deviceName" to deviceName,
                        "lastSyncedAtMillis" to lastSyncedAtMillis,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "deviceName" to deviceName,
                        "lastSyncedAtMillis" to lastSyncedAtMillis,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchAllUserData(userId: String): Result<CloudUserSnapshot> {
        val basePath = "users/$userId"
        return try {
            val uid = requireActiveUserId(userId)
            val root = userDoc(uid)

            val profileSnap = root.get().await()
            val profile = if (profileSnap.exists()) {
                val dto = profileSnap.toObject(FirestoreUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                dto?.let {
                    UserProfileEntity(
                        userId = uid,
                        displayName = it.displayName,
                        email = it.email,
                        photoUrl = it.photoUrl,
                        createdAtMillis = it.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                        lastLoginAtMillis = it.lastLoginAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                }
            } else null

            val settingsSnap = root.collection("settings").document("preferences").get().await()
            val settings = if (settingsSnap.exists()) {
                val dto = settingsSnap.toObject(FirestoreUserSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                dto?.let {
                    UserSettingsEntity(
                        userId = uid,
                        themeMode = ThemeMode.fromRaw(it.themeMode).name,
                        notificationsEnabled = it.notificationsEnabled,
                        defaultReminderMinutesBefore = it.defaultReminderMinutesBefore.toInt().coerceIn(0, 1440),
                        autoBackupReminder = it.autoBackupReminder,
                        version = it.version,
                        baseCloudVersion = it.version,
                        syncStatus = SyncStatus.SYNCED.name,
                        updatedAtMillis = it.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                }
            } else null

            val projectsSnap = root.collection("projects").get().await()
            val projects = projectsSnap.documents.mapNotNull { doc ->
                val dto = doc.toObject(FirestoreProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                ProjectEntity(
                    id = doc.id,
                    userId = uid,
                    name = dto.name,
                    description = dto.description,
                    startDate = dto.startDate,
                    targetDate = dto.targetDate,
                    status = ProjectStatus.fromRaw(dto.status).name,
                    colorHex = dto.colorHex,
                    version = dto.version,
                    baseCloudVersion = dto.version,
                    createdAtMillis = dto.createdAt?.toDate()?.time ?: dto.clientUpdatedAtMillis,
                    updatedAtMillis = dto.clientUpdatedAtMillis.takeIf { it > 0L } ?: (dto.updatedAt?.toDate()?.time ?: System.currentTimeMillis()),
                    syncStatus = SyncStatus.SYNCED.name
                )
            }

            val tasksSnap = root.collection("tasks").get().await()
            val tasks = tasksSnap.documents.mapNotNull { doc ->
                val dto = doc.toObject(FirestoreTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                TaskEntity(
                    id = doc.id,
                    userId = uid,
                    title = dto.title,
                    description = dto.description,
                    dueDate = dto.dueDate,
                    deadlineMillis = dto.deadlineMillis,
                    priority = TaskPriority.fromRaw(dto.priority).name,
                    status = TaskStatus.fromRaw(dto.status).name,
                    reminderAtMillis = dto.reminderAtMillis,
                    projectId = dto.projectId,
                    completedAtMillis = dto.completedAtMillis,
                    version = dto.version,
                    baseCloudVersion = dto.version,
                    createdAtMillis = dto.createdAt?.toDate()?.time ?: dto.clientUpdatedAtMillis,
                    updatedAtMillis = dto.clientUpdatedAtMillis.takeIf { it > 0L } ?: (dto.updatedAt?.toDate()?.time ?: System.currentTimeMillis()),
                    syncStatus = SyncStatus.SYNCED.name
                )
            }

            val milestonesSnap = root.collection("milestones").get().await()
            val milestones = milestonesSnap.documents.mapNotNull { doc ->
                val dto = doc.toObject(FirestoreMilestone::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                MilestoneEntity(
                    id = doc.id,
                    userId = uid,
                    projectId = dto.projectId,
                    title = dto.title,
                    description = dto.description,
                    completed = dto.completed,
                    completedAtMillis = dto.completedAtMillis,
                    sortOrder = dto.sortOrder.toInt(),
                    version = dto.version,
                    baseCloudVersion = dto.version,
                    createdAtMillis = dto.createdAt?.toDate()?.time ?: dto.clientUpdatedAtMillis,
                    updatedAtMillis = dto.clientUpdatedAtMillis.takeIf { it > 0L } ?: (dto.updatedAt?.toDate()?.time ?: System.currentTimeMillis()),
                    syncStatus = SyncStatus.SYNCED.name
                )
            }

            val journalsSnap = root.collection("journalEntries").get().await()
            val journals = journalsSnap.documents.mapNotNull { doc ->
                val dto = doc.toObject(FirestoreJournalEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                JournalEntryEntity(
                    id = doc.id,
                    userId = uid,
                    projectId = dto.projectId,
                    activityDate = dto.activityDate,
                    workDescription = dto.workDescription,
                    hoursSpent = dto.hoursSpent,
                    notes = dto.notes,
                    blockers = dto.blockers,
                    version = dto.version,
                    baseCloudVersion = dto.version,
                    createdAtMillis = dto.createdAt?.toDate()?.time ?: dto.clientUpdatedAtMillis,
                    updatedAtMillis = dto.clientUpdatedAtMillis.takeIf { it > 0L } ?: (dto.updatedAt?.toDate()?.time ?: System.currentTimeMillis()),
                    syncStatus = SyncStatus.SYNCED.name
                )
            }

            Result.success(
                CloudUserSnapshot(
                    profile = profile,
                    settings = settings,
                    projects = projects,
                    tasks = tasks,
                    milestones = milestones,
                    journals = journals
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, basePath)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserCloudData(userId: String): Result<Unit> {
        val basePath = "users/$userId"
        return try {
            val uid = requireActiveUserId(userId)
            val root = userDoc(uid)
            val subcollections = listOf("journalEntries", "milestones", "tasks", "projects", "settings", "syncMetadata")
            for (sub in subcollections) {
                val docs = root.collection(sub).get().await()
                for (doc in docs.documents) {
                    doc.reference.delete().await()
                }
            }
            root.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, basePath)
            Result.failure(e)
        }
    }

    suspend fun fetchLatestAppVersion(): Result<FirestoreAppVersionConfig?> {
        val path = "appConfig/android"
        return try {
            if (auth.currentUser == null) return Result.success(null)
            val snap = db.collection("appConfig").document("android").get().await()
            val config = if (snap.exists()) snap.toObject(FirestoreAppVersionConfig::class.java) else null
            Result.success(config)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }
}
