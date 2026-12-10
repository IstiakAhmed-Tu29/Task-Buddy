package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.R
import com.example.data.local.LocalBackupRecordEntity
import com.example.data.local.ProfileExtras
import com.example.data.local.UserProfileEntity
import com.example.data.local.UserSettingsEntity
import com.example.data.model.AppUpdateInfo
import com.example.data.model.SyncSummary
import com.example.data.model.ThemeMode
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppLanguage
import com.example.i18n.LocalAppLocale
import com.example.i18n.LocalAppResources
import com.example.i18n.tr
import com.example.ui.DateUtils
import com.example.ui.components.FittedSingleLineText
import com.example.ui.components.SyncStatusBanner
import com.example.ui.theme.LocalExtendedColors

enum class MoreSubScreen {
    HUB,
    REPORTS,
    JOURNAL_HISTORY,
    BACKUP_EXPORT,
    SETTINGS_PROFILE
}

@Composable
fun MoreHubScreen(
    profile: UserProfileEntity?,
    syncSummary: SyncSummary,
    onSyncNow: () -> Unit,
    onResolveConflicts: () -> Unit,
    onNavigate: (MoreSubScreen) -> Unit
) {
    val ext = LocalExtendedColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(tr(R.string.more_title), style = MaterialTheme.typography.headlineMedium, color = ext.primaryText)
        }
        item {
            SyncStatusBanner(
                summary = syncSummary,
                onSyncNow = onSyncNow,
                onResolveConflicts = onResolveConflicts
            )
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ext.borderSubtle, RoundedCornerShape(20.dp))
                    .clickable { onNavigate(MoreSubScreen.SETTINGS_PROFILE) }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(ext.primaryAccent.copy(alpha = 0.2f)),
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
                            Icon(Icons.Rounded.AccountCircle, contentDescription = null, tint = ext.primaryAccent, modifier = Modifier.size(32.dp))
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile?.displayName ?: tr(R.string.more_google_account),
                            style = MaterialTheme.typography.titleMedium,
                            color = ext.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = profile?.email ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = ext.secondaryText)
                }
            }
        }
        item {
            MoreMenuRow(
                icon = Icons.Rounded.BarChart,
                accent = ext.primaryAccent,
                title = tr(R.string.progress_reports),
                subtitle = tr(R.string.more_reports_sub),
                testTag = "more_reports_button",
                onClick = { onNavigate(MoreSubScreen.REPORTS) }
            )
        }
        item {
            MoreMenuRow(
                icon = Icons.Rounded.Book,
                accent = ext.secondaryAccent,
                title = tr(R.string.journal_history),
                subtitle = tr(R.string.more_journal_sub),
                testTag = "more_journal_button",
                onClick = { onNavigate(MoreSubScreen.JOURNAL_HISTORY) }
            )
        }
        item {
            MoreMenuRow(
                icon = Icons.Rounded.Backup,
                accent = ext.success,
                title = tr(R.string.backup_export),
                subtitle = tr(R.string.more_backup_sub),
                testTag = "more_backup_button",
                onClick = { onNavigate(MoreSubScreen.BACKUP_EXPORT) }
            )
        }
        item {
            MoreMenuRow(
                icon = Icons.Rounded.Settings,
                accent = ext.warning,
                title = tr(R.string.more_settings_title),
                subtitle = tr(R.string.more_settings_sub),
                testTag = "more_settings_button",
                onClick = { onNavigate(MoreSubScreen.SETTINGS_PROFILE) }
            )
        }
    }
}

@Composable
private fun MoreMenuRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    val ext = LocalExtendedColors.current
    Card(
        colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ext.borderSubtle, RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent)
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = ext.primaryText)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ext.secondaryText)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = ext.secondaryText)
        }
    }
}

