package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.JournalEntryEntity
import com.example.data.local.ProjectEntity
import com.example.data.model.ProjectProgressInfo
import com.example.i18n.LocalAppLocale
import com.example.i18n.tr
import com.example.ui.DailyReportStats
import com.example.ui.DateUtils
import com.example.ui.DayBreakdownPoint
import com.example.ui.MonthlyReportStats
import com.example.ui.WeeklyReportStats
import com.example.ui.components.AnimatedProgressRing
import com.example.ui.components.AnimatedProjectProgressBar
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FittedSingleLineText
import com.example.ui.theme.LocalExtendedColors
import java.util.Locale

@Composable
fun ReportsScreen(
    dailyReport: DailyReportStats,
    weeklyReport: WeeklyReportStats,
    monthlyReport: MonthlyReportStats,
    projects: List<ProjectEntity>,
    projectProgress: Map<String, ProjectProgressInfo>,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val ext = LocalExtendedColors.current
    val locale = LocalAppLocale.current
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = tr(R.string.action_back), tint = ext.primaryText)
            }
            Text(tr(R.string.progress_reports), style = MaterialTheme.typography.titleLarge, color = ext.primaryText, modifier = Modifier.weight(1f))
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = ext.primaryBackground,
            contentColor = ext.primaryAccent
        ) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { FittedSingleLineText(tr(R.string.report_tab_daily)) })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { FittedSingleLineText(tr(R.string.report_tab_weekly)) })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { FittedSingleLineText(tr(R.string.report_tab_monthly)) })
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, ext.borderSubtle, RoundedCornerShape(22.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AnimatedProgressRing(
                                    progressFraction = dailyReport.completionPercent / 100f,
                                    size = 94.dp,
                                    centerLabel = "${dailyReport.completionPercent}%",
                                    centerSubLabel = tr(R.string.dashboard_today_ring_sub)
                                )
                                Spacer(Modifier.width(18.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(tr(R.string.report_daily_summary), style = MaterialTheme.typography.titleLarge, color = ext.primaryText)
                                    Text(
                                        DateUtils.formatShortDate(dailyReport.dateIso, locale),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.secondaryText
                                    )
                                    Text(
                                        tr(R.string.report_tasks_completed_ratio, dailyReport.completedTasks, dailyReport.totalTasks),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ext.success
                                    )
                                }
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            MetricTile(tr(R.string.report_total_tasks), "${dailyReport.totalTasks}", ext.primaryAccent, Modifier.weight(1f))
                            MetricTile(tr(R.string.stat_pending), "${dailyReport.pendingTasks}", ext.warning, Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            MetricTile(tr(R.string.report_projects_logged), "${dailyReport.activeProjectsWorkedCount}", ext.secondaryAccent, Modifier.weight(1f))
                            MetricTile(
                                tr(R.string.report_journal_hours),
                                tr(R.string.hours_short_format, String.format(Locale.US, "%.1f", dailyReport.journalHours)),
                                ext.success,
                                Modifier.weight(1f)
                            )
                        }
                    }
                }

                1 -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, ext.borderSubtle, RoundedCornerShape(22.dp))
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = tr(R.string.report_weekly_breakdown),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ext.primaryText,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${weeklyReport.completionPercent}%",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ext.primaryAccent,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                WeeklyBarChart(points = weeklyReport.dailyBreakdown)
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            MetricTile(tr(R.string.report_week_tasks), "${weeklyReport.totalTasks}", ext.primaryAccent, Modifier.weight(1f))
                            MetricTile(tr(R.string.report_completed), "${weeklyReport.completedTasks}", ext.success, Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            MetricTile(
                                tr(R.string.report_milestones),
                                "${weeklyReport.completedMilestonesCount}/${weeklyReport.totalMilestonesCount}",
                                ext.secondaryAccent,
                                Modifier.weight(1f)
                            )
                            MetricTile(
                                tr(R.string.report_journal_hours),
                                tr(R.string.hours_short_format, String.format(Locale.US, "%.1f", weeklyReport.totalJournalHours)),
                                ext.warning,
                                Modifier.weight(1f)
                            )
                        }
                    }
                }

                2 -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, ext.borderSubtle, RoundedCornerShape(22.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AnimatedProgressRing(
                                    progressFraction = monthlyReport.completionPercent / 100f,
                                    size = 94.dp,
                                    centerLabel = "${monthlyReport.completionPercent}%",
                                    centerSubLabel = tr(R.string.report_month_sub)
                                )
                                Spacer(Modifier.width(18.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        DateUtils.formatMonthYear(monthlyReport.year, monthlyReport.monthZeroBased, locale),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = ext.primaryText
                                    )
                                    Text(
                                        tr(R.string.report_tasks_completed_ratio, monthlyReport.completedTasks, monthlyReport.totalTasks),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ext.success
                                    )
                                    val bestDayText = if (monthlyReport.bestDayCompletedCount == 0) {
                                        tr(R.string.report_no_completions_yet)
                                    } else {
                                        monthlyReport.bestDayLabel
                                    }
                                    Text(
                                        tr(R.string.report_best_day, bestDayText, monthlyReport.bestDayCompletedCount),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.warning
                                    )
                                }
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            MetricTile(tr(R.string.report_avg_project), "${monthlyReport.avgProjectProgressPercent}%", ext.primaryAccent, Modifier.weight(1f))
                            MetricTile(
                                tr(R.string.report_journal_hours),
                                tr(R.string.hours_short_format, String.format(Locale.US, "%.1f", monthlyReport.totalJournalHours)),
                                ext.success,
                                Modifier.weight(1f)
                            )
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            MetricTile(tr(R.string.stat_active_projects), "${monthlyReport.activeProjectsCount}", ext.secondaryAccent, Modifier.weight(1f))
                            MetricTile(tr(R.string.report_journal_logs), "${monthlyReport.journalEntriesCount}", ext.warning, Modifier.weight(1f))
                        }
                    }
                    if (projects.isNotEmpty()) {
                        item {
                            Text(tr(R.string.report_project_milestone_progress), style = MaterialTheme.typography.titleMedium, color = ext.primaryText)
                        }
                        items(projects.take(6), key = { it.id }) { p ->
                            val info = projectProgress[p.id]
                            val pct = info?.progressPercent ?: 0
                            val accent = runCatching { Color(android.graphics.Color.parseColor(p.colorHex)) }
                                .getOrDefault(ext.primaryAccent)
                            Card(
                                colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp))
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = p.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = ext.primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                                        )
                                        Text("$pct%", style = MaterialTheme.typography.labelLarge, color = accent, maxLines = 1, softWrap = false)
                                    }
                                    AnimatedProjectProgressBar(progressFraction = pct / 100f, accentColor = accent)
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun WeeklyBarChart(points: List<DayBreakdownPoint>) {
    val ext = LocalExtendedColors.current
    val locale = LocalAppLocale.current
    val maxVal = (points.maxOfOrNull { maxOf(it.totalCount, it.completedCount) } ?: 1).coerceAtLeast(1)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            if (points.isEmpty()) return@Canvas
            val count = points.size
            val slotW = size.width / count
            val barW = (slotW * 0.42f).coerceAtMost(34f)
            val usableH = size.height - 16f

            // Baseline
            drawLine(
                color = ext.borderSubtle,
                start = Offset(0f, usableH),
                end = Offset(size.width, usableH),
                strokeWidth = 2f
            )

            val trendPath = Path()
            points.forEachIndexed { idx, p ->
                val centerX = slotW * idx + slotW / 2f
                val totalH = (p.totalCount.toFloat() / maxVal.toFloat()) * (usableH - 12f)
                val compH = (p.completedCount.toFloat() / maxVal.toFloat()) * (usableH - 12f)

                if (totalH > 0f) {
                    drawRoundRect(
                        color = ext.borderSubtle,
                        topLeft = Offset(centerX - barW / 2f, usableH - totalH),
                        size = Size(barW, totalH),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                }
                if (compH > 0f) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(ext.primaryAccent, ext.secondaryAccent)),
                        topLeft = Offset(centerX - barW / 2f, usableH - compH),
                        size = Size(barW, compH),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                }
                val yDot = usableH - compH
                if (idx == 0) trendPath.moveTo(centerX, yDot) else trendPath.lineTo(centerX, yDot)
            }
            drawPath(
                path = trendPath,
                color = ext.success.copy(alpha = 0.75f),
                style = Stroke(width = 4f, cap = StrokeCap.Round)
            )
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEach { p ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val localizedDay = DateUtils.formatShortDayFromIso(p.dateIso, locale).ifBlank { p.label }
                    FittedSingleLineText(localizedDay, style = MaterialTheme.typography.labelSmall, color = ext.secondaryText)
                    FittedSingleLineText("${p.completedCount}/${p.totalCount}", style = MaterialTheme.typography.labelSmall, color = ext.primaryText)
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    Card(
        colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.border(1.dp, ext.borderSubtle, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FittedSingleLineText(value, style = MaterialTheme.typography.headlineMedium, color = accent, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.bodySmall, color = ext.secondaryText, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalHistoryScreen(
    journals: List<JournalEntryEntity>,
    projects: List<ProjectEntity>,
    onBack: () -> Unit,
    onSaveJournal: (
        projectId: String,
        existingId: String?,
        activityDate: String,
        workDescription: String,
        hoursSpent: Double,
        notes: String,
        blockers: String
    ) -> Unit,
    onDeleteJournal: (String) -> Unit
) {
    BackHandler { onBack() }
    val ext = LocalExtendedColors.current
    val locale = LocalAppLocale.current
    var search by remember { mutableStateOf("") }
    var selectedProjectId by remember { mutableStateOf<String?>(null) }
    var selectedDateIso by remember { mutableStateOf<String?>(null) }
    var pickFilterDate by remember { mutableStateOf(false) }

    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<JournalEntryEntity?>(null) }
    var deleting by remember { mutableStateOf<JournalEntryEntity?>(null) }

    val projectNames = remember(projects) { projects.associate { it.id to it.name } }
    val filtered = remember(journals, search, selectedProjectId, selectedDateIso) {
        journals.filter { j ->
            val matchText = search.isBlank() ||
                j.workDescription.contains(search, ignoreCase = true) ||
                j.notes.contains(search, ignoreCase = true) ||
                j.blockers.contains(search, ignoreCase = true)
            val matchProj = selectedProjectId == null || j.projectId == selectedProjectId
            val matchDate = selectedDateIso == null || j.activityDate == selectedDateIso
            matchText && matchProj && matchDate
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = tr(R.string.action_back), tint = ext.primaryText)
            }
            Text(
                text = tr(R.string.journal_history),
                style = MaterialTheme.typography.titleLarge,
                color = ext.primaryText,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Button(
                onClick = {
                    editing = null
                    showEditor = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = ext.primaryAccent),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(tr(R.string.journal_log_short), maxLines = 1, softWrap = false)
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text(tr(R.string.journal_search_placeholder)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (search.isNotEmpty()) {
                        IconButton(onClick = { search = "" }) { Icon(Icons.Rounded.Close, contentDescription = tr(R.string.action_clear)) }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(onClick = { pickFilterDate = true }, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Rounded.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(selectedDateIso?.let { DateUtils.formatShortDate(it, locale) } ?: tr(R.string.journal_all_dates), maxLines = 1, softWrap = false)
                }
                if (selectedDateIso != null) {
                    TextButton(onClick = { selectedDateIso = null }) {
                        Text(tr(R.string.journal_clear_date), maxLines = 1, softWrap = false)
                    }
                }
                FilterChip(
                    selected = selectedProjectId == null,
                    onClick = { selectedProjectId = null },
                    label = { Text(tr(R.string.journal_all_projects), maxLines = 1, softWrap = false) }
                )
                projects.forEach { p ->
                    FilterChip(
                        selected = selectedProjectId == p.id,
                        onClick = { selectedProjectId = if (selectedProjectId == p.id) null else p.id },
                        label = { Text(p.name, maxLines = 1, softWrap = false) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ext.primaryAccent,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Book,
                        title = tr(R.string.journal_none_found),
                        subtitle = if (projects.isEmpty()) tr(R.string.journal_none_found_no_proj) else tr(R.string.journal_none_found_has_proj)
                    )
                }
            } else {
                items(filtered, key = { it.id }) { entry ->
                    JournalCardItem(
                        entry = entry,
                        projectName = projectNames[entry.projectId] ?: tr(R.string.journal_default_project),
                        onEdit = {
                            editing = entry
                            showEditor = true
                        },
                        onDelete = { deleting = entry }
                    )
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (pickFilterDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = selectedDateIso?.let { DateUtils.parseIsoToMillis(it) } ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { pickFilterDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { selectedDateIso = DateUtils.formatIso(it) }
                    pickFilterDate = false
                }) { Text(tr(R.string.action_apply)) }
            },
            dismissButton = { TextButton(onClick = { pickFilterDate = false }) { Text(tr(R.string.action_cancel)) } }
        ) { DatePicker(state = state) }
    }

    if (showEditor) {
        JournalEditorBottomSheet(
            existing = editing,
            projects = projects,
            fixedProjectId = null,
            onSave = onSaveJournal,
            onDismiss = { showEditor = false }
        )
    }

    if (deleting != null) {
        ConfirmDeleteDialog(
            title = tr(R.string.journal_delete_title),
            message = tr(R.string.journal_delete_perm_msg),
            onConfirm = {
                val id = deleting!!.id
                deleting = null
                onDeleteJournal(id)
            },
            onDismiss = { deleting = null }
        )
    }
}
