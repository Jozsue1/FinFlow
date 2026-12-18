package com.example.assistant

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.SearchManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.support.v4.media.MediaBrowserCompat
import android.support.v4.media.MediaDescriptionCompat
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.media.MediaBrowserServiceCompat
import com.example.R
import com.example.data.model.PaymentStatus
import com.example.ui.components.AppOperationalPreferences
import com.example.ui.components.ParsedVoiceExpense
import com.example.ui.components.VoiceExpenseParser
import com.example.ui.components.roundQuantity2Decimals
import com.example.ui.viewmodel.LedgerViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Android Auto MediaBrowserService integration for FinFlow.
 *
 * Supports single and multi-expense voice dictation (e.g. "300 de prensado 4.5 de leche y 2 kg de manteca"):
 * 1. Direct Google Assistant voice commands (fastest & uses the car's native mic):
 *    - "Hey Google, pon 300 de prensado 4.5 de leche y 2 kg de manteca en FinFlow"
 *    - "Hey Google, pon pagué 300 de gasolina en FinFlow"
 *    Routed directly into onPlayFromSearch / onSearch and saved atomically in Firestore with TTS confirmation.
 * 2. Dedicated Microphone button on the Android Auto card (no Play button displayed):
 *    Omits ACTION_PLAY / ACTION_PAUSE / ACTION_PLAY_PAUSE / ACTION_STOP from PlaybackStateCompat
 *    and exposes only the Microphone custom action so the car card shows only the mic button.
 */
class FinFlowAutoMediaService : MediaBrowserServiceCompat() {

    companion object {
        private const val ROOT_ID = "finflow_auto_root"
        private const val SUGGESTED_ROOT_ID = "finflow_auto_suggested"

        private const val MEDIA_ID_DICTATE_NOW = "finflow_action_dictate_now"
        private const val MEDIA_ID_SAVE_PENDING = "finflow_action_save_pending"
        private const val MEDIA_ID_VOICE_TIP = "finflow_info_hey_google_tip"
        private const val MEDIA_ID_OPEN_PHONE = "finflow_action_open_phone"
        private const val MEDIA_ID_LAST_STATUS = "finflow_info_last_status"

        private const val CUSTOM_ACTION_SAVE_NOW = "com.example.auto.ACTION_SAVE_NOW"
        private const val CUSTOM_ACTION_DICTATE_VOICE = "com.example.auto.ACTION_DICTATE_VOICE"

        private const val CONTENT_STYLE_SUPPORTED = "android.media.browse.CONTENT_STYLE_SUPPORTED"
        private const val CONTENT_STYLE_PLAYABLE_HINT = "android.media.browse.CONTENT_STYLE_PLAYABLE_HINT"
        private const val CONTENT_STYLE_BROWSABLE_HINT = "android.media.browse.CONTENT_STYLE_BROWSABLE_HINT"
        private const val SEARCH_SUPPORTED = "android.media.browse.SEARCH_SUPPORTED"
        private const val CONTENT_STYLE_LIST_ITEM_HINT_VALUE = 1

        private const val AUTO_VOICE_CHANNEL_ID = "finflow_auto_voice_channel"
        private const val AUTO_VOICE_NOTIFICATION_ID = 7842
    }

    private enum class AutoVoicePhase {
        IDLE,
        LISTENING,
        PROCESSING,
        REVIEWING,
        SAVING,
        SAVED,
        ERROR
    }

    private lateinit var mediaSession: MediaSessionCompat
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var catalogSnapshot = VoiceExpenseCatalogSnapshot()
    private var catalogLoaded = false

    private var speechRecognizer: SpeechRecognizer? = null
    private var ttsEngine: TextToSpeech? = null
    private var ttsReady = false

    private var audioManager: AudioManager? = null
    private var ttsAudioFocusRequest: AudioFocusRequest? = null

    private var autoSaveJob: Job? = null
    private var startListeningJob: Job? = null
    private var foregroundActive = false
    private var listeningStartedAtMillis = 0L
    private var isCommittingSave = false

    private var currentPhase: AutoVoicePhase = AutoVoicePhase.IDLE
    private var liveStatusTitle: String = "FinFlow • Dictado por Voz"
    private var liveStatusSubtitle: String = "Toca el micrófono o di \"Hey Google, pon 300 de prensado en FinFlow\""
    private var pendingParsedExpenses: List<ParsedVoiceExpense> = emptyList()
    private var lastSavedSummary: String = ""

    override fun onCreate() {
        super.onCreate()
        AppOperationalPreferences.ensureLoaded(applicationContext)
        audioManager = getSystemService(AudioManager::class.java)
        ensureNotificationChannel()

        val sessionIntent = VoiceExpenseLauncherHelper.createLaunchIntent(
            context = applicationContext,
            fromCarMode = true
        )
        val sessionPendingIntent = PendingIntent.getActivity(
            this,
            7842,
            sessionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSessionCompat(this, "FinFlowAutoVoiceSession").apply {
            @Suppress("DEPRECATION")
            setFlags(
                MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS or
                    MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS
            )
            setSessionActivity(sessionPendingIntent)
            setCallback(sessionCallback)
            isActive = true
        }
        sessionToken = mediaSession.sessionToken

        initTextToSpeech()
        updateCarSessionUi(
            playbackState = PlaybackStateCompat.STATE_PAUSED,
            title = liveStatusTitle,
            subtitle = liveStatusSubtitle
        )

        serviceScope.launch {
            catalogSnapshot = VoiceExpenseLauncherHelper.loadCatalogSnapshot(applicationContext)
            catalogLoaded = true
        }
    }

    override fun onDestroy() {
        cancelPendingJobs()
        destroySpeechRecognizer()
        abandonTtsAudioFocus()
        stopForegroundSilently()
        runCatching {
            ttsEngine?.stop()
            ttsEngine?.shutdown()
        }
        ttsEngine = null
        runCatching {
            mediaSession.isActive = false
            mediaSession.release()
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onGetRoot(
        clientPackageName: String,
        clientUid: Int,
        rootHints: Bundle?
    ): BrowserRoot {
        val isSuggestedOrRecent = rootHints?.getBoolean(BrowserRoot.EXTRA_SUGGESTED, false) == true ||
            rootHints?.getBoolean(BrowserRoot.EXTRA_RECENT, false) == true

        val extras = Bundle().apply {
            putBoolean(CONTENT_STYLE_SUPPORTED, true)
            putBoolean(SEARCH_SUPPORTED, true)
            putInt(CONTENT_STYLE_PLAYABLE_HINT, CONTENT_STYLE_LIST_ITEM_HINT_VALUE)
            putInt(CONTENT_STYLE_BROWSABLE_HINT, CONTENT_STYLE_LIST_ITEM_HINT_VALUE)
        }

        return BrowserRoot(if (isSuggestedOrRecent) SUGGESTED_ROOT_ID else ROOT_ID, extras)
    }

    override fun onLoadChildren(
        parentId: String,
        result: Result<MutableList<MediaBrowserCompat.MediaItem>>
    ) {
        if (parentId == SUGGESTED_ROOT_ID) {
            result.sendResult(mutableListOf(buildDictateNowItem()))
            return
        }

        val items = mutableListOf<MediaBrowserCompat.MediaItem>()
        items.add(buildDictateNowItem())

        if (currentPhase == AutoVoicePhase.REVIEWING && pendingParsedExpenses.isNotEmpty()) {
            val total = roundQuantity2Decimals(pendingParsedExpenses.sumOf { it.amount })
            val saveTitle = if (pendingParsedExpenses.size == 1) {
                val item = pendingParsedExpenses.first()
                "Guardar ahora: ${item.reason} ($${LedgerViewModel.formatAmount(item.amount)})"
            } else {
                "Guardar ${pendingParsedExpenses.size} gastos ($${LedgerViewModel.formatAmount(total)})"
            }
            val saveSub = if (pendingParsedExpenses.size == 1) {
                val item = pendingParsedExpenses.first()
                val statusLabel = if (item.paymentStatus == PaymentStatus.PENDING) "Pendiente" else "Pagado"
                "${item.category} • $statusLabel" +
                    if (item.calculationSummary.isNotBlank()) " • ${item.calculationSummary}" else ""
            } else {
                pendingParsedExpenses.joinToString(" • ") { "${it.reason} ($${LedgerViewModel.formatAmount(it.amount)})" }
            }
            items.add(
                buildPlayableItem(
                    mediaId = MEDIA_ID_SAVE_PENDING,
                    title = saveTitle,
                    subtitle = saveSub
                )
            )
        }

        if (lastSavedSummary.isNotBlank()) {
            items.add(
                buildPlayableItem(
                    mediaId = MEDIA_ID_LAST_STATUS,
                    title = "Guardado: $lastSavedSummary",
                    subtitle = "Toca para dictar otro gasto"
                )
            )
        }

        items.add(
            buildPlayableItem(
                mediaId = MEDIA_ID_VOICE_TIP,
                title = "Comando rápido con Hey Google",
                subtitle = "Usa \"pon\" (no \"anota\"): \"Hey Google, pon 300 de prensado y 4.5 de leche en FinFlow\""
            )
        )

        items.add(
            buildPlayableItem(
                mediaId = MEDIA_ID_OPEN_PHONE,
                title = "Abrir pantalla de voz en teléfono",
                subtitle = "Abre Gasto por Voz directamente en el celular"
            )
        )

        result.sendResult(items)
    }

    override fun onSearch(
        query: String,
        extras: Bundle?,
        result: Result<MutableList<MediaBrowserCompat.MediaItem>>
    ) {
        val combined = extractAssistantVoiceQuery(query, extras)
        AppOperationalPreferences.recordVoiceAssistantTrace(
            applicationContext,
            "Auto onSearch",
            if (combined.isBlank()) "Consulta vacía" else "\"$combined\""
        )
        if (combined.isNotBlank()) {
            handleDirectAssistantCommand(combined)
        }
        result.sendResult(mutableListOf(buildDictateNowItem()))
    }

    private val sessionCallback = object : MediaSessionCompat.Callback() {
        override fun onPlay() {
            // Kept as silent fallback if a steering-wheel media button triggers onPlay
            if (currentPhase == AutoVoicePhase.REVIEWING && pendingParsedExpenses.isNotEmpty()) {
                executeSaveBatch(pendingParsedExpenses)
            } else {
                toggleOrStartMicrophone()
            }
        }

        override fun onPause() {
            if (currentPhase == AutoVoicePhase.LISTENING) {
                val elapsed = System.currentTimeMillis() - listeningStartedAtMillis
                if (elapsed > 1500L) {
                    runCatching { speechRecognizer?.stopListening() }
                }
            } else if (currentPhase == AutoVoicePhase.REVIEWING) {
                cancelPendingJobs()
                pendingParsedExpenses = emptyList()
                currentPhase = AutoVoicePhase.IDLE
                updateCarSessionUi(
                    playbackState = PlaybackStateCompat.STATE_PAUSED,
                    title = "Dictado cancelado",
                    subtitle = "Toca el micrófono o usa \"Hey Google, pon [gasto] en FinFlow\""
                )
                refreshBrowseTree()
            }
        }

        override fun onStop() {
            cancelPendingJobs()
            stopSpeechRecognitionSilently()
            stopForegroundSilently()
            currentPhase = AutoVoicePhase.IDLE
            pendingParsedExpenses = emptyList()
            updateCarSessionUi(
                playbackState = PlaybackStateCompat.STATE_PAUSED,
                title = "FinFlow • Dictado por Voz",
                subtitle = "Toca el micrófono o di \"Hey Google, pon 300 de prensado en FinFlow\""
            )
            refreshBrowseTree()
        }

        override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) {
            when (mediaId) {
                MEDIA_ID_DICTATE_NOW, MEDIA_ID_LAST_STATUS -> {
                    toggleOrStartMicrophone()
                }

                MEDIA_ID_SAVE_PENDING -> {
                    if (pendingParsedExpenses.isNotEmpty()) {
                        executeSaveBatch(pendingParsedExpenses)
                    } else {
                        startVoiceCaptureFromAuto()
                    }
                }

                MEDIA_ID_VOICE_TIP -> {
                    speakIfEnabled(
                        "Para registrar directo con Google di la palabra pon en lugar de anota. Por ejemplo: Hey Google, pon 300 de prensado, 4.5 de leche y 2 kilos de manteca en FinFlow."
                    )
                }

                MEDIA_ID_OPEN_PHONE -> {
                    openVoiceScreenOnPhone()
                }

                else -> toggleOrStartMicrophone()
            }
        }

        override fun onPrepareFromSearch(query: String?, extras: Bundle?) {
            val combined = extractAssistantVoiceQuery(query, extras)
            if (combined.isNotBlank()) {
                updateCarSessionUi(
                    playbackState = PlaybackStateCompat.STATE_CONNECTING,
                    title = "Procesando: \"$combined\"",
                    subtitle = "Registrando en FinFlow..."
                )
            }
        }

        override fun onPlayFromSearch(query: String?, extras: Bundle?) {
            val combined = extractAssistantVoiceQuery(query, extras)
            AppOperationalPreferences.recordVoiceAssistantTrace(
                applicationContext,
                "Auto onPlayFromSearch",
                if (combined.isBlank()) "Consulta vacía (iniciando mic)" else "\"$combined\""
            )
            if (combined.isBlank()) {
                startVoiceCaptureFromAuto()
            } else {
                handleDirectAssistantCommand(combined)
            }
        }

        override fun onCustomAction(action: String?, extras: Bundle?) {
            when (action) {
                CUSTOM_ACTION_SAVE_NOW -> {
                    if (pendingParsedExpenses.isNotEmpty()) {
                        executeSaveBatch(pendingParsedExpenses)
                    }
                }

                CUSTOM_ACTION_DICTATE_VOICE -> {
                    toggleOrStartMicrophone()
                }
            }
        }
    }

    private fun toggleOrStartMicrophone() {
        val elapsed = System.currentTimeMillis() - listeningStartedAtMillis
        if (currentPhase == AutoVoicePhase.LISTENING && elapsed > 1800L) {
            runCatching { speechRecognizer?.stopListening() }
        } else if (currentPhase != AutoVoicePhase.LISTENING) {
            startVoiceCaptureFromAuto()
        }
    }

    /**
     * Reconstructs the full spoken expense text sent by Google Assistant / Android Auto
     * from either the raw search query, SearchManager/MediaStore extras, or any string extra fallback.
     */
    private fun extractAssistantVoiceQuery(query: String?, extras: Bundle?): String {
        val rawQuery = query?.trim().orEmpty()
        if (rawQuery.isNotBlank()) return rawQuery

        if (extras == null) return ""
        val candidates = listOfNotNull(
            extras.getString(SearchManager.QUERY),
            extras.getString(SearchManager.USER_QUERY),
            extras.getString("android.intent.extra.user_query"),
            extras.getString(MediaStore.EXTRA_MEDIA_TITLE),
            extras.getString(MediaStore.EXTRA_MEDIA_ARTIST),
            extras.getString(MediaStore.EXTRA_MEDIA_ALBUM),
            extras.getString(MediaStore.EXTRA_MEDIA_GENRE),
            extras.getString(MediaStore.EXTRA_MEDIA_PLAYLIST),
            extras.getString(Intent.EXTRA_TEXT),
            extras.getString(Intent.EXTRA_SUBJECT)
        ).map { it.trim() }.filter { it.isNotBlank() }.distinct()

        if (candidates.isNotEmpty()) {
            return candidates.joinToString(" ").trim()
        }

        // Fallback: inspect any remaining string extras in case Assistant passed a non-standard key
        val fallbackStrings = runCatching {
            extras.keySet().mapNotNull { key ->
                val value = extras.getString(key)?.trim()
                if (!value.isNullOrBlank() && !value.startsWith("vnd.android") && value.length <= 240) {
                    value
                } else {
                    null
                }
            }.distinct()
        }.getOrDefault(emptyList())

        return fallbackStrings.joinToString(" ").trim()
    }

    /**
     * Ultra-fast path for direct Google Assistant commands like:
     * "Hey Google, pon 300 de prensado 4.5 de leche y 2 kg de manteca en FinFlow".
     * Uses PROCESSING state (NOT SAVING) so executeSaveBatch is never skipped,
     * commits atomically to Firestore, and confirms aloud via TTS.
     */
    private fun handleDirectAssistantCommand(spokenText: String) {
        cancelPendingJobs()
        stopSpeechRecognitionSilently()
        stopForegroundSilently()

        val currentUser = Firebase.auth.currentUser
        if (currentUser == null) {
            currentPhase = AutoVoicePhase.ERROR
            updateCarSessionUi(
                playbackState = PlaybackStateCompat.STATE_ERROR,
                title = "Inicia sesión en FinFlow",
                subtitle = "Abre FinFlow en tu teléfono para guardar gastos",
                errorMessage = "Inicia sesión en FinFlow desde tu teléfono"
            )
            speakIfEnabled("Abre FinFlow en tu teléfono e inicia sesión para guardar gastos.")
            refreshBrowseTree()
            return
        }

        currentPhase = AutoVoicePhase.PROCESSING
        updateCarSessionUi(
            playbackState = PlaybackStateCompat.STATE_CONNECTING,
            title = "Procesando: \"$spokenText\"",
            subtitle = "Calculando productos y montos..."
        )
        refreshBrowseTree()

        serviceScope.launch {
            if (!catalogLoaded) {
                catalogSnapshot = VoiceExpenseLauncherHelper.loadCatalogSnapshot(applicationContext)
                catalogLoaded = true
            }
            handleTranscript(
                rawText = spokenText,
                saveImmediately = AppOperationalPreferences.voiceAutoSaveEnabledFlow.value
            )
        }
    }

    private fun buildDictateNowItem(): MediaBrowserCompat.MediaItem {
        val (title, subtitle) = when (currentPhase) {
            AutoVoicePhase.LISTENING -> liveStatusTitle to liveStatusSubtitle
            AutoVoicePhase.PROCESSING -> liveStatusTitle to "Calculando productos..."
            AutoVoicePhase.SAVING -> liveStatusTitle to "Guardando en FinFlow..."
            AutoVoicePhase.REVIEWING -> "Repetir dictado por voz" to liveStatusTitle
            else -> "Dictar gasto ahora" to "Puedes dictar varios seguidos: \"300 de prensado 4.5 de leche y 2 kg de manteca\""
        }
        return buildPlayableItem(
            mediaId = MEDIA_ID_DICTATE_NOW,
            title = title,
            subtitle = subtitle
        )
    }

    private fun buildPlayableItem(
        mediaId: String,
        title: String,
        subtitle: String
    ): MediaBrowserCompat.MediaItem {
        val iconUri = Uri.parse("android.resource://$packageName/${R.drawable.ic_voice_expense_shortcut}")
        val desc = MediaDescriptionCompat.Builder()
            .setMediaId(mediaId)
            .setTitle(title)
            .setSubtitle(subtitle)
            .setIconUri(iconUri)
            .build()
        return MediaBrowserCompat.MediaItem(desc, MediaBrowserCompat.MediaItem.FLAG_PLAYABLE)
    }

    private fun refreshBrowseTree() {
        runCatching {
            notifyChildrenChanged(ROOT_ID)
        }
    }

    private fun openVoiceScreenOnPhone() {
        cancelPendingJobs()
        stopSpeechRecognitionSilently()
        stopForegroundSilently()
        currentPhase = AutoVoicePhase.IDLE
        VoiceExpenseLauncherHelper.launchVoiceExpenseCapture(
            context = applicationContext,
            fromCarMode = true
        )
        updateCarSessionUi(
            playbackState = PlaybackStateCompat.STATE_PAUSED,
            title = "Abierto en tu teléfono",
            subtitle = "Pantalla de Gasto por Voz activa en el celular"
        )
        refreshBrowseTree()
    }

    private fun startVoiceCaptureFromAuto() {
        cancelPendingJobs()
        stopSpeechRecognitionSilently()
        pendingParsedExpenses = emptyList()

        val currentUser = Firebase.auth.currentUser
        if (currentUser == null) {
            currentPhase = AutoVoicePhase.ERROR
            updateCarSessionUi(
                playbackState = PlaybackStateCompat.STATE_ERROR,
                title = "Inicia sesión en FinFlow",
                subtitle = "Abre FinFlow en tu teléfono para conectar tu cuenta",
                errorMessage = "Inicia sesión en FinFlow desde tu teléfono"
            )
            speakIfEnabled("Inicia sesión en FinFlow desde tu teléfono para guardar gastos.")
            refreshBrowseTree()
            return
        }

        val hasMicPermission = ContextCompat.checkSelfPermission(
            applicationContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasMicPermission) {
            currentPhase = AutoVoicePhase.ERROR
            updateCarSessionUi(
                playbackState = PlaybackStateCompat.STATE_ERROR,
                title = "Falta permiso de micrófono",
                subtitle = "Abre FinFlow en tu teléfono y autoriza el micrófono",
                errorMessage = "Autoriza el micrófono en FinFlow desde tu teléfono"
            )
            speakIfEnabled("Autoriza el permiso de micrófono en FinFlow desde tu teléfono.")
            refreshBrowseTree()
            return
        }

        currentPhase = AutoVoicePhase.LISTENING
        listeningStartedAtMillis = System.currentTimeMillis()
        updateCarSessionUi(
            playbackState = PlaybackStateCompat.STATE_BUFFERING,
            title = "Preparando micrófono...",
            subtitle = "Di uno o varios: \"300 de prensado 4.5 de leche y 2 kg de manteca\""
        )
        refreshBrowseTree()

        // Required on Android 14+ so SpeechRecognizer is not blocked in background while on Android Auto
        promoteToForegroundForVoice()

        startListeningJob = serviceScope.launch {
            if (!catalogLoaded) {
                catalogSnapshot = VoiceExpenseLauncherHelper.loadCatalogSnapshot(applicationContext)
                catalogLoaded = true
            }
            // Allow foreground service + car audio route to settle before opening SpeechRecognizer
            delay(350L)
            startSpeechListeningInternal()
        }
    }

    private fun ensureSpeechRecognizer(): SpeechRecognizer? {
        destroySpeechRecognizer()
        if (!SpeechRecognizer.isRecognitionAvailable(applicationContext)) {
            return null
        }
        val recognizer = runCatching {
            SpeechRecognizer.createSpeechRecognizer(applicationContext)
        }.getOrNull() ?: return null

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                listeningStartedAtMillis = System.currentTimeMillis()
                currentPhase = AutoVoicePhase.LISTENING
                updateCarSessionUi(
                    playbackState = PlaybackStateCompat.STATE_PLAYING,
                    title = "Escuchando... habla ahora",
                    subtitle = "Ej.: \"300 de prensado 4.5 de leche y 2 kg de manteca\""
                )
                refreshBrowseTree()
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {}

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                updateCarSessionUi(
                    playbackState = PlaybackStateCompat.STATE_BUFFERING,
                    title = "Procesando audio...",
                    subtitle = "Analizando productos y montos"
                )
            }

            override fun onError(error: Int) {
                stopForegroundSilently()
                destroySpeechRecognizer()
                currentPhase = AutoVoicePhase.ERROR
                val isMicRestricted = error == SpeechRecognizer.ERROR_AUDIO ||
                    error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ||
                    error == SpeechRecognizer.ERROR_CLIENT

                val title = if (isMicRestricted) {
                    "Usa Hey Google directo"
                } else {
                    "No escuché el gasto"
                }
                val subtitle = if (isMicRestricted) {
                    "Di: \"Hey Google, pon 300 de prensado en FinFlow\""
                } else {
                    "Toca el micrófono o di: \"Hey Google, pon 4 de leche en FinFlow\""
                }
                updateCarSessionUi(
                    playbackState = PlaybackStateCompat.STATE_PAUSED,
                    title = title,
                    subtitle = subtitle
                )
                if (isMicRestricted) {
                    speakIfEnabled("Tu auto reservó el micrófono. Di: Hey Google, pon tu gasto en FinFlow.")
                } else {
                    speakIfEnabled("No te escuché bien. Toca el micrófono o di: Hey Google, pon tu gasto en FinFlow.")
                }
                refreshBrowseTree()
            }

            override fun onResults(results: Bundle?) {
                stopForegroundSilently()
                destroySpeechRecognizer()
                val best = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                handleTranscript(best, saveImmediately = false)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank() && currentPhase == AutoVoicePhase.LISTENING) {
                    updateCarSessionUi(
                        playbackState = PlaybackStateCompat.STATE_PLAYING,
                        title = "\"$partial\"",
                        subtitle = "Escuchando tus gastos..."
                    )
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        speechRecognizer = recognizer
        return recognizer
    }

    private fun startSpeechListeningInternal() {
        runCatching { ttsEngine?.stop() }
        abandonTtsAudioFocus()

        val recognizer = ensureSpeechRecognizer()
        if (recognizer == null) {
            stopForegroundSilently()
            currentPhase = AutoVoicePhase.ERROR
            updateCarSessionUi(
                playbackState = PlaybackStateCompat.STATE_PAUSED,
                title = "Usa Hey Google directo",
                subtitle = "Di: \"Hey Google, pon 300 de prensado en FinFlow\""
            )
            refreshBrowseTree()
            return
        }

        val recognitionIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-MX")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "es-MX")
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            // Generous timeouts so car Bluetooth HFP mic stays open for multi-expense dictation
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 4500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2400L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2800L)
        }

        runCatching {
            recognizer.startListening(recognitionIntent)
        }.onFailure {
            stopForegroundSilently()
            destroySpeechRecognizer()
            currentPhase = AutoVoicePhase.ERROR
            updateCarSessionUi(
                playbackState = PlaybackStateCompat.STATE_PAUSED,
                title = "Usa Hey Google directo",
                subtitle = "Di: \"Hey Google, pon 300 de prensado en FinFlow\""
            )
            refreshBrowseTree()
        }
    }

    private fun handleTranscript(rawText: String, saveImmediately: Boolean) {
        val trimmed = rawText.trim()
        if (trimmed.isBlank()) {
            currentPhase = AutoVoicePhase.ERROR
            updateCarSessionUi(
                playbackState = PlaybackStateCompat.STATE_PAUSED,
                title = "No escuché el gasto",
                subtitle = "Toca el micrófono o di \"Hey Google, pon 300 de prensado en FinFlow\""
            )
            speakIfEnabled("No escuché el gasto. Intenta de nuevo.")
            refreshBrowseTree()
            return
        }

        val parsedList = VoiceExpenseParser.parseMultiple(
            rawTranscript = trimmed,
            customCategories = catalogSnapshot.categories,
            investmentProducts = catalogSnapshot.products
        )

        if (parsedList.isEmpty()) {
            currentPhase = AutoVoicePhase.ERROR
            updateCarSessionUi(
                playbackState = PlaybackStateCompat.STATE_PAUSED,
                title = "Sin monto detectado",
                subtitle = "Escuché \"$trimmed\". Di el monto o cantidad."
            )
            speakIfEnabled("Escuché $trimmed, pero no detecté ningún monto. Intenta de nuevo.")
            refreshBrowseTree()
            return
        }

        if (saveImmediately) {
            executeSaveBatch(parsedList)
            return
        }

        pendingParsedExpenses = parsedList
        currentPhase = AutoVoicePhase.REVIEWING

        val autoSaveEnabled = AppOperationalPreferences.voiceAutoSaveEnabledFlow.value
        val total = roundQuantity2Decimals(parsedList.sumOf { it.amount })

        val reviewTitle = if (parsedList.size == 1) {
            val item = parsedList.first()
            "${item.reason} — $${LedgerViewModel.formatAmount(item.amount)}"
        } else {
            "${parsedList.size} gastos detectados — $${LedgerViewModel.formatAmount(total)}"
        }

        val detailLine = if (parsedList.size == 1) {
            val item = parsedList.first()
            val statusLabel = if (item.paymentStatus == PaymentStatus.PENDING) "Pendiente" else "Pagado"
            buildString {
                append("${item.category} • $statusLabel")
                if (item.calculationSummary.isNotBlank()) {
                    append(" • ${item.calculationSummary}")
                }
            }
        } else {
            parsedList.joinToString(" • ") { "${it.reason} ($${LedgerViewModel.formatAmount(it.amount)})" }
        }

        updateCarSessionUi(
            playbackState = PlaybackStateCompat.STATE_PLAYING,
            title = reviewTitle,
            subtitle = if (autoSaveEnabled) "Guardando... • $detailLine" else "Toca Guardar • $detailLine",
            includeReviewActions = !autoSaveEnabled
        )
        refreshBrowseTree()

        if (autoSaveEnabled) {
            autoSaveJob?.cancel()
            autoSaveJob = serviceScope.launch {
                delay(1800L)
                if (currentPhase == AutoVoicePhase.REVIEWING && pendingParsedExpenses == parsedList) {
                    executeSaveBatch(parsedList)
                }
            }
        }
    }

    private fun executeSaveBatch(expenses: List<ParsedVoiceExpense>) {
        if (isCommittingSave || expenses.isEmpty()) return
        isCommittingSave = true
        autoSaveJob?.cancel()
        currentPhase = AutoVoicePhase.SAVING

        val total = roundQuantity2Decimals(expenses.sumOf { it.amount })
        val savingTitle = if (expenses.size == 1) {
            "Guardando ${expenses.first().reason}..."
        } else {
            "Guardando ${expenses.size} gastos..."
        }

        updateCarSessionUi(
            playbackState = PlaybackStateCompat.STATE_BUFFERING,
            title = savingTitle,
            subtitle = "$${LedgerViewModel.formatAmount(total)}"
        )
        refreshBrowseTree()

        serviceScope.launch {
            try {
                val result = VoiceExpenseLauncherHelper.saveParsedVoiceExpenses(applicationContext, expenses)
                result.fold(
                    onSuccess = {
                        pendingParsedExpenses = emptyList()
                        currentPhase = AutoVoicePhase.SAVED

                        val (savedTitle, savedSubtitle, savedBadge) = if (expenses.size == 1) {
                            val item = expenses.first()
                            val statusLabel = if (item.paymentStatus == PaymentStatus.PENDING) "Pendiente" else "Pagado"
                            val detailLine = buildString {
                                append("${item.category} • $statusLabel")
                                if (item.calculationSummary.isNotBlank()) {
                                    append(" • ${item.calculationSummary}")
                                }
                            }
                            Triple(
                                "Guardado: ${item.reason} • $${LedgerViewModel.formatAmount(item.amount)}",
                                detailLine,
                                "${item.reason} — $${LedgerViewModel.formatAmount(item.amount)} ($statusLabel)"
                            )
                        } else {
                            val itemsInline = expenses.joinToString(" • ") {
                                "${it.reason} ($${LedgerViewModel.formatAmount(it.amount)})"
                            }
                            Triple(
                                "${expenses.size} gastos guardados • $${LedgerViewModel.formatAmount(total)}",
                                itemsInline,
                                "${expenses.size} gastos — $${LedgerViewModel.formatAmount(total)}"
                            )
                        }

                        lastSavedSummary = savedBadge
                        AppOperationalPreferences.recordVoiceAssistantTrace(
                            applicationContext,
                            "Android Auto",
                            "Guardado OK: $savedBadge"
                        )
                        updateCarSessionUi(
                            playbackState = PlaybackStateCompat.STATE_PAUSED,
                            title = savedTitle,
                            subtitle = savedSubtitle
                        )
                        refreshBrowseTree()
                        speakIfEnabled(VoiceExpenseLauncherHelper.buildSpokenConfirmationText(expenses))
                    },
                    onFailure = { err ->
                        currentPhase = AutoVoicePhase.ERROR
                        AppOperationalPreferences.recordVoiceAssistantTrace(
                            applicationContext,
                            "Android Auto",
                            "Error al guardar: ${err.localizedMessage ?: "desconocido"}"
                        )
                        updateCarSessionUi(
                            playbackState = PlaybackStateCompat.STATE_PAUSED,
                            title = "Error al guardar",
                            subtitle = err.localizedMessage ?: "Toca el micrófono para reintentar"
                        )
                        refreshBrowseTree()
                        speakIfEnabled("No pude guardar el gasto.")
                    }
                )
            } finally {
                isCommittingSave = false
            }
        }
    }

    private fun updateCarSessionUi(
        playbackState: Int,
        title: String,
        subtitle: String,
        errorMessage: String? = null,
        includeReviewActions: Boolean = false
    ) {
        liveStatusTitle = title
        liveStatusSubtitle = subtitle

        val iconUri = "android.resource://$packageName/${R.drawable.ic_voice_expense_shortcut}"
        val metadata = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_MEDIA_ID, MEDIA_ID_DICTATE_NOW)
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, title)
            .putString(MediaMetadataCompat.METADATA_KEY_DISPLAY_TITLE, title)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, subtitle)
            .putString(MediaMetadataCompat.METADATA_KEY_DISPLAY_SUBTITLE, subtitle)
            .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, "FinFlow • Dictado por Voz")
            .putString(MediaMetadataCompat.METADATA_KEY_ART_URI, iconUri)
            .putString(MediaMetadataCompat.METADATA_KEY_DISPLAY_ICON_URI, iconUri)
            .build()
        mediaSession.setMetadata(metadata)

        // Intentionally omit ACTION_PLAY / ACTION_PAUSE / ACTION_PLAY_PAUSE / ACTION_STOP so Android Auto
        // does NOT show a Play button on the FinFlow card — ONLY the Microphone button is shown.
        val stateBuilder = PlaybackStateCompat.Builder()
            .setActions(
                PlaybackStateCompat.ACTION_PLAY_FROM_MEDIA_ID or
                    PlaybackStateCompat.ACTION_PLAY_FROM_SEARCH or
                    PlaybackStateCompat.ACTION_PREPARE_FROM_SEARCH
            )
            .setState(playbackState, 0L, 1.0f)

        if (!errorMessage.isNullOrBlank()) {
            stateBuilder.setErrorMessage(
                PlaybackStateCompat.ERROR_CODE_APP_ERROR,
                errorMessage
            )
        }

        if (includeReviewActions) {
            stateBuilder.addCustomAction(
                PlaybackStateCompat.CustomAction.Builder(
                    CUSTOM_ACTION_SAVE_NOW,
                    "Guardar ahora",
                    R.drawable.ic_car_attribution_mic
                ).build()
            )
        }

        stateBuilder.addCustomAction(
            PlaybackStateCompat.CustomAction.Builder(
                CUSTOM_ACTION_DICTATE_VOICE,
                "Dictar gasto",
                R.drawable.ic_car_attribution_mic
            ).build()
        )

        mediaSession.setPlaybackState(stateBuilder.build())
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(AUTO_VOICE_CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    AUTO_VOICE_CHANNEL_ID,
                    "FinFlow Android Auto (Voz)",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Permite capturar gastos por voz en Android Auto."
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun promoteToForegroundForVoice() {
        runCatching {
            val notification = NotificationCompat.Builder(this, AUTO_VOICE_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_car_attribution_mic)
                .setContentTitle("FinFlow • Escuchando gastos")
                .setContentText("Dictado activo desde Android Auto")
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOngoing(true)
                .setSilent(true)
                .build()

            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                0
            }

            ServiceCompat.startForeground(this, AUTO_VOICE_NOTIFICATION_ID, notification, fgsType)
            foregroundActive = true
        }.onFailure {
            runCatching {
                val notification = NotificationCompat.Builder(this, AUTO_VOICE_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_car_attribution_mic)
                    .setContentTitle("FinFlow • Android Auto")
                    .setContentText("Registro de gastos por voz")
                    .setPriority(NotificationCompat.PRIORITY_LOW)
                    .setOngoing(true)
                    .setSilent(true)
                    .build()
                val fallbackType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                } else {
                    0
                }
                ServiceCompat.startForeground(this, AUTO_VOICE_NOTIFICATION_ID, notification, fallbackType)
                foregroundActive = true
            }
        }
    }

    private fun stopForegroundSilently() {
        if (!foregroundActive) return
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        foregroundActive = false
    }

    private fun initTextToSpeech() {
        runCatching {
            var engine: TextToSpeech? = null
            engine = TextToSpeech(applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val mxLocale = Locale("es", "MX")
                    val res = engine?.setLanguage(mxLocale)
                    if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                        engine?.setLanguage(Locale("es"))
                    }
                    engine?.setSpeechRate(1.04f)
                    engine?.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                            .build()
                    )
                    ttsReady = true
                }
            }
            ttsEngine = engine
        }
    }

    private fun speakIfEnabled(message: String) {
        if (AppOperationalPreferences.voiceTtsFeedbackEnabledFlow.value && ttsReady && message.isNotBlank()) {
            requestTtsDuckAudioFocus()
            runCatching {
                ttsEngine?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "finflow_auto_tts")
            }
            val holdMillis = (message.length * 65L).coerceIn(3800L, 9500L)
            serviceScope.launch {
                delay(holdMillis)
                abandonTtsAudioFocus()
            }
        }
    }

    private fun requestTtsDuckAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                    .build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(attrs)
                    .build()
                ttsAudioFocusRequest = req
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
            }
        }
    }

    private fun abandonTtsAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ttsAudioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                ttsAudioFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(null)
            }
        }
    }

    private fun cancelPendingJobs() {
        autoSaveJob?.cancel()
        autoSaveJob = null
        startListeningJob?.cancel()
        startListeningJob = null
    }

    private fun stopSpeechRecognitionSilently() {
        runCatching { speechRecognizer?.cancel() }
    }

    private fun destroySpeechRecognizer() {
        runCatching {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
    }
}
