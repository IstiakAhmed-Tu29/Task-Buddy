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
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.SyncConflictEntity
import com.example.data.local.TaskEntity
import com.example.data.model.AppUpdateInfo
import com.example.data.model.SyncStatus
import com.example.data.model.SyncSummary
import com.example.data.model.TaskNoteCodec
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.i18n.LocalAppLocale
import com.example.i18n.tr
import com.example.ui.DateUtils
import com.example.ui.theme.LocalExtendedColors

private class FittedTextLayoutHolder(
    var layoutResult: TextLayoutResult? = null
)

/**
 * Renders a crisp single-line label that gently scales down font size in a single layout pass
 * if horizontal space is tight, avoiding multi-frame relayout loops.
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
    val textMeasurer = rememberTextMeasurer()
    val contentColor = LocalContentColor.current
    val resolvedColor = when {
        color != Color.Unspecified -> color
        style.color != Color.Unspecified -> style.color
        else -> contentColor
    }
    val baseSize = if (style.fontSize != TextUnit.Unspecified && style.fontSize.isSp) style.fontSize else 14.sp
    val minSizeSp = (if (minFontSize.isSp) minFontSize.value else 9f).coerceAtMost(baseSize.value)
    val baseStyle = style.merge(
        TextStyle(
            fontWeight = fontWeight,
            textAlign = textAlign ?: TextAlign.Unspecified
        )
    )
    val layoutHolder = remember { FittedTextLayoutHolder() }

    val measurePolicy = remember(text, baseStyle, baseSize, minSizeSp, textAlign, textMeasurer) {
        fun fitText(constraints: Constraints): TextLayoutResult {
            val maxW = constraints.maxWidth
            var resolvedSizeSp = baseSize.value
            var styled = baseStyle.copy(fontSize = resolvedSizeSp.sp)
            var result = textMeasurer.measure(
                text = AnnotatedString(text),
                style = styled,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                constraints = Constraints(maxWidth = maxW)
            )
            if (constraints.hasBoundedWidth && maxW > 0) {
                var step = 0
                while (result.didOverflowWidth && resolvedSizeSp > minSizeSp && step < 8) {
                    resolvedSizeSp = (resolvedSizeSp * 0.9f).coerceAtLeast(minSizeSp)
                    val ratio = (resolvedSizeSp / baseSize.value).coerceAtMost(1f)
                    val scaledLineHeight = if (baseStyle.lineHeight != TextUnit.Unspecified && baseStyle.lineHeight.isSp) {
                        (baseStyle.lineHeight.value * ratio).sp
                    } else {
                        baseStyle.lineHeight
                    }
                    styled = baseStyle.copy(fontSize = resolvedSizeSp.sp, lineHeight = scaledLineHeight)
                    result = textMeasurer.measure(
                        text = AnnotatedString(text),
                        style = styled,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        constraints = Constraints(maxWidth = maxW)
                    )
                    step++
                }
            }
            val finalWidth = result.size.width.coerceIn(constraints.minWidth, constraints.maxWidth)
            if (finalWidth > result.size.width && textAlign != null && textAlign != TextAlign.Start && textAlign != TextAlign.Left) {
                result = textMeasurer.measure(
                    text = AnnotatedString(text),
                    style = styled,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    constraints = Constraints(minWidth = finalWidth, maxWidth = finalWidth)
                )
            }
            return result
        }

        object : MeasurePolicy {
            override fun MeasureScope.measure(
                measurables: List<Measurable>,
                constraints: Constraints
            ): MeasureResult {
                val result = fitText(constraints)
                layoutHolder.layoutResult = result
                val width = result.size.width.coerceIn(constraints.minWidth, constraints.maxWidth)
                val height = result.size.height.coerceIn(constraints.minHeight, constraints.maxHeight)
                return layout(width, height) {}
            }

            override fun IntrinsicMeasureScope.minIntrinsicWidth(
                measurables: List<IntrinsicMeasurable>,
                height: Int
            ): Int = textMeasurer.measure(
                text = AnnotatedString(text),
                style = baseStyle.copy(fontSize = minSizeSp.sp),
                maxLines = 1,
                softWrap = false
            ).size.width

            override fun IntrinsicMeasureScope.maxIntrinsicWidth(
                measurables: List<IntrinsicMeasurable>,
                height: Int
            ): Int = textMeasurer.measure(
                text = AnnotatedString(text),
                style = baseStyle.copy(fontSize = baseSize.value.sp),
                maxLines = 1,
                softWrap = false
            ).size.width

            override fun IntrinsicMeasureScope.minIntrinsicHeight(
                measurables: List<IntrinsicMeasurable>,
                width: Int
            ): Int = fitText(Constraints(maxWidth = width)).size.height

            override fun IntrinsicMeasureScope.maxIntrinsicHeight(
                measurables: List<IntrinsicMeasurable>,
                width: Int
            ): Int = fitText(Constraints(maxWidth = width)).size.height
        }
    }

    val styleBrush = style.brush
    Layout(
        content = {},
        modifier = modifier
            .semantics { this.text = AnnotatedString(text) }
            .drawBehind {
                layoutHolder.layoutResult?.let { result ->
                    if (styleBrush != null && color == Color.Unspecified) {
                        drawText(
                            textLayoutResult = result,
                            brush = styleBrush
                        )
                    } else {
                        drawText(
                            textLayoutResult = result,
                            color = resolvedColor
                        )
                    }
                }
            },
        measurePolicy = measurePolicy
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
    val locale = LocalAppLocale.current
    val (bgColor, tint, icon, title, subtitle) = when {
        summary.conflictCount > 0 -> BannerSpec(
            ext.warning.copy(alpha = 0.14f),
            ext.warning,
            Icons.Rounded.WarningAmber,
            tr(R.string.sync_conflict_title, summary.conflictCount),
            tr(R.string.sync_conflict_sub)
        )
        summary.isSyncing -> BannerSpec(
            ext.secondaryAccent.copy(alpha = 0.14f),
            ext.secondaryAccent,
            Icons.Rounded.CloudSync,
            tr(R.string.sync_syncing_title),
            tr(R.string.sync_syncing_sub)
        )
        !summary.isOnline -> BannerSpec(
            ext.warning.copy(alpha = 0.12f),
            ext.warning,
            Icons.Rounded.CloudOff,
            tr(R.string.sync_offline_title),
            if (summary.pendingCount > 0) tr(R.string.sync_offline_pending, summary.pendingCount)
            else tr(R.string.sync_offline_clean)
        )
        summary.pendingCount > 0 || summary.failedCount > 0 -> BannerSpec(
            ext.primaryAccent.copy(alpha = 0.14f),
            ext.primaryAccent,
            Icons.Rounded.CloudSync,
            tr(R.string.sync_pending_title, summary.pendingCount),
            summary.lastErrorMessage ?: tr(R.string.sync_pending_sub)
        )
        else -> BannerSpec(
            ext.success.copy(alpha = 0.12f),
            ext.success,
            Icons.Rounded.CloudDone,
            tr(R.string.sync_synced_title),
            summary.lastSyncedAtMillis?.let { tr(R.string.sync_last_synced, DateUtils.formatDateTime(it, locale)) }
                ?: tr(R.string.sync_ready_backed_up)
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
                    Text(tr(R.string.sync_resolve), color = ext.warning, maxLines = 1, softWrap = false)
                }
            } else if (summary.isOnline && !summary.isSyncing) {
                TextButton(
                    onClick = onSyncNow,
                    modifier = Modifier.testTag("banner_sync_now_button")
                ) {
                    Text(tr(R.string.sync_action), color = tint, maxLines = 1, softWrap = false)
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
            Icon(Icons.Rounded.SystemUpdate, contentDescription = tr(R.string.update_dialog_title), tint = ext.primaryAccent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr(R.string.update_banner_title, update.latestVersionName),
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
                Text(tr(R.string.update_action), color = ext.primaryAccent, maxLines = 1, softWrap = false)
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
            Text(tr(R.string.update_dialog_title), color = ext.primaryText)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = tr(R.string.update_dialog_version, update.latestVersionName, update.currentVersionName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.primaryText
                )
                Surface(
                    color = ext.secondaryBackground,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(tr(R.string.update_whats_new), style = MaterialTheme.typography.labelMedium, color = ext.primaryAccent)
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
                Text(tr(R.string.update_now_btn), maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            if (!update.isMandatory) {
                TextButton(onClick = onDismiss) {
                    Text(tr(R.string.action_later), color = ext.secondaryText, maxLines = 1, softWrap = false)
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
    val locale = LocalAppLocale.current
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
                            contentDescription = tr(R.string.status_completed),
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
                        text = tr(priority.labelRes),
                        tint = priorityColor
                    )
                    MetadataChip(
                        icon = Icons.Rounded.Event,
                        text = if (isOverdue) tr(R.string.task_overdue_prefix, DateUtils.formatShortDate(task.dueDate, locale))
                        else DateUtils.formatShortDate(task.dueDate, locale),
                        tint = if (isOverdue) ext.danger else ext.secondaryText
                    )
                    if (task.reminderAtMillis != null && !isCompleted) {
                        MetadataChip(
                            icon = Icons.Rounded.Alarm,
                            text = DateUtils.formatTimeOnly(task.reminderAtMillis, locale),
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
                    Icon(Icons.Rounded.Edit, contentDescription = tr(R.string.task_edit_desc), tint = ext.secondaryText, modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = tr(R.string.task_delete_desc), tint = ext.danger, modifier = Modifier.size(18.dp))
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
                Text(tr(R.string.action_delete), maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr(R.string.action_cancel), color = ext.secondaryText, maxLines = 1, softWrap = false)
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
        title = { Text(tr(R.string.conflict_dialog_title), color = ext.primaryText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = tr(R.string.conflict_dialog_body, first.title),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.secondaryText
                )
                Surface(
                    color = ext.secondaryBackground,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(10.dp)) {
                        Text(tr(R.string.conflict_this_device), style = MaterialTheme.typography.labelSmall, color = ext.primaryAccent)
                        Text(first.localSummary, style = MaterialTheme.typography.bodySmall, color = ext.primaryText)
                    }
                }
                Surface(
                    color = ext.secondaryBackground,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(10.dp)) {
                        Text(tr(R.string.conflict_cloud_version), style = MaterialTheme.typography.labelSmall, color = ext.success)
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
                Text(tr(R.string.conflict_keep_mine), maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onDismiss) {
                    Text(tr(R.string.action_later), color = ext.secondaryText, maxLines = 1, softWrap = false)
                }
                OutlinedButton(onClick = { onResolve(first.id, false) }) {
                    Text(tr(R.string.conflict_use_cloud), color = ext.success, maxLines = 1, softWrap = false)
                }
            }
        }
    )
}

