package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.SyncConflictEntity
import com.example.data.local.TaskEntity
import com.example.data.model.AppUpdateInfo
import com.example.data.model.SyncStatus
import com.example.data.model.SyncSummary
import com.example.data.model.TaskNoteCodec
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.ui.DateUtils
import com.example.ui.theme.LocalExtendedColors

/**
 * Renders a crisp single-line label that gently scales down font size if horizontal
 * space is tight, preventing awkward mid-word line breaks ("Toda/y") and premature "...".
 */
@Composable
fun FittedSingleLineText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    minFontSize: TextUnit = 9.sp
) {
    val baseSize = if (style.fontSize != TextUnit.Unspecified) style.fontSize else 14.sp
    var multiplier by remember(text, baseSize) { mutableFloatStateOf(1f) }
    var readyToDraw by remember(text, baseSize) { mutableFloatStateOf(1f) }

    val resolvedSize = (baseSize.value * multiplier).coerceAtLeast(minFontSize.value).sp
    Text(
        text = text,
        color = color,
        style = style.copy(fontSize = resolvedSize),
        fontWeight = fontWeight,
        textAlign = textAlign,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { result ->
            if (result.didOverflowWidth && resolvedSize.value > minFontSize.value) {
                multiplier *= 0.9f
            } else {
                readyToDraw = 1f
            }
        },
        modifier = modifier.drawWithContent {
            if (readyToDraw > 0f) drawContent()
        }
    )
}

@Composable
fun AnimatedProgressRing(
    progressFraction: Float,
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    strokeWidth: Dp = 10.dp,
    centerLabel: String,
    centerSubLabel: String? = null
) {
    val ext = LocalExtendedColors.current
    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "progressRing"
    )
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(strokePx / 2f, strokePx / 2f)

            drawArc(
                color = ext.borderSubtle,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (animatedProgress > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(ext.primaryAccent, ext.secondaryAccent, ext.success, ext.primaryAccent)
                    ),
                    startAngle = -90f,
                    sweepAngle = animatedProgress * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            FittedSingleLineText(
                text = centerLabel,
                style = MaterialTheme.typography.titleLarge,
                color = ext.primaryText,
                fontWeight = FontWeight.Bold
            )
            if (centerSubLabel != null) {
                FittedSingleLineText(
                    text = centerSubLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.secondaryText
                )
            }
        }
    }
}

@Composable
fun AnimatedProjectProgressBar(
    progressFraction: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val animated by animateFloatAsState(
        targetValue = progressFraction.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 300f),
        label = "projectBar"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(9.dp)
            .clip(CircleShape)
            .background(ext.borderSubtle)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animated)
                .height(9.dp)
                .clip(CircleShape)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(accentColor, ext.secondaryAccent)
                    )
                )
        )
    }
}

