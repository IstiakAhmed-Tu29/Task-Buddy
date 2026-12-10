package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AssignmentTurnedIn
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.JournalEntryEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.TaskEntity
import com.example.data.local.UserProfileEntity
import com.example.data.model.AppUpdateInfo
import com.example.data.model.ProjectProgressInfo
import com.example.data.model.ProjectStatus
import com.example.data.model.SyncSummary
import com.example.data.model.TaskStatus
import com.example.i18n.LocalAppLocale
import com.example.i18n.tr
import com.example.ui.DateUtils
import com.example.ui.MonthlyReportStats
import com.example.ui.components.AnimatedProgressRing
import com.example.ui.components.AnimatedProjectProgressBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FittedSingleLineText
import com.example.ui.components.SyncStatusBanner
import com.example.ui.components.TaskCardItem
import com.example.ui.components.UpdateAvailableBanner
import com.example.ui.theme.LocalExtendedColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    profile: UserProfileEntity?,
    tasks: List<TaskEntity>,
    projects: List<ProjectEntity>,
    projectProgress: Map<String, ProjectProgressInfo>,
    journals: List<JournalEntryEntity>,
    monthlyReport: MonthlyReportStats,
    syncSummary: SyncSummary,
    isRefreshing: Boolean,
    onRefreshSync: () -> Unit,
    onResolveConflicts: () -> Unit,
    onOpenProfile: () -> Unit,
    onAddTask: () -> Unit,
    onEditTask: (TaskEntity) -> Unit,
    onToggleTask: (String) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit,
    onOpenProjects: () -> Unit,
    onOpenProjectDetail: (String) -> Unit,
    onOpenPreviousTasks: () -> Unit = {},
    availableUpdate: AppUpdateInfo? = null,
    onOpenUpdateDialog: () -> Unit = {}
) {
    val ext = LocalExtendedColors.current
    val locale = LocalAppLocale.current
    val defaultUserLabel = tr(R.string.default_user_name)
    val todayIso = remember { DateUtils.todayIso() }
    val todaysTasks = remember(tasks, todayIso) { tasks.filter { it.dueDate == todayIso } }
    val completedToday = remember(todaysTasks) { todaysTasks.count { it.status == TaskStatus.COMPLETED.name } }
    val pendingToday = todaysTasks.size - completedToday
    val progressFraction = if (todaysTasks.isEmpty()) 0f else completedToday.toFloat() / todaysTasks.size.toFloat()

    val activeProjects = remember(projects) { projects.filter { it.status == ProjectStatus.ACTIVE.name } }
    val projectNames = remember(projects) { projects.associate { it.id to it.name } }

    val upcomingDeadlines = remember(tasks) {
        tasks.filter { it.status == TaskStatus.PENDING.name && it.deadlineMillis != null }
            .sortedBy { it.deadlineMillis }
            .take(5)
    }

    val scheduledReminders = remember(tasks) {
        tasks.filter { it.status == TaskStatus.PENDING.name && it.reminderAtMillis != null && it.reminderAtMillis > System.currentTimeMillis() }
            .sortedBy { it.reminderAtMillis }
    }

    val recentJournals = remember(journals) { journals.take(4) }
    var showRemindersDialog by remember { mutableStateOf(false) }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefreshSync,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    ) {
                        Text(
                            text = DateUtils.formatDisplayDate(locale = locale),
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.secondaryText
                        )
                        Spacer(Modifier.height(2.dp))
                        val firstName = remember(profile?.displayName, defaultUserLabel) {
                            profile?.displayName?.trim()
                                ?.split(Regex("\\s+"))
                                ?.firstOrNull()
                                ?.takeIf { it.isNotBlank() }
                                ?: defaultUserLabel
                        }
                        Text(
                            text = firstName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = ext.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("dashboard_user_name")
                        )
                    }

                    IconButton(
                        onClick = { showRemindersDialog = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("dashboard_notifications_button")
                    ) {
                        Box {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = tr(R.string.dashboard_reminders_desc),
                                tint = ext.primaryText
                            )
                            if (scheduledReminders.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(ext.primaryAccent)
                                        .align(Alignment.TopEnd)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(6.dp))

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(ext.primaryAccent.copy(alpha = 0.2f))
                            .border(1.5.dp, ext.primaryAccent, CircleShape)
                            .clickable { onOpenProfile() }
                            .testTag("dashboard_profile_avatar"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!profile?.photoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = profile?.photoUrl,
                                contentDescription = tr(R.string.dashboard_profile_photo_desc),
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Text(
                                text = (profile?.displayName?.firstOrNull() ?: 'U').uppercase(),
                                style = MaterialTheme.typography.titleMedium,
                                color = ext.primaryAccent
                            )
                        }
                    }
                }
            }

            // Sync Banner
            item {
                SyncStatusBanner(
                    summary = syncSummary,
                    onSyncNow = onRefreshSync,
                    onResolveConflicts = onResolveConflicts
                )
            }

            if (availableUpdate != null) {
                item {
                    UpdateAvailableBanner(
                        update = availableUpdate,
                        onViewUpdate = onOpenUpdateDialog
                    )
                }
            }

            // Hero Daily Summary Card with Progress Ring
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ext.borderSubtle, RoundedCornerShape(24.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            ext.primaryAccent.copy(alpha = if (ext.isDark) 0.22f else 0.10f),
                                            ext.secondaryAccent.copy(alpha = if (ext.isDark) 0.10f else 0.05f),
                                            Color.Transparent
                                        )
                                    )
                                )
                                .padding(18.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AnimatedProgressRing(
                                        progressFraction = progressFraction,
                                        size = 96.dp,
                                        strokeWidth = 10.dp,
                                        centerLabel = "${(progressFraction * 100).toInt()}%",
                                        centerSubLabel = tr(R.string.dashboard_today_ring_sub)
                                    )
                                    Spacer(Modifier.width(16.dp))
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = tr(R.string.dashboard_daily_overview),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = ext.primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (todaysTasks.isEmpty()) tr(R.string.dashboard_no_tasks_today)
                                            else tr(R.string.dashboard_tasks_completed_today, completedToday, todaysTasks.size),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ext.secondaryText
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    StatBadge(tr(R.string.stat_today), "${todaysTasks.size}", ext.primaryAccent, Modifier.weight(1f))
                                    StatBadge(tr(R.string.stat_done), "$completedToday", ext.success, Modifier.weight(1f))
                                    StatBadge(tr(R.string.stat_pending), "$pendingToday", ext.warning, Modifier.weight(1f))
                                }

                                val monthName = DateUtils.formatMonthName(monthlyReport.year, monthlyReport.monthZeroBased, locale)
                                val hoursFormatted = String.format(Locale.US, "%.1f", monthlyReport.totalJournalHours)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    MiniSummaryCard(
                                        label = tr(R.string.stat_active_projects),
                                        value = "${activeProjects.size}",
                                        accent = ext.secondaryAccent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    MiniSummaryCard(
                                        label = tr(R.string.stat_month_rate, monthName),
                                        value = "${monthlyReport.completionPercent}%",
                                        accent = ext.primaryAccent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    MiniSummaryCard(
                                        label = tr(R.string.stat_journal_hrs),
                                        value = tr(R.string.hours_short_format, hoursFormatted),
                                        accent = ext.success,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

            // Today Task + Previous + New Task header actions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FittedSingleLineText(
                        text = tr(R.string.dashboard_today_task),
                        style = MaterialTheme.typography.titleLarge,
                        color = ext.primaryText,
                        minFontSize = 14.sp,
                        modifier = Modifier.weight(1f)
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val prevDesc = tr(R.string.dashboard_view_previous_desc)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(
                                    role = Role.Button,
                                    onClick = onOpenPreviousTasks
                                )
                                .semantics { contentDescription = prevDesc }
                                .testTag("previous_tasks_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                color = ext.primaryAccent.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, ext.primaryAccent.copy(alpha = 0.30f))
                            ) {
                                FittedSingleLineText(
                                    text = tr(R.string.dashboard_previous_pill),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ext.primaryAccent,
                                    minFontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }

                        val newTaskDesc = tr(R.string.dashboard_add_new_task_desc)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(
                                    role = Role.Button,
                                    onClick = onAddTask
                                )
                                .semantics { contentDescription = newTaskDesc }
                                .testTag("dashboard_new_task_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                color = Color.Transparent,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(ext.accentGradientBrush)
                            ) {
                                FittedSingleLineText(
                                    text = tr(R.string.dashboard_new_task_pill),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    minFontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (todaysTasks.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.AssignmentTurnedIn,
                        title = tr(R.string.dashboard_empty_today_title),
                        subtitle = tr(R.string.dashboard_empty_today_subtitle),
                        actionLabel = tr(R.string.dashboard_empty_today_action),
                        onAction = onAddTask
                    )
                }
            } else {
                items(todaysTasks.take(5), key = { it.id }) { task ->
                    TaskCardItem(
                        task = task,
                        projectName = task.projectId?.let { projectNames[it] },
                        onToggleComplete = { onToggleTask(task.id) },
                        onEdit = { onEditTask(task) },
                        onDelete = { onDeleteTask(task) }
                    )
                }
            }

            // Project Progress
            item {
                SectionHeader(
                    title = tr(R.string.dashboard_project_progress),
                    actionText = tr(R.string.dashboard_all_projects),
                    onAction = onOpenProjects
                )
            }

            if (activeProjects.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.FolderSpecial,
                        title = tr(R.string.dashboard_no_active_projects_title),
                        subtitle = tr(R.string.dashboard_no_active_projects_sub),
                        actionLabel = tr(R.string.dashboard_open_projects),
                        onAction = onOpenProjects
                    )
                }
            } else {
                items(activeProjects.take(4), key = { it.id }) { project ->
                    val info = projectProgress[project.id]
                    val pct = info?.progressPercent ?: 0
                    val done = info?.completedMilestones ?: 0
                    val total = info?.totalMilestones ?: 0
                    val accent = runCatching { Color(android.graphics.Color.parseColor(project.colorHex)) }
                        .getOrDefault(ext.primaryAccent)

                    Card(
                        colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ext.borderSubtle, RoundedCornerShape(18.dp))
                            .clickable { onOpenProjectDetail(project.id) }
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(accent)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = project.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ext.primaryText,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$pct%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = accent
                                )
                            }
                            AnimatedProjectProgressBar(
                                progressFraction = pct / 100f,
                                accentColor = accent
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = tr(R.string.dashboard_milestones_ratio, done, total),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                )
                                Text(
                                    text = tr(R.string.dashboard_target_date, DateUtils.formatShortDate(project.targetDate, locale)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.secondaryText,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            // Upcoming Deadlines
            if (upcomingDeadlines.isNotEmpty()) {
                item {
                    SectionHeader(title = tr(R.string.dashboard_upcoming_deadlines), actionText = null, onAction = {})
                }
                items(upcomingDeadlines, key = { "dl_${it.id}" }) { task ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp))
                            .clickable { onEditTask(task) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = ext.warning)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(task.title, style = MaterialTheme.typography.titleSmall, color = ext.primaryText)
                                Text(
                                    text = tr(R.string.dashboard_due_at, DateUtils.formatDateTime(task.deadlineMillis!!, locale)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.warning
                                )
                            }
                        }
                    }
                }
            }

            // Recent Activities
            if (recentJournals.isNotEmpty()) {
                item {
                    SectionHeader(title = tr(R.string.dashboard_recent_activities), actionText = null, onAction = {})
                }
                items(recentJournals, key = { "act_${it.id}" }) { entry ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Book, contentDescription = null, tint = ext.secondaryAccent)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = projectNames[entry.projectId] ?: tr(R.string.dashboard_project_log),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.primaryAccent
                                )
                                Text(
                                    text = entry.workDescription,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.primaryText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val hoursStr = if (entry.hoursSpent % 1.0 == 0.0) entry.hoursSpent.toInt().toString() else String.format(Locale.US, "%.1f", entry.hoursSpent)
                                Text(
                                    text = "${DateUtils.formatShortDate(entry.activityDate, locale)} • ${tr(R.string.hours_short_format, hoursStr)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.secondaryText
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showRemindersDialog) {
        AlertDialog(
            onDismissRequest = { showRemindersDialog = false },
            containerColor = ext.cardBackground,
            title = { Text(tr(R.string.dashboard_scheduled_reminders), color = ext.primaryText) },
            text = {
                if (scheduledReminders.isEmpty()) {
                    Text(
                        tr(R.string.dashboard_no_reminders),
                        color = ext.secondaryText
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        scheduledReminders.take(6).forEach { t ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Alarm, contentDescription = null, tint = ext.primaryAccent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(t.title, style = MaterialTheme.typography.titleSmall, color = ext.primaryText)
                                    Text(
                                        DateUtils.formatDateTime(t.reminderAtMillis!!, locale),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.secondaryText
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRemindersDialog = false }) {
                    Text(tr(R.string.action_close), color = ext.primaryAccent)
                }
            }
        )
    }
}

@Composable
private fun StatBadge(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    Surface(
        color = ext.secondaryBackground.copy(alpha = 0.7f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FittedSingleLineText(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            FittedSingleLineText(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = ext.secondaryText
            )
        }
    }
}

@Composable
private fun MiniSummaryCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    Surface(
        color = ext.secondaryBackground.copy(alpha = 0.65f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
            FittedSingleLineText(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            FittedSingleLineText(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = ext.secondaryText
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionText: String?,
    onAction: () -> Unit
) {
    val ext = LocalExtendedColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = ext.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
        if (actionText != null) {
            TextButton(onClick = onAction) {
                Text(
                    text = actionText,
                    color = ext.primaryAccent,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