@Composable
fun BackupExportScreen(
    syncSummary: SyncSummary,
    localBackups: List<LocalBackupRecordEntity>,
    suggestFileName: () -> String,
    onSyncNow: () -> Unit,
    onResolveConflicts: () -> Unit,
    onExportToUri: (Uri) -> Unit,
    onImportFromUri: (Uri) -> Unit,
    onCreateLocalBackup: () -> Unit,
    onRestoreLocalBackup: (LocalBackupRecordEntity) -> Unit,
    onDeleteLocalBackup: (LocalBackupRecordEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val ext = LocalExtendedColors.current
    val locale = LocalAppLocale.current
    var pendingRestoreRecord by remember { mutableStateOf<LocalBackupRecordEntity?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let { onExportToUri(it) }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { onImportFromUri(it) }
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
            Text(tr(R.string.backup_export), style = MaterialTheme.typography.titleLarge, color = ext.primaryText)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SyncStatusBanner(
                    summary = syncSummary,
                    onSyncNow = onSyncNow,
                    onResolveConflicts = onResolveConflicts
                )
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(tr(R.string.backup_cloud_recovery_title), style = MaterialTheme.typography.titleMedium, color = ext.primaryText)
                        Text(
                            tr(R.string.backup_cloud_recovery_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.secondaryText
                        )
                        Button(
                            onClick = onSyncNow,
                            colors = ButtonDefaults.buttonColors(containerColor = ext.primaryAccent),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.CloudDone, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            FittedSingleLineText(tr(R.string.sync_now))
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(tr(R.string.backup_json_title), style = MaterialTheme.typography.titleMedium, color = ext.primaryText)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { exportLauncher.launch(suggestFileName()) },
                                colors = ButtonDefaults.buttonColors(containerColor = ext.secondaryAccent),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).testTag("export_json_button")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                FittedSingleLineText(tr(R.string.backup_export_json))
                            }
                            OutlinedButton(
                                onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).testTag("import_json_button")
                            ) {
                                Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                FittedSingleLineText(tr(R.string.backup_import_json))
                            }
                        }
                        OutlinedButton(
                            onClick = onCreateLocalBackup,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("create_local_backup_button")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            FittedSingleLineText(tr(R.string.backup_create_local))
                        }
                    }
                }
            }

            item {
                Text(tr(R.string.backup_saved_local_count, localBackups.size), style = MaterialTheme.typography.titleMedium, color = ext.primaryText)
            }

            if (localBackups.isEmpty()) {
                item {
                    Text(
                        tr(R.string.backup_empty_local),
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.secondaryText
                    )
                }
            } else {
                items(localBackups, key = { it.id }) { rec ->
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.fileName, style = MaterialTheme.typography.titleSmall, color = ext.primaryText)
                                Text(
                                    tr(R.string.backup_item_meta, DateUtils.formatDateTime(rec.createdAtMillis, locale), rec.itemCount),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.secondaryText
                                )
                            }
                            IconButton(
                                onClick = { pendingRestoreRecord = rec },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.Restore, contentDescription = tr(R.string.backup_restore_desc), tint = ext.success)
                            }
                            IconButton(
                                onClick = { onDeleteLocalBackup(rec) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = tr(R.string.backup_delete_desc), tint = ext.danger)
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (pendingRestoreRecord != null) {
        AlertDialog(
            onDismissRequest = { pendingRestoreRecord = null },
            containerColor = ext.cardBackground,
            title = { Text(tr(R.string.backup_restore_title), color = ext.primaryText) },
            text = {
                Text(
                    tr(R.string.backup_restore_message, pendingRestoreRecord!!.itemCount, pendingRestoreRecord!!.fileName),
                    color = ext.secondaryText
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val r = pendingRestoreRecord!!
                        pendingRestoreRecord = null
                        onRestoreLocalBackup(r)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.primaryAccent)
                ) { Text(tr(R.string.backup_restore_action)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreRecord = null }) { Text(tr(R.string.action_cancel)) }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsProfileScreen(
    profile: UserProfileEntity?,
    profileExtras: ProfileExtras = ProfileExtras(),
    settings: UserSettingsEntity,
    syncSummary: SyncSummary,
    onUpdateTheme: (ThemeMode) -> Unit,
    onChangeLanguage: (AppLanguage) -> Unit = {},
    onToggleNotifications: (Boolean) -> Unit,
    onUpdateReminderMinutes: (Int) -> Unit,
    onUpdateProfile: (name: String, profession: String, gender: String, dateOfBirth: String) -> Unit = { _, _, _, _ -> },
    onSyncNow: () -> Unit,
    onClearLocalCache: (force: Boolean, onUnsyncedWarning: (String) -> Unit) -> Unit,
    onLogout: () -> Unit,
    onDeleteAccountData: () -> Unit,
    onBack: () -> Unit,
    availableUpdate: AppUpdateInfo? = null,
    isCheckingUpdate: Boolean = false,
    onCheckForUpdates: () -> Unit = {},
    onOpenUpdateDialog: () -> Unit = {}
) {
    BackHandler { onBack() }
    val ext = LocalExtendedColors.current
    val context = LocalContext.current
    val currentLanguage = LocalAppLanguage.current
    val locale = LocalAppLocale.current
    val res = LocalAppResources.current

    var unsyncedCacheWarning by remember { mutableStateOf<String?>(null) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var deleteConfirmText by remember { mutableStateOf("") }
    var deleteConfirmedCheckbox by remember { mutableStateOf(false) }

    val notifGranted = remember(settings.notificationsEnabled) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onToggleNotifications(granted)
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
            Text(tr(R.string.settings_title), style = MaterialTheme.typography.titleLarge, color = ext.primaryText)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Account Profile
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                tr(R.string.account_profile),
                                style = MaterialTheme.typography.titleMedium,
                                color = ext.primaryText,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { showEditProfileDialog = true },
                                modifier = Modifier.testTag("edit_profile_button")
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, tint = ext.primaryAccent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                FittedSingleLineText(tr(R.string.settings_edit_profile), color = ext.primaryAccent)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(ext.primaryAccent.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!profile?.photoUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = profile?.photoUrl,
                                        contentDescription = tr(R.string.settings_google_avatar_desc),
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Icon(Icons.Rounded.AccountCircle, contentDescription = null, tint = ext.primaryAccent, modifier = Modifier.size(34.dp))
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = profile?.displayName ?: tr(R.string.settings_google_user),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ext.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = profile?.email ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val localizedGender = when (profileExtras.gender) {
                                    "Male" -> tr(R.string.gender_male)
                                    "Female" -> tr(R.string.gender_female)
                                    "Non-binary" -> tr(R.string.gender_non_binary)
                                    "Prefer not to say" -> tr(R.string.gender_prefer_not)
                                    else -> profileExtras.gender
                                }
                                val detailParts = listOfNotNull(
                                    profileExtras.profession.takeIf { it.isNotBlank() },
                                    localizedGender.takeIf { it.isNotBlank() },
                                    profileExtras.dateOfBirth.takeIf { it.isNotBlank() }?.let { tr(R.string.settings_dob_prefix, it) }
                                )
                                if (detailParts.isNotEmpty()) {
                                    Text(
                                        text = detailParts.joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.primaryAccent,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = tr(R.string.settings_session_persisted),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.success
                                )
                            }
                        }
                        profile?.createdAtMillis?.let {
                            Text(
                                text = tr(R.string.settings_member_since, DateUtils.formatShortDate(DateUtils.formatIso(it), locale)),
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.secondaryText,
                                modifier = Modifier.testTag("member_since_label")
                            )
                        }
                        OutlinedButton(
                            onClick = onLogout,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("logout_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = ext.primaryAccent)
                            Spacer(Modifier.width(8.dp))
                            FittedSingleLineText(tr(R.string.settings_sign_out), color = ext.primaryText)
                        }
                    }
                }
            }

            // Appearance
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(tr(R.string.settings_appearance), style = MaterialTheme.typography.titleMedium, color = ext.primaryText)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.themeMode == mode.name,
                                    onClick = { onUpdateTheme(mode) },
                                    label = {
                                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                            FittedSingleLineText(tr(mode.labelRes))
                                        }
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ext.primaryAccent,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("theme_${mode.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            // Language (English / Bangla)
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Translate, contentDescription = null, tint = ext.primaryAccent, modifier = Modifier.size(20.dp))
                            Text(tr(R.string.settings_language), style = MaterialTheme.typography.titleMedium, color = ext.primaryText)
                        }
                        Text(
                            tr(R.string.settings_language_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.secondaryText
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            AppLanguage.entries.forEach { lang ->
                                val labelRes = if (lang == AppLanguage.ENGLISH) R.string.language_english else R.string.language_bangla
                                FilterChip(
                                    selected = currentLanguage == lang,
                                    onClick = { onChangeLanguage(lang) },
                                    label = {
                                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                            FittedSingleLineText(tr(labelRes))
                                        }
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ext.primaryAccent,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("lang_${lang.code}")
                                )
                            }
                        }
                    }
                }
            }

            // Notifications
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tr(R.string.settings_task_reminders), style = MaterialTheme.typography.titleMedium, color = ext.primaryText)
                                Text(
                                    if (!notifGranted) tr(R.string.settings_notif_perm_needed)
                                    else tr(R.string.settings_notif_enabled_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (!notifGranted) ext.warning else ext.secondaryText
                                )
                            }
                            Switch(
                                checked = settings.notificationsEnabled && notifGranted,
                                onCheckedChange = { checked ->
                                    if (checked && !notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        onToggleNotifications(checked)
                                    }
                                }
                            )
                        }
                        Text(tr(R.string.settings_reminder_lead_time), style = MaterialTheme.typography.labelMedium, color = ext.secondaryText)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(5, 15, 30, 60).forEach { mins ->
                                FilterChip(
                                    selected = settings.defaultReminderMinutesBefore == mins,
                                    onClick = { onUpdateReminderMinutes(mins) },
                                    label = { Text(tr(R.string.settings_minutes_short, mins), maxLines = 1, softWrap = false) }
                                )
                            }
                        }
                    }
                }
            }

            // Data & Recovery
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(tr(R.string.settings_data_cache), style = MaterialTheme.typography.titleMedium, color = ext.primaryText)
                        val lastSyncedText = syncSummary.lastSyncedAtMillis?.let { DateUtils.formatDateTime(it, locale) }
                            ?: tr(R.string.settings_not_synced_yet)
                        Text(
                            text = tr(R.string.settings_last_sync_line, lastSyncedText, syncSummary.pendingCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.secondaryText
                        )
                        OutlinedButton(
                            onClick = {
                                onClearLocalCache(false) { warn -> unsyncedCacheWarning = warn }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("clear_cache_button")
                        ) {
                            Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            FittedSingleLineText(tr(R.string.settings_clear_cache))
                        }
                        Button(
                            onClick = { showDeleteAccountDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = ext.danger.copy(alpha = 0.16f), contentColor = ext.danger),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("delete_account_data_button")
                        ) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            FittedSingleLineText(tr(R.string.settings_delete_all_data))
                        }
                    }
                }
            }

            // About & Updates
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ext.cardBackground),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr(R.string.settings_about_title), style = MaterialTheme.typography.titleMedium, color = ext.primaryText)
                        Text(
                            text = tr(R.string.settings_version_line, BuildConfig.VERSION_NAME),
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.secondaryText
                        )
                        Text(
                            text = tr(R.string.settings_copyright),
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.secondaryText
                        )
                        if (availableUpdate != null) {
                            Button(
                                onClick = onOpenUpdateDialog,
                                colors = ButtonDefaults.buttonColors(containerColor = ext.primaryAccent, contentColor = Color.White),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("settings_view_update_button")
                            ) {
                                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                FittedSingleLineText(tr(R.string.settings_update_available_btn, availableUpdate.latestVersionName))
                            }
                        }
                        OutlinedButton(
                            onClick = onCheckForUpdates,
                            enabled = !isCheckingUpdate,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("check_for_updates_button")
                        ) {
                            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            FittedSingleLineText(
                                if (isCheckingUpdate) tr(R.string.settings_checking_updates) else tr(R.string.settings_check_updates)
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (unsyncedCacheWarning != null) {
        AlertDialog(
            onDismissRequest = { unsyncedCacheWarning = null },
            containerColor = ext.cardBackground,
            title = { Text(tr(R.string.settings_unsynced_title), color = ext.warning) },
            text = { Text(unsyncedCacheWarning!!, color = ext.secondaryText) },
            confirmButton = {
                Button(
                    onClick = {
                        unsyncedCacheWarning = null
                        onSyncNow()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.primaryAccent)
                ) { Text(tr(R.string.settings_sync_first)) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        unsyncedCacheWarning = null
                        onClearLocalCache(true) {}
                    }
                ) { Text(tr(R.string.settings_force_clear), color = ext.danger) }
            }
        )
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            containerColor = ext.cardBackground,
            title = { Text(tr(R.string.settings_delete_forever_title), color = ext.danger) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        tr(R.string.settings_delete_forever_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.secondaryText
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = deleteConfirmedCheckbox, onCheckedChange = { deleteConfirmedCheckbox = it })
                        Text(tr(R.string.settings_delete_confirm_check), style = MaterialTheme.typography.bodySmall, color = ext.primaryText)
                    }
                    OutlinedTextField(
                        value = deleteConfirmText,
                        onValueChange = { deleteConfirmText = it },
                        label = { Text(tr(R.string.settings_delete_type_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAccountDialog = false
                        onDeleteAccountData()
                    },
                    enabled = deleteConfirmedCheckbox && deleteConfirmText.trim() == "DELETE",
                    colors = ButtonDefaults.buttonColors(containerColor = ext.danger)
                ) { Text(tr(R.string.settings_delete_forever_btn)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountDialog = false }) { Text(tr(R.string.action_cancel)) }
            }
        )
    }

    if (showEditProfileDialog) {
        EditProfileDialog(
            initialName = profile?.displayName ?: "",
            initialProfession = profileExtras.profession,
            initialGender = profileExtras.gender,
            initialDob = profileExtras.dateOfBirth,
            onSave = { name, profession, gender, dob ->
                showEditProfileDialog = false
                onUpdateProfile(name, profession, gender, dob)
            },
            onDismiss = { showEditProfileDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun EditProfileDialog(
    initialName: String,
    initialProfession: String,
    initialGender: String,
    initialDob: String,
    onSave: (name: String, profession: String, gender: String, dateOfBirth: String) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val res = LocalAppResources.current
    var name by remember { mutableStateOf(initialName) }
    var profession by remember { mutableStateOf(initialProfession) }
    var gender by remember { mutableStateOf(initialGender) }
    var dob by remember { mutableStateOf(initialDob) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var showDobPicker by remember { mutableStateOf(false) }

    val genderOptions = listOf(
        "Male" to R.string.gender_male,
        "Female" to R.string.gender_female,
        "Non-binary" to R.string.gender_non_binary,
        "Prefer not to say" to R.string.gender_prefer_not
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.cardBackground,
        title = { Text(tr(R.string.settings_edit_profile), color = ext.primaryText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        nameError = null
                    },
                    label = { Text(tr(R.string.edit_profile_name_label)) },
                    isError = nameError != null,
                    supportingText = nameError?.let { msg -> { Text(msg, color = ext.danger) } },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_profile_name_input")
                )

                OutlinedTextField(
                    value = profession,
                    onValueChange = { profession = it },
                    label = { Text(tr(R.string.edit_profile_profession_label)) },
                    placeholder = { Text(tr(R.string.edit_profile_profession_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_profile_profession_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr(R.string.edit_profile_gender_label), style = MaterialTheme.typography.labelMedium, color = ext.secondaryText)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        genderOptions.forEach { (canonical, labelRes) ->
                            FilterChip(
                                selected = gender == canonical,
                                onClick = { gender = if (gender == canonical) "" else canonical },
                                label = { Text(tr(labelRes), maxLines = 1, softWrap = false) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ext.primaryAccent,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = dob,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(tr(R.string.edit_profile_dob_label)) },
                    placeholder = { Text("YYYY-MM-DD") },
                    trailingIcon = {
                        Row {
                            if (dob.isNotBlank()) {
                                IconButton(onClick = { dob = "" }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = tr(R.string.edit_profile_clear_dob_desc), tint = ext.secondaryText)
                                }
                            }
                            IconButton(onClick = { showDobPicker = true }) {
                                Icon(Icons.Rounded.Event, contentDescription = tr(R.string.edit_profile_select_dob_desc), tint = ext.primaryAccent)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDobPicker = true }
                        .testTag("edit_profile_dob_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        nameError = res.getString(R.string.edit_profile_name_empty)
                    } else {
                        onSave(trimmed, profession.trim(), gender.trim(), dob.trim())
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ext.primaryAccent, contentColor = Color.White),
                modifier = Modifier.testTag("save_profile_button")
            ) {
                FittedSingleLineText(tr(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                FittedSingleLineText(tr(R.string.action_cancel), color = ext.secondaryText)
            }
        }
    )

    if (showDobPicker) {
        val pickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDobPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val utcIso = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply {
                                timeZone = java.util.TimeZone.getTimeZone("UTC")
                            }.format(java.util.Date(millis))
                            dob = utcIso
                        }
                        showDobPicker = false
                    }
                ) {
                    Text(tr(R.string.action_select), color = ext.primaryAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDobPicker = false }) {
                    Text(tr(R.string.action_cancel), color = ext.secondaryText)
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
