package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ProjectEntity
import com.example.data.local.TaskEntity
import com.example.data.model.TaskStatus
import com.example.i18n.LocalAppLocale
import com.example.i18n.tr
import com.example.ui.DateUtils
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FittedSingleLineText
import com.example.ui.components.TaskCardItem
import com.example.ui.theme.LocalExtendedColors

@Composable
fun CalendarScreen(
    year: Int,
    monthZeroBased: Int,
    selectedDateIso: String,
    tasks: List<TaskEntity>,
    projects: List<ProjectEntity>,
    onShiftMonth: (Int) -> Unit,
    onJumpToday: () -> Unit,
    onSelectDate: (String) -> Unit,
    onAddTaskForDate: (String) -> Unit,
    onEditTask: (TaskEntity) -> Unit,
    onToggleTask: (String) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit
) {
    val ext = LocalExtendedColors.current
    val locale = LocalAppLocale.current
    val todayIso = remember { DateUtils.todayIso() }
    val gridDays = remember(year, monthZeroBased) { DateUtils.daysInMonthGrid(year, monthZeroBased) }
    val tasksByDate = remember(tasks) { tasks.groupBy { it.dueDate } }
    val deadlineDates = remember(tasks) {
        tasks.mapNotNull { t -> t.deadlineMillis?.let { DateUtils.formatIso(it) } }.toSet()
    }
    val selectedDayTasks = remember(tasks, selectedDateIso) {
        tasks.filter { it.dueDate == selectedDateIso }
    }
    val projectNames = remember(projects) { projects.associate { it.id to it.name } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr(R.string.calendar_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = ext.primaryText,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onJumpToday,
                    modifier = Modifier.testTag("calendar_today_button")
                ) {
                    Text(tr(R.string.calendar_today), color = ext.primaryAccent, maxLines = 1, softWrap = false)
                }
            }
        }

        // Month Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ext.borderSubtle, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { onShiftMonth(-1) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("calendar_prev_month")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = tr(R.string.calendar_prev_month),
                                tint = ext.primaryText
                            )
                        }
                        FittedSingleLineText(
                            text = DateUtils.formatMonthYear(year, monthZeroBased, locale),
                            style = MaterialTheme.typography.titleLarge,
                            color = ext.primaryText,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onShiftMonth(1) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("calendar_next_month")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = tr(R.string.calendar_next_month),
                                tint = ext.primaryText
                            )
                        }
                    }

                    // Weekday Headers
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf(
                            R.string.day_sun,
                            R.string.day_mon,
                            R.string.day_tue,
                            R.string.day_wed,
                            R.string.day_thu,
                            R.string.day_fri,
                            R.string.day_sat
                        ).forEach { dayRes ->
                            FittedSingleLineText(
                                text = tr(dayRes),
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.secondaryText,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Grid rows
                    val weeks = gridDays.chunked(7)
                    weeks.forEach { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            week.forEach { dateIso ->
                                if (dateIso == null) {
                                    Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                } else {
                                    val isToday = dateIso == todayIso
                                    val isSelected = dateIso == selectedDateIso
                                    val dayTasks = tasksByDate[dateIso].orEmpty()
                                    val hasPending = dayTasks.any { it.status == TaskStatus.PENDING.name }
                                    val hasCompleted = dayTasks.any { it.status == TaskStatus.COMPLETED.name }
                                    val hasDeadline = dateIso in deadlineDates

                                    val cellBg by animateColorAsState(
                                        targetValue = when {
                                            isSelected -> ext.primaryAccent
                                            isToday -> ext.primaryAccent.copy(alpha = 0.16f)
                                            else -> Color.Transparent
                                        },
                                        animationSpec = spring(),
                                        label = "calendarCell"
                                    )

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(cellBg)
                                            .then(
                                                if (isToday && !isSelected) {
                                                    Modifier.border(1.dp, ext.primaryAccent, RoundedCornerShape(12.dp))
                                                } else Modifier
                                            )
                                            .clickable { onSelectDate(dateIso) }
                                            .testTag("calendar_day_$dateIso"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = dateIso.takeLast(2).toIntOrNull()?.toString() ?: "",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSelected) Color.White else ext.primaryText
                                            )
                                            Spacer(Modifier.height(3.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                if (hasPending) {
                                                    Box(
                                                        Modifier
                                                            .size(5.dp)
                                                            .clip(CircleShape)
                                                            .background(if (isSelected) Color.White else ext.primaryAccent)
                                                    )
                                                }
                                                if (hasCompleted) {
                                                    Box(
                                                        Modifier
                                                            .size(5.dp)
                                                            .clip(CircleShape)
                                                            .background(if (isSelected) Color.White.copy(alpha = 0.8f) else ext.success)
                                                    )
                                                }
                                                if (hasDeadline) {
                                                    Box(
                                                        Modifier
                                                            .size(5.dp)
                                                            .clip(CircleShape)
                                                            .background(ext.warning)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Legend
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        LegendDot(color = ext.primaryAccent, label = tr(R.string.legend_pending))
                        LegendDot(color = ext.success, label = tr(R.string.legend_completed))
                        LegendDot(color = ext.warning, label = tr(R.string.legend_deadline))
                    }
                }
            }
        }

        // Selected Day Tasks Header
        item {
            val formattedSelectedDate = DateUtils.formatShortDate(selectedDateIso, locale)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = if (selectedDateIso == todayIso) tr(R.string.calendar_today_header, formattedSelectedDate)
                        else formattedSelectedDate,
                        style = MaterialTheme.typography.titleLarge,
                        color = ext.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = tr(R.string.calendar_task_count, selectedDayTasks.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.secondaryText
                    )
                }
                Button(
                    onClick = { onAddTaskForDate(selectedDateIso) },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.primaryAccent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("calendar_add_task_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(tr(R.string.calendar_add_task), maxLines = 1, softWrap = false)
                }
            }
        }

        if (selectedDayTasks.isEmpty()) {
            item {
                val formattedSelectedDate = DateUtils.formatShortDate(selectedDateIso, locale)
                EmptyStateCard(
                    icon = Icons.Rounded.CalendarToday,
                    title = tr(R.string.calendar_clear_schedule, formattedSelectedDate),
                    subtitle = tr(R.string.calendar_empty_sub),
                    actionLabel = tr(R.string.calendar_add_task_for, formattedSelectedDate),
                    onAction = { onAddTaskForDate(selectedDateIso) }
                )
            }
        } else {
            items(selectedDayTasks, key = { it.id }) { task ->
                TaskCardItem(
                    task = task,
                    projectName = task.projectId?.let { projectNames[it] },
                    onToggleComplete = { onToggleTask(task.id) },
                    onEdit = { onEditTask(task) },
                    onDelete = { onDeleteTask(task) }
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val ext = LocalExtendedColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        FittedSingleLineText(label, style = MaterialTheme.typography.labelSmall, color = ext.secondaryText)
    }
}
