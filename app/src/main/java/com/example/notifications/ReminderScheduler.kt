package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.R
import com.example.data.local.TaskEntity
import com.example.data.model.TaskStatus
import com.example.i18n.localizedString

object ReminderScheduler {
    const val CHANNEL_ID = "daily_task_reminders"
    const val CHANNEL_NAME = "Task Reminders"

    const val ACTION_FIRE_REMINDER = "com.example.action.FIRE_REMINDER"
    const val ACTION_COMPLETE_TASK = "com.example.action.COMPLETE_TASK"
    const val ACTION_SNOOZE_TASK = "com.example.action.SNOOZE_TASK"

    const val EXTRA_TASK_ID = "extra_task_id"
    const val EXTRA_TASK_TITLE = "extra_task_title"
    const val EXTRA_TASK_DESC = "extra_task_desc"
    const val EXTRA_USER_ID = "extra_user_id"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.localizedString(R.string.notif_channel_reminders),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.localizedString(R.string.settings_notif_enabled_desc)
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun scheduleTaskReminder(context: Context, task: TaskEntity, notificationsEnabled: Boolean = true) {
        val triggerAt = task.reminderAtMillis
        if (!notificationsEnabled || triggerAt == null || triggerAt <= System.currentTimeMillis() || task.status == TaskStatus.COMPLETED.name) {
            cancelTaskReminder(context, task.id)
            return
        }

        ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_FIRE_REMINDER
            putExtra(EXTRA_TASK_ID, task.id)
            putExtra(EXTRA_TASK_TITLE, task.title)
            putExtra(EXTRA_TASK_DESC, task.description)
            putExtra(EXTRA_USER_ID, task.userId)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            task.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        } catch (e: SecurityException) {
            Log.w("ReminderScheduler", "Exact alarm permission unavailable, falling back: ${e.message}")
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        } catch (e: Exception) {
            Log.e("ReminderScheduler", "Failed to schedule reminder for ${task.id}", e)
        }
    }

    fun cancelTaskReminder(context: Context, taskId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_FIRE_REMINDER
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            taskId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(taskId.hashCode())
    }

    const val UPDATE_CHANNEL_ID = "taskbuddy_app_updates"
    const val UPDATE_CHANNEL_NAME = "App Updates"
    private const val UPDATE_NOTIFICATION_ID = 94021

    fun ensureUpdateChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(UPDATE_CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    UPDATE_CHANNEL_ID,
                    context.localizedString(R.string.notif_channel_updates),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = context.localizedString(R.string.notif_channel_updates)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun showAppUpdateNotification(context: Context, update: com.example.data.model.AppUpdateInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureUpdateChannel(context)

        val openAppIntent = Intent(context, com.example.MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            context,
            UPDATE_NOTIFICATION_ID,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val targetUrl = update.downloadUrl.trim().ifBlank {
            "https://play.google.com/store/apps/details?id=${context.packageName}"
        }
        val updateIntent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(targetUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val updatePending = PendingIntent.getActivity(
            context,
            UPDATE_NOTIFICATION_ID + 1,
            updateIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = androidx.core.app.NotificationCompat.Builder(context, UPDATE_CHANNEL_ID)
            .setSmallIcon(com.example.R.mipmap.ic_launcher_round)
            .setContentTitle(context.localizedString(R.string.notif_update_title, update.latestVersionName))
            .setContentText(update.releaseNotes)
            .setStyle(androidx.core.app.NotificationCompat.BigTextStyle().bigText(update.releaseNotes))
            .setPriority(androidx.core.app.NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .addAction(0, context.localizedString(R.string.update_now_btn), updatePending)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(UPDATE_NOTIFICATION_ID, notification)
    }
}
