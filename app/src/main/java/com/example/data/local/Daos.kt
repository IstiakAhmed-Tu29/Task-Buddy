package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profiles WHERE userId = :userId LIMIT 1")
    fun observeProfile(userId: String): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profiles WHERE userId = :userId LIMIT 1")
    suspend fun getProfile(userId: String): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: UserProfileEntity)

    @Query("DELETE FROM user_profiles WHERE userId = :userId")
    suspend fun deleteForUser(userId: String)
}

@Dao
interface UserSettingsDao {
    @Query("SELECT * FROM user_settings WHERE userId = :userId LIMIT 1")
    fun observeSettings(userId: String): Flow<UserSettingsEntity?>

    @Query("SELECT * FROM user_settings WHERE userId = :userId LIMIT 1")
    suspend fun getSettings(userId: String): UserSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: UserSettingsEntity)

    @Query("DELETE FROM user_settings WHERE userId = :userId")
    suspend fun deleteForUser(userId: String)
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE userId = :userId AND syncStatus != 'PENDING_DELETE' ORDER BY dueDate ASC, updatedAtMillis DESC")
    fun observeTasks(userId: String): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE userId = :userId")
    suspend fun getAllTasksIncludingDeleted(userId: String): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getTaskById(id: String): TaskEntity?

    @Query("SELECT * FROM tasks WHERE reminderAtMillis IS NOT NULL AND reminderAtMillis > :nowMillis AND status = 'PENDING' AND syncStatus != 'PENDING_DELETE'")
    suspend fun getFutureReminderTasks(nowMillis: Long): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: TaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tasks: List<TaskEntity>)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM tasks WHERE userId = :userId")
    suspend fun deleteForUser(userId: String)
}

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects WHERE userId = :userId AND syncStatus != 'PENDING_DELETE' ORDER BY updatedAtMillis DESC")
    fun observeProjects(userId: String): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE userId = :userId")
    suspend fun getAllProjectsIncludingDeleted(userId: String): List<ProjectEntity>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(project: ProjectEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(projects: List<ProjectEntity>)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM projects WHERE userId = :userId")
    suspend fun deleteForUser(userId: String)
}

@Dao
interface MilestoneDao {
    @Query("SELECT * FROM milestones WHERE userId = :userId AND syncStatus != 'PENDING_DELETE' ORDER BY sortOrder ASC, createdAtMillis ASC")
    fun observeMilestones(userId: String): Flow<List<MilestoneEntity>>

    @Query("SELECT * FROM milestones WHERE userId = :userId AND projectId = :projectId AND syncStatus != 'PENDING_DELETE' ORDER BY sortOrder ASC, createdAtMillis ASC")
    fun observeProjectMilestones(userId: String, projectId: String): Flow<List<MilestoneEntity>>

    @Query("SELECT * FROM milestones WHERE userId = :userId")
    suspend fun getAllMilestonesIncludingDeleted(userId: String): List<MilestoneEntity>

    @Query("SELECT * FROM milestones WHERE id = :id LIMIT 1")
    suspend fun getMilestoneById(id: String): MilestoneEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(milestone: MilestoneEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(milestones: List<MilestoneEntity>)

    @Query("DELETE FROM milestones WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM milestones WHERE projectId = :projectId")
    suspend fun deleteByProjectId(projectId: String)

    @Query("DELETE FROM milestones WHERE userId = :userId")
    suspend fun deleteForUser(userId: String)
}

@Dao
interface JournalDao {
    @Query("SELECT * FROM journal_entries WHERE userId = :userId AND syncStatus != 'PENDING_DELETE' ORDER BY activityDate DESC, createdAtMillis DESC")
    fun observeJournals(userId: String): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries WHERE userId = :userId AND projectId = :projectId AND syncStatus != 'PENDING_DELETE' ORDER BY activityDate DESC, createdAtMillis DESC")
    fun observeProjectJournals(userId: String, projectId: String): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries WHERE userId = :userId")
    suspend fun getAllJournalsIncludingDeleted(userId: String): List<JournalEntryEntity>

    @Query("SELECT * FROM journal_entries WHERE id = :id LIMIT 1")
    suspend fun getJournalById(id: String): JournalEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: JournalEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<JournalEntryEntity>)

    @Query("DELETE FROM journal_entries WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM journal_entries WHERE projectId = :projectId")
    suspend fun deleteByProjectId(projectId: String)

    @Query("DELETE FROM journal_entries WHERE userId = :userId")
    suspend fun deleteForUser(userId: String)
}

@Dao
interface SyncQueueDao {
    @Query("SELECT * FROM sync_queue WHERE userId = :userId ORDER BY enqueuedAtMillis ASC")
    fun observeQueue(userId: String): Flow<List<SyncQueueEntity>>

    @Query("SELECT * FROM sync_queue WHERE userId = :userId ORDER BY enqueuedAtMillis ASC")
    suspend fun getQueue(userId: String): List<SyncQueueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(item: SyncQueueEntity)

    @Query("DELETE FROM sync_queue WHERE `key` = :key")
    suspend fun remove(key: String)

    @Query("DELETE FROM sync_queue WHERE userId = :userId")
    suspend fun deleteForUser(userId: String)
}

@Dao
interface SyncMetadataDao {
    @Query("SELECT * FROM sync_metadata WHERE userId = :userId LIMIT 1")
    fun observeMetadata(userId: String): Flow<SyncMetadataEntity?>

    @Query("SELECT * FROM sync_metadata WHERE userId = :userId LIMIT 1")
    suspend fun getMetadata(userId: String): SyncMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(metadata: SyncMetadataEntity)

    @Query("DELETE FROM sync_metadata WHERE userId = :userId")
    suspend fun deleteForUser(userId: String)
}

@Dao
interface SyncConflictDao {
    @Query("SELECT * FROM sync_conflicts WHERE userId = :userId ORDER BY detectedAtMillis DESC")
    fun observeConflicts(userId: String): Flow<List<SyncConflictEntity>>

    @Query("SELECT * FROM sync_conflicts WHERE userId = :userId")
    suspend fun getConflicts(userId: String): List<SyncConflictEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(conflict: SyncConflictEntity)

    @Query("DELETE FROM sync_conflicts WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM sync_conflicts WHERE userId = :userId")
    suspend fun deleteForUser(userId: String)
}

@Dao
interface LocalBackupRecordDao {
    @Query("SELECT * FROM local_backups WHERE userId = :userId ORDER BY createdAtMillis DESC")
    fun observeBackups(userId: String): Flow<List<LocalBackupRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: LocalBackupRecordEntity)

    @Query("DELETE FROM local_backups WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM local_backups WHERE userId = :userId")
    suspend fun deleteForUser(userId: String)
}
