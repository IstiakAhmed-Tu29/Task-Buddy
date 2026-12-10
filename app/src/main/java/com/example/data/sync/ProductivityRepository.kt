package com.example.data.sync

import android.content.Context
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.JournalEntryEntity
import com.example.data.local.LocalBackupRecordEntity
import com.example.data.local.MilestoneEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.SyncConflictEntity
import com.example.data.local.SyncMetadataEntity
import com.example.data.local.SyncQueueEntity
import com.example.data.local.TaskEntity
import com.example.data.local.UserProfileEntity
import com.example.data.local.UserSettingsEntity
import com.example.data.model.AppUpdateInfo
import com.example.data.model.EntityType
import com.example.data.model.ProjectProgressInfo
import com.example.data.model.ProjectStatus
import com.example.data.model.SyncStatus
import com.example.data.model.SyncSummary
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.data.model.ThemeMode
import com.example.data.model.sanitizeFirestoreId
import com.example.data.remote.FirestoreDataSource
import com.example.data.remote.toFriendlySyncMessage
import com.example.data.update.AppUpdateManager
import com.example.notifications.ReminderScheduler
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.example.R
import com.example.i18n.localizedString
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.UUID

class UnsyncedChangesException(message: String) : IllegalStateException(message)

class ProductivityRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val remote: FirestoreDataSource,
    val connectivityObserver: ConnectivityObserver,
    private val authProvider: () -> FirebaseAuth = { FirebaseAuth.getInstance() }
) {
    private val auth: FirebaseAuth by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { authProvider() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private val _isSyncing = MutableStateFlow(false)
    private val _transientSyncError = MutableStateFlow<String?>(null)

    init {
        scope.launch {
            connectivityObserver.isOnline
                .collect { online ->
                    val uid = auth.currentUser?.uid
                    if (online && !uid.isNullOrBlank()) {
                        syncNow(uid)
                    }
                }
        }
    }

    fun observeProfile(userId: String): Flow<UserProfileEntity?> =
        db.userProfileDao().observeProfile(userId)

    fun observeSettings(userId: String): Flow<UserSettingsEntity> =
        db.userSettingsDao().observeSettings(userId).map {
            it ?: UserSettingsEntity(userId = userId)
        }

    fun observeTasks(userId: String): Flow<List<TaskEntity>> =
        db.taskDao().observeTasks(userId)

    fun observeProjects(userId: String): Flow<List<ProjectEntity>> =
        db.projectDao().observeProjects(userId)

    fun observeMilestones(userId: String): Flow<List<MilestoneEntity>> =
        db.milestoneDao().observeMilestones(userId)

    fun observeProjectMilestones(userId: String, projectId: String): Flow<List<MilestoneEntity>> =
        db.milestoneDao().observeProjectMilestones(userId, projectId)

    fun observeProjectProgress(userId: String): Flow<Map<String, ProjectProgressInfo>> =
        db.milestoneDao().observeMilestones(userId).map { list ->
            list.groupBy { it.projectId }.mapValues { (projectId, milestones) ->
                ProjectProgressInfo(
                    projectId = projectId,
                    totalMilestones = milestones.size,
                    completedMilestones = milestones.count { it.completed }
                )
            }
        }

    fun observeJournals(userId: String): Flow<List<JournalEntryEntity>> =
        db.journalDao().observeJournals(userId)

    fun observeProjectJournals(userId: String, projectId: String): Flow<List<JournalEntryEntity>> =
        db.journalDao().observeProjectJournals(userId, projectId)

    fun observeConflicts(userId: String): Flow<List<SyncConflictEntity>> =
        db.syncConflictDao().observeConflicts(userId)

    fun observeLocalBackups(userId: String): Flow<List<LocalBackupRecordEntity>> =
        db.localBackupRecordDao().observeBackups(userId)

    fun observeSyncSummary(userId: String): Flow<SyncSummary> =
        combine(
            connectivityObserver.isOnline,
            _isSyncing,
            db.syncQueueDao().observeQueue(userId),
            db.syncConflictDao().observeConflicts(userId),
            db.syncMetadataDao().observeMetadata(userId),
            _transientSyncError
        ) { values ->
            val online = values[0] as Boolean
            val syncing = values[1] as Boolean
            @Suppress("UNCHECKED_CAST")
            val queue = values[2] as List<SyncQueueEntity>
            @Suppress("UNCHECKED_CAST")
            val conflicts = values[3] as List<SyncConflictEntity>
            val metadata = values[4] as SyncMetadataEntity?
            val transientErr = values[5] as String?
            val failedCount = queue.count { it.retryCount > 0 && !it.lastError.isNullOrBlank() }
            val latestQueueError = queue.lastOrNull { !it.lastError.isNullOrBlank() }?.lastError
            SyncSummary(
                isOnline = online,
                isSyncing = syncing,
                pendingCount = queue.size,
                conflictCount = conflicts.size,
                failedCount = failedCount,
                lastSyncedAtMillis = metadata?.lastSyncedAtMillis,
                lastErrorMessage = transientErr ?: latestQueueError ?: metadata?.lastSyncError
            )
        }

    suspend fun ensureUserInitialized(firebaseUser: FirebaseUser): Result<Boolean> {
        val uid = firebaseUser.uid
        val now = System.currentTimeMillis()
        val existingProfile = db.userProfileDao().getProfile(uid)
        val profile = UserProfileEntity(
            userId = uid,
            displayName = existingProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: firebaseUser.displayName?.takeIf { it.isNotBlank() }
                ?: "Task Buddy User",
            email = firebaseUser.email ?: existingProfile?.email ?: "",
            photoUrl = firebaseUser.photoUrl?.toString() ?: existingProfile?.photoUrl,
            createdAtMillis = existingProfile?.createdAtMillis ?: now,
            lastLoginAtMillis = now
        )
        db.userProfileDao().upsert(profile)

        if (db.userSettingsDao().getSettings(uid) == null) {
            db.userSettingsDao().upsert(
                UserSettingsEntity(
                    userId = uid,
                    themeMode = ThemeMode.DARK.name,
                    notificationsEnabled = true,
                    defaultReminderMinutesBefore = 15,
                    autoBackupReminder = false,
                    version = 1L,
                    baseCloudVersion = 0L,
                    syncStatus = SyncStatus.PENDING_CREATE.name,
                    updatedAtMillis = now
                )
            )
        }

        val wasLocalEmpty = db.taskDao().getAllTasksIncludingDeleted(uid).isEmpty() &&
            db.projectDao().getAllProjectsIncludingDeleted(uid).isEmpty()

        if (connectivityObserver.isOnline.value) {
            remote.upsertUserProfile(profile)
            syncNow(uid)
        }
        val restoredCount = db.taskDao().getAllTasksIncludingDeleted(uid).size +
            db.projectDao().getAllProjectsIncludingDeleted(uid).size
        return Result.success(wasLocalEmpty && restoredCount > 0)
    }

    suspend fun updateUserProfileName(userId: String, displayName: String) {
        val cleanName = displayName.trim()
        if (cleanName.isBlank()) return
        val existing = db.userProfileDao().getProfile(userId) ?: return
        val updated = existing.copy(
            displayName = cleanName,
            lastLoginAtMillis = System.currentTimeMillis()
        )
        db.userProfileDao().upsert(updated)
        if (connectivityObserver.isOnline.value) {
            runCatching { remote.upsertUserProfile(updated) }
        }
    }

    suspend fun updateSettings(
        userId: String,
        themeMode: ThemeMode? = null,
        notificationsEnabled: Boolean? = null,
        defaultReminderMinutesBefore: Int? = null,
        autoBackupReminder: Boolean? = null
    ) {
        val current = db.userSettingsDao().getSettings(userId) ?: UserSettingsEntity(userId = userId)
        val now = System.currentTimeMillis()
        val isNew = current.baseCloudVersion == 0L
        val updated = current.copy(
            themeMode = (themeMode?.name ?: current.themeMode),
            notificationsEnabled = notificationsEnabled ?: current.notificationsEnabled,
            defaultReminderMinutesBefore = (defaultReminderMinutesBefore ?: current.defaultReminderMinutesBefore).coerceIn(0, 1440),
            autoBackupReminder = autoBackupReminder ?: current.autoBackupReminder,
            version = current.version + 1L,
            syncStatus = if (isNew) SyncStatus.PENDING_CREATE.name else SyncStatus.PENDING_UPDATE.name,
            updatedAtMillis = now
        )
        db.userSettingsDao().upsert(updated)
        enqueue(userId, EntityType.SETTINGS, "preferences", if (isNew) "CREATE" else "UPDATE")

        if (notificationsEnabled == false) {
            db.taskDao().getAllTasksIncludingDeleted(userId).forEach {
                ReminderScheduler.cancelTaskReminder(context, it.id)
            }
        } else if (notificationsEnabled == true) {
            rescheduleFutureReminders(userId)
        }
        triggerSyncAsync(userId)
    }

    suspend fun saveTask(
        userId: String,
        existingId: String?,
        title: String,
        description: String,
        dueDate: String,
        deadlineMillis: Long?,
        priority: TaskPriority,
        reminderAtMillis: Long?,
        projectId: String?,
        markCompleted: Boolean? = null
    ): TaskEntity {
        val now = System.currentTimeMillis()
        val id = existingId?.takeIf { it.isNotBlank() }?.let { sanitizeFirestoreId(it) }
            ?: "tsk_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val existing = db.taskDao().getTaskById(id)
        val isNew = existing == null || existing.baseCloudVersion == 0L
        val resolvedStatus = when (markCompleted) {
            true -> TaskStatus.COMPLETED.name
            false -> TaskStatus.PENDING.name
            null -> existing?.status ?: TaskStatus.PENDING.name
        }
        val resolvedCompletedAt = when (markCompleted) {
            true -> existing?.completedAtMillis ?: now
            false -> null
            null -> existing?.completedAtMillis
        }

        val entity = TaskEntity(
            id = id,
            userId = userId,
            title = title.trim().take(160).ifBlank { "Untitled task" },
            description = description.trim().take(2000),
            dueDate = dueDate,
            deadlineMillis = deadlineMillis,
            priority = priority.name,
            status = resolvedStatus,
            reminderAtMillis = reminderAtMillis,
            projectId = projectId?.takeIf { it.isNotBlank() },
            completedAtMillis = resolvedCompletedAt,
            version = (existing?.version ?: 0L) + 1L,
            baseCloudVersion = existing?.baseCloudVersion ?: 0L,
            createdAtMillis = existing?.createdAtMillis ?: now,
            updatedAtMillis = now,
            syncStatus = if (isNew) SyncStatus.PENDING_CREATE.name else SyncStatus.PENDING_UPDATE.name
        )
        db.taskDao().upsert(entity)
        enqueue(userId, EntityType.TASK, id, if (isNew) "CREATE" else "UPDATE")

        val settings = db.userSettingsDao().getSettings(userId)
        ReminderScheduler.scheduleTaskReminder(context, entity, settings?.notificationsEnabled != false)
        triggerSyncAsync(userId)
        return entity
    }

    suspend fun toggleTaskCompletion(userId: String, taskId: String) {
        val task = db.taskDao().getTaskById(taskId) ?: return
        val now = System.currentTimeMillis()
        val completing = task.status != TaskStatus.COMPLETED.name
        val isNew = task.baseCloudVersion == 0L
        val updated = task.copy(
            status = if (completing) TaskStatus.COMPLETED.name else TaskStatus.PENDING.name,
            completedAtMillis = if (completing) now else null,
            version = task.version + 1L,
            updatedAtMillis = now,
            syncStatus = if (isNew) SyncStatus.PENDING_CREATE.name else SyncStatus.PENDING_UPDATE.name
        )
        db.taskDao().upsert(updated)
        enqueue(userId, EntityType.TASK, taskId, if (isNew) "CREATE" else "UPDATE")
        val settings = db.userSettingsDao().getSettings(userId)
        ReminderScheduler.scheduleTaskReminder(context, updated, settings?.notificationsEnabled != false)
        triggerSyncAsync(userId)
    }

    suspend fun deleteTask(userId: String, taskId: String) {
        val task = db.taskDao().getTaskById(taskId) ?: return
        ReminderScheduler.cancelTaskReminder(context, taskId)
        if (task.baseCloudVersion == 0L) {
            db.taskDao().deleteById(taskId)
            db.syncQueueDao().remove("${EntityType.TASK.name}_$taskId")
        } else {
            db.taskDao().upsert(
                task.copy(
                    syncStatus = SyncStatus.PENDING_DELETE.name,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
            enqueue(userId, EntityType.TASK, taskId, "DELETE")
        }
        db.syncConflictDao().deleteById("${EntityType.TASK.name}_$taskId")
        triggerSyncAsync(userId)
    }

    suspend fun saveProject(
        userId: String,
        existingId: String?,
        name: String,
        description: String,
        startDate: String,
        targetDate: String,
        status: ProjectStatus,
        colorHex: String
    ): ProjectEntity {
        val now = System.currentTimeMillis()
        val id = existingId?.takeIf { it.isNotBlank() }?.let { sanitizeFirestoreId(it) }
            ?: "prj_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val existing = db.projectDao().getProjectById(id)
        val isNew = existing == null || existing.baseCloudVersion == 0L

        val entity = ProjectEntity(
            id = id,
            userId = userId,
            name = name.trim().take(140).ifBlank { "Untitled Project" },
            description = description.trim().take(2000),
            startDate = startDate,
            targetDate = targetDate,
            status = status.name,
            colorHex = if (colorHex.matches(Regex("^#[0-9A-Fa-f]{6}$"))) colorHex else "#8B72FF",
            version = (existing?.version ?: 0L) + 1L,
            baseCloudVersion = existing?.baseCloudVersion ?: 0L,
            createdAtMillis = existing?.createdAtMillis ?: now,
            updatedAtMillis = now,
            syncStatus = if (isNew) SyncStatus.PENDING_CREATE.name else SyncStatus.PENDING_UPDATE.name
        )
        db.projectDao().upsert(entity)
        enqueue(userId, EntityType.PROJECT, id, if (isNew) "CREATE" else "UPDATE")
        triggerSyncAsync(userId)
        return entity
    }

    suspend fun setProjectStatus(userId: String, projectId: String, status: ProjectStatus) {
        val project = db.projectDao().getProjectById(projectId) ?: return
        val isNew = project.baseCloudVersion == 0L
        db.projectDao().upsert(
            project.copy(
                status = status.name,
                version = project.version + 1L,
                updatedAtMillis = System.currentTimeMillis(),
                syncStatus = if (isNew) SyncStatus.PENDING_CREATE.name else SyncStatus.PENDING_UPDATE.name
            )
        )
        enqueue(userId, EntityType.PROJECT, projectId, if (isNew) "CREATE" else "UPDATE")
        triggerSyncAsync(userId)
    }

    suspend fun deleteProject(userId: String, projectId: String) {
        val project = db.projectDao().getProjectById(projectId) ?: return
        val now = System.currentTimeMillis()

        // Cascade delete milestones & journals cleanly
        db.milestoneDao().getAllMilestonesIncludingDeleted(userId)
            .filter { it.projectId == projectId }
            .forEach { m -> deleteMilestone(userId, m.id) }

        db.journalDao().getAllJournalsIncludingDeleted(userId)
            .filter { it.projectId == projectId }
            .forEach { j -> deleteJournal(userId, j.id) }

        if (project.baseCloudVersion == 0L) {
            db.projectDao().deleteById(projectId)
            db.syncQueueDao().remove("${EntityType.PROJECT.name}_$projectId")
        } else {
            db.projectDao().upsert(
                project.copy(syncStatus = SyncStatus.PENDING_DELETE.name, updatedAtMillis = now)
            )
            enqueue(userId, EntityType.PROJECT, projectId, "DELETE")
        }
        db.syncConflictDao().deleteById("${EntityType.PROJECT.name}_$projectId")
        triggerSyncAsync(userId)
    }

    suspend fun saveMilestone(
        userId: String,
        projectId: String,
        existingId: String?,
        title: String,
        description: String
    ): MilestoneEntity {
        val now = System.currentTimeMillis()
        val id = existingId?.takeIf { it.isNotBlank() }?.let { sanitizeFirestoreId(it) }
            ?: "mls_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val existing = db.milestoneDao().getMilestoneById(id)
        val isNew = existing == null || existing.baseCloudVersion == 0L
        val currentCount = db.milestoneDao().getAllMilestonesIncludingDeleted(userId).count { it.projectId == projectId }

        val entity = MilestoneEntity(
            id = id,
            userId = userId,
            projectId = sanitizeFirestoreId(projectId),
            title = title.trim().take(160).ifBlank { "Milestone" },
            description = description.trim().take(1000),
            completed = existing?.completed ?: false,
            completedAtMillis = existing?.completedAtMillis,
            sortOrder = existing?.sortOrder ?: currentCount,
            version = (existing?.version ?: 0L) + 1L,
            baseCloudVersion = existing?.baseCloudVersion ?: 0L,
            createdAtMillis = existing?.createdAtMillis ?: now,
            updatedAtMillis = now,
            syncStatus = if (isNew) SyncStatus.PENDING_CREATE.name else SyncStatus.PENDING_UPDATE.name
        )
        db.milestoneDao().upsert(entity)
        enqueue(userId, EntityType.MILESTONE, id, if (isNew) "CREATE" else "UPDATE")
        triggerSyncAsync(userId)
        return entity
    }

    suspend fun toggleMilestone(userId: String, milestoneId: String) {
        val m = db.milestoneDao().getMilestoneById(milestoneId) ?: return
        val now = System.currentTimeMillis()
        val completing = !m.completed
        val isNew = m.baseCloudVersion == 0L
        db.milestoneDao().upsert(
            m.copy(
                completed = completing,
                completedAtMillis = if (completing) now else null,
                version = m.version + 1L,
                updatedAtMillis = now,
                syncStatus = if (isNew) SyncStatus.PENDING_CREATE.name else SyncStatus.PENDING_UPDATE.name
            )
        )
        enqueue(userId, EntityType.MILESTONE, milestoneId, if (isNew) "CREATE" else "UPDATE")
        triggerSyncAsync(userId)
    }

    suspend fun deleteMilestone(userId: String, milestoneId: String) {
        val m = db.milestoneDao().getMilestoneById(milestoneId) ?: return
        if (m.baseCloudVersion == 0L) {
            db.milestoneDao().deleteById(milestoneId)
            db.syncQueueDao().remove("${EntityType.MILESTONE.name}_$milestoneId")
        } else {
            db.milestoneDao().upsert(
                m.copy(syncStatus = SyncStatus.PENDING_DELETE.name, updatedAtMillis = System.currentTimeMillis())
            )
            enqueue(userId, EntityType.MILESTONE, milestoneId, "DELETE")
        }
        db.syncConflictDao().deleteById("${EntityType.MILESTONE.name}_$milestoneId")
        triggerSyncAsync(userId)
    }

    suspend fun saveJournal(
        userId: String,
        projectId: String,
        existingId: String?,
        activityDate: String,
        workDescription: String,
        hoursSpent: Double,
        notes: String,
        blockers: String
    ): JournalEntryEntity {
        val now = System.currentTimeMillis()
        val id = existingId?.takeIf { it.isNotBlank() }?.let { sanitizeFirestoreId(it) }
            ?: "jrn_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val existing = db.journalDao().getJournalById(id)
        val isNew = existing == null || existing.baseCloudVersion == 0L

        val entity = JournalEntryEntity(
            id = id,
            userId = userId,
            projectId = sanitizeFirestoreId(projectId),
            activityDate = activityDate,
            workDescription = workDescription.trim().take(4000).ifBlank { "Work log" },
            hoursSpent = hoursSpent.coerceIn(0.0, 24.0),
            notes = notes.trim().take(2000),
            blockers = blockers.trim().take(2000),
            version = (existing?.version ?: 0L) + 1L,
            baseCloudVersion = existing?.baseCloudVersion ?: 0L,
            createdAtMillis = existing?.createdAtMillis ?: now,
            updatedAtMillis = now,
            syncStatus = if (isNew) SyncStatus.PENDING_CREATE.name else SyncStatus.PENDING_UPDATE.name
        )
        db.journalDao().upsert(entity)
        enqueue(userId, EntityType.JOURNAL, id, if (isNew) "CREATE" else "UPDATE")
        triggerSyncAsync(userId)
        return entity
    }

    suspend fun deleteJournal(userId: String, entryId: String) {
        val j = db.journalDao().getJournalById(entryId) ?: return
        if (j.baseCloudVersion == 0L) {
            db.journalDao().deleteById(entryId)
            db.syncQueueDao().remove("${EntityType.JOURNAL.name}_$entryId")
        } else {
            db.journalDao().upsert(
                j.copy(syncStatus = SyncStatus.PENDING_DELETE.name, updatedAtMillis = System.currentTimeMillis())
            )
            enqueue(userId, EntityType.JOURNAL, entryId, "DELETE")
        }
        db.syncConflictDao().deleteById("${EntityType.JOURNAL.name}_$entryId")
        triggerSyncAsync(userId)
    }

    suspend fun resolveConflict(userId: String, conflictId: String, keepLocal: Boolean) {
        val conflict = db.syncConflictDao().getConflicts(userId).firstOrNull { it.id == conflictId } ?: return
        val entityType = EntityType.fromRaw(conflict.entityType)
        if (keepLocal) {
            val targetVersion = conflict.cloudVersion + 1L
            when (entityType) {
                EntityType.TASK -> {
                    val local = db.taskDao().getTaskById(conflict.entityId)
                    if (local != null) {
                        db.taskDao().upsert(
                            local.copy(
                                version = targetVersion,
                                baseCloudVersion = conflict.cloudVersion,
                                syncStatus = SyncStatus.PENDING_UPDATE.name,
                                updatedAtMillis = System.currentTimeMillis()
                            )
                        )
                        enqueue(userId, EntityType.TASK, local.id, "UPDATE")
                    }
                }
                EntityType.PROJECT -> {
                    val local = db.projectDao().getProjectById(conflict.entityId)
                    if (local != null) {
                        db.projectDao().upsert(
                            local.copy(
                                version = targetVersion,
                                baseCloudVersion = conflict.cloudVersion,
                                syncStatus = SyncStatus.PENDING_UPDATE.name,
                                updatedAtMillis = System.currentTimeMillis()
                            )
                        )
                        enqueue(userId, EntityType.PROJECT, local.id, "UPDATE")
                    }
                }
                EntityType.MILESTONE -> {
                    val local = db.milestoneDao().getMilestoneById(conflict.entityId)
                    if (local != null) {
                        db.milestoneDao().upsert(
                            local.copy(
                                version = targetVersion,
                                baseCloudVersion = conflict.cloudVersion,
                                syncStatus = SyncStatus.PENDING_UPDATE.name,
                                updatedAtMillis = System.currentTimeMillis()
                            )
                        )
                        enqueue(userId, EntityType.MILESTONE, local.id, "UPDATE")
                    }
                }
                EntityType.JOURNAL -> {
                    val local = db.journalDao().getJournalById(conflict.entityId)
                    if (local != null) {
                        db.journalDao().upsert(
                            local.copy(
                                version = targetVersion,
                                baseCloudVersion = conflict.cloudVersion,
                                syncStatus = SyncStatus.PENDING_UPDATE.name,
                                updatedAtMillis = System.currentTimeMillis()
                            )
                        )
                        enqueue(userId, EntityType.JOURNAL, local.id, "UPDATE")
                    }
                }
                EntityType.SETTINGS -> {
                    val local = db.userSettingsDao().getSettings(userId)
                    if (local != null) {
                        db.userSettingsDao().upsert(
                            local.copy(
                                version = targetVersion,
                                baseCloudVersion = conflict.cloudVersion,
                                syncStatus = SyncStatus.PENDING_UPDATE.name
                            )
                        )
                        enqueue(userId, EntityType.SETTINGS, "preferences", "UPDATE")
                    }
                }
            }
        } else {
            applyCloudPayloadToLocal(userId, entityType, conflict.entityId, conflict.cloudPayloadJson)
        }
        db.syncConflictDao().deleteById(conflictId)
        if (keepLocal) triggerSyncAsync(userId)
    }

    private suspend fun applyCloudPayloadToLocal(userId: String, type: EntityType, entityId: String, jsonStr: String) {
        val json = JSONObject(jsonStr)
        when (type) {
            EntityType.TASK -> {
                db.taskDao().upsert(
                    TaskEntity(
                        id = entityId,
                        userId = userId,
                        title = json.optString("title"),
                        description = json.optString("description"),
                        dueDate = json.optString("dueDate"),
                        deadlineMillis = if (json.has("deadlineMillis")) json.optLong("deadlineMillis") else null,
                        priority = json.optString("priority", TaskPriority.NORMAL.name),
                        status = json.optString("status", TaskStatus.PENDING.name),
                        reminderAtMillis = if (json.has("reminderAtMillis")) json.optLong("reminderAtMillis") else null,
                        projectId = json.optString("projectId").takeIf { it.isNotBlank() },
                        completedAtMillis = if (json.has("completedAtMillis")) json.optLong("completedAtMillis") else null,
                        version = json.optLong("version", 1L),
                        baseCloudVersion = json.optLong("version", 1L),
                        createdAtMillis = json.optLong("createdAtMillis", System.currentTimeMillis()),
                        updatedAtMillis = json.optLong("updatedAtMillis", System.currentTimeMillis()),
                        syncStatus = SyncStatus.SYNCED.name
                    )
                )
            }
            EntityType.PROJECT -> {
                db.projectDao().upsert(
                    ProjectEntity(
                        id = entityId,
                        userId = userId,
                        name = json.optString("name"),
                        description = json.optString("description"),
                        startDate = json.optString("startDate"),
                        targetDate = json.optString("targetDate"),
                        status = json.optString("status", ProjectStatus.ACTIVE.name),
                        colorHex = json.optString("colorHex", "#8B72FF"),
                        version = json.optLong("version", 1L),
                        baseCloudVersion = json.optLong("version", 1L),
                        createdAtMillis = json.optLong("createdAtMillis", System.currentTimeMillis()),
                        updatedAtMillis = json.optLong("updatedAtMillis", System.currentTimeMillis()),
                        syncStatus = SyncStatus.SYNCED.name
                    )
                )
            }
            EntityType.MILESTONE -> {
                db.milestoneDao().upsert(
                    MilestoneEntity(
                        id = entityId,
                        userId = userId,
                        projectId = json.optString("projectId"),
                        title = json.optString("title"),
                        description = json.optString("description"),
                        completed = json.optBoolean("completed", false),
                        completedAtMillis = if (json.has("completedAtMillis")) json.optLong("completedAtMillis") else null,
                        sortOrder = json.optInt("sortOrder", 0),
                        version = json.optLong("version", 1L),
                        baseCloudVersion = json.optLong("version", 1L),
                        createdAtMillis = json.optLong("createdAtMillis", System.currentTimeMillis()),
                        updatedAtMillis = json.optLong("updatedAtMillis", System.currentTimeMillis()),
                        syncStatus = SyncStatus.SYNCED.name
                    )
                )
            }
            EntityType.JOURNAL -> {
                db.journalDao().upsert(
                    JournalEntryEntity(
                        id = entityId,
                        userId = userId,
                        projectId = json.optString("projectId"),
                        activityDate = json.optString("activityDate"),
                        workDescription = json.optString("workDescription"),
                        hoursSpent = json.optDouble("hoursSpent", 0.0),
                        notes = json.optString("notes"),
                        blockers = json.optString("blockers"),
                        version = json.optLong("version", 1L),
                        baseCloudVersion = json.optLong("version", 1L),
                        createdAtMillis = json.optLong("createdAtMillis", System.currentTimeMillis()),
                        updatedAtMillis = json.optLong("updatedAtMillis", System.currentTimeMillis()),
                        syncStatus = SyncStatus.SYNCED.name
                    )
                )
            }
            EntityType.SETTINGS -> {}
        }
    }

    private suspend fun enqueue(userId: String, type: EntityType, entityId: String, operation: String) {
        db.syncQueueDao().enqueue(
            SyncQueueEntity(
                key = "${type.name}_$entityId",
                userId = userId,
                entityType = type.name,
                entityId = entityId,
                operation = operation,
                retryCount = 0,
                lastError = null,
                enqueuedAtMillis = System.currentTimeMillis()
            )
        )
    }

    fun triggerSyncAsync(userId: String) {
        scope.launch {
            syncNow(userId)
        }
    }

    suspend fun syncNow(userId: String): Result<Unit> = syncMutex.withLock {
        if (!connectivityObserver.isOnline.value) {
            _transientSyncError.value = context.localizedString(R.string.msg_offline_changes_saved)
            return Result.failure(IllegalStateException(context.localizedString(R.string.msg_sync_queued)))
        }
        val activeUid = auth.currentUser?.uid
        if (activeUid.isNullOrBlank() || activeUid != userId) {
            return Result.failure(IllegalStateException("User not signed in"))
        }

        _isSyncing.value = true
        _transientSyncError.value = null

        return try {
            val queue = db.syncQueueDao().getQueue(userId)
            val orderedQueue = queue.sortedWith(
                compareBy<SyncQueueEntity> { item ->
                    val isDelete = item.operation == "DELETE"
                    when (EntityType.fromRaw(item.entityType)) {
                        EntityType.SETTINGS -> 0
                        EntityType.PROJECT -> if (isDelete) 5 else 1
                        EntityType.TASK -> if (isDelete) 4 else 2
                        EntityType.MILESTONE -> if (isDelete) 3 else 3
                        EntityType.JOURNAL -> if (isDelete) 2 else 4
                    }
                }.thenBy { it.enqueuedAtMillis }
            )

            var anyPushFailure: String? = null
            for (item in orderedQueue) {
                val pushRes = processQueueItem(userId, item)
                if (pushRes.isFailure) {
                    val errMsg = pushRes.exceptionOrNull()?.toFriendlySyncMessage() ?: "Sync failed"
                    anyPushFailure = errMsg
                    db.syncQueueDao().enqueue(
                        item.copy(retryCount = item.retryCount + 1, lastError = errMsg)
                    )
                }
            }

            // Pull cloud snapshot for reinstall recovery & multi-device sync
            val pullResult = remote.fetchAllUserData(userId)
            if (pullResult.isSuccess) {
                val cloud = pullResult.getOrThrow()
                mergeCloudSnapshot(userId, cloud)
                val now = System.currentTimeMillis()
                if (anyPushFailure == null) {
                    db.syncMetadataDao().upsert(
                        SyncMetadataEntity(
                            userId = userId,
                            lastSyncedAtMillis = now,
                            lastRestoredAtMillis = db.syncMetadataDao().getMetadata(userId)?.lastRestoredAtMillis ?: now,
                            lastSyncError = null
                        )
                    )
                    remote.pushSyncMetadata(userId, now)
                } else {
                    val prev = db.syncMetadataDao().getMetadata(userId)
                    db.syncMetadataDao().upsert(
                        SyncMetadataEntity(
                            userId = userId,
                            lastSyncedAtMillis = prev?.lastSyncedAtMillis,
                            lastRestoredAtMillis = prev?.lastRestoredAtMillis,
                            lastSyncError = anyPushFailure
                        )
                    )
                    _transientSyncError.value = anyPushFailure
                }
                rescheduleFutureReminders(userId)
                if (anyPushFailure == null) Result.success(Unit) else Result.failure(IllegalStateException(anyPushFailure))
            } else {
                val msg = pullResult.exceptionOrNull()?.toFriendlySyncMessage() ?: "Cloud sync error"
                val prev = db.syncMetadataDao().getMetadata(userId)
                db.syncMetadataDao().upsert(
                    SyncMetadataEntity(
                        userId = userId,
                        lastSyncedAtMillis = prev?.lastSyncedAtMillis,
                        lastRestoredAtMillis = prev?.lastRestoredAtMillis,
                        lastSyncError = msg
                    )
                )
                _transientSyncError.value = msg
                Result.failure(pullResult.exceptionOrNull() ?: IllegalStateException(msg))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("SyncEngine", "Sync failed", e)
            val msg = e.toFriendlySyncMessage()
            _transientSyncError.value = msg
            Result.failure(e)
        } finally {
            _isSyncing.value = false
        }
    }

    private suspend fun processQueueItem(userId: String, item: SyncQueueEntity): Result<Unit> {
        val type = EntityType.fromRaw(item.entityType)
        if (item.operation == "DELETE") {
            val res = when (type) {
                EntityType.TASK -> remote.deleteTask(userId, item.entityId)
                EntityType.PROJECT -> remote.deleteProject(userId, item.entityId)
                EntityType.MILESTONE -> remote.deleteMilestone(userId, item.entityId)
                EntityType.JOURNAL -> remote.deleteJournal(userId, item.entityId)
                EntityType.SETTINGS -> Result.success(Unit)
            }
            if (res.isSuccess) {
                when (type) {
                    EntityType.TASK -> db.taskDao().deleteById(item.entityId)
                    EntityType.PROJECT -> db.projectDao().deleteById(item.entityId)
                    EntityType.MILESTONE -> db.milestoneDao().deleteById(item.entityId)
                    EntityType.JOURNAL -> db.journalDao().deleteById(item.entityId)
                    EntityType.SETTINGS -> {}
                }
                db.syncQueueDao().remove(item.key)
            }
            return res
        }

        when (type) {
            EntityType.SETTINGS -> {
                val local = db.userSettingsDao().getSettings(userId) ?: run {
                    db.syncQueueDao().remove(item.key)
                    return Result.success(Unit)
                }
                val res = remote.pushSettings(local)
                if (res.isSuccess) {
                    db.userSettingsDao().upsert(local.copy(baseCloudVersion = local.version, syncStatus = SyncStatus.SYNCED.name))
                    db.syncQueueDao().remove(item.key)
                }
                return res
            }

            EntityType.PROJECT -> {
                val local = db.projectDao().getProjectById(item.entityId) ?: run {
                    db.syncQueueDao().remove(item.key)
                    return Result.success(Unit)
                }
                if (local.baseCloudVersion > 0L) {
                    val remoteRes = remote.getRemoteProject(userId, local.id)
                    val remoteDoc = remoteRes.getOrNull()
                    if (remoteDoc != null && remoteDoc.version > local.baseCloudVersion) {
                        recordProjectConflict(local, remoteDoc.name, remoteDoc.description, remoteDoc.startDate, remoteDoc.targetDate, remoteDoc.status, remoteDoc.colorHex, remoteDoc.version, remoteDoc.clientUpdatedAtMillis)
                        db.syncQueueDao().remove(item.key)
                        return Result.success(Unit)
                    }
                }
                val res = remote.pushProject(local)
                if (res.isSuccess) {
                    db.projectDao().upsert(local.copy(baseCloudVersion = local.version, syncStatus = SyncStatus.SYNCED.name))
                    db.syncQueueDao().remove(item.key)
                }
                return res
            }

            EntityType.TASK -> {
                val local = db.taskDao().getTaskById(item.entityId) ?: run {
                    db.syncQueueDao().remove(item.key)
                    return Result.success(Unit)
                }
                if (local.baseCloudVersion > 0L) {
                    val remoteRes = remote.getRemoteTask(userId, local.id)
                    val r = remoteRes.getOrNull()
                    if (r != null && r.version > local.baseCloudVersion) {
                        recordTaskConflict(local, r.title, r.description, r.dueDate, r.deadlineMillis, r.priority, r.status, r.reminderAtMillis, r.projectId, r.completedAtMillis, r.version, r.clientUpdatedAtMillis)
                        db.syncQueueDao().remove(item.key)
                        return Result.success(Unit)
                    }
                }
                val res = remote.pushTask(local)
                if (res.isSuccess) {
                    db.taskDao().upsert(local.copy(baseCloudVersion = local.version, syncStatus = SyncStatus.SYNCED.name))
                    db.syncQueueDao().remove(item.key)
                }
                return res
            }

            EntityType.MILESTONE -> {
                val local = db.milestoneDao().getMilestoneById(item.entityId) ?: run {
                    db.syncQueueDao().remove(item.key)
                    return Result.success(Unit)
                }
                if (local.baseCloudVersion > 0L) {
                    val remoteRes = remote.getRemoteMilestone(userId, local.id)
                    val r = remoteRes.getOrNull()
                    if (r != null && r.version > local.baseCloudVersion) {
                        recordMilestoneConflict(local, r.title, r.description, r.completed, r.completedAtMillis, r.sortOrder.toInt(), r.version, r.clientUpdatedAtMillis)
                        db.syncQueueDao().remove(item.key)
                        return Result.success(Unit)
                    }
                }
                val res = remote.pushMilestone(local)
                if (res.isSuccess) {
                    db.milestoneDao().upsert(local.copy(baseCloudVersion = local.version, syncStatus = SyncStatus.SYNCED.name))
                    db.syncQueueDao().remove(item.key)
                }
                return res
            }

            EntityType.JOURNAL -> {
                val local = db.journalDao().getJournalById(item.entityId) ?: run {
                    db.syncQueueDao().remove(item.key)
                    return Result.success(Unit)
                }
                if (local.baseCloudVersion > 0L) {
                    val remoteRes = remote.getRemoteJournal(userId, local.id)
                    val r = remoteRes.getOrNull()
                    if (r != null && r.version > local.baseCloudVersion) {
                        recordJournalConflict(local, r.activityDate, r.workDescription, r.hoursSpent, r.notes, r.blockers, r.version, r.clientUpdatedAtMillis)
                        db.syncQueueDao().remove(item.key)
                        return Result.success(Unit)
                    }
                }
                val res = remote.pushJournal(local)
                if (res.isSuccess) {
                    db.journalDao().upsert(local.copy(baseCloudVersion = local.version, syncStatus = SyncStatus.SYNCED.name))
                    db.syncQueueDao().remove(item.key)
                }
                return res
            }
        }
    }

    private suspend fun mergeCloudSnapshot(userId: String, cloud: com.example.data.remote.CloudUserSnapshot) {
        cloud.profile?.let { db.userProfileDao().upsert(it) }

        cloud.settings?.let { remoteSettings ->
            val local = db.userSettingsDao().getSettings(userId)
            if (local == null || local.syncStatus == SyncStatus.SYNCED.name || local.baseCloudVersion == 0L) {
                if (local == null || remoteSettings.version >= local.version || local.syncStatus == SyncStatus.SYNCED.name) {
                    db.userSettingsDao().upsert(remoteSettings)
                }
            }
        }

        // Projects
        val localProjects = db.projectDao().getAllProjectsIncludingDeleted(userId).associateBy { it.id }
        val remoteProjectIds = cloud.projects.map { it.id }.toSet()
        for (rp in cloud.projects) {
            val lp = localProjects[rp.id]
            if (lp == null) {
                db.projectDao().upsert(rp)
            } else if (lp.syncStatus == SyncStatus.SYNCED.name) {
                if (rp.version >= lp.version) db.projectDao().upsert(rp)
            } else if (lp.syncStatus != SyncStatus.PENDING_DELETE.name && rp.version > lp.baseCloudVersion) {
                recordProjectConflict(lp, rp.name, rp.description, rp.startDate, rp.targetDate, rp.status, rp.colorHex, rp.version, rp.updatedAtMillis)
            }
        }
        localProjects.values.filter { it.syncStatus == SyncStatus.SYNCED.name && it.id !in remoteProjectIds }
            .forEach { db.projectDao().deleteById(it.id) }

        // Tasks
        val localTasks = db.taskDao().getAllTasksIncludingDeleted(userId).associateBy { it.id }
        val remoteTaskIds = cloud.tasks.map { it.id }.toSet()
        for (rt in cloud.tasks) {
            val lt = localTasks[rt.id]
            if (lt == null) {
                db.taskDao().upsert(rt)
            } else if (lt.syncStatus == SyncStatus.SYNCED.name) {
                if (rt.version >= lt.version) db.taskDao().upsert(rt)
            } else if (lt.syncStatus != SyncStatus.PENDING_DELETE.name && rt.version > lt.baseCloudVersion) {
                recordTaskConflict(lt, rt.title, rt.description, rt.dueDate, rt.deadlineMillis, rt.priority, rt.status, rt.reminderAtMillis, rt.projectId, rt.completedAtMillis, rt.version, rt.updatedAtMillis)
            }
        }
        localTasks.values.filter { it.syncStatus == SyncStatus.SYNCED.name && it.id !in remoteTaskIds }
            .forEach {
                ReminderScheduler.cancelTaskReminder(context, it.id)
                db.taskDao().deleteById(it.id)
            }

        // Milestones
        val localMilestones = db.milestoneDao().getAllMilestonesIncludingDeleted(userId).associateBy { it.id }
        val remoteMilestoneIds = cloud.milestones.map { it.id }.toSet()
        for (rm in cloud.milestones) {
            val lm = localMilestones[rm.id]
            if (lm == null) {
                db.milestoneDao().upsert(rm)
            } else if (lm.syncStatus == SyncStatus.SYNCED.name) {
                if (rm.version >= lm.version) db.milestoneDao().upsert(rm)
            } else if (lm.syncStatus != SyncStatus.PENDING_DELETE.name && rm.version > lm.baseCloudVersion) {
                recordMilestoneConflict(lm, rm.title, rm.description, rm.completed, rm.completedAtMillis, rm.sortOrder, rm.version, rm.updatedAtMillis)
            }
        }
        localMilestones.values.filter { it.syncStatus == SyncStatus.SYNCED.name && it.id !in remoteMilestoneIds }
            .forEach { db.milestoneDao().deleteById(it.id) }

        // Journals
        val localJournals = db.journalDao().getAllJournalsIncludingDeleted(userId).associateBy { it.id }
        val remoteJournalIds = cloud.journals.map { it.id }.toSet()
        for (rj in cloud.journals) {
            val lj = localJournals[rj.id]
            if (lj == null) {
                db.journalDao().upsert(rj)
            } else if (lj.syncStatus == SyncStatus.SYNCED.name) {
                if (rj.version >= lj.version) db.journalDao().upsert(rj)
            } else if (lj.syncStatus != SyncStatus.PENDING_DELETE.name && rj.version > lj.baseCloudVersion) {
                recordJournalConflict(lj, rj.activityDate, rj.workDescription, rj.hoursSpent, rj.notes, rj.blockers, rj.version, rj.updatedAtMillis)
            }
        }
        localJournals.values.filter { it.syncStatus == SyncStatus.SYNCED.name && it.id !in remoteJournalIds }
            .forEach { db.journalDao().deleteById(it.id) }
    }

    private suspend fun recordTaskConflict(
        local: TaskEntity,
        rTitle: String,
        rDesc: String,
        rDueDate: String,
        rDeadline: Long?,
        rPriority: String,
        rStatus: String,
        rReminder: Long?,
        rProjectId: String?,
        rCompletedAt: Long?,
        rVersion: Long,
        rUpdatedAt: Long
    ) {
        val json = JSONObject().apply {
            put("title", rTitle)
            put("description", rDesc)
            put("dueDate", rDueDate)
            rDeadline?.let { put("deadlineMillis", it) }
            put("priority", rPriority)
            put("status", rStatus)
            rReminder?.let { put("reminderAtMillis", it) }
            rProjectId?.let { put("projectId", it) }
            rCompletedAt?.let { put("completedAtMillis", it) }
            put("version", rVersion)
            put("createdAtMillis", local.createdAtMillis)
            put("updatedAtMillis", rUpdatedAt)
        }.toString()
        db.taskDao().upsert(local.copy(syncStatus = SyncStatus.CONFLICT.name))
        db.syncConflictDao().upsert(
            SyncConflictEntity(
                id = "${EntityType.TASK.name}_${local.id}",
                userId = local.userId,
                entityType = EntityType.TASK.name,
                entityId = local.id,
                title = "Task: ${local.title}",
                localSummary = "${local.title} (${local.status}, v${local.version})",
                cloudSummary = "$rTitle ($rStatus, v$rVersion)",
                cloudPayloadJson = json,
                cloudVersion = rVersion
            )
        )
    }

    private suspend fun recordProjectConflict(
        local: ProjectEntity,
        rName: String,
        rDesc: String,
        rStart: String,
        rTarget: String,
        rStatus: String,
        rColor: String,
        rVersion: Long,
        rUpdatedAt: Long
    ) {
        val json = JSONObject().apply {
            put("name", rName)
            put("description", rDesc)
            put("startDate", rStart)
            put("targetDate", rTarget)
            put("status", rStatus)
            put("colorHex", rColor)
            put("version", rVersion)
            put("createdAtMillis", local.createdAtMillis)
            put("updatedAtMillis", rUpdatedAt)
        }.toString()
        db.projectDao().upsert(local.copy(syncStatus = SyncStatus.CONFLICT.name))
        db.syncConflictDao().upsert(
            SyncConflictEntity(
                id = "${EntityType.PROJECT.name}_${local.id}",
                userId = local.userId,
                entityType = EntityType.PROJECT.name,
                entityId = local.id,
                title = "Project: ${local.name}",
                localSummary = "${local.name} (${local.status}, v${local.version})",
                cloudSummary = "$rName ($rStatus, v$rVersion)",
                cloudPayloadJson = json,
                cloudVersion = rVersion
            )
        )
    }

    private suspend fun recordMilestoneConflict(
        local: MilestoneEntity,
        rTitle: String,
        rDesc: String,
        rCompleted: Boolean,
        rCompletedAt: Long?,
        rSortOrder: Int,
        rVersion: Long,
        rUpdatedAt: Long
    ) {
        val json = JSONObject().apply {
            put("projectId", local.projectId)
            put("title", rTitle)
            put("description", rDesc)
            put("completed", rCompleted)
            rCompletedAt?.let { put("completedAtMillis", it) }
            put("sortOrder", rSortOrder)
            put("version", rVersion)
            put("createdAtMillis", local.createdAtMillis)
            put("updatedAtMillis", rUpdatedAt)
        }.toString()
        db.milestoneDao().upsert(local.copy(syncStatus = SyncStatus.CONFLICT.name))
        db.syncConflictDao().upsert(
            SyncConflictEntity(
                id = "${EntityType.MILESTONE.name}_${local.id}",
                userId = local.userId,
                entityType = EntityType.MILESTONE.name,
                entityId = local.id,
                title = "Milestone: ${local.title}",
                localSummary = "${local.title} (${if (local.completed) "Done" else "Pending"}, v${local.version})",
                cloudSummary = "$rTitle (${if (rCompleted) "Done" else "Pending"}, v$rVersion)",
                cloudPayloadJson = json,
                cloudVersion = rVersion
            )
        )
    }

    private suspend fun recordJournalConflict(
        local: JournalEntryEntity,
        rDate: String,
        rWork: String,
        rHours: Double,
        rNotes: String,
        rBlockers: String,
        rVersion: Long,
        rUpdatedAt: Long
    ) {
        val json = JSONObject().apply {
            put("projectId", local.projectId)
            put("activityDate", rDate)
            put("workDescription", rWork)
            put("hoursSpent", rHours)
            put("notes", rNotes)
            put("blockers", rBlockers)
            put("version", rVersion)
            put("createdAtMillis", local.createdAtMillis)
            put("updatedAtMillis", rUpdatedAt)
        }.toString()
        db.journalDao().upsert(local.copy(syncStatus = SyncStatus.CONFLICT.name))
        db.syncConflictDao().upsert(
            SyncConflictEntity(
                id = "${EntityType.JOURNAL.name}_${local.id}",
                userId = local.userId,
                entityType = EntityType.JOURNAL.name,
                entityId = local.id,
                title = "Journal ($rDate)",
                localSummary = "${local.workDescription.take(40)} (${local.hoursSpent}h, v${local.version})",
                cloudSummary = "${rWork.take(40)} (${rHours}h, v$rVersion)",
                cloudPayloadJson = json,
                cloudVersion = rVersion
            )
        )
    }

    suspend fun rescheduleFutureReminders(userId: String) {
        val settings = db.userSettingsDao().getSettings(userId)
        val enabled = settings?.notificationsEnabled != false
        val future = db.taskDao().getFutureReminderTasks(System.currentTimeMillis())
            .filter { it.userId == userId }
        for (t in future) {
            ReminderScheduler.scheduleTaskReminder(context, t, enabled)
        }
    }

    suspend fun clearLocalCache(userId: String, forceEvenIfUnsynced: Boolean = false): Result<Unit> {
        val queue = db.syncQueueDao().getQueue(userId)
        if (queue.isNotEmpty() && !forceEvenIfUnsynced) {
            return Result.failure(
                UnsyncedChangesException(context.localizedString(R.string.msg_unsynced_warning, queue.size))
            )
        }
        db.taskDao().getAllTasksIncludingDeleted(userId).forEach {
            ReminderScheduler.cancelTaskReminder(context, it.id)
        }
        db.journalDao().deleteForUser(userId)
        db.milestoneDao().deleteForUser(userId)
        db.taskDao().deleteForUser(userId)
        db.projectDao().deleteForUser(userId)
        db.syncQueueDao().deleteForUser(userId)
        db.syncConflictDao().deleteForUser(userId)
        db.syncMetadataDao().deleteForUser(userId)
        return if (connectivityObserver.isOnline.value) {
            syncNow(userId)
        } else {
            Result.success(Unit)
        }
    }

    suspend fun deleteAllUserAccountData(userId: String): Result<Unit> {
        val cloudRes = remote.deleteAllUserCloudData(userId)
        if (cloudRes.isFailure) return cloudRes
        db.taskDao().getAllTasksIncludingDeleted(userId).forEach {
            ReminderScheduler.cancelTaskReminder(context, it.id)
        }
        db.journalDao().deleteForUser(userId)
        db.milestoneDao().deleteForUser(userId)
        db.taskDao().deleteForUser(userId)
        db.projectDao().deleteForUser(userId)
        db.userSettingsDao().deleteForUser(userId)
        db.userProfileDao().deleteForUser(userId)
        db.syncQueueDao().deleteForUser(userId)
        db.syncConflictDao().deleteForUser(userId)
        db.syncMetadataDao().deleteForUser(userId)
        return Result.success(Unit)
    }

    suspend fun checkForAppUpdate(): Result<AppUpdateInfo?> {
        if (!connectivityObserver.isOnline.value) {
            return Result.failure(IllegalStateException(context.localizedString(R.string.msg_offline_update_check)))
        }
        val remoteRes = remote.fetchLatestAppVersion()
        return remoteRes.map { cfg -> AppUpdateManager.evaluateUpdate(cfg) }
    }

    fun postAppUpdateNotification(update: AppUpdateInfo) {
        ReminderScheduler.showAppUpdateNotification(context, update)
    }
}
