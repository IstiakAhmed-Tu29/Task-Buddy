package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.ProjectStatus
import com.example.data.model.SyncStatus
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.data.model.ThemeMode

@Entity(
    tableName = "user_profiles",
    indices = [Index("userId")]
)
data class UserProfileEntity(
    @PrimaryKey val userId: String,
    val displayName: String,
    val email: String,
    val photoUrl: String?,
    val createdAtMillis: Long,
    val lastLoginAtMillis: Long
)

@Entity(
    tableName = "user_settings",
    indices = [Index("userId")]
)
data class UserSettingsEntity(
    @PrimaryKey val userId: String,
    val themeMode: String = ThemeMode.DARK.name,
    val notificationsEnabled: Boolean = true,
    val defaultReminderMinutesBefore: Int = 15,
    val autoBackupReminder: Boolean = false,
    val version: Long = 1L,
    val baseCloudVersion: Long = 0L,
    val syncStatus: String = SyncStatus.PENDING_CREATE.name,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "tasks",
    indices = [Index("userId"), Index("dueDate"), Index("projectId"), Index("syncStatus")]
)
data class TaskEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val description: String,
    val dueDate: String, // ISO yyyy-MM-dd
    val deadlineMillis: Long? = null,
    val priority: String = TaskPriority.NORMAL.name,
    val status: String = TaskStatus.PENDING.name,
    val reminderAtMillis: Long? = null,
    val projectId: String? = null,
    val completedAtMillis: Long? = null,
    val version: Long = 1L,
    val baseCloudVersion: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncStatus.PENDING_CREATE.name
)

@Entity(
    tableName = "projects",
    indices = [Index("userId"), Index("status"), Index("syncStatus")]
)
data class ProjectEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val description: String,
    val startDate: String, // ISO yyyy-MM-dd
    val targetDate: String, // ISO yyyy-MM-dd
    val status: String = ProjectStatus.ACTIVE.name,
    val colorHex: String = "#8B72FF",
    val version: Long = 1L,
    val baseCloudVersion: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncStatus.PENDING_CREATE.name
)

@Entity(
    tableName = "milestones",
    indices = [Index("userId"), Index("projectId"), Index("syncStatus")]
)
data class MilestoneEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val projectId: String,
    val title: String,
    val description: String,
    val completed: Boolean = false,
    val completedAtMillis: Long? = null,
    val sortOrder: Int = 0,
    val version: Long = 1L,
    val baseCloudVersion: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncStatus.PENDING_CREATE.name
)

@Entity(
    tableName = "journal_entries",
    indices = [Index("userId"), Index("projectId"), Index("activityDate"), Index("syncStatus")]
)
data class JournalEntryEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val projectId: String,
    val activityDate: String, // ISO yyyy-MM-dd
    val workDescription: String,
    val hoursSpent: Double = 0.0,
    val notes: String = "",
    val blockers: String = "",
    val version: Long = 1L,
    val baseCloudVersion: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncStatus.PENDING_CREATE.name
)

@Entity(
    tableName = "sync_queue",
    indices = [Index("userId"), Index("entityType", "entityId")]
)
data class SyncQueueEntity(
    @PrimaryKey val key: String, // "${entityType}_${entityId}"
    val userId: String,
    val entityType: String,
    val entityId: String,
    val operation: String, // CREATE, UPDATE, DELETE
    val retryCount: Int = 0,
    val lastError: String? = null,
    val enqueuedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "sync_metadata")
data class SyncMetadataEntity(
    @PrimaryKey val userId: String,
    val lastSyncedAtMillis: Long? = null,
    val lastRestoredAtMillis: Long? = null,
    val lastSyncError: String? = null
)

@Entity(
    tableName = "sync_conflicts",
    indices = [Index("userId")]
)
data class SyncConflictEntity(
    @PrimaryKey val id: String, // "${entityType}_${entityId}"
    val userId: String,
    val entityType: String,
    val entityId: String,
    val title: String,
    val localSummary: String,
    val cloudSummary: String,
    val cloudPayloadJson: String,
    val cloudVersion: Long,
    val detectedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "local_backups",
    indices = [Index("userId")]
)
data class LocalBackupRecordEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val fileName: String,
    val filePath: String,
    val createdAtMillis: Long,
    val itemCount: Int
)
