package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.SessionPreferences
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.backup.BackupManager
import com.example.data.local.AppDatabase
import com.example.data.local.ProfileExtrasPreferences
import com.example.data.local.TaskEntity
import com.example.data.model.ThemeMode
import com.example.data.remote.FirestoreDataSource
import com.example.data.sync.ConnectivityObserver
import com.example.data.sync.ProductivityRepository
import com.example.data.update.AppUpdateManager
import com.example.i18n.AppLanguage
import com.example.i18n.AppLanguageHolder
import com.example.i18n.AppLanguagePreferences
import com.example.i18n.LocalAppLanguage
import com.example.i18n.LocalAppLocale
import com.example.i18n.LocalAppResources
import com.example.i18n.localizedResources
import com.example.i18n.localizedString
import com.example.i18n.tr
import com.example.ui.DateUtils
import com.example.ui.MainViewModel
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.ConflictResolutionDialog
import com.example.ui.components.FittedSingleLineText
import com.example.ui.components.UpdateAvailableDialog
import com.example.ui.screens.BackupExportScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.JournalHistoryScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.MoreSubScreen
import com.example.ui.screens.OnboardingAuthScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsProfileScreen
import com.example.ui.screens.TaskEditorBottomSheet
import com.example.ui.screens.TaskFilterTab
import com.example.ui.screens.TasksScreen
import com.example.ui.theme.DailyTaskManagerTheme
import com.example.ui.theme.LocalExtendedColors
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            AppNavigation()
        }
    }
}

enum class MainNavTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME(R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    TASKS(R.string.nav_tasks, Icons.Rounded.CheckCircle, Icons.Outlined.CheckCircle, "nav_tasks"),
    CALENDAR(R.string.nav_calendar, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_calendar"),
    PROJECTS(R.string.nav_projects, Icons.Rounded.Folder, Icons.Outlined.Folder, "nav_projects"),
    MORE(R.string.nav_more, Icons.Rounded.GridView, Icons.Outlined.GridView, "nav_more")
}

@Composable
fun AppNavigation() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val langPrefs = remember { AppLanguagePreferences(context.applicationContext) }
    val currentLanguage by langPrefs.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguageHolder.current)
    AppLanguageHolder.current = currentLanguage
    val localizedRes = remember(context, currentLanguage) { context.localizedResources(currentLanguage) }

    var authInstance by remember { mutableStateOf<FirebaseAuth?>(null) }
    var sessionCheckComplete by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val resolvedAuth = withContext(Dispatchers.IO) {
            val fa = Firebase.auth
            val prefs = SessionPreferences(context.applicationContext).getState()
            if (!prefs.rememberMe && fa.currentUser != null) {
                fa.signOut()
            }
            fa
        }
        authInstance = resolvedAuth
        sessionCheckComplete = true
    }

    val currentUser by remember(authInstance) {
        authInstance?.authStateFlow() ?: flowOf(null)
    }.collectAsStateWithLifecycle(initialValue = authInstance?.currentUser)
    val user = currentUser

    val onChangeLanguage: (AppLanguage) -> Unit = { targetLang ->
        AppLanguageHolder.current = targetLang
        scope.launch {
            langPrefs.setLanguage(targetLang)
        }
    }

    CompositionLocalProvider(
        LocalAppLanguage provides currentLanguage,
        LocalAppLocale provides currentLanguage.locale,
        LocalAppResources provides localizedRes
    ) {
        if (!sessionCheckComplete) {
            DailyTaskManagerTheme(themeMode = ThemeMode.DARK) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(LocalExtendedColors.current.primaryBackground)
                )
            }
        } else if (user == null) {
            DailyTaskManagerTheme(themeMode = ThemeMode.DARK) {
                OnboardingAuthScreen(
                    onAuthSuccess = {},
                    onSelectLanguage = onChangeLanguage
                )
            }
        } else {
            key(user.uid) {
                AuthenticatedAppRoot(
                    firebaseUser = user,
                    onChangeLanguage = onChangeLanguage
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedAppRoot(
    firebaseUser: FirebaseUser,
    onChangeLanguage: (AppLanguage) -> Unit
) {
    val uid = firebaseUser.uid
    val viewModel: MainViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = AppDatabase.getInstance(app)
                val remote = FirestoreDataSource(app)
                val connectivity = ConnectivityObserver(app)
                val repo = ProductivityRepository(app, db, remote, connectivity)
                val backup = BackupManager(app, db, repo)
                val profileExtrasPrefs = ProfileExtrasPreferences(app)
                MainViewModel(app.applicationContext, repo, backup, profileExtrasPrefs, uid, firebaseUser)
            }
        }
    )

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val themeMode = ThemeMode.fromRaw(settings.themeMode)

    DailyTaskManagerTheme(themeMode = themeMode) {
        MainAppShell(
            viewModel = viewModel,
            onChangeLanguage = onChangeLanguage
        )
    }
}

