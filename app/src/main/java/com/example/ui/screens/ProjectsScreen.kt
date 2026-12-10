package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.JournalEntryEntity
import com.example.data.local.MilestoneEntity
import com.example.data.local.ProjectEntity
import com.example.data.model.ProjectProgressInfo
import com.example.data.model.ProjectStatus
import com.example.i18n.LocalAppLocale
import com.example.i18n.LocalAppResources
import com.example.i18n.tr
import com.example.ui.DateUtils
import com.example.ui.components.AnimatedProgressRing
import com.example.ui.components.AnimatedProjectProgressBar
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FittedSingleLineText
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.theme.ProjectPaletteHex

@Composable
fun ProjectsScreen(
    projects: List<ProjectEntity>,
    milestones: List<MilestoneEntity>,
    journals: List<JournalEntryEntity>,
    projectProgress: Map<String, ProjectProgressInfo>,
    selectedProjectId: String?,
    onSelectProject: (String?) -> Unit,
    onSaveProject: (
        existingId: String?,
        name: String,
        description: String,
        startDate: String,
        targetDate: String,
        status: ProjectStatus,
        colorHex: String
    ) -> Unit,
    onSetProjectStatus: (String, ProjectStatus) -> Unit,
    onDeleteProject: (String) -> Unit,
    onSaveMilestone: (projectId: String, existingId: String?, title: String, description: String) -> Unit,
    onToggleMilestone: (String) -> Unit,
    onDeleteMilestone: (String) -> Unit,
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
    val ext = LocalExtendedColors.current
    val locale = LocalAppLocale.current
    var statusFilter by remember { mutableStateOf<ProjectStatus?>(ProjectStatus.ACTIVE) }
    var editingProject by remember { mutableStateOf<ProjectEntity?>(null) }
    var showProjectEditor by remember { mutableStateOf(false) }
    var deletingProject by remember { mutableStateOf<ProjectEntity?>(null) }

    val selectedProject = remember(projects, selectedProjectId) {
        projects.firstOrNull { it.id == selectedProjectId }
    }

    if (selectedProject != null) {
        BackHandler { onSelectProject(null) }
        ProjectDetailScreen(
            project = selectedProject,
            progress = projectProgress[selectedProject.id],
            milestones = milestones.filter { it.projectId == selectedProject.id },
            journals = journals.filter { it.projectId == selectedProject.id },
            onBack = { onSelectProject(null) },
            onEditProject = {
                editingProject = selectedProject
                showProjectEditor = true
            },
            onArchiveProject = {
                val next = if (selectedProject.status == ProjectStatus.ARCHIVED.name) ProjectStatus.ACTIVE else ProjectStatus.ARCHIVED
                onSetProjectStatus(selectedProject.id, next)
            },
            onDeleteProject = { deletingProject = selectedProject },
            onSaveMilestone = { existingId, title, desc ->
                onSaveMilestone(selectedProject.id, existingId, title, desc)
            },
            onToggleMilestone = onToggleMilestone,
            onDeleteMilestone = onDeleteMilestone,
            onSaveJournal = { existingId, date, work, hours, notes, blockers ->
                onSaveJournal(selectedProject.id, existingId, date, work, hours, notes, blockers)
            },
            onDeleteJournal = onDeleteJournal
        )
    } else {
        val filteredProjects = remember(projects, statusFilter) {
            if (statusFilter == null) projects else projects.filter { it.status == statusFilter!!.name }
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
                        text = tr(R.string.projects_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = ext.primaryText,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Button(
                        onClick = {
                            editingProject = null
                            showProjectEditor = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ext.primaryAccent),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("add_project_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(tr(R.string.projects_new_button), maxLines = 1, softWrap = false)
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = statusFilter == null,
                        onClick = { statusFilter = null },
                        label = { Text(tr(R.string.projects_all_count, projects.size), maxLines = 1, softWrap = false) }
                    )
                    ProjectStatus.entries.forEach { st ->
                        FilterChip(
                            selected = statusFilter == st,
                            onClick = { statusFilter = st },
                            label = { Text(tr(st.labelRes), maxLines = 1, softWrap = false) },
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
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (filteredProjects.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.FolderSpecial,
                            title = tr(R.string.projects_empty_title),
                            subtitle = tr(R.string.projects_empty_sub),
                            actionLabel = tr(R.string.projects_create_action),
                            onAction = {
                                editingProject = null
                                showProjectEditor = true
                            }
                        )
                    }
                } else {
                    items(filteredProjects, key = { it.id }) { project ->
                        val prog = projectProgress[project.id]
                        val pct = prog?.progressPercent ?: 0
                        val done = prog?.completedMilestones ?: 0
                        val total = prog?.totalMilestones ?: 0
                        val accent = runCatching { Color(android.graphics.Color.parseColor(project.colorHex)) }
                            .getOrDefault(ext.primaryAccent)

                        Card(
                            colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, ext.borderSubtle, RoundedCornerShape(20.dp))
                                .clickable { onSelectProject(project.id) }
                                .testTag("project_card_${project.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = project.name,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = ext.primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (project.description.isNotBlank()) {
                                            Text(
                                                text = project.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = ext.secondaryText,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Surface(
                                        color = accent.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = "$pct%",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = accent,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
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
                                        text = if (total == 0) tr(R.string.projects_no_milestones)
                                        else tr(R.string.projects_milestones_done, done, total),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.secondaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    Text(
                                        text = "${DateUtils.formatShortDate(project.startDate, locale)} → ${DateUtils.formatShortDate(project.targetDate, locale)}",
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
            }
        }
    }

    if (showProjectEditor) {
        ProjectEditorBottomSheet(
            existing = editingProject,
            onSave = onSaveProject,
            onDismiss = { showProjectEditor = false }
        )
    }

    if (deletingProject != null) {
        ConfirmDeleteDialog(
            title = tr(R.string.project_delete_title),
            message = tr(R.string.project_delete_message, deletingProject!!.name),
            onConfirm = {
                val id = deletingProject!!.id
                deletingProject = null
                onSelectProject(null)
                onDeleteProject(id)
            },
            onDismiss = { deletingProject = null }
        )
    }
}

@Composable
private fun ProjectDetailScreen(
    project: ProjectEntity,
    progress: ProjectProgressInfo?,
    milestones: List<MilestoneEntity>,
    journals: List<JournalEntryEntity>,
    onBack: () -> Unit,
    onEditProject: () -> Unit,
    onArchiveProject: () -> Unit,
    onDeleteProject: () -> Unit,
    onSaveMilestone: (existingId: String?, title: String, description: String) -> Unit,
    onToggleMilestone: (String) -> Unit,
    onDeleteMilestone: (String) -> Unit,
    onSaveJournal: (
        existingId: String?,
        activityDate: String,
        workDescription: String,
        hoursSpent: Double,
        notes: String,
        blockers: String
    ) -> Unit,
    onDeleteJournal: (String) -> Unit
) {
    val ext = LocalExtendedColors.current
    val locale = LocalAppLocale.current
    val res = LocalAppResources.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showMilestoneDialog by remember { mutableStateOf(false) }
    var editingMilestone by remember { mutableStateOf<MilestoneEntity?>(null) }
    var deletingMilestone by remember { mutableStateOf<MilestoneEntity?>(null) }

    var showJournalSheet by remember { mutableStateOf(false) }
    var editingJournal by remember { mutableStateOf<JournalEntryEntity?>(null) }
    var deletingJournal by remember { mutableStateOf<JournalEntryEntity?>(null) }

    val pct = progress?.progressPercent ?: 0
    val completedCount = progress?.completedMilestones ?: 0
    val totalCount = progress?.totalMilestones ?: 0
    val accent = runCatching { Color(android.graphics.Color.parseColor(project.colorHex)) }
        .getOrDefault(ext.primaryAccent)

    Column(modifier = Modifier.fillMaxSize()) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp).testTag("project_detail_back")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = tr(R.string.project_back_desc), tint = ext.primaryText)
            }
            Text(
                text = project.name,
                style = MaterialTheme.typography.titleLarge,
                color = ext.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onEditProject, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Edit, contentDescription = tr(R.string.project_edit_desc), tint = ext.primaryText)
            }
            IconButton(onClick = onArchiveProject, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Archive, contentDescription = tr(R.string.project_archive_desc), tint = ext.secondaryText)
            }
            IconButton(onClick = onDeleteProject, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = tr(R.string.project_delete_desc), tint = ext.danger)
            }
        }

        // Progress Card
        Card(
            colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .border(1.dp, ext.borderSubtle, RoundedCornerShape(20.dp))
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedProgressRing(
                    progressFraction = pct / 100f,
                    size = 76.dp,
                    strokeWidth = 8.dp,
                    centerLabel = "$pct%"
                )
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (totalCount == 0) tr(R.string.project_zero_milestones)
                        else tr(R.string.project_milestones_complete, completedCount, totalCount),
                        style = MaterialTheme.typography.titleSmall,
                        color = ext.primaryText
                    )
                    if (project.description.isNotBlank()) {
                        Text(project.description, style = MaterialTheme.typography.bodySmall, color = ext.secondaryText, maxLines = 2)
                    }
                    Text(
                        text = "${DateUtils.formatShortDate(project.startDate, locale)} → ${DateUtils.formatShortDate(project.targetDate, locale)} • ${tr(ProjectStatus.fromRaw(project.status).labelRes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = ext.primaryBackground,
            contentColor = ext.primaryAccent
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { FittedSingleLineText(tr(R.string.tab_milestones_count, milestones.size)) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { FittedSingleLineText(tr(R.string.tab_journal_count, journals.size)) }
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (selectedTab == 0) {
                item {
                    Button(
                        onClick = {
                            editingMilestone = null
                            showMilestoneDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ext.primaryAccent),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("add_milestone_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(tr(R.string.milestone_add_button))
                    }
                }
                if (milestones.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Flag,
                            title = tr(R.string.projects_no_milestones),
                            subtitle = tr(R.string.milestone_empty_sub)
                        )
                    }
                } else {
                    items(milestones, key = { it.id }) { m ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable { onToggleMilestone(m.id) }
                                        .testTag("milestone_toggle_${m.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(if (m.completed) ext.success else Color.Transparent)
                                            .border(2.dp, if (m.completed) ext.success else accent, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (m.completed) {
                                            Icon(Icons.Rounded.Check, contentDescription = tr(R.string.filter_done), tint = Color.White, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = m.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (m.completed) ext.secondaryText else ext.primaryText,
                                        textDecoration = if (m.completed) TextDecoration.LineThrough else TextDecoration.None
                                    )
                                    if (m.description.isNotBlank()) {
                                        Text(m.description, style = MaterialTheme.typography.bodySmall, color = ext.secondaryText)
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        editingMilestone = m
                                        showMilestoneDialog = true
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = tr(R.string.milestone_edit_desc), tint = ext.secondaryText, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { deletingMilestone = m },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = tr(R.string.milestone_delete_desc), tint = ext.danger, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    Button(
                        onClick = {
                            editingJournal = null
                            showJournalSheet = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ext.primaryAccent),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("add_journal_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(tr(R.string.journal_log_daily_btn))
                    }
                }
                if (journals.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Book,
                            title = tr(R.string.journal_empty_title),
                            subtitle = tr(R.string.journal_empty_sub)
                        )
                    }
                } else {
                    items(journals, key = { it.id }) { entry ->
                        JournalCardItem(
                            entry = entry,
                            projectName = null,
                            onEdit = {
                                editingJournal = entry
                                showJournalSheet = true
                            },
                            onDelete = { deletingJournal = entry }
                        )
                    }
                }
            }
        }
    }

    if (showMilestoneDialog) {
        var title by remember { mutableStateOf(editingMilestone?.title ?: "") }
        var desc by remember { mutableStateOf(editingMilestone?.description ?: "") }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showMilestoneDialog = false },
            containerColor = ext.cardBackground,
            title = {
                Text(
                    if (editingMilestone == null) tr(R.string.milestone_add_button) else tr(R.string.milestone_edit_title),
                    color = ext.primaryText
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it; err = null },
                        label = { Text(tr(R.string.milestone_title_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("milestone_title_input")
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text(tr(R.string.task_description_label)) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (err != null) Text(err!!, color = ext.danger, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isBlank()) {
                            err = res.getString(R.string.milestone_title_required)
                            return@Button
                        }
                        onSaveMilestone(editingMilestone?.id, title.trim(), desc.trim())
                        showMilestoneDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.primaryAccent),
                    modifier = Modifier.testTag("save_milestone_button")
                ) { Text(tr(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showMilestoneDialog = false }) { Text(tr(R.string.action_cancel)) }
            }
        )
    }

    if (deletingMilestone != null) {
        ConfirmDeleteDialog(
            title = tr(R.string.milestone_delete_title),
            message = tr(R.string.milestone_delete_message, deletingMilestone!!.title),
            onConfirm = {
                val id = deletingMilestone!!.id
                deletingMilestone = null
                onDeleteMilestone(id)
            },
            onDismiss = { deletingMilestone = null }
        )
    }

    if (showJournalSheet) {
        JournalEditorBottomSheet(
            existing = editingJournal,
            projects = listOf(project),
            fixedProjectId = project.id,
            onSave = { _, existingId, date, work, hours, notes, blockers ->
                onSaveJournal(existingId, date, work, hours, notes, blockers)
            },
            onDismiss = { showJournalSheet = false }
        )
    }

    if (deletingJournal != null) {
        ConfirmDeleteDialog(
            title = tr(R.string.journal_delete_title),
            message = tr(R.string.journal_delete_message, DateUtils.formatShortDate(deletingJournal!!.activityDate, locale)),
            onConfirm = {
                val id = deletingJournal!!.id
                deletingJournal = null
                onDeleteJournal(id)
            },
            onDismiss = { deletingJournal = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JournalCardItem(
    entry: JournalEntryEntity,
    projectName: String?,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val locale = LocalAppLocale.current
    Card(
        colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ext.borderSubtle, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f).padding(end = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(color = ext.primaryAccent.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = DateUtils.formatShortDate(entry.activityDate, locale),
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.primaryAccent,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (entry.hoursSpent > 0.0) {
                        Surface(color = ext.success.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = tr(R.string.hours_short_format, entry.hoursSpent.toString()),
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.success,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (!projectName.isNullOrBlank()) {
                        Text(
                            text = projectName,
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.secondaryAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Edit, contentDescription = tr(R.string.journal_edit_entry_desc), tint = ext.secondaryText, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = tr(R.string.journal_delete_entry_desc), tint = ext.danger, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Text(entry.workDescription, style = MaterialTheme.typography.bodyLarge, color = ext.primaryText)
            if (entry.notes.isNotBlank()) {
                Text(tr(R.string.journal_notes_prefix, entry.notes), style = MaterialTheme.typography.bodySmall, color = ext.secondaryText)
            }
            if (entry.blockers.isNotBlank()) {
                Surface(color = ext.danger.copy(alpha = 0.12f), shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = tr(R.string.journal_blocker_prefix, entry.blockers),
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.danger,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectEditorBottomSheet(
    existing: ProjectEntity?,
    onSave: (
        existingId: String?,
        name: String,
        description: String,
        startDate: String,
        targetDate: String,
        status: ProjectStatus,
        colorHex: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val locale = LocalAppLocale.current
    val res = LocalAppResources.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var startDate by remember { mutableStateOf(existing?.startDate ?: DateUtils.todayIso()) }
    var targetDate by remember { mutableStateOf(existing?.targetDate ?: DateUtils.todayIso()) }
    var status by remember { mutableStateOf(ProjectStatus.fromRaw(existing?.status)) }
    var colorHex by remember { mutableStateOf(existing?.colorHex ?: ProjectPaletteHex.first()) }
    var err by remember { mutableStateOf<String?>(null) }

    var pickStart by remember { mutableStateOf(false) }
    var pickTarget by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = ext.cardBackground) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                if (existing == null) tr(R.string.projects_new_button) else tr(R.string.project_editor_edit),
                style = MaterialTheme.typography.headlineSmall,
                color = ext.primaryText
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it; err = null },
                label = { Text(tr(R.string.project_name_label)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("project_name_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(tr(R.string.task_description_label)) },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { pickStart = true }, modifier = Modifier.weight(1f)) {
                    FittedSingleLineText(tr(R.string.project_start_date, DateUtils.formatShortDate(startDate, locale)))
                }
                OutlinedButton(onClick = { pickTarget = true }, modifier = Modifier.weight(1f)) {
                    FittedSingleLineText(tr(R.string.project_target_date, DateUtils.formatShortDate(targetDate, locale)))
                }
            }

            if (existing != null) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProjectStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(tr(st.labelRes), maxLines = 1, softWrap = false) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(tr(R.string.project_color_label), style = MaterialTheme.typography.labelMedium, color = ext.secondaryText)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ProjectPaletteHex.forEach { hex ->
                        val c = Color(android.graphics.Color.parseColor(hex))
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (colorHex == hex) 3.dp else 0.dp,
                                    color = if (colorHex == hex) ext.primaryText else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }
            }

            if (err != null) Text(err!!, color = ext.danger, style = MaterialTheme.typography.bodySmall)

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    FittedSingleLineText(tr(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        if (name.isBlank()) {
                            err = res.getString(R.string.project_name_required)
                            return@Button
                        }
                        onSave(existing?.id, name.trim(), description.trim(), startDate, targetDate, status, colorHex)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f).testTag("save_project_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.primaryAccent)
                ) { FittedSingleLineText(tr(R.string.action_save)) }
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    if (pickStart) {
        val state = rememberDatePickerState(initialSelectedDateMillis = DateUtils.parseIsoToMillis(startDate))
        DatePickerDialog(
            onDismissRequest = { pickStart = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { startDate = DateUtils.formatIso(it) }
                    pickStart = false
                }) { Text(tr(R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = { pickStart = false }) { Text(tr(R.string.action_cancel)) } }
        ) { DatePicker(state = state) }
    }

    if (pickTarget) {
        val state = rememberDatePickerState(initialSelectedDateMillis = DateUtils.parseIsoToMillis(targetDate))
        DatePickerDialog(
            onDismissRequest = { pickTarget = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { targetDate = DateUtils.formatIso(it) }
                    pickTarget = false
                }) { Text(tr(R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = { pickTarget = false }) { Text(tr(R.string.action_cancel)) } }
        ) { DatePicker(state = state) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalEditorBottomSheet(
    existing: JournalEntryEntity?,
    projects: List<ProjectEntity>,
    fixedProjectId: String?,
    onSave: (
        projectId: String,
        existingId: String?,
        activityDate: String,
        workDescription: String,
        hoursSpent: Double,
        notes: String,
        blockers: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val locale = LocalAppLocale.current
    val res = LocalAppResources.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var projectId by remember { mutableStateOf(fixedProjectId ?: existing?.projectId ?: projects.firstOrNull()?.id.orEmpty()) }
    var activityDate by remember { mutableStateOf(existing?.activityDate ?: DateUtils.todayIso()) }
    var workDescription by remember { mutableStateOf(existing?.workDescription ?: "") }
    var hoursText by remember { mutableStateOf(existing?.hoursSpent?.takeIf { it > 0 }?.toString() ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var blockers by remember { mutableStateOf(existing?.blockers ?: "") }
    var err by remember { mutableStateOf<String?>(null) }
    var pickDate by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = ext.cardBackground) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                if (existing == null) tr(R.string.journal_editor_new) else tr(R.string.journal_editor_edit),
                style = MaterialTheme.typography.headlineSmall,
                color = ext.primaryText
            )

            if (fixedProjectId == null && projects.isNotEmpty()) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    projects.forEach { p ->
                        FilterChip(
                            selected = projectId == p.id,
                            onClick = { projectId = p.id },
                            label = { Text(p.name) }
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { pickDate = true }, modifier = Modifier.weight(1f)) {
                    FittedSingleLineText(tr(R.string.task_date_prefix, DateUtils.formatShortDate(activityDate, locale)))
                }
                OutlinedTextField(
                    value = hoursText,
                    onValueChange = { hoursText = it; err = null },
                    label = { Text(tr(R.string.journal_hours_label), maxLines = 1, softWrap = false) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = workDescription,
                onValueChange = { workDescription = it; err = null },
                label = { Text(tr(R.string.journal_work_label)) },
                minLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("journal_work_input")
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(tr(R.string.journal_notes_label)) },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = blockers,
                onValueChange = { blockers = it },
                label = { Text(tr(R.string.journal_blockers_label)) },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (err != null) Text(err!!, color = ext.danger, style = MaterialTheme.typography.bodySmall)

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    FittedSingleLineText(tr(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        if (projectId.isBlank()) {
                            err = res.getString(R.string.journal_need_project)
                            return@Button
                        }
                        if (workDescription.isBlank()) {
                            err = res.getString(R.string.journal_work_required)
                            return@Button
                        }
                        val hours = hoursText.trim().toDoubleOrNull() ?: 0.0
                        if (hours < 0.0 || hours > 24.0) {
                            err = res.getString(R.string.journal_hours_range)
                            return@Button
                        }
                        onSave(projectId, existing?.id, activityDate, workDescription.trim(), hours, notes.trim(), blockers.trim())
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f).testTag("save_journal_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.primaryAccent)
                ) { FittedSingleLineText(tr(R.string.journal_save_entry)) }
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    if (pickDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = DateUtils.parseIsoToMillis(activityDate))
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { activityDate = DateUtils.formatIso(it) }
                    pickDate = false
                }) { Text(tr(R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text(tr(R.string.action_cancel)) } }
        ) { DatePicker(state = state) }
    }
}
