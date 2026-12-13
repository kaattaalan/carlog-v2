package com.carlog.garage.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.carlog.garage.domain.analytics.EvaluatedMaintenance
import com.carlog.garage.domain.analytics.ReminderUrgency
import com.example.R

object MaintenanceReminderNotifier {

    private const val CHANNEL_ID = "carlog_maintenance_reminders"
    private const val CHANNEL_NAME = "Vehicle Maintenance Reminders"
    private const val SUMMARY_NOTIFICATION_ID = 4102

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Alerts for overdue and upcoming periodic vehicle maintenance."
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun notifyIfNeeded(
        context: Context,
        vehicleName: String,
        evaluatedTasks: List<EvaluatedMaintenance>
    ) {
        val urgent = evaluatedTasks.filter {
            it.urgency == ReminderUrgency.OVERDUE || it.urgency == ReminderUrgency.DUE_SOON
        }
        if (urgent.isEmpty()) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(context)

        val overdueCount = urgent.count { it.urgency == ReminderUrgency.OVERDUE }
        val title = if (overdueCount > 0) {
            "$vehicleName: $overdueCount maintenance item${if (overdueCount == 1) "" else "s"} overdue"
        } else {
            "$vehicleName: Upcoming maintenance reminder"
        }

        val body = urgent.take(3).joinToString(" • ") {
            "${it.schedule.title} (${it.statusLabel})"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(SUMMARY_NOTIFICATION_ID, notification)
        }
    }
}
