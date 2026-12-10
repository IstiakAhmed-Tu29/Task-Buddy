package com.example.data.backup

import android.content.Context
import android.net.Uri
import com.example.data.local.AppDatabase
import com.example.data.local.JournalEntryEntity
import com.example.data.local.LocalBackupRecordEntity
import com.example.data.local.MilestoneEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.SyncQueueEntity
import com.example.data.local.TaskEntity
import com.example.data.local.UserSettingsEntity
import com.example.data.model.EntityType
import com.example.data.model.ProjectStatus
import com.example.data.model.SyncStatus
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.data.model.ThemeMode
import com.example.data.model.sanitizeFirestoreId
import com.example.R
import com.example.data.sync.ProductivityRepository
import com.example.i18n.localizedString
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class BackupParseResult(
    val exportedAtMillis: Long,
    val tasks: List<TaskEntity>,
    val projects: List<ProjectEntity>,
    val milestones: List<MilestoneEntity>,
    val journals: List<JournalEntryEntity>,
    val settings: UserSettingsEntity?
)

class BackupManager(
    private val context: Context,
    private val db: AppDatabase,
    private val repository: ProductivityRepository
) {
    private val isoDateRegex = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")

    fun suggestExportFileName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "Task_Buddy_Backup_$stamp.json"
    }

    suspend fun buildExportJson(userId: String): String {
        val tasks = db.taskDao().getAllTasksIncludingDeleted(userId)
            .filter { it.syncStatus != SyncStatus.PENDING_DELETE.name }
        val projects = db.projectDao().getAllProjectsIncludingDeleted(userId)
            .filter { it.syncStatus != SyncStatus.PENDING_DELETE.name }
        val milestones = db.milestoneDao().getAllMilestonesIncludingDeleted(userId)
            .filter { it.syncStatus != SyncStatus.PENDING_DELETE.name }
        val journals = db.journalDao().getAllJournalsIncludingDeleted(userId)
            .filter { it.syncStatus != SyncStatus.PENDING_DELETE.name }
        val settings = db.userSettingsDao().getSettings(userId)
        val profile = db.userProfileDao().getProfile(userId)

        val root = JSONObject().apply {
            put("schemaVersion", 1)
            put("appName", "Task Buddy")
            put("exportedAtMillis", System.currentTimeMillis())
            put("userEmail", profile?.email ?: "")
            put("settings", settings?.let {
                JSONObject().apply {
                    put("themeMode", it.themeMode)
                    put("notificationsEnabled", it.notificationsEnabled)
                    put("defaultReminderMinutesBefore", it.defaultReminderMinutesBefore)
                    put("autoBackupReminder", it.autoBackupReminder)
                }
            })
            put("projects", JSONArray().apply {
                projects.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("description", p.description)
                        put("startDate", p.startDate)
                        put("targetDate", p.targetDate)
                        put("status", p.status)
                        put("colorHex", p.colorHex)
                        put("createdAtMillis", p.createdAtMillis)
                        put("updatedAtMillis", p.updatedAtMillis)
                    })
                }
            })
            put("milestones", JSONArray().apply {
                milestones.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id)
                        put("projectId", m.projectId)
                        put("title", m.title)
                        put("description", m.description)
                        put("completed", m.completed)
                        m.completedAtMillis?.let { put("completedAtMillis", it) }
                        put("sortOrder", m.sortOrder)
                        put("createdAtMillis", m.createdAtMillis)
                        put("updatedAtMillis", m.updatedAtMillis)
                    })
                }
            })
            put("tasks", JSONArray().apply {
                tasks.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("title", t.title)
                        put("description", t.description)
                        put("dueDate", t.dueDate)
                        t.deadlineMillis?.let { put("deadlineMillis", it) }
                        put("priority", t.priority)
                        put("status", t.status)
                        t.reminderAtMillis?.let { put("reminderAtMillis", it) }
                        t.projectId?.let { put("projectId", it) }
                        t.completedAtMillis?.let { put("completedAtMillis", it) }
                        put("createdAtMillis", t.createdAtMillis)
                        put("updatedAtMillis", t.updatedAtMillis)
                    })
                }
            })
            put("journalEntries", JSONArray().apply {
                journals.forEach { j ->
                    put(JSONObject().apply {
                        put("id", j.id)
                        put("projectId", j.projectId)
                        put("activityDate", j.activityDate)
                        put("workDescription", j.workDescription)
                        put("hoursSpent", j.hoursSpent)
                        put("notes", j.notes)
                        put("blockers", j.blockers)
                        put("createdAtMillis", j.createdAtMillis)
                        put("updatedAtMillis", j.updatedAtMillis)
                    })
                }
            })
        }
        return root.toString(2)
    }

    suspend fun exportToUri(userId: String, uri: Uri): Result<String> {
        return try {
            val json = buildExportJson(userId)
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(json.toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: return Result.failure(IllegalStateException("Unable to open destination file."))
            Result.success(context.localizedString(R.string.msg_export_success))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createLocalBackupFile(userId: String, prefix: String = "Manual"): Result<LocalBackupRecordEntity> {
        return try {
            val dir = File(context.filesDir, "backups/$userId").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val fileName = "${prefix}_Backup_$stamp.json"
            val file = File(dir, fileName)
            val json = buildExportJson(userId)
            file.writeText(json, Charsets.UTF_8)

            val parsed = parseAndValidateBackupJson(userId, json).getOrThrow()
            val count = parsed.tasks.size + parsed.projects.size + parsed.milestones.size + parsed.journals.size
            val record = LocalBackupRecordEntity(
                id = UUID.randomUUID().toString(),
                userId = userId,
                fileName = fileName,
                filePath = file.absolutePath,
                createdAtMillis = System.currentTimeMillis(),
                itemCount = count
            )
            db.localBackupRecordDao().upsert(record)
            Result.success(record)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteLocalBackupFile(record: LocalBackupRecordEntity) {
        try {
            File(record.filePath).delete()
        } catch (_: Exception) {}
        db.localBackupRecordDao().deleteById(record.id)
    }

    fun readUriText(uri: Uri): Result<String> {
        return try {
            val text = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            } ?: return Result.failure(IllegalStateException("Cannot read selected file."))
            Result.success(text)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun parseAndValidateBackupJson(userId: String, rawJson: String): Result<BackupParseResult> {
        return try {
            if (rawJson.isBlank()) return Result.failure(IllegalArgumentException("Backup file is empty."))
            val root = JSONObject(rawJson)
            val schemaVersion = root.optInt("schemaVersion", -1)
            if (schemaVersion != 1) {
                return Result.failure(IllegalArgumentException("Unsupported or invalid backup file (missing schemaVersion=1)."))
            }
            if (!root.has("tasks") || !root.has("projects") || !root.has("milestones") || !root.has("journalEntries")) {
                return Result.failure(IllegalArgumentException("Backup file is missing required data sections."))
            }

            val exportedAt = root.optLong("exportedAtMillis", System.currentTimeMillis())
            val now = System.currentTimeMillis()

            val projectsArr = root.getJSONArray("projects")
            val projects = mutableListOf<ProjectEntity>()
            val projectIds = mutableSetOf<String>()
            for (i in 0 until projectsArr.length()) {
                val obj = projectsArr.getJSONObject(i)
                val id = sanitizeFirestoreId(obj.optString("id"))
                val name = obj.optString("name").trim().take(140)
                val start = obj.optString("startDate")
                val target = obj.optString("targetDate")
                if (name.isBlank() || !isoDateRegex.matches(start) || !isoDateRegex.matches(target)) {
                    return Result.failure(IllegalArgumentException("Invalid project entry at index $i."))
                }
                val color = obj.optString("colorHex", "#8B72FF").let {
                    if (it.matches(Regex("^#[0-9A-Fa-f]{6}$"))) it else "#8B72FF"
                }
                projectIds.add(id)
                projects.add(
                    ProjectEntity(
                        id = id,
                        userId = userId,
                        name = name,
                        description = obj.optString("description").take(2000),
                        startDate = start,
                        targetDate = target,
                        status = ProjectStatus.fromRaw(obj.optString("status")).name,
                        colorHex = color,
                        version = 1L,
                        baseCloudVersion = 0L,
                        createdAtMillis = obj.optLong("createdAtMillis", now),
                        updatedAtMillis = obj.optLong("updatedAtMillis", now),
                        syncStatus = SyncStatus.PENDING_CREATE.name
                    )
                )
            }

            val milestonesArr = root.getJSONArray("milestones")
            val milestones = mutableListOf<MilestoneEntity>()
            for (i in 0 until milestonesArr.length()) {
                val obj = milestonesArr.getJSONObject(i)
                val id = sanitizeFirestoreId(obj.optString("id"))
                val projectId = sanitizeFirestoreId(obj.optString("projectId"))
                val title = obj.optString("title").trim().take(160)
                if (title.isBlank() || projectId !in projectIds) {
                    return Result.failure(IllegalArgumentException("Invalid milestone or missing parent project at index $i."))
                }
                milestones.add(
                    MilestoneEntity(
                        id = id,
                        userId = userId,
                        projectId = projectId,
                        title = title,
                        description = obj.optString("description").take(1000),
                        completed = obj.optBoolean("completed", false),
                        completedAtMillis = if (obj.has("completedAtMillis")) obj.optLong("completedAtMillis") else null,
                        sortOrder = obj.optInt("sortOrder", i).coerceAtLeast(0),
                        version = 1L,
                        baseCloudVersion = 0L,
                        createdAtMillis = obj.optLong("createdAtMillis", now),
                        updatedAtMillis = obj.optLong("updatedAtMillis", now),
                        syncStatus = SyncStatus.PENDING_CREATE.name
                    )
                )
            }

            val tasksArr = root.getJSONArray("tasks")
            val tasks = mutableListOf<TaskEntity>()
            for (i in 0 until tasksArr.length()) {
                val obj = tasksArr.getJSONObject(i)
                val id = sanitizeFirestoreId(obj.optString("id"))
                val title = obj.optString("title").trim().take(160)
                val dueDate = obj.optString("dueDate")
                if (title.isBlank() || !isoDateRegex.matches(dueDate)) {
                    return Result.failure(IllegalArgumentException("Invalid task entry at index $i."))
                }
                val linkedProject = obj.optString("projectId").takeIf { it.isNotBlank() }?.let { sanitizeFirestoreId(it) }
                tasks.add(
                    TaskEntity(
                        id = id,
                        userId = userId,
                        title = title,
                        description = obj.optString("description").take(2000),
                        dueDate = dueDate,
                        deadlineMillis = if (obj.has("deadlineMillis")) obj.optLong("deadlineMillis") else null,
                        priority = TaskPriority.fromRaw(obj.optString("priority")).name,
                        status = TaskStatus.fromRaw(obj.optString("status")).name,
                        reminderAtMillis = if (obj.has("reminderAtMillis")) obj.optLong("reminderAtMillis") else null,
                        projectId = linkedProject?.takeIf { it in projectIds },
                        completedAtMillis = if (obj.has("completedAtMillis")) obj.optLong("completedAtMillis") else null,
                        version = 1L,
                        baseCloudVersion = 0L,
                        createdAtMillis = obj.optLong("createdAtMillis", now),
                        updatedAtMillis = obj.optLong("updatedAtMillis", now),
                        syncStatus = SyncStatus.PENDING_CREATE.name
                    )
                )
            }

            val journalsArr = root.getJSONArray("journalEntries")
            val journals = mutableListOf<JournalEntryEntity>()
            for (i in 0 until journalsArr.length()) {
                val obj = journalsArr.getJSONObject(i)
                val id = sanitizeFirestoreId(obj.optString("id"))
                val projectId = sanitizeFirestoreId(obj.optString("projectId"))
                val activityDate = obj.optString("activityDate")
                val work = obj.optString("workDescription").trim().take(4000)
                if (work.isBlank() || !isoDateRegex.matches(activityDate) || projectId !in projectIds) {
                    return Result.failure(IllegalArgumentException("Invalid journal entry at index $i."))
                }
                journals.add(
                    JournalEntryEntity(
                        id = id,
                        userId = userId,
                        projectId = projectId,
                        activityDate = activityDate,
                        workDescription = work,
                        hoursSpent = obj.optDouble("hoursSpent", 0.0).coerceIn(0.0, 24.0),
                        notes = obj.optString("notes").take(2000),
                        blockers = obj.optString("blockers").take(2000),
                        version = 1L,
                        baseCloudVersion = 0L,
                        createdAtMillis = obj.optLong("createdAtMillis", now),
                        updatedAtMillis = obj.optLong("updatedAtMillis", now),
                        syncStatus = SyncStatus.PENDING_CREATE.name
                    )
                )
            }

            val settingsObj = root.optJSONObject("settings")
            val settings = settingsObj?.let {
                UserSettingsEntity(
                    userId = userId,
                    themeMode = ThemeMode.fromRaw(it.optString("themeMode")).name,
                    notificationsEnabled = it.optBoolean("notificationsEnabled", true),
                    defaultReminderMinutesBefore = it.optInt("defaultReminderMinutesBefore", 15).coerceIn(0, 1440),
                    autoBackupReminder = it.optBoolean("autoBackupReminder", false),
                    version = 1L,
                    baseCloudVersion = 0L,
                    syncStatus = SyncStatus.PENDING_CREATE.name,
                    updatedAtMillis = now
                )
            }

            Result.success(BackupParseResult(exportedAt, tasks, projects, milestones, journals, settings))
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Invalid JSON backup format: ${e.localizedMessage ?: "malformed JSON"}"))
        }
    }

    suspend fun restoreFromBackupJson(userId: String, rawJson: String): Result<Int> {
        val parsed = parseAndValidateBackupJson(userId, rawJson).getOrElse { return Result.failure(it) }

        // Always create a pre-restore safety copy first
        createLocalBackupFile(userId, prefix = "SafetyPreRestore")

        // Preserve existing baseCloudVersions so existing docs update cleanly instead of colliding
        val existingProjects = db.projectDao().getAllProjectsIncludingDeleted(userId).associateBy { it.id }
        val existingTasks = db.taskDao().getAllTasksIncludingDeleted(userId).associateBy { it.id }
        val existingMilestones = db.milestoneDao().getAllMilestonesIncludingDeleted(userId).associateBy { it.id }
        val existingJournals = db.journalDao().getAllJournalsIncludingDeleted(userId).associateBy { it.id }

        val mergedProjects = parsed.projects.map { p ->
            val prev = existingProjects[p.id]
            val base = prev?.baseCloudVersion ?: 0L
            p.copy(
                version = maxOf(prev?.version ?: 0L, base) + 1L,
                baseCloudVersion = base,
                syncStatus = if (base > 0L) SyncStatus.PENDING_UPDATE.name else SyncStatus.PENDING_CREATE.name
            )
        }
        val mergedMilestones = parsed.milestones.map { m ->
            val prev = existingMilestones[m.id]
            val base = prev?.baseCloudVersion ?: 0L
            m.copy(
                version = maxOf(prev?.version ?: 0L, base) + 1L,
                baseCloudVersion = base,
                syncStatus = if (base > 0L) SyncStatus.PENDING_UPDATE.name else SyncStatus.PENDING_CREATE.name
            )
        }
        val mergedTasks = parsed.tasks.map { t ->
            val prev = existingTasks[t.id]
            val base = prev?.baseCloudVersion ?: 0L
            t.copy(
                version = maxOf(prev?.version ?: 0L, base) + 1L,
                baseCloudVersion = base,
                syncStatus = if (base > 0L) SyncStatus.PENDING_UPDATE.name else SyncStatus.PENDING_CREATE.name
            )
        }
        val mergedJournals = parsed.journals.map { j ->
            val prev = existingJournals[j.id]
            val base = prev?.baseCloudVersion ?: 0L
            j.copy(
                version = maxOf(prev?.version ?: 0L, base) + 1L,
                baseCloudVersion = base,
                syncStatus = if (base > 0L) SyncStatus.PENDING_UPDATE.name else SyncStatus.PENDING_CREATE.name
            )
        }

        db.projectDao().upsertAll(mergedProjects)
        db.milestoneDao().upsertAll(mergedMilestones)
        db.taskDao().upsertAll(mergedTasks)
        db.journalDao().upsertAll(mergedJournals)
        parsed.settings?.let { s ->
            val prev = db.userSettingsDao().getSettings(userId)
            val base = prev?.baseCloudVersion ?: 0L
            db.userSettingsDao().upsert(
                s.copy(
                    version = maxOf(prev?.version ?: 0L, base) + 1L,
                    baseCloudVersion = base,
                    syncStatus = if (base > 0L) SyncStatus.PENDING_UPDATE.name else SyncStatus.PENDING_CREATE.name
                )
            )
            db.syncQueueDao().enqueue(
                SyncQueueEntity(
                    key = "${EntityType.SETTINGS.name}_preferences",
                    userId = userId,
                    entityType = EntityType.SETTINGS.name,
                    entityId = "preferences",
                    operation = if (base > 0L) "UPDATE" else "CREATE"
                )
            )
        }

        mergedProjects.forEach {
            db.syncQueueDao().enqueue(
                SyncQueueEntity("${EntityType.PROJECT.name}_${it.id}", userId, EntityType.PROJECT.name, it.id, if (it.baseCloudVersion > 0L) "UPDATE" else "CREATE")
            )
        }
        mergedTasks.forEach {
            db.syncQueueDao().enqueue(
                SyncQueueEntity("${EntityType.TASK.name}_${it.id}", userId, EntityType.TASK.name, it.id, if (it.baseCloudVersion > 0L) "UPDATE" else "CREATE")
            )
        }
        mergedMilestones.forEach {
            db.syncQueueDao().enqueue(
                SyncQueueEntity("${EntityType.MILESTONE.name}_${it.id}", userId, EntityType.MILESTONE.name, it.id, if (it.baseCloudVersion > 0L) "UPDATE" else "CREATE")
            )
        }
        mergedJournals.forEach {
            db.syncQueueDao().enqueue(
                SyncQueueEntity("${EntityType.JOURNAL.name}_${it.id}", userId, EntityType.JOURNAL.name, it.id, if (it.baseCloudVersion > 0L) "UPDATE" else "CREATE")
            )
        }

        repository.rescheduleFutureReminders(userId)
        repository.triggerSyncAsync(userId)
        val total = mergedProjects.size + mergedTasks.size + mergedMilestones.size + mergedJournals.size
        return Result.success(total)
    }

    suspend fun restoreFromLocalBackupFile(userId: String, record: LocalBackupRecordEntity): Result<Int> {
        return try {
            val file = File(record.filePath)
            if (!file.exists()) return Result.failure(IllegalStateException("Backup file no longer exists on device."))
            restoreFromBackupJson(userId, file.readText(Charsets.UTF_8))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
