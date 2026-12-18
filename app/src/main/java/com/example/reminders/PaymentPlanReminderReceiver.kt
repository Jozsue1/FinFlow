package com.example.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.ui.components.ProductionFireTimerManager

class PaymentPlanReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null) return
        val action = intent.action
        Log.d(TAG, "PaymentPlanReminderReceiver received action: $action")

        when (action) {
            PaymentPlanReminderManager.ACTION_PAYMENT_PLAN_REMINDER -> {
                val planId = intent.getStringExtra(PaymentPlanReminderManager.EXTRA_PLAN_ID) ?: return
                val planLabel = intent.getStringExtra(PaymentPlanReminderManager.EXTRA_PLAN_NAME) ?: "Plan de Pago"
                val remainingAmount = intent.getDoubleExtra(PaymentPlanReminderManager.EXTRA_REMAINING_AMOUNT, 0.0)
                val dueDateMillis = intent.getLongExtra(PaymentPlanReminderManager.EXTRA_DUE_DATE_MILLIS, 0L)

                PaymentPlanReminderManager.showReminderNotification(
                    context = context,
                    planId = planId,
                    planLabel = planLabel,
                    remainingAmount = remainingAmount,
                    dueDateMillis = dueDateMillis
                )
            }
            ProductionFireTimerManager.ACTION_PRODUCTION_TIMER_ALERT -> {
                val alertType = intent.getStringExtra(ProductionFireTimerManager.EXTRA_TIMER_ALERT_TYPE) ?: return
                val targetMinutes = intent.getIntExtra(ProductionFireTimerManager.EXTRA_TIMER_TARGET_MINUTES, 15)
                val sessionId = intent.getLongExtra(ProductionFireTimerManager.EXTRA_TIMER_SESSION_ID, 0L)
                ProductionFireTimerManager.handleSystemAlarmBroadcast(
                    context = context.applicationContext,
                    alertType = alertType,
                    targetMinutes = targetMinutes,
                    sessionId = sessionId
                )
            }
            Intent.ACTION_BOOT_COMPLETED -> {
                Log.d(TAG, "Device reboot completed; reminders will re-sync upon app launch")
            }
        }
    }

    companion object {
        private const val TAG = "PlanReminderReceiver"
    }
}
