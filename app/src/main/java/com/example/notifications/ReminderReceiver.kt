package com.example.notifications

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.SyncQueueEntity
import com.example.data.model.EntityType
import com.example.data.model.SyncStatus
import com.example.data.model.TaskStatus
import com.example.i18n.localizedString
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getStringExtra(ReminderScheduler.EXTRA_TASK_ID) ?: return
        val action = intent.action ?: ReminderScheduler.ACTION_FIRE_REMINDER
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.getInstance(context)
                val taskDao = db.taskDao()
                val queueDao = db.syncQueueDao()

                when (action) {
                    ReminderScheduler.ACTION_COMPLETE_TASK -> {
                        val task = taskDao.getTaskById(taskId)
                        if (task != null) {
                            val now = System.currentTimeMillis()
                            val updated = task.copy(
                                status = TaskStatus.COMPLETED.name,
                                completedAtMillis = now,
                                reminderAtMillis = null,
                                version = task.version + 1,
                                updatedAtMillis = now,
                                syncStatus = if (task.syncStatus == SyncStatus.PENDING_CREATE.name) {
                                    SyncStatus.PENDING_CREATE.name
                                } else {
                                    SyncStatus.PENDING_UPDATE.name
                                }
                            )
                            taskDao.upsert(updated)
                            queueDao.enqueue(
                                SyncQueueEntity(
                                    key = "${EntityType.TASK.name}_${task.id}",
                                    userId = task.userId,
                                    entityType = EntityType.TASK.name,
                                    entityId = task.id,
                                    operation = if (updated.syncStatus == SyncStatus.PENDING_CREATE.name) "CREATE" else "UPDATE"
                                )
                            )
                        }
                        ReminderScheduler.cancelTaskReminder(context, taskId)
                    }

                    ReminderScheduler.ACTION_SNOOZE_TASK -> {
                        val task = taskDao.getTaskById(taskId)
                        if (task != null) {
                            val snoozeAt = System.currentTimeMillis() + 15 * 60_000L
                            val updated = task.copy(
                                reminderAtMillis = snoozeAt,
                                version = task.version + 1,
                                updatedAtMillis = System.currentTimeMillis(),
                                syncStatus = if (task.syncStatus == SyncStatus.PENDING_CREATE.name) {
                                    SyncStatus.PENDING_CREATE.name
                                } else {
                                    SyncStatus.PENDING_UPDATE.name
                                }
                            )
                            taskDao.upsert(updated)
                            queueDao.enqueue(
                                SyncQueueEntity(
                                    key = "${EntityType.TASK.name}_${task.id}",
                                    userId = task.userId,
                                    entityType = EntityType.TASK.name,
                                    entityId = task.id,
                                    operation = if (updated.syncStatus == SyncStatus.PENDING_CREATE.name) "CREATE" else "UPDATE"
                                )
                            )
                            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                            nm.cancel(taskId.hashCode())
                            ReminderScheduler.scheduleTaskReminder(context, updated, notificationsEnabled = true)
                        }
                    }

                    else -> {
                        val task = taskDao.getTaskById(taskId)
                        if (task != null && task.status != TaskStatus.COMPLETED.name && task.syncStatus != SyncStatus.PENDING_DELETE.name) {
                            val settings = db.userSettingsDao().getSettings(task.userId)
                            if (settings?.notificationsEnabled != false) {
                                showNotification(context, task.id, task.title, task.description)
                            }
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun showNotification(context: Context, taskId: String, title: String, description: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ReminderScheduler.ensureChannel(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ReminderScheduler.EXTRA_TASK_ID, taskId)
        }
        val contentPending = PendingIntent.getActivity(
            context,
            taskId.hashCode(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val completeIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderScheduler.ACTION_COMPLETE_TASK
            putExtra(ReminderScheduler.EXTRA_TASK_ID, taskId)
        }
        val completePending = PendingIntent.getBroadcast(
            context,
            (taskId + "_complete").hashCode(),
            completeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderScheduler.ACTION_SNOOZE_TASK
            putExtra(ReminderScheduler.EXTRA_TASK_ID, taskId)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            (taskId + "_snooze").hashCode(),
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title.ifBlank { context.localizedString(R.string.notif_task_reminder_default_title) })
            .setContentText(description.ifBlank { context.localizedString(R.string.notif_task_reminder_default_body) })
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .addAction(0, context.localizedString(R.string.notif_action_complete), completePending)
            .addAction(0, context.localizedString(R.string.notif_action_snooze), snoozePending)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(taskId.hashCode(), notification)
    }
}
