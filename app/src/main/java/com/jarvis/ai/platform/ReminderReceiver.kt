package com.jarvis.ai.platform

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.jarvis.ai.MainActivity
import com.jarvis.ai.R

/** Shows the reminder notification at the chosen time. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val text = intent.getStringExtra(EXTRA_TEXT) ?: "Reminder from JARVIS"
        Notifications.ensureReminderChannel(context)

        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, Notifications.REMINDER_CHANNEL)
            .setSmallIcon(R.drawable.ic_mic)
            .setContentTitle("JARVIS reminder")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify((System.currentTimeMillis() % 100000).toInt(), notification)
        } catch (_: SecurityException) {
            // Notification permission was not granted. Nothing else to do here.
        }
    }

    companion object {
        const val EXTRA_TEXT = "text"
        const val CHANNEL = "jarvis_reminder"
    }
}

/** Notification channels used by the app. */
object Notifications {
    const val REMINDER_CHANNEL = "jarvis_reminder"
    const val WAKE_CHANNEL = "jarvis_wake"

    fun ensureReminderChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                REMINDER_CHANNEL,
                "Reminders",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply { description = "Reminders set through JARVIS" }
            manager.createNotificationChannel(channel)
        }
    }

    fun ensureWakeChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                WAKE_CHANNEL,
                "Wake word listener",
                NotificationManager.IMPORTANCE_LOW,
            ).apply { description = "Shown while JARVIS listens for \"Hey Jarvis\"" }
            manager.createNotificationChannel(channel)
        }
    }
}