@Composable
fun SyncStatusBanner(
    summary: SyncSummary,
    onSyncNow: () -> Unit,
    onResolveConflicts: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val (bgColor, tint, icon, title, subtitle) = when {
        summary.conflictCount > 0 -> BannerSpec(
            ext.warning.copy(alpha = 0.14f),
            ext.warning,
            Icons.Rounded.WarningAmber,
            "${summary.conflictCount} Sync Conflict(s) Detected",
            "Tap Resolve to choose between local and cloud changes."
        )
        summary.isSyncing -> BannerSpec(
            ext.secondaryAccent.copy(alpha = 0.14f),
            ext.secondaryAccent,
            Icons.Rounded.CloudSync,
            "Synchronizing...",
            "Updating your tasks, projects, and journals."
        )
        !summary.isOnline -> BannerSpec(
            ext.warning.copy(alpha = 0.12f),
            ext.warning,
            Icons.Rounded.CloudOff,
            "Offline Mode",
            if (summary.pendingCount > 0) "${summary.pendingCount} local change(s) saved safely — waiting to sync."
            else "All local records available offline."
        )
        summary.pendingCount > 0 || summary.failedCount > 0 -> BannerSpec(
            ext.primaryAccent.copy(alpha = 0.14f),
            ext.primaryAccent,
            Icons.Rounded.CloudSync,
            "${summary.pendingCount} Change(s) Waiting to Sync",
            summary.lastErrorMessage ?: "Tap Sync to upload pending local changes."
        )
        else -> BannerSpec(
            ext.success.copy(alpha = 0.12f),
            ext.success,
            Icons.Rounded.CloudDone,
            "Cloud Synced",
            summary.lastSyncedAtMillis?.let { "Last synced ${DateUtils.formatDateTime(it)}" } ?: "Ready and backed up"
        )
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = ext.primaryText)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ext.secondaryText, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (summary.conflictCount > 0) {
                TextButton(
                    onClick = onResolveConflicts,
                    modifier = Modifier.testTag("resolve_conflicts_button")
                ) {
                    Text("Resolve", color = ext.warning, maxLines = 1, softWrap = false)
                }
            } else if (summary.isOnline && !summary.isSyncing) {
                TextButton(
                    onClick = onSyncNow,
                    modifier = Modifier.testTag("banner_sync_now_button")
                ) {
                    Text("Sync", color = tint, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
fun UpdateAvailableBanner(
    update: AppUpdateInfo,
    onViewUpdate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    Surface(
        color = ext.primaryAccent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, ext.primaryAccent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .clickable { onViewUpdate() }
            .testTag("update_available_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.SystemUpdate, contentDescription = "Update available", tint = ext.primaryAccent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Update Available • v${update.latestVersionName}",
                    style = MaterialTheme.typography.labelLarge,
                    color = ext.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = update.releaseNotes,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.secondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(onClick = onViewUpdate) {
                Text("Update", color = ext.primaryAccent, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
fun UpdateAvailableDialog(
    update: AppUpdateInfo,
    onUpdateNow: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalExtendedColors.current
    AlertDialog(
        onDismissRequest = { if (!update.isMandatory) onDismiss() },
        containerColor = ext.cardBackground,
        icon = {
            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = ext.primaryAccent)
        },
        title = {
            Text("Update Available", color = ext.primaryText)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Version ${update.latestVersionName} is available (installed: v${update.currentVersionName}).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.primaryText
                )
                Surface(
                    color = ext.secondaryBackground,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("What's New", style = MaterialTheme.typography.labelMedium, color = ext.primaryAccent)
                        Text(update.releaseNotes, style = MaterialTheme.typography.bodySmall, color = ext.secondaryText)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onUpdateNow,
                colors = ButtonDefaults.buttonColors(containerColor = ext.primaryAccent, contentColor = Color.White),
                modifier = Modifier.testTag("update_now_button")
            ) {
                Text("Update Now", maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            if (!update.isMandatory) {
                TextButton(onClick = onDismiss) {
                    Text("Later", color = ext.secondaryText, maxLines = 1, softWrap = false)
                }
            }
        }
    )
}

private data class BannerSpec(
    val bgColor: Color,
    val tint: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: String,
    val subtitle: String
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskCardItem(
    task: TaskEntity,
    projectName: String?,
    onToggleComplete: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val isCompleted = task.status == TaskStatus.COMPLETED.name
    val priority = TaskPriority.fromRaw(task.priority)
    val priorityColor = when (priority) {
        TaskPriority.HIGH -> ext.danger
        TaskPriority.NORMAL -> ext.primaryAccent
        TaskPriority.LOW -> ext.success
    }
    val checkBg by animateColorAsState(
        targetValue = if (isCompleted) ext.success else Color.Transparent,
        animationSpec = spring(),
        label = "taskCheck"
    )
    val isOverdue = !isCompleted && task.dueDate < DateUtils.todayIso()
    val (cleanDescription, taskNote) = remember(task.description) {
        TaskNoteCodec.split(task.description)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (isOverdue) ext.danger.copy(alpha = 0.45f) else ext.borderSubtle,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable { onEdit() }
            .testTag("task_card_${task.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { onToggleComplete() }
                    .testTag("task_toggle_${task.id}"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(checkBg)
                        .border(2.dp, if (isCompleted) ext.success else priorityColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (isCompleted) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Completed",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isCompleted) ext.secondaryText else ext.primaryText,
                        textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (task.syncStatus != SyncStatus.SYNCED.name) {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (task.syncStatus == SyncStatus.CONFLICT.name) ext.danger else ext.warning
                                )
                        )
                    }
                }

                if (cleanDescription.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = cleanDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.secondaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (taskNote.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        color = ext.secondaryAccent.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Notes, contentDescription = null, tint = ext.secondaryAccent, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = taskNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.primaryText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MetadataChip(
                        icon = Icons.Rounded.Flag,
                        text = priority.label,
                        tint = priorityColor
                    )
                    MetadataChip(
                        icon = Icons.Rounded.Event,
                        text = if (isOverdue) "Overdue • ${DateUtils.formatShortDate(task.dueDate)}" else DateUtils.formatShortDate(task.dueDate),
                        tint = if (isOverdue) ext.danger else ext.secondaryText
                    )
                    if (task.reminderAtMillis != null && !isCompleted) {
                        MetadataChip(
                            icon = Icons.Rounded.Alarm,
                            text = DateUtils.formatTimeOnly(task.reminderAtMillis),
                            tint = ext.secondaryAccent
                        )
                    }
                }

                if (!projectName.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        color = ext.primaryAccent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = projectName,
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.primaryAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Column {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit task", tint = ext.secondaryText, modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete task", tint = ext.danger, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
fun MetadataChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color
) {
    Surface(
        color = tint.copy(alpha = 0.12f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val ext = LocalExtendedColors.current
    Card(
        colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ext.borderSubtle, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(ext.primaryAccent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = ext.primaryAccent, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = ext.primaryText,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ext.secondaryText,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(containerColor = ext.primaryAccent)
                ) {
                    FittedSingleLineText(text = actionLabel)
                }
            }
        }
    }
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalExtendedColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.cardBackground,
        title = { Text(title, color = ext.primaryText) },
        text = { Text(message, color = ext.secondaryText) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = ext.danger, contentColor = Color.White)
            ) {
                Text("Delete", maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = ext.secondaryText, maxLines = 1, softWrap = false)
            }
        }
    )
}

@Composable
fun ConflictResolutionDialog(
    conflicts: List<SyncConflictEntity>,
    onResolve: (conflictId: String, keepLocal: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val first = conflicts.firstOrNull() ?: return
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.cardBackground,
        title = { Text("Resolve Sync Conflict", color = ext.primaryText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${first.title} was modified both offline on this device and in the cloud.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.secondaryText
                )
                Surface(
                    color = ext.secondaryBackground,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(10.dp)) {
                        Text("This Device", style = MaterialTheme.typography.labelSmall, color = ext.primaryAccent)
                        Text(first.localSummary, style = MaterialTheme.typography.bodySmall, color = ext.primaryText)
                    }
                }
                Surface(
                    color = ext.secondaryBackground,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(10.dp)) {
                        Text("Cloud Version", style = MaterialTheme.typography.labelSmall, color = ext.success)
                        Text(first.cloudSummary, style = MaterialTheme.typography.bodySmall, color = ext.primaryText)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onResolve(first.id, true) },
                colors = ButtonDefaults.buttonColors(containerColor = ext.primaryAccent)
            ) {
                Text("Keep Mine", maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onDismiss) {
                    Text("Later", color = ext.secondaryText, maxLines = 1, softWrap = false)
                }
                OutlinedButton(onClick = { onResolve(first.id, false) }) {
                    Text("Use Cloud", color = ext.success, maxLines = 1, softWrap = false)
                }
            }
        }
    )
}

