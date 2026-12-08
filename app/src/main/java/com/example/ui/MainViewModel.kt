package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import com.google.firebase.auth.FirebaseUser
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
        MonthlyReportStats(DateUtils.formatMonthYear(2026, 11), 0, 0, 0, "No completions yet", 0, 0, 0, 0.0, 0)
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
            viewModelScope.launch {
                val res = repository.ensureUserInitialized(firebaseUser)
                if (res.getOrNull() == true) {
                    _events.tryEmit("Restored your tasks and projects from cloud backup.")
                }
            }
        }
        viewModelScope.launch {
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
                    _events.tryEmit("You're on the latest version.")
                }
            } else if (manual) {
                _events.tryEmit(res.exceptionOrNull()?.message ?: "Offline — connect to internet to check for updates.")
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
            _events.tryEmit("Please enter your name.")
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
            _events.tryEmit("Profile updated.")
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
                _events.tryEmit("All data synchronized with cloud.")
            } else {
                _events.tryEmit(res.exceptionOrNull()?.message ?: "Sync queued for when internet is available.")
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
                markCompleted == true -> "Task updated & marked completed"
                existingId == null -> "Task saved"
                else -> "Task updated"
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
            _events.tryEmit("Task deleted")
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
            _events.tryEmit(if (existingId == null) "Project created" else "Project updated")
        }
    }

    fun setProjectStatus(projectId: String, status: ProjectStatus) {
        viewModelScope.launch {
            repository.setProjectStatus(currentUserId, projectId, status)
            _events.tryEmit("Project marked ${status.label.lowercase()}")
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(currentUserId, projectId)
            _events.tryEmit("Project deleted")
        }
    }

    fun saveMilestone(projectId: String, existingId: String?, title: String, description: String) {
        viewModelScope.launch {
            repository.saveMilestone(currentUserId, projectId, existingId, title, description)
            _events.tryEmit(if (existingId == null) "Milestone added" else "Milestone updated")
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
            _events.tryEmit("Milestone deleted")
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
            _events.tryEmit(if (existingId == null) "Journal entry saved" else "Journal entry updated")
        }
    }

    fun deleteJournal(entryId: String) {
        viewModelScope.launch {
            repository.deleteJournal(currentUserId, entryId)
            _events.tryEmit("Journal entry deleted")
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
            _events.tryEmit(if (enabled) "Reminders enabled" else "Reminders paused")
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
            _events.tryEmit(if (keepLocal) "Kept local version and queued sync." else "Restored cloud version.")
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
            _events.tryEmit(res.getOrElse { it.localizedMessage ?: "Export failed" })
        }
    }

    fun createLocalBackup() {
        viewModelScope.launch {
            val res = backupManager.createLocalBackupFile(currentUserId)
            if (res.isSuccess) {
                val rec = res.getOrThrow()
                _events.tryEmit("Created local backup: ${rec.fileName} (${rec.itemCount} items)")
            } else {
                _events.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Failed to create local backup")
            }
        }
    }

    fun deleteLocalBackup(record: LocalBackupRecordEntity) {
        viewModelScope.launch {
            backupManager.deleteLocalBackupFile(record)
            _events.tryEmit("Deleted local backup file (cloud data untouched).")
        }
    }

    fun importAndRestoreFromUri(uri: Uri) {
        viewModelScope.launch {
            val textRes = backupManager.readUriText(uri)
            if (textRes.isFailure) {
                _events.tryEmit(textRes.exceptionOrNull()?.localizedMessage ?: "Unable to read file")
                return@launch
            }
            val restoreRes = backupManager.restoreFromBackupJson(currentUserId, textRes.getOrThrow())
            if (restoreRes.isSuccess) {
                _events.tryEmit("Restored ${restoreRes.getOrThrow()} items (safety copy saved).")
            } else {
                _events.tryEmit(restoreRes.exceptionOrNull()?.localizedMessage ?: "Invalid backup file")
            }
        }
    }

    fun restoreFromLocalBackup(record: LocalBackupRecordEntity) {
        viewModelScope.launch {
            val res = backupManager.restoreFromLocalBackupFile(currentUserId, record)
            if (res.isSuccess) {
                _events.tryEmit("Restored ${res.getOrThrow()} items from ${record.fileName}")
            } else {
                _events.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Failed to restore backup")
            }
        }
    }

    fun clearLocalCache(forceEvenIfUnsynced: Boolean = false, onUnsyncedWarning: (String) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.clearLocalCache(currentUserId, forceEvenIfUnsynced)
            if (res.isSuccess) {
                _events.tryEmit("Local cache refreshed from cloud.")
            } else {
                val msg = res.exceptionOrNull()?.message ?: "Cache clear failed"
                if (msg.contains("unsynchronized", ignoreCase = true)) {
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
                _events.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Failed to delete cloud account data.")
            }
        }
    }
}
