package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.ProjectEntity
import com.example.data.local.TaskEntity
import com.example.data.model.TaskNoteCodec
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.i18n.LocalAppLocale
import com.example.i18n.tr
import com.example.ui.DateUtils
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FittedSingleLineText
import com.example.ui.components.TaskCardItem
import com.example.ui.theme.LocalExtendedColors
import java.util.Calendar

enum class TaskFilterTab(val labelRes: Int) {
    ALL(R.string.filter_all),
    TODAY(R.string.filter_today),
    PREVIOUS(R.string.filter_previous),
    OVERDUE(R.string.filter_overdue),
    UPCOMING(R.string.filter_upcoming),
    COMPLETED(R.string.filter_done)
}

@Composable
fun TasksScreen(
    tasks: List<TaskEntity>,
    projects: List<ProjectEntity>,
    selectedTab: TaskFilterTab = TaskFilterTab.ALL,
    onSelectTab: (TaskFilterTab) -> Unit = {},
    onAddTask: () -> Unit,
    onEditTask: (TaskEntity) -> Unit,
    onToggleTask: (String) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit
) {
    val ext = LocalExtendedColors.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedPriority by remember { mutableStateOf<TaskPriority?>(null) }

    val todayIso = remember { DateUtils.todayIso() }
    val projectNames = remember(projects) { projects.associate { it.id to it.name } }

    val filteredTasks = remember(tasks, searchQuery, selectedTab, selectedPriority, todayIso) {
        tasks.filter { task ->
            val matchesQuery = searchQuery.isBlank() ||
                task.title.contains(searchQuery, ignoreCase = true) ||
                task.description.contains(searchQuery, ignoreCase = true)

            val isDone = task.status == TaskStatus.COMPLETED.name
            val matchesTab = when (selectedTab) {
                TaskFilterTab.ALL -> true
                TaskFilterTab.TODAY -> task.dueDate == todayIso
                TaskFilterTab.PREVIOUS -> task.dueDate < todayIso
                TaskFilterTab.OVERDUE -> !isDone && task.dueDate < todayIso
                TaskFilterTab.UPCOMING -> !isDone && task.dueDate > todayIso
                TaskFilterTab.COMPLETED -> isDone
            }

            val matchesPriority = selectedPriority == null || task.priority == selectedPriority!!.name
            matchesQuery && matchesTab && matchesPriority
        }.sortedWith(
            compareBy<TaskEntity> { it.status == TaskStatus.COMPLETED.name }
                .thenBy { TaskPriority.fromRaw(it.priority).sortRank }
                .thenBy { it.dueDate }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr(R.string.tasks_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = ext.primaryText,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = tr(R.string.tasks_pending_count, tasks.count { it.status == TaskStatus.PENDING.name }),
                    style = MaterialTheme.typography.labelLarge,
                    color = ext.primaryAccent,
                    maxLines = 1,
                    softWrap = false
                )
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(tr(R.string.tasks_search_placeholder)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = tr(R.string.tasks_clear_search))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_search_input")
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TaskFilterTab.entries.forEach { tab ->
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { onSelectTab(tab) },
                        label = { Text(tr(tab.labelRes), maxLines = 1, softWrap = false) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ext.primaryAccent,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("task_filter_${tab.name.lowercase()}")
                    )
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedPriority == null,
                    onClick = { selectedPriority = null },
                    label = { Text(tr(R.string.filter_all_priorities), maxLines = 1, softWrap = false) }
                )
                TaskPriority.entries.forEach { prio ->
                    FilterChip(
                        selected = selectedPriority == prio,
                        onClick = { selectedPriority = if (selectedPriority == prio) null else prio },
                        label = { Text(tr(prio.labelRes), maxLines = 1, softWrap = false) }
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (filteredTasks.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.CheckCircleOutline,
                        title = tr(R.string.tasks_empty_title),
                        subtitle = tr(R.string.tasks_empty_subtitle),
                        actionLabel = tr(R.string.tasks_empty_action),
                        onAction = onAddTask
                    )
                }
            } else {
                items(filteredTasks, key = { it.id }) { task ->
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
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskEditorBottomSheet(
    existingTask: TaskEntity?,
    initialDueDate: String,
    projects: List<ProjectEntity>,
    onSave: (
        existingId: String?,
        title: String,
        description: String,
        dueDate: String,
        deadlineMillis: Long?,
        priority: TaskPriority,
        reminderAtMillis: Long?,
        projectId: String?,
        markCompleted: Boolean?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val context = LocalContext.current
    val locale = LocalAppLocale.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val initialSplit = remember(existingTask?.id, existingTask?.description) {
        TaskNoteCodec.split(existingTask?.description ?: "")
    }

    var title by remember { mutableStateOf(existingTask?.title ?: "") }
    var description by remember { mutableStateOf(initialSplit.first) }
    var taskNote by remember { mutableStateOf(initialSplit.second) }
    var dueDate by remember { mutableStateOf(existingTask?.dueDate ?: initialDueDate) }
    var priority by remember { mutableStateOf(TaskPriority.fromRaw(existingTask?.priority)) }
    var selectedProjectId by remember { mutableStateOf(existingTask?.projectId) }
    var hasDeadline by remember { mutableStateOf(existingTask?.deadlineMillis != null) }
    var deadlineMillis by remember { mutableStateOf(existingTask?.deadlineMillis) }
    var hasReminder by remember { mutableStateOf(existingTask?.reminderAtMillis != null) }
    var reminderMillis by remember { mutableStateOf(existingTask?.reminderAtMillis) }
    var validationError by remember { mutableStateOf<String?>(null) }

    var showUpdateConfirmPopup by remember { mutableStateOf(false) }
    var showDueDatePicker by remember { mutableStateOf(false) }
    var showDeadlineDatePicker by remember { mutableStateOf(false) }
    var showReminderTimePicker by remember { mutableStateOf(false) }
    var projectDropdownExpanded by remember { mutableStateOf(false) }

    val permDeniedMsg = tr(R.string.task_perm_denied_warn)
    val emptyTitleMsg = tr(R.string.error_empty_title)

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showReminderTimePicker = true
        } else {
            validationError = permDeniedMsg
            showReminderTimePicker = true
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ext.cardBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (existingTask == null) tr(R.string.task_new_title) else tr(R.string.task_edit_title),
                style = MaterialTheme.typography.headlineSmall,
                color = ext.primaryText
            )

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    validationError = null
                },
                label = { Text(tr(R.string.task_title_label)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_title_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(tr(R.string.task_description_label)) },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Date & Priority
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { showDueDatePicker = true },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Event, contentDescription = null, tint = ext.primaryAccent)
                    Spacer(Modifier.width(6.dp))
                    FittedSingleLineText(
                        tr(R.string.task_date_prefix, DateUtils.formatShortDate(dueDate, locale)),
                        color = ext.primaryText
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(tr(R.string.task_priority_label), style = MaterialTheme.typography.labelMedium, color = ext.secondaryText)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(tr(p.labelRes), maxLines = 1, softWrap = false) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ext.primaryAccent,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }

            // Optional Project Link
            if (projects.isNotEmpty()) {
                ExposedDropdownMenuBox(
                    expanded = projectDropdownExpanded,
                    onExpandedChange = { projectDropdownExpanded = !projectDropdownExpanded }
                ) {
                    val selectedName = projects.firstOrNull { it.id == selectedProjectId }?.name
                        ?: tr(R.string.task_none_standalone)
                    OutlinedTextField(
                        value = selectedName,
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text(tr(R.string.task_link_project_label)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = projectDropdownExpanded) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = projectDropdownExpanded,
                        onDismissRequest = { projectDropdownExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(tr(R.string.task_none_standalone)) },
                            onClick = {
                                selectedProjectId = null
                                projectDropdownExpanded = false
                            }
                        )
                        projects.forEach { p ->
                            DropdownMenuItem(
                                text = { Text(p.name) },
                                onClick = {
                                    selectedProjectId = p.id
                                    projectDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // Optional Deadline
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(tr(R.string.task_deadline_label), style = MaterialTheme.typography.titleSmall, color = ext.primaryText)
                    Text(
                        text = if (hasDeadline && deadlineMillis != null) DateUtils.formatDateTime(deadlineMillis!!, locale)
                        else tr(R.string.task_no_deadline),
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.secondaryText
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasDeadline) {
                        TextButton(onClick = { showDeadlineDatePicker = true }) {
                            Text(tr(R.string.task_change), color = ext.primaryAccent, maxLines = 1, softWrap = false)
                        }
                    }
                    Switch(
                        checked = hasDeadline,
                        onCheckedChange = { checked ->
                            hasDeadline = checked
                            if (checked && deadlineMillis == null) {
                                deadlineMillis = DateUtils.combineDateAndTime(dueDate, 17, 0)
                                showDeadlineDatePicker = true
                            } else if (!checked) {
                                deadlineMillis = null
                            }
                        }
                    )
                }
            }

            // Optional Reminder
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(tr(R.string.task_reminder_notification), style = MaterialTheme.typography.titleSmall, color = ext.primaryText)
                    Text(
                        text = if (hasReminder && reminderMillis != null) DateUtils.formatDateTime(reminderMillis!!, locale)
                        else tr(R.string.task_no_reminder),
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.secondaryText
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasReminder) {
                        TextButton(onClick = { showReminderTimePicker = true }) {
                            Icon(Icons.Rounded.Alarm, contentDescription = null, tint = ext.primaryAccent)
                            Spacer(Modifier.width(4.dp))
                            Text(tr(R.string.task_time), color = ext.primaryAccent, maxLines = 1, softWrap = false)
                        }
                    }
                    Switch(
                        checked = hasReminder,
                        onCheckedChange = { checked ->
                            hasReminder = checked
                            if (checked) {
                                if (reminderMillis == null) {
                                    reminderMillis = DateUtils.combineDateAndTime(dueDate, 9, 0)
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    showReminderTimePicker = true
                                }
                            } else {
                                reminderMillis = null
                            }
                        }
                    )
                }
            }

            if (validationError != null) {
                Text(validationError!!, color = ext.danger, style = MaterialTheme.typography.bodySmall)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    FittedSingleLineText(tr(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        if (title.trim().isBlank()) {
                            validationError = emptyTitleMsg
                            return@Button
                        }
                        if (existingTask == null) {
                            onSave(
                                null,
                                title.trim(),
                                TaskNoteCodec.combine(description, taskNote),
                                dueDate,
                                if (hasDeadline) deadlineMillis else null,
                                priority,
                                if (hasReminder) reminderMillis else null,
                                selectedProjectId,
                                null
                            )
                            onDismiss()
                        } else {
                            showUpdateConfirmPopup = true
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_task_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.primaryAccent)
                ) {
                    FittedSingleLineText(if (existingTask == null) tr(R.string.task_save) else tr(R.string.task_update))
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    if (showUpdateConfirmPopup && existingTask != null) {
        AlertDialog(
            onDismissRequest = { showUpdateConfirmPopup = false },
            containerColor = ext.cardBackground,
            title = {
                Text(tr(R.string.task_update), color = ext.primaryText)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = tr(R.string.task_update_popup_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.secondaryText
                    )
                    OutlinedTextField(
                        value = taskNote,
                        onValueChange = { taskNote = it },
                        label = { Text(tr(R.string.task_note_label)) },
                        placeholder = { Text(tr(R.string.task_note_placeholder)) },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("task_update_note_input")
                    )
                    Button(
                        onClick = {
                            showUpdateConfirmPopup = false
                            onSave(
                                existingTask.id,
                                title.trim(),
                                TaskNoteCodec.combine(description, taskNote),
                                dueDate,
                                if (hasDeadline) deadlineMillis else null,
                                priority,
                                if (hasReminder) reminderMillis else null,
                                selectedProjectId,
                                true
                            )
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.success,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("popup_task_completed_button")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        FittedSingleLineText(tr(R.string.task_completed_button))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showUpdateConfirmPopup = false
                        onSave(
                            existingTask.id,
                            title.trim(),
                            TaskNoteCodec.combine(description, taskNote),
                            dueDate,
                            if (hasDeadline) deadlineMillis else null,
                            priority,
                            if (hasReminder) reminderMillis else null,
                            selectedProjectId,
                            null
                        )
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.primaryAccent,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("popup_confirm_update_button")
                ) {
                    Text(tr(R.string.task_save_update), maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showUpdateConfirmPopup = false },
                    modifier = Modifier.testTag("popup_cancel_update_button")
                ) {
                    Text(tr(R.string.action_back), color = ext.secondaryText, maxLines = 1, softWrap = false)
                }
            }
        )
    }

    if (showDueDatePicker) {
        val initialMillis = DateUtils.parseIsoToMillis(dueDate) ?: System.currentTimeMillis()
        val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDueDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { dueDate = DateUtils.formatIso(it) }
                    showDueDatePicker = false
                }) { Text(tr(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showDueDatePicker = false }) { Text(tr(R.string.action_cancel)) }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (showDeadlineDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = deadlineMillis ?: System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showDeadlineDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        val iso = DateUtils.formatIso(it)
                        deadlineMillis = DateUtils.combineDateAndTime(iso, 17, 0)
                    }
                    showDeadlineDatePicker = false
                }) { Text(tr(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeadlineDatePicker = false }) { Text(tr(R.string.action_cancel)) }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (showReminderTimePicker) {
        val cal = Calendar.getInstance().apply {
            timeInMillis = reminderMillis ?: DateUtils.combineDateAndTime(dueDate, 9, 0)
        }
        val timeState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE)
        )
        AlertDialog(
            onDismissRequest = { showReminderTimePicker = false },
            containerColor = ext.cardBackground,
            title = { Text(tr(R.string.task_select_reminder_time), color = ext.primaryText) },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    reminderMillis = DateUtils.combineDateAndTime(dueDate, timeState.hour, timeState.minute)
                    showReminderTimePicker = false
                }) { Text(tr(R.string.task_set_reminder), color = ext.primaryAccent, maxLines = 1, softWrap = false) }
            },
            dismissButton = {
                TextButton(onClick = { showReminderTimePicker = false }) { Text(tr(R.string.action_cancel), maxLines = 1, softWrap = false) }
            }
        )
    }
}
