package com.example.assistant

import android.app.Notification
import android.app.RemoteInput
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.R
import com.example.data.repository.LedgerRepository
import com.example.ui.viewmodel.LedgerDashboardData
import com.example.ui.viewmodel.LedgerViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.LinkedHashMap
import java.util.Locale

/**
 * Listens for incoming WhatsApp Business ("com.whatsapp.w4b") and WhatsApp ("com.whatsapp")
 * notifications on the device, extracts the message even when the sender is saved as a contact name
 * or grouped in MessagingStyle, executes the ledger command automatically, and replies via RemoteInput.
 */
class WhatsAppNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        activeInstance = this
        scanCurrentActiveNotifications()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (activeInstance === this) {
            activeInstance = null
        }
    }

    fun scanCurrentActiveNotifications() {
        try {
            val currentList = activeNotifications ?: return
            for (sbn in currentList) {
                handleStatusBarNotification(sbn)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error scanning active notifications", e)
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn != null) {
            handleStatusBarNotification(sbn)
        }
    }

    private fun handleStatusBarNotification(sbn: StatusBarNotification) {
        val pkg = sbn.packageName?.lowercase(Locale.ROOT) ?: return
        if (!pkg.contains("whatsapp")) return

        val config = WhatsAppAssistantStorage.loadConfig(applicationContext)
        if (!config.autoProcessNotifications) return

        val notification = sbn.notification ?: return
        val extras = notification.extras ?: return

        val title = (
            extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
                ?: extras.getCharSequence(Notification.EXTRA_TITLE)
            )?.toString()?.trim().orEmpty()

        val messagingSender = extractMessagingStyleSender(extras)

        // Strictly verify that the notification comes from the authorized personal sender
        // (+525655236577 or saved contact "Josué Silva").
        if (!config.isAuthorizedSender(chatTitle = title, messageSender = messagingSender)) {
            return
        }

        // Extract all candidate message strings from MessagingStyle bundles, textLines, bigText, and text
        val candidateMessages = extractCandidateMessages(extras, title)
        if (candidateMessages.isEmpty()) return

        val uid = Firebase.auth.currentUser?.uid ?: return

        for (rawCandidate in candidateMessages) {
            val cleanedText = cleanWhatsAppMessageLine(rawCandidate, title, config)
            if (cleanedText.isBlank() || isSystemOrAssistantMessage(cleanedText)) continue

            val dedupKey = "$uid|${title.lowercase(Locale.ROOT)}|${cleanedText.lowercase(Locale.ROOT)}"
            val now = System.currentTimeMillis()
            synchronized(processedSignatures) {
                val previousTime = processedSignatures[dedupKey]
                if (previousTime != null && (now - previousTime) < 45_000L) {
                    continue
                }
                processedSignatures[dedupKey] = now
            }

            val timeLabel = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(now))
            WhatsAppAssistantStorage.saveLastNotificationStatus(
                applicationContext,
                "Último WhatsApp recibido ($timeLabel): \"$cleanedText\" de ${title.ifBlank { config.personalSenderContactName }}"
            )

            serviceScope.launch {
                try {
                    val dbId = applicationContext.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(dbId)
                    LedgerRepository.enableOfflinePersistenceSafely(db)
                    val repo = LedgerRepository(db)
                    val processor = WhatsAppCommandProcessor(repo, uid, applicationContext)

                    val txs = repo.observeTransactions(uid).first()
                    val posList = repo.observePointsOfSale(uid).first()
                    val prodList = repo.observeInvestmentProducts(uid).first()
                    val catList = repo.observeCategories(uid).first()
                    val rawPlans = repo.observePaymentPlans(uid).first()
                    val rawContribs = repo.observePaymentContributions(uid).first()
                    val planUiModels = LedgerViewModel.buildPaymentPlanUiModels(
                        plans = rawPlans,
                        contributions = rawContribs,
                        todayMillis = now
                    )
                    val activeListPlans = planUiModels.filter { !it.isMarkedAsPaid }
                    val planWeekGroups = LedgerViewModel.groupPaymentPlansByWeekNearestFirst(
                        plans = activeListPlans,
                        todayMillis = now
                    )
                    val snapshotData = LedgerDashboardData(
                        allTransactions = txs,
                        incomeTransactions = txs.filter { it.type == "INCOME" },
                        expenseTransactions = txs.filter { it.type == "EXPENSE" },
                        pointsOfSale = posList,
                        investmentProducts = prodList,
                        categories = catList,
                        paymentPlans = planUiModels,
                        paymentPlanWeekGroups = planWeekGroups,
                        completedPaymentPlans = planUiModels.filter { it.isMarkedAsPaid },
                        todayTotalSuggestedContribution = activeListPlans
                            .filter { !it.isCompleted && it.hasStartedCycle }
                            .sumOf { it.todayPromptAmount },
                        todayTotalContributed = planUiModels.sumOf { it.todayContributedAmount }
                    )

                    val result = processor.processIncomingMessage(
                        rawMessage = cleanedText,
                        dashboardData = snapshotData,
                        config = config,
                        nowMillis = now
                    )

                    // Persist in chat history and trigger live UI update
                    val senderLabel = if (title.isNotBlank()) {
                        "$title (${config.personalSenderPhoneNumber})"
                    } else {
                        "${config.personalSenderContactName} (${config.personalSenderPhoneNumber})"
                    }
                    val currentMessages = WhatsAppAssistantStorage.loadMessages(applicationContext, uid).toMutableList()
                    currentMessages.add(
                        AssistantChatMessage(
                            senderPhone = senderLabel,
                            isFromUser = true,
                            text = cleanedText,
                            timestampMillis = now
                        )
                    )
                    currentMessages.add(
                        AssistantChatMessage(
                            senderPhone = config.businessPhoneNumber,
                            isFromUser = false,
                            text = result.replyText,
                            timestampMillis = System.currentTimeMillis(),
                            actionBadges = result.actionBadges,
                            isError = result.isError
                        )
                    )
                    WhatsAppAssistantStorage.saveMessages(applicationContext, uid, currentMessages)

                    // Reply to WhatsApp notification via RemoteInput if available
                    if (!result.isError) {
                        sendWhatsAppNotificationReply(notification, result.replyText)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to process WhatsApp notification command", e)
                }
            }
        }
    }

    private fun extractMessagingStyleSender(extras: Bundle): String? {
        return try {
            val parcelables: Array<Parcelable>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelableArray(Notification.EXTRA_MESSAGES, Parcelable::class.java)
            } else {
                @Suppress("DEPRECATION")
                extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            }
            val latestBundle = parcelables?.lastOrNull() as? Bundle ?: return null
            val directSender = latestBundle.getCharSequence("sender")?.toString()?.trim()
            if (!directSender.isNullOrBlank()) {
                return directSender
            }
            val person: android.app.Person? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                latestBundle.getParcelable("sender_person", android.app.Person::class.java)
            } else {
                @Suppress("DEPRECATION")
                latestBundle.getParcelable("sender_person")
            }
            person?.name?.toString()?.trim()?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractCandidateMessages(extras: Bundle, title: String): List<String> {
        val results = mutableListOf<String>()

        // 1. MessagingStyle EXTRA_MESSAGES Parcelable array (most reliable for latest message in WhatsApp)
        try {
            val parcelables: Array<Parcelable>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelableArray(Notification.EXTRA_MESSAGES, Parcelable::class.java)
            } else {
                @Suppress("DEPRECATION")
                extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            }
            if (!parcelables.isNullOrEmpty()) {
                val latestBundle = parcelables.lastOrNull() as? Bundle
                val msgText = latestBundle?.getCharSequence("text")?.toString()?.trim().orEmpty()
                if (msgText.isNotBlank() && !isSummaryCounterLine(msgText)) {
                    results.add(msgText)
                    return results
                }
            }
        } catch (_: Exception) {
        }

        // 2. EXTRA_TEXT (if not a summary counter like "2 mensajes nuevos")
        val directText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (directText.isNotBlank() && !isSummaryCounterLine(directText)) {
            results.add(directText)
            return results
        }

        // 3. EXTRA_BIG_TEXT
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        if (bigText.isNotBlank()) {
            val lastLine = bigText.lines()
                .map { it.trim() }
                .lastOrNull { it.isNotBlank() && !isSummaryCounterLine(it) }
            if (!lastLine.isNullOrBlank()) {
                results.add(lastLine)
                return results
            }
        }

        // 4. EXTRA_TEXT_LINES (InboxStyle lines)
        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
        if (!textLines.isNullOrEmpty()) {
            val lastLine = textLines
                .mapNotNull { it?.toString()?.trim() }
                .lastOrNull { it.isNotBlank() && !isSummaryCounterLine(it) }
            if (!lastLine.isNullOrBlank()) {
                results.add(lastLine)
            }
        }

        return results
    }

    private fun cleanWhatsAppMessageLine(
        rawLine: String,
        title: String,
        config: WhatsAppConnectionConfig
    ): String {
        var line = rawLine.trim()
        // If WhatsApp InboxStyle prefixes the line with "ContactName: message", strip the prefix
        if (title.isNotBlank() && line.startsWith("$title:", ignoreCase = true)) {
            line = line.substringAfter(":").trim()
        } else if (line.contains(": ") && !line.startsWith("$")) {
            val beforeColon = line.substringBefore(": ").trim()
            if (config.isSingleIdentifierAuthorized(beforeColon)) {
                line = line.substringAfter(": ").trim()
            }
        }
        return line.trim()
    }

    private fun isSummaryCounterLine(text: String): Boolean {
        val lower = text.trim().lowercase(Locale.ROOT)
        return SUMMARY_COUNTER_REGEX.matches(lower) ||
            lower.contains("mensajes nuevos") ||
            lower.contains("nuevos mensajes") ||
            lower.contains("new messages") ||
            lower.contains("buscando mensajes") ||
            lower.contains("checking for new messages") ||
            lower.contains("whatsapp web")
    }

    private fun isSystemOrAssistantMessage(text: String): Boolean {
        if (isSummaryCounterLine(text)) return true
        val trimmed = text.trim()
        // Ignore the assistant's own replies
        if (trimmed.startsWith("✅") ||
            trimmed.startsWith("🗑️") ||
            trimmed.startsWith("🤖") ||
            trimmed.startsWith("⚠️") ||
            trimmed.startsWith("📊") ||
            trimmed.contains("Asistente Virtual WhatsApp Business")
        ) {
            return true
        }
        return false
    }

    private fun sendWhatsAppNotificationReply(notification: Notification?, replyText: String) {
        val actions = notification?.actions ?: return
        for (action in actions) {
            val remoteInputs = action.remoteInputs ?: continue
            if (remoteInputs.isNotEmpty() && action.actionIntent != null) {
                try {
                    val intent = Intent()
                    val bundle = Bundle()
                    for (remoteInput in remoteInputs) {
                        bundle.putCharSequence(remoteInput.resultKey, replyText)
                    }
                    RemoteInput.addResultsToIntent(remoteInputs, intent, bundle)
                    action.actionIntent.send(applicationContext, 0, intent)
                    return
                } catch (e: Exception) {
                    Log.w(TAG, "Could not send RemoteInput reply to WhatsApp", e)
                }
            }
        }
    }

    override fun onDestroy() {
        if (activeInstance === this) {
            activeInstance = null
        }
        super.onDestroy()
        serviceScope.cancel()
    }

    companion object {
        private const val TAG = "WANotificationService"
        private val SUMMARY_COUNTER_REGEX = Regex("""^\d+\s+(mensajes?|chats?|nuevos?).*""")

        @Volatile
        private var activeInstance: WhatsAppNotificationListenerService? = null

        private val processedSignatures: MutableMap<String, Long> = Collections.synchronizedMap(
            object : LinkedHashMap<String, Long>(64, 0.75f, true) {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean {
                    return size > 80
                }
            }
        )

        fun triggerActiveNotificationsScan(): Boolean {
            val instance = activeInstance ?: return false
            instance.scanCurrentActiveNotifications()
            return true
        }
    }
}
