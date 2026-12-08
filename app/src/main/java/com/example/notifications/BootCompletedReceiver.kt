package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.getInstance(context)
                val now = System.currentTimeMillis()
                val futureTasks = db.taskDao().getFutureReminderTasks(now)
                for (task in futureTasks) {
                    val settings = db.userSettingsDao().getSettings(task.userId)
                    if (settings?.notificationsEnabled != false) {
                        ReminderScheduler.scheduleTaskReminder(context, task, notificationsEnabled = true)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
