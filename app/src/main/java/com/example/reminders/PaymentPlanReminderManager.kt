package com.example.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.ui.viewmodel.PaymentPlanUiModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PaymentPlanReminderManager {

    const val TAG = "PlanReminderMgr"
    const val CHANNEL_ID = "payment_plan_reminders_channel"
    const val ACTION_PAYMENT_PLAN_REMINDER = "com.example.ACTION_PAYMENT_PLAN_REMINDER"

    const val EXTRA_PLAN_ID = "extra_plan_id"
    const val EXTRA_PLAN_NAME = "extra_plan_name"
    const val EXTRA_REMAINING_AMOUNT = "extra_remaining_amount"
    const val EXTRA_DUE_DATE_MILLIS = "extra_due_date_millis"

    private const val PREFS_NAME = "payment_plan_reminders_prefs"
    private const val KEY_LAST_NOTIFIED_PREFIX = "notified_plan_"
    private const val KEY_REMINDERS_ENABLED = "reminders_enabled"
    private const val KEY_REMINDER_LEAD_HOURS = "reminder_lead_hours"
    const val DEFAULT_REMINDER_LEAD_HOURS = 24
    val PRESET_REMINDER_HOURS = listOf(6, 12, 24, 48, 72)

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun isRemindersEnabled(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_REMINDERS_ENABLED, true)
    }

    fun setRemindersEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_REMINDERS_ENABLED, enabled).apply()
        lastSyncedFingerprint = 0
    }

    fun getReminderLeadHours(context: Context): Int {
        return getPrefs(context)
            .getInt(KEY_REMINDER_LEAD_HOURS, DEFAULT_REMINDER_LEAD_HOURS)
            .coerceIn(1, 168)
    }

    fun setReminderLeadHours(context: Context, hours: Int) {
        val clamped = hours.coerceIn(1, 168)
        getPrefs(context).edit().putInt(KEY_REMINDER_LEAD_HOURS, clamped).apply()
        lastSyncedFingerprint = 0
    }

    fun calculateReminderTriggerMillis(dueDateMillis: Long, leadHours: Int = DEFAULT_REMINDER_LEAD_HOURS): Long {
        val safeHours = leadHours.coerceIn(1, 168)
        return dueDateMillis - (safeHours * 3_600_000L)
    }

    fun formatLeadTimeLabel(hours: Int): String {
        val safeHours = hours.coerceIn(1, 168)
        return when (safeHours) {
            24 -> "24 horas (1 día) antes"
            48 -> "48 horas (2 días) antes"
            72 -> "72 horas (3 días) antes"
            1 -> "1 hora antes"
            else -> "$safeHours horas antes"
        }
    }

    /**
     * Creates the notification channel for payment plan deadline reminders.
     */
    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Recordatorios de Planes de Pago"
            val descriptionText = "Notificaciones automáticas antes del vencimiento de un plan de pago pendiente."
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 250, 150, 250)
                setShowBadge(true)
            }
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            notificationManager?.createNotificationChannel(channel)
        }
    }

    private var lastSyncedFingerprint: Int = 0

    /**
     * Schedules or refreshes reminders for all active, uncompleted payment plans on IO dispatcher.
     * Cancels alarms for completed or paid plans, or all plans when reminders are disabled.
     */
    suspend fun syncAllActivePlanReminders(context: Context, plans: List<PaymentPlanUiModel>) = withContext(Dispatchers.IO) {
        val enabled = isRemindersEnabled(context)
        val leadHours = getReminderLeadHours(context)
        val leadWindowMillis = leadHours * 3_600_000L

        val currentFingerprint = buildString {
            append(enabled).append('_').append(leadHours).append('_')
            plans.forEach {
                append("${it.plan.id}_${it.plan.dueDateMillis}_${it.remainingAmount}_${it.isCompleted}_${it.isMarkedAsPaid};")
            }
        }.hashCode()

        if (currentFingerprint == lastSyncedFingerprint && lastSyncedFingerprint != 0) return@withContext
        lastSyncedFingerprint = currentFingerprint

        if (!enabled) {
            for (planUi in plans) {
                val planId = planUi.plan.id
                if (planId.isNotBlank()) {
                    cancelPlanReminder(context, planId)
                }
            }
            return@withContext
        }

        ensureNotificationChannel(context)
        val now = System.currentTimeMillis()

        for (planUi in plans) {
            val plan = planUi.plan
            if (plan.id.isBlank()) continue

            // If the plan is completed or marked as paid, cancel reminder
            if (planUi.isCompleted || planUi.isMarkedAsPaid || planUi.remainingAmount <= 0.01) {
                cancelPlanReminder(context, plan.id)
                continue
            }

            val dueDateMillis = plan.dueDateMillis
            if (dueDateMillis <= 0L) continue

            val reminderTriggerMillis = calculateReminderTriggerMillis(dueDateMillis, leadHours)

            when {
                // Scenario 1: The reminder time is still in the future -> Schedule Alarm
                reminderTriggerMillis > now -> {
                    scheduleAlarm(
                        context = context,
                        planId = plan.id,
                        planLabel = plan.displayLabel.ifBlank { plan.name },
                        remainingAmount = planUi.remainingAmount,
                        dueDateMillis = dueDateMillis,
                        triggerAtMillis = reminderTriggerMillis
                    )
                }
                // Scenario 2: Within lead time window right now and not yet expired -> notify if not notified today
                dueDateMillis > now && (dueDateMillis - now) <= leadWindowMillis -> {
                    val prefs = getPrefs(context)
                    val lastNotified = prefs.getLong("$KEY_LAST_NOTIFIED_PREFIX${plan.id}", 0L)
                    val dayStart = (now / 86_400_000L) * 86_400_000L
                    if (lastNotified < dayStart) {
                        showReminderNotification(
                            context = context,
                            planId = plan.id,
                            planLabel = plan.displayLabel.ifBlank { plan.name },
                            remainingAmount = planUi.remainingAmount,
                            dueDateMillis = dueDateMillis
                        )
                        prefs.edit().putLong("$KEY_LAST_NOTIFIED_PREFIX${plan.id}", now).apply()
                    }
                }
                // Scenario 3: Already past due date
                else -> {
                    cancelPlanReminder(context, plan.id)
                }
            }
        }
    }

    private fun scheduleAlarm(
        context: Context,
        planId: String,
        planLabel: String,
        remainingAmount: Double,
        dueDateMillis: Long,
        triggerAtMillis: Long
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, PaymentPlanReminderReceiver::class.java).apply {
            action = ACTION_PAYMENT_PLAN_REMINDER
            putExtra(EXTRA_PLAN_ID, planId)
            putExtra(EXTRA_PLAN_NAME, planLabel)
            putExtra(EXTRA_REMAINING_AMOUNT, remainingAmount)
            putExtra(EXTRA_DUE_DATE_MILLIS, dueDateMillis)
        }

        val requestCode = planId.hashCode()
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
            Log.d(TAG, "Scheduled reminder for '$planLabel' at $triggerAtMillis")
        } catch (e: SecurityException) {
            Log.w(TAG, "Could not schedule exact alarm for '$planLabel', falling back to inexact", e)
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    fun cancelPlanReminder(context: Context, planId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, PaymentPlanReminderReceiver::class.java).apply {
            action = ACTION_PAYMENT_PLAN_REMINDER
        }
        val requestCode = planId.hashCode()
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
            Log.d(TAG, "Cancelled reminder alarm for plan ID: $planId")
        }
    }

    /**
     * Builds and displays the local notification alerting the user that a payment plan is due soon.
     */
    fun showReminderNotification(
        context: Context,
        planId: String,
        planLabel: String,
        remainingAmount: Double,
        dueDateMillis: Long
    ) {
        ensureNotificationChannel(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("OPEN_TAB", "PAYMENT_PLAN")
            putExtra("SELECTED_PLAN_ID", planId)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            planId.hashCode(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val leadHours = getReminderLeadHours(context)
        val formattedAmount = formatCurrency(remainingAmount)
        val formattedDueDate = formatDueDate(dueDateMillis)

        val title = "⚠️ Vence en ${leadHours}h: $planLabel"
        val message = "Faltan $formattedAmount por liquidar. Fecha límite: $formattedDueDate."

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$message Recuerda realizar tu abono para mantener tus cuentas al corriente y evitar retrasos."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            val notificationManager = NotificationManagerCompat.from(context)
            val notificationId = planId.hashCode()
            notificationManager.notify(notificationId, notification)
            Log.d(TAG, "Posted reminder notification for plan '$planLabel' ($notificationId)")
        } catch (e: SecurityException) {
            Log.w(TAG, "Notification permission missing or denied", e)
        }
    }

    /**
     * Fires a simulated test reminder immediately so the user can verify the notification appearance and behavior.
     */
    fun triggerTestReminder(context: Context) {
        val leadHours = getReminderLeadHours(context)
        showReminderNotification(
            context = context,
            planId = "test_reminder_${System.currentTimeMillis()}",
            planLabel = "Pitarra Jaco #7 [ 1 / 2 ] (Prueba)",
            remainingAmount = 660.0,
            dueDateMillis = System.currentTimeMillis() + (leadHours * 3_600_000L)
        )
    }

    private fun formatCurrency(amount: Double): String {
        val format = NumberFormat.getCurrencyInstance(Locale("es", "MX"))
        return format.format(amount)
    }

    private fun formatDueDate(millis: Long): String {
        if (millis <= 0L) return "Próximamente"
        val sdf = SimpleDateFormat("EEEE d 'de' MMMM", Locale("es", "MX"))
        return sdf.format(Date(millis)).replaceFirstChar { it.uppercase() }
    }
}
