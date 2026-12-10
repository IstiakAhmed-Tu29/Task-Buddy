package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

import com.example.R

enum class TaskPriority(val label: String, val labelRes: Int, val sortRank: Int) {
    HIGH("High", R.string.priority_high, 0),
    NORMAL("Normal", R.string.priority_normal, 1),
    LOW("Low", R.string.priority_low, 2);

    companion object {
        fun fromRaw(raw: String?): TaskPriority =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NORMAL
    }
}

enum class TaskStatus(val label: String, val labelRes: Int) {
    PENDING("Pending", R.string.status_pending),
    COMPLETED("Completed", R.string.status_completed);

    companion object {
        fun fromRaw(raw: String?): TaskStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class ProjectStatus(val label: String, val labelRes: Int) {
    ACTIVE("Active", R.string.project_status_active),
    COMPLETED("Completed", R.string.project_status_completed),
    ARCHIVED("Archived", R.string.project_status_archived);

    companion object {
        fun fromRaw(raw: String?): ProjectStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

enum class ThemeMode(val label: String, val labelRes: Int) {
    DARK("Dark Mode", R.string.theme_dark),
    LIGHT("Light Mode", R.string.theme_light),
    SYSTEM("System Default", R.string.theme_system);

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DARK
    }
}

enum class SyncStatus {
    SYNCED,
    PENDING_CREATE,
    PENDING_UPDATE,
    PENDING_DELETE,
    CONFLICT,
    FAILED;

    companion object {
        fun fromRaw(raw: String?): SyncStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING_CREATE
    }
}

enum class EntityType {
    SETTINGS,
    PROJECT,
    TASK,
    MILESTONE,
    JOURNAL;

    companion object {
        fun fromRaw(raw: String?): EntityType =
            entries.firstOrNull { it.name == raw } ?: TASK
    }
}

data class SyncSummary(
    val isOnline: Boolean = true,
    val isSyncing: Boolean = false,
    val pendingCount: Int = 0,
    val conflictCount: Int = 0,
    val failedCount: Int = 0,
    val lastSyncedAtMillis: Long? = null,
    val lastErrorMessage: String? = null
)

data class ProjectProgressInfo(
    val projectId: String,
    val totalMilestones: Int,
    val completedMilestones: Int
) {
    val progressPercent: Int
        get() = if (totalMilestones <= 0) 0 else ((completedMilestones * 100f) / totalMilestones).toInt().coerceIn(0, 100)
}

@Keep
@IgnoreExtraProperties
data class FirestoreUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    @ServerTimestampPlaceholder val lastLoginAt: Timestamp? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreUserSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val themeMode: String = ThemeMode.DARK.name,
    val notificationsEnabled: Boolean = true,
    val defaultReminderMinutesBefore: Long = 15L,
    val autoBackupReminder: Boolean = false,
    val version: Long = 1L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val dueDate: String = "",
    val deadlineMillis: Long? = null,
    val priority: String = TaskPriority.NORMAL.name,
    val status: String = TaskStatus.PENDING.name,
    val reminderAtMillis: Long? = null,
    val projectId: String? = null,
    val completedAtMillis: Long? = null,
    val version: Long = 1L,
    val clientUpdatedAtMillis: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val startDate: String = "",
    val targetDate: String = "",
    val status: String = ProjectStatus.ACTIVE.name,
    val colorHex: String = "#8B72FF",
    val version: Long = 1L,
    val clientUpdatedAtMillis: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreMilestone(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val title: String = "",
    val description: String = "",
    val completed: Boolean = false,
    val completedAtMillis: Long? = null,
    val sortOrder: Long = 0L,
    val version: Long = 1L,
    val clientUpdatedAtMillis: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreJournalEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val activityDate: String = "",
    val workDescription: String = "",
    val hoursSpent: Double = 0.0,
    val notes: String = "",
    val blockers: String = "",
    val version: Long = 1L,
    val clientUpdatedAtMillis: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreAppVersionConfig(
    @DocumentId val id: String = "",
    val latestVersionCode: Long = 1L,
    val latestVersionName: String = "1.0",
    val releaseNotes: String = "",
    val downloadUrl: String = "",
    val mandatory: Boolean = false
)

data class AppUpdateInfo(
    val currentVersionCode: Int,
    val currentVersionName: String,
    val latestVersionCode: Int,
    val latestVersionName: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val isMandatory: Boolean
)

/**
 * Helper alias annotation note: Firestore uses [com.google.firebase.firestore.ServerTimestamp].
 * We write explicit serverTimestamp() maps on create/update for guaranteed rule parity.
 */
@Target(AnnotationTarget.PROPERTY)
@Retention(AnnotationRetention.RUNTIME)
annotation class ServerTimestampPlaceholder

fun sanitizeFirestoreId(raw: String): String =
    raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128).ifBlank { "item_${System.currentTimeMillis()}" }

fun buildOptionalDeleteOrValue(value: Any?): Any = value ?: FieldValue.delete()

/**
 * Stores an optional task note cleanly inside TaskEntity.description so Room SQLite and
 * Firestore document schemas remain 100% unchanged and backward-compatible.
 */
object TaskNoteCodec {
    private const val NOTE_MARKER = "\n\n[Task Note]\n"
    private const val NOTE_HEADER_PREFIX = "[Task Note]\n"

    fun split(rawDescription: String): Pair<String, String> {
        val markerIdx = rawDescription.indexOf(NOTE_MARKER)
        if (markerIdx >= 0) {
            val base = rawDescription.substring(0, markerIdx).trimEnd()
            val note = rawDescription.substring(markerIdx + NOTE_MARKER.length).trim()
            return base to note
        }
        if (rawDescription.startsWith(NOTE_HEADER_PREFIX)) {
            return "" to rawDescription.removePrefix(NOTE_HEADER_PREFIX).trim()
        }
        return rawDescription to ""
    }

    fun combine(baseDescription: String, taskNote: String): String {
        val cleanBase = baseDescription.trim()
        val cleanNote = taskNote.trim()
        if (cleanNote.isBlank()) return cleanBase.take(2000)
        if (cleanBase.isBlank()) return "$NOTE_HEADER_PREFIX$cleanNote".take(2000)
        return "$cleanBase$NOTE_MARKER$cleanNote".take(2000)
    }
}
