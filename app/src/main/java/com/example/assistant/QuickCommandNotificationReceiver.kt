package com.example.assistant

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.RemoteInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Receives direct inline text replies submitted from the Quick-Command notification in
 * Android's notification shade and executes them using the WhatsApp Assistant rule engine.
 */
class QuickCommandNotificationReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null) return
        val appContext = context.applicationContext

        when (intent.action) {
            QuickCommandNotificationManager.ACTION_SUBMIT_COMMAND -> {
                val resultsBundle = RemoteInput.getResultsFromIntent(intent)
                val typedCommand = resultsBundle
                    ?.getCharSequence(QuickCommandNotificationManager.KEY_TEXT_REPLY)
                    ?.toString()
                    ?.trim()
                    .orEmpty()

                if (typedCommand.isBlank()) {
                    QuickCommandNotificationManager.showReadyNotification(appContext)
                    return
                }

                val pendingResult = goAsync()
                receiverScope.launch {
                    try {
                        QuickCommandNotificationManager.handleIncomingNotificationCommand(
                            context = appContext,
                            rawCommandText = typedCommand
                        )
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed handling quick command reply", e)
                        QuickCommandNotificationManager.showReadyNotification(appContext)
                    } finally {
                        try {
                            pendingResult.finish()
                        } catch (_: Exception) {
                        }
                    }
                }
            }

            QuickCommandNotificationManager.ACTION_CLEAR_PREVIEW -> {
                QuickCommandNotificationManager.clearHistoryPreview(appContext)
            }

            Intent.ACTION_BOOT_COMPLETED -> {
                QuickCommandNotificationManager.syncNotificationWithPreference(appContext)
            }
        }
    }

    companion object {
        private const val TAG = "QuickCmdNotifReceiver"
        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