@Composable
private fun MainAppShell(
    viewModel: MainViewModel,
    onChangeLanguage: (AppLanguage) -> Unit
) {
    val ext = LocalExtendedColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lazyCredentialManager = remember(context) {
        lazy(LazyThreadSafetyMode.NONE) { CredentialManager.create(context) }
    }
    val snackbarHostState = remember { SnackbarHostState() }

    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val profileExtras by viewModel.profileExtras.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val milestones by viewModel.milestones.collectAsStateWithLifecycle()
    val projectProgress by viewModel.projectProgress.collectAsStateWithLifecycle()
    val journals by viewModel.journals.collectAsStateWithLifecycle()
    val conflicts by viewModel.conflicts.collectAsStateWithLifecycle()
    val localBackups by viewModel.localBackups.collectAsStateWithLifecycle()
    val syncSummary by viewModel.syncSummary.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val calendarYearMonth by viewModel.selectedCalendarYearMonth.collectAsStateWithLifecycle()
    val selectedCalendarDate by viewModel.selectedCalendarDate.collectAsStateWithLifecycle()
    val dailyReport by viewModel.dailyReport.collectAsStateWithLifecycle()
    val weeklyReport by viewModel.weeklyReport.collectAsStateWithLifecycle()
    val monthlyReport by viewModel.monthlyReport.collectAsStateWithLifecycle()
    val availableUpdate by viewModel.availableUpdate.collectAsStateWithLifecycle()
    val showUpdateDialog by viewModel.showUpdateDialog.collectAsStateWithLifecycle()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(MainNavTab.HOME) }
    var selectedTaskFilter by rememberSaveable { mutableStateOf(TaskFilterTab.ALL) }
    var moreSubScreen by rememberSaveable { mutableStateOf(MoreSubScreen.HUB) }
    var selectedProjectId by rememberSaveable { mutableStateOf<String?>(null) }

    var showTaskEditor by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var taskEditorInitialDate by remember { mutableStateOf(DateUtils.todayIso()) }
    var deletingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var showConflictDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val openNewTaskEditor: (String) -> Unit = { dateIso ->
        editingTask = null
        taskEditorInitialDate = dateIso
        showTaskEditor = true
    }

    val openEditTaskEditor: (TaskEntity) -> Unit = { t ->
        editingTask = t
        taskEditorInitialDate = t.dueDate
        showTaskEditor = true
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.primaryBackground)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ext.primaryBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                val showFab = currentTab == MainNavTab.HOME || currentTab == MainNavTab.TASKS || currentTab == MainNavTab.CALENDAR
                if (showFab) {
                    FloatingActionButton(
                        onClick = {
                            val defaultDate = if (currentTab == MainNavTab.CALENDAR) selectedCalendarDate else DateUtils.todayIso()
                            openNewTaskEditor(defaultDate)
                        },
                        containerColor = ext.primaryAccent,
                        contentColor = Color.White,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.testTag("fab_add_task")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = tr(R.string.calendar_add_task))
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = ext.secondaryBackground,
                        tonalElevation = 0.dp
                    ) {
                        MainNavTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    currentTab = tab
                                    if (tab != MainNavTab.MORE) moreSubScreen = MoreSubScreen.HUB
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tr(tab.labelRes)
                                    )
                                },
                                label = { FittedSingleLineText(tr(tab.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ext.primaryAccent,
                                    selectedTextColor = ext.primaryAccent,
                                    indicatorColor = ext.primaryAccent.copy(alpha = 0.16f),
                                    unselectedIconColor = ext.secondaryText,
                                    unselectedTextColor = ext.secondaryText
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = ext.secondaryBackground,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        MainNavTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    currentTab = tab
                                    if (tab != MainNavTab.MORE) moreSubScreen = MoreSubScreen.HUB
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tr(tab.labelRes)
                                    )
                                },
                                label = { FittedSingleLineText(tr(tab.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ext.primaryAccent,
                                    selectedTextColor = ext.primaryAccent,
                                    indicatorColor = ext.primaryAccent.copy(alpha = 0.16f),
                                    unselectedIconColor = ext.secondaryText,
                                    unselectedTextColor = ext.secondaryText
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxSize()
                    ) {
                        Crossfade(
                            targetState = currentTab,
                            animationSpec = tween(220),
                            label = "mainTabCrossfade"
                        ) { tab ->
                            when (tab) {
                                MainNavTab.HOME -> DashboardScreen(
                                    profile = profile,
                                    tasks = tasks,
                                    projects = projects,
                                    projectProgress = projectProgress,
                                    journals = journals,
                                    monthlyReport = monthlyReport,
                                    syncSummary = syncSummary,
                                    isRefreshing = isRefreshing,
                                    onRefreshSync = { viewModel.syncNow() },
                                    onResolveConflicts = { showConflictDialog = true },
                                    onOpenProfile = {
                                        currentTab = MainNavTab.MORE
                                        moreSubScreen = MoreSubScreen.SETTINGS_PROFILE
                                    },
                                    onAddTask = { openNewTaskEditor(DateUtils.todayIso()) },
                                    onEditTask = openEditTaskEditor,
                                    onToggleTask = { viewModel.toggleTask(it) },
                                    onDeleteTask = { deletingTask = it },
                                    onOpenProjects = {
                                        selectedProjectId = null
                                        currentTab = MainNavTab.PROJECTS
                                    },
                                    onOpenProjectDetail = { pid ->
                                        selectedProjectId = pid
                                        currentTab = MainNavTab.PROJECTS
                                    },
                                    onOpenPreviousTasks = {
                                        selectedTaskFilter = TaskFilterTab.PREVIOUS
                                        currentTab = MainNavTab.TASKS
                                    },
                                    availableUpdate = availableUpdate,
                                    onOpenUpdateDialog = { viewModel.openUpdateDialog() }
                                )

                                MainNavTab.TASKS -> TasksScreen(
                                    tasks = tasks,
                                    projects = projects,
                                    selectedTab = selectedTaskFilter,
                                    onSelectTab = { selectedTaskFilter = it },
                                    onAddTask = { openNewTaskEditor(DateUtils.todayIso()) },
                                    onEditTask = openEditTaskEditor,
                                    onToggleTask = { viewModel.toggleTask(it) },
                                    onDeleteTask = { deletingTask = it }
                                )

                                MainNavTab.CALENDAR -> CalendarScreen(
                                    year = calendarYearMonth.first,
                                    monthZeroBased = calendarYearMonth.second,
                                    selectedDateIso = selectedCalendarDate,
                                    tasks = tasks,
                                    projects = projects,
                                    onShiftMonth = { viewModel.shiftCalendarMonth(it) },
                                    onJumpToday = {
                                        val (y, m) = DateUtils.currentYearMonth()
                                        viewModel.selectCalendarMonth(y, m)
                                        viewModel.selectCalendarDate(DateUtils.todayIso())
                                    },
                                    onSelectDate = { viewModel.selectCalendarDate(it) },
                                    onAddTaskForDate = { dateIso -> openNewTaskEditor(dateIso) },
                                    onEditTask = openEditTaskEditor,
                                    onToggleTask = { viewModel.toggleTask(it) },
                                    onDeleteTask = { deletingTask = it }
                                )

                                MainNavTab.PROJECTS -> ProjectsScreen(
                                    projects = projects,
                                    milestones = milestones,
                                    journals = journals,
                                    projectProgress = projectProgress,
                                    selectedProjectId = selectedProjectId,
                                    onSelectProject = { selectedProjectId = it },
                                    onSaveProject = { id, name, desc, start, target, status, color ->
                                        viewModel.saveProject(id, name, desc, start, target, status, color)
                                    },
                                    onSetProjectStatus = { id, status -> viewModel.setProjectStatus(id, status) },
                                    onDeleteProject = { viewModel.deleteProject(it) },
                                    onSaveMilestone = { pid, mid, title, desc ->
                                        viewModel.saveMilestone(pid, mid, title, desc)
                                    },
                                    onToggleMilestone = { viewModel.toggleMilestone(it) },
                                    onDeleteMilestone = { viewModel.deleteMilestone(it) },
                                    onSaveJournal = { pid, jid, date, work, hours, notes, blockers ->
                                        viewModel.saveJournal(pid, jid, date, work, hours, notes, blockers)
                                    },
                                    onDeleteJournal = { viewModel.deleteJournal(it) }
                                )

                                MainNavTab.MORE -> when (moreSubScreen) {
                                    MoreSubScreen.HUB -> MoreHubScreen(
                                        profile = profile,
                                        syncSummary = syncSummary,
                                        onSyncNow = { viewModel.syncNow() },
                                        onResolveConflicts = { showConflictDialog = true },
                                        onNavigate = { moreSubScreen = it }
                                    )
                                    MoreSubScreen.REPORTS -> ReportsScreen(
                                        dailyReport = dailyReport,
                                        weeklyReport = weeklyReport,
                                        monthlyReport = monthlyReport,
                                        projects = projects,
                                        projectProgress = projectProgress,
                                        onBack = { moreSubScreen = MoreSubScreen.HUB }
                                    )
                                    MoreSubScreen.JOURNAL_HISTORY -> JournalHistoryScreen(
                                        journals = journals,
                                        projects = projects,
                                        onBack = { moreSubScreen = MoreSubScreen.HUB },
                                        onSaveJournal = { pid, jid, date, work, hours, notes, blockers ->
                                            viewModel.saveJournal(pid, jid, date, work, hours, notes, blockers)
                                        },
                                        onDeleteJournal = { viewModel.deleteJournal(it) }
                                    )
                                    MoreSubScreen.BACKUP_EXPORT -> BackupExportScreen(
                                        syncSummary = syncSummary,
                                        localBackups = localBackups,
                                        suggestFileName = { viewModel.suggestExportFileName() },
                                        onSyncNow = { viewModel.syncNow() },
                                        onResolveConflicts = { showConflictDialog = true },
                                        onExportToUri = { viewModel.exportToUri(it) },
                                        onImportFromUri = { viewModel.importAndRestoreFromUri(it) },
                                        onCreateLocalBackup = { viewModel.createLocalBackup() },
                                        onRestoreLocalBackup = { viewModel.restoreFromLocalBackup(it) },
                                        onDeleteLocalBackup = { viewModel.deleteLocalBackup(it) },
                                        onBack = { moreSubScreen = MoreSubScreen.HUB }
                                    )
                                    MoreSubScreen.SETTINGS_PROFILE -> SettingsProfileScreen(
                                        profile = profile,
                                        profileExtras = profileExtras,
                                        settings = settings,
                                        syncSummary = syncSummary,
                                        onUpdateTheme = { viewModel.updateTheme(it) },
                                        onChangeLanguage = onChangeLanguage,
                                        onToggleNotifications = { viewModel.updateNotificationsEnabled(it) },
                                        onUpdateReminderMinutes = { viewModel.updateDefaultReminderMinutes(it) },
                                        onUpdateProfile = { name, profession, gender, dob ->
                                            viewModel.updateUserProfile(name, profession, gender, dob)
                                        },
                                        onSyncNow = { viewModel.syncNow() },
                                        onClearLocalCache = { force, onWarn -> viewModel.clearLocalCache(force, onWarn) },
                                        onLogout = { signOut(context, lazyCredentialManager.value, scope) },
                                        onDeleteAccountData = {
                                            viewModel.deleteAllAccountData {
                                                signOut(context, lazyCredentialManager.value, scope)
                                            }
                                        },
                                        onBack = { moreSubScreen = MoreSubScreen.HUB },
                                        availableUpdate = availableUpdate,
                                        isCheckingUpdate = isCheckingUpdate,
                                        onCheckForUpdates = { viewModel.checkForUpdates(manual = true) },
                                        onOpenUpdateDialog = { viewModel.openUpdateDialog() }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTaskEditor) {
        TaskEditorBottomSheet(
            existingTask = editingTask,
            initialDueDate = taskEditorInitialDate,
            projects = projects,
            onSave = { id, title, desc, dueDate, deadline, prio, reminder, projId, markCompleted ->
                viewModel.saveTask(id, title, desc, dueDate, deadline, prio, reminder, projId, markCompleted)
            },
            onDismiss = { showTaskEditor = false }
        )
    }

    if (deletingTask != null) {
        ConfirmDeleteDialog(
            title = tr(R.string.task_delete_title),
            message = tr(R.string.task_delete_message, deletingTask!!.title),
            onConfirm = {
                val id = deletingTask!!.id
                deletingTask = null
                viewModel.deleteTask(id)
            },
            onDismiss = { deletingTask = null }
        )
    }

    if (showConflictDialog && conflicts.isNotEmpty()) {
        ConflictResolutionDialog(
            conflicts = conflicts,
            onResolve = { cid, keepLocal ->
                viewModel.resolveConflict(cid, keepLocal)
                if (conflicts.size <= 1) showConflictDialog = false
            },
            onDismiss = { showConflictDialog = false }
        )
    }

    if (showUpdateDialog && availableUpdate != null) {
        val update = availableUpdate!!
        UpdateAvailableDialog(
            update = update,
            onUpdateNow = {
                val opened = AppUpdateManager.openUpdateAction(context, update.downloadUrl)
                viewModel.dismissUpdateDialog()
                if (!opened) {
                    scope.launch {
                        snackbarHostState.showSnackbar(context.localizedString(R.string.msg_unable_open_update))
                    }
                }
            },
            onDismiss = { viewModel.dismissUpdateDialog() }
        )
    }
}
