package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.backup.BackupManager
import com.example.data.local.JournalEntryEntity
import com.example.data.local.LocalBackupRecordEntity
import com.example.data.local.MilestoneEntity
import com.example.data.local.ProfileExtras
import com.example.data.local.ProfileExtrasPreferences
import com.example.data.local.ProjectEntity
import com.example.data.local.SyncConflictEntity
import com.example.data.local.TaskEntity
import com.example.data.local.UserProfileEntity
import com.example.data.local.UserSettingsEntity
import com.example.data.model.AppUpdateInfo
import com.example.data.model.ProjectProgressInfo
import com.example.data.model.ProjectStatus
import com.example.data.model.SyncSummary
import com.example.data.model.TaskPriority
import com.example.data.model.ThemeMode
import com.example.data.sync.ProductivityRepository
import com.example.data.sync.UnsyncedChangesException
import com.example.i18n.localizedString
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val appContext: Context,
    private val repository: ProductivityRepository,
    private val backupManager: BackupManager,
    private val profileExtrasPrefs: ProfileExtrasPreferences,
    val currentUserId: String,
    firebaseUser: FirebaseUser?
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val profile: StateFlow<UserProfileEntity?> = repository.observeProfile(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val profileExtras: StateFlow<ProfileExtras> = profileExtrasPrefs.observe(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ProfileExtras())

    val settings: StateFlow<UserSettingsEntity> = repository.observeSettings(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserSettingsEntity(userId = currentUserId))

    val tasks: StateFlow<List<TaskEntity>> = repository.observeTasks(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val projects: StateFlow<List<ProjectEntity>> = repository.observeProjects(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val milestones: StateFlow<List<MilestoneEntity>> = repository.observeMilestones(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val projectProgress: StateFlow<Map<String, ProjectProgressInfo>> = repository.observeProjectProgress(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val journals: StateFlow<List<JournalEntryEntity>> = repository.observeJournals(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val conflicts: StateFlow<List<SyncConflictEntity>> = repository.observeConflicts(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val localBackups: StateFlow<List<LocalBackupRecordEntity>> = repository.observeLocalBackups(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val syncSummary: StateFlow<SyncSummary> = repository.observeSyncSummary(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SyncSummary())

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _selectedCalendarYearMonth = MutableStateFlow(DateUtils.currentYearMonth())
    val selectedCalendarYearMonth: StateFlow<Pair<Int, Int>> = _selectedCalendarYearMonth.asStateFlow()

    private val _selectedCalendarDate = MutableStateFlow(DateUtils.todayIso())
    val selectedCalendarDate: StateFlow<String> = _selectedCalendarDate.asStateFlow()

    val dailyReport: StateFlow<DailyReportStats> = combine(tasks, journals) { t, j ->
        ReportCalculator.computeDailyReport(DateUtils.todayIso(), t, j)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        DailyReportStats(DateUtils.todayIso(), 0, 0, 0, 0, 0, 0.0)
    )

    val weeklyReport: StateFlow<WeeklyReportStats> = combine(tasks, journals, projectProgress) { t, j, p ->
        ReportCalculator.computeWeeklyReport(t, j, p)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        WeeklyReportStats(0, 0, 0, 0, emptyList(), 0.0, 0, 0)
    )

    val monthlyReport: StateFlow<MonthlyReportStats> = combine(
        selectedCalendarYearMonth,
        tasks,
        projects,
        projectProgress,
        journals
    ) { ym, t, pr, prog, j ->
        ReportCalculator.computeMonthlyReport(ym.first, ym.second, t, pr, prog, j)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        MonthlyReportStats(DateUtils.formatMonthYear(2026, 11), 0, 0, 0, "", 0, 0, 0, 0.0, 0)
    )

    private val _availableUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    val availableUpdate: StateFlow<AppUpdateInfo?> = _availableUpdate.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    private var lastNotifiedUpdateVersion: Int? = null

    init {
        if (firebaseUser != null) {
            viewModelScope.launch(Dispatchers.IO) {
                val res = repository.ensureUserInitialized(firebaseUser)
                if (res.getOrNull() == true) {
                    _events.tryEmit(appContext.localizedString(R.string.msg_restored_cloud_backup))
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.connectivityObserver.isOnline
                .filter { it }
                .collect {
                    checkForUpdates(manual = false)
                }
        }
    }

    fun checkForUpdates(manual: Boolean = true) {
        viewModelScope.launch {
            if (_isCheckingUpdate.value) return@launch
            _isCheckingUpdate.value = true
            val res = repository.checkForAppUpdate()
            _isCheckingUpdate.value = false
            if (res.isSuccess) {
                val info = res.getOrNull()
                _availableUpdate.value = info
                if (info != null) {
                    val alreadyNotified = lastNotifiedUpdateVersion == info.latestVersionCode
                    if (manual || !alreadyNotified) {
                        lastNotifiedUpdateVersion = info.latestVersionCode
                        _showUpdateDialog.value = true
                        if (settings.value.notificationsEnabled) {
                            repository.postAppUpdateNotification(info)
                        }
                    }
                } else if (manual) {
                    _events.tryEmit(appContext.localizedString(R.string.msg_latest_version))
                }
            } else if (manual) {
                _events.tryEmit(res.exceptionOrNull()?.message ?: appContext.localizedString(R.string.msg_offline_update_check))
            }
        }
    }

    fun updateUserProfile(
        displayName: String,
        profession: String,
        gender: String,
        dateOfBirth: String
    ) {
        val cleanName = displayName.trim()
        if (cleanName.isEmpty()) {
            _events.tryEmit(appContext.localizedString(R.string.msg_enter_name))
            return
        }
        viewModelScope.launch {
            repository.updateUserProfileName(currentUserId, cleanName)
            profileExtrasPrefs.save(
                currentUserId,
                ProfileExtras(
                    profession = profession.trim(),
                    gender = gender.trim(),
                    dateOfBirth = dateOfBirth.trim()
                )
            )
            _events.tryEmit(appContext.localizedString(R.string.msg_profile_updated))
        }
    }

    fun openUpdateDialog() {
        if (_availableUpdate.value != null) {
            _showUpdateDialog.value = true
        }
    }

    fun dismissUpdateDialog() {
        _showUpdateDialog.value = false
    }

    fun syncNow() {
        viewModelScope.launch {
            _isRefreshing.value = true
            val res = repository.syncNow(currentUserId)
            _isRefreshing.value = false
            if (res.isSuccess) {
                _events.tryEmit(appContext.localizedString(R.string.msg_sync_success))
            } else {
                _events.tryEmit(res.exceptionOrNull()?.message ?: appContext.localizedString(R.string.msg_sync_queued))
            }
        }
    }

    fun saveTask(
        existingId: String?,
        title: String,
        description: String,
        dueDate: String,
        deadlineMillis: Long?,
        priority: TaskPriority,
        reminderAtMillis: Long?,
        projectId: String?,
        markCompleted: Boolean? = null
    ) {
        viewModelScope.launch {
            repository.saveTask(
                userId = currentUserId,
                existingId = existingId,
                title = title,
                description = description,
                dueDate = dueDate,
                deadlineMillis = deadlineMillis,
                priority = priority,
                reminderAtMillis = reminderAtMillis,
                projectId = projectId,
                markCompleted = markCompleted
            )
            val msg = when {
                markCompleted == true -> appContext.localizedString(R.string.msg_task_updated_completed)
                existingId == null -> appContext.localizedString(R.string.msg_task_saved)
                else -> appContext.localizedString(R.string.msg_task_updated)
            }
            _events.tryEmit(msg)
        }
    }

    fun toggleTask(taskId: String) {
        viewModelScope.launch {
            repository.toggleTaskCompletion(currentUserId, taskId)
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            repository.deleteTask(currentUserId, taskId)
            _events.tryEmit(appContext.localizedString(R.string.msg_task_deleted))
        }
    }

    fun saveProject(
        existingId: String?,
        name: String,
        description: String,
        startDate: String,
        targetDate: String,
        status: ProjectStatus,
        colorHex: String
    ) {
        viewModelScope.launch {
            repository.saveProject(
                userId = currentUserId,
                existingId = existingId,
                name = name,
                description = description,
                startDate = startDate,
                targetDate = targetDate,
                status = status,
                colorHex = colorHex
            )
            _events.tryEmit(
                appContext.localizedString(
                    if (existingId == null) R.string.msg_project_created else R.string.msg_project_updated
                )
            )
        }
    }

    fun setProjectStatus(projectId: String, status: ProjectStatus) {
        viewModelScope.launch {
            repository.setProjectStatus(currentUserId, projectId, status)
            val statusLabel = appContext.localizedString(status.labelRes)
            _events.tryEmit(appContext.localizedString(R.string.msg_project_status_changed, statusLabel))
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(currentUserId, projectId)
            _events.tryEmit(appContext.localizedString(R.string.msg_project_deleted))
        }
    }

    fun saveMilestone(projectId: String, existingId: String?, title: String, description: String) {
        viewModelScope.launch {
            repository.saveMilestone(currentUserId, projectId, existingId, title, description)
            _events.tryEmit(
                appContext.localizedString(
                    if (existingId == null) R.string.msg_milestone_added else R.string.msg_milestone_updated
                )
            )
        }
    }

    fun toggleMilestone(milestoneId: String) {
        viewModelScope.launch {
            repository.toggleMilestone(currentUserId, milestoneId)
        }
    }

    fun deleteMilestone(milestoneId: String) {
        viewModelScope.launch {
            repository.deleteMilestone(currentUserId, milestoneId)
            _events.tryEmit(appContext.localizedString(R.string.msg_milestone_deleted))
        }
    }

    fun saveJournal(
        projectId: String,
        existingId: String?,
        activityDate: String,
        workDescription: String,
        hoursSpent: Double,
        notes: String,
        blockers: String
    ) {
        viewModelScope.launch {
            repository.saveJournal(
                userId = currentUserId,
                projectId = projectId,
                existingId = existingId,
                activityDate = activityDate,
                workDescription = workDescription,
                hoursSpent = hoursSpent,
                notes = notes,
                blockers = blockers
            )
            _events.tryEmit(
                appContext.localizedString(
                    if (existingId == null) R.string.msg_journal_saved else R.string.msg_journal_updated
                )
            )
        }
    }

    fun deleteJournal(entryId: String) {
        viewModelScope.launch {
            repository.deleteJournal(currentUserId, entryId)
            _events.tryEmit(appContext.localizedString(R.string.msg_journal_deleted))
        }
    }

    fun updateTheme(mode: ThemeMode) {
        viewModelScope.launch {
            repository.updateSettings(currentUserId, themeMode = mode)
        }
    }

    fun updateNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings(currentUserId, notificationsEnabled = enabled)
            _events.tryEmit(
                appContext.localizedString(
                    if (enabled) R.string.msg_reminders_enabled else R.string.msg_reminders_paused
                )
            )
        }
    }

    fun updateDefaultReminderMinutes(minutes: Int) {
        viewModelScope.launch {
            repository.updateSettings(currentUserId, defaultReminderMinutesBefore = minutes)
        }
    }

    fun resolveConflict(conflictId: String, keepLocal: Boolean) {
        viewModelScope.launch {
            repository.resolveConflict(currentUserId, conflictId, keepLocal)
            _events.tryEmit(
                appContext.localizedString(
                    if (keepLocal) R.string.msg_conflict_kept_local else R.string.msg_conflict_used_cloud
                )
            )
        }
    }

    fun selectCalendarMonth(year: Int, monthZeroBased: Int) {
        _selectedCalendarYearMonth.value = year to monthZeroBased
    }

    fun shiftCalendarMonth(delta: Int) {
        val (y, m) = _selectedCalendarYearMonth.value
        val total = y * 12 + m + delta
        val newY = Math.floorDiv(total, 12)
        val newM = Math.floorMod(total, 12)
        _selectedCalendarYearMonth.value = newY to newM
    }

    fun selectCalendarDate(isoDate: String) {
        _selectedCalendarDate.value = isoDate
    }

    fun suggestExportFileName(): String = backupManager.suggestExportFileName()

    fun exportToUri(uri: Uri) {
        viewModelScope.launch {
            val res = backupManager.exportToUri(currentUserId, uri)
            _events.tryEmit(res.getOrElse { it.localizedMessage ?: appContext.localizedString(R.string.msg_export_failed) })
        }
    }

    fun createLocalBackup() {
        viewModelScope.launch {
            val res = backupManager.createLocalBackupFile(currentUserId)
            if (res.isSuccess) {
                val rec = res.getOrThrow()
                _events.tryEmit(appContext.localizedString(R.string.msg_local_backup_created, rec.fileName, rec.itemCount))
            } else {
                _events.tryEmit(res.exceptionOrNull()?.localizedMessage ?: appContext.localizedString(R.string.msg_local_backup_failed))
            }
        }
    }

    fun deleteLocalBackup(record: LocalBackupRecordEntity) {
        viewModelScope.launch {
            backupManager.deleteLocalBackupFile(record)
            _events.tryEmit(appContext.localizedString(R.string.msg_local_backup_deleted))
        }
    }

    fun importAndRestoreFromUri(uri: Uri) {
        viewModelScope.launch {
            val textRes = backupManager.readUriText(uri)
            if (textRes.isFailure) {
                _events.tryEmit(textRes.exceptionOrNull()?.localizedMessage ?: appContext.localizedString(R.string.msg_read_file_error))
                return@launch
            }
            val restoreRes = backupManager.restoreFromBackupJson(currentUserId, textRes.getOrThrow())
            if (restoreRes.isSuccess) {
                _events.tryEmit(appContext.localizedString(R.string.msg_restored_items, restoreRes.getOrThrow()))
            } else {
                _events.tryEmit(restoreRes.exceptionOrNull()?.localizedMessage ?: appContext.localizedString(R.string.msg_invalid_backup))
            }
        }
    }

    fun restoreFromLocalBackup(record: LocalBackupRecordEntity) {
        viewModelScope.launch {
            val res = backupManager.restoreFromLocalBackupFile(currentUserId, record)
            if (res.isSuccess) {
                _events.tryEmit(appContext.localizedString(R.string.msg_restored_from_file, res.getOrThrow(), record.fileName))
            } else {
                _events.tryEmit(res.exceptionOrNull()?.localizedMessage ?: appContext.localizedString(R.string.msg_restore_failed))
            }
        }
    }

    fun clearLocalCache(forceEvenIfUnsynced: Boolean = false, onUnsyncedWarning: (String) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.clearLocalCache(currentUserId, forceEvenIfUnsynced)
            if (res.isSuccess) {
                _events.tryEmit(appContext.localizedString(R.string.msg_cache_refreshed))
            } else {
                val ex = res.exceptionOrNull()
                val msg = ex?.message ?: appContext.localizedString(R.string.msg_cache_clear_failed)
                if (ex is UnsyncedChangesException) {
                    onUnsyncedWarning(msg)
                } else {
                    _events.tryEmit(msg)
                }
            }
        }
    }

    fun deleteAllAccountData(onComplete: () -> Unit) {
        viewModelScope.launch {
            val res = repository.deleteAllUserAccountData(currentUserId)
            if (res.isSuccess) {
                onComplete()
            } else {
                _events.tryEmit(res.exceptionOrNull()?.localizedMessage ?: appContext.localizedString(R.string.msg_delete_cloud_failed))
            }
        }
    }
}
