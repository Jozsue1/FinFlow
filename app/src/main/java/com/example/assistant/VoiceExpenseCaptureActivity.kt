package com.example.assistant

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.model.PaymentStatus
import com.example.ui.components.AppOperationalPreferences
import com.example.ui.components.ParsedVoiceExpense
import com.example.ui.components.VoiceExpenseParser
import com.example.ui.components.formatQuantityMax2Decimals
import com.example.ui.components.roundQuantity2Decimals
import com.example.ui.components.translateUnitToSpanish
import com.example.ui.theme.AmberPending
import com.example.ui.theme.FinFlowThemePreferenceStore
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.components.KeyboardDismissOnBackHandler
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.LedgerViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private val VoiceSuccessGreen = Color(0xFF10B981)

private sealed interface VoiceCaptureUiState {
    data object NeedAudioPermission : VoiceCaptureUiState
    data class Listening(val partialTranscript: String = "") : VoiceCaptureUiState
    data class ReviewAndAutoSave(
        val items: List<ParsedVoiceExpense>,
        val isEditing: Boolean = false,
        val rawTranscript: String = ""
    ) : VoiceCaptureUiState
    data class Saving(val items: List<ParsedVoiceExpense>) : VoiceCaptureUiState
    data class Saved(val items: List<ParsedVoiceExpense>, val spokenConfirmation: String) : VoiceCaptureUiState
    data class Error(val message: String, val lastTranscript: String = "") : VoiceCaptureUiState
}

/**
 * Dedicated hands-free voice expense capture activity built for driving and Google Assistant Routines.
 * Launches directly into microphone listening, parses natural Spanish phrases (e.g. "pagué 300 de gasolina"),
 * auto-saves with a brief cancel window, confirms aloud with TextToSpeech, and closes cleanly.
 */
class VoiceExpenseCaptureActivity : ComponentActivity() {

    private var presetTextState by mutableStateOf<String?>(null)
    private var launchTriggerCounter by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppOperationalPreferences.ensureLoaded(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()

        presetTextState = extractPresetText(intent)

        setContent {
            val themePreset = remember { FinFlowThemePreferenceStore.loadThemePreset(this@VoiceExpenseCaptureActivity) }
            MyApplicationTheme(themePreset = themePreset) {
                HandsFreeVoiceExpenseScreen(
                    initialPresetText = presetTextState,
                    launchCounter = launchTriggerCounter,
                    onConsumePreset = { presetTextState = null },
                    onOpenMainApp = {
                        VoiceExpenseLauncherHelper.launchMainAppBypassingCarMode(this@VoiceExpenseCaptureActivity)
                        finish()
                    },
                    onClose = { finish() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        presetTextState = extractPresetText(intent)
        launchTriggerCounter++
    }

    private fun extractPresetText(intent: Intent?): String? {
        if (intent == null) return null
        val fromExtra = intent.getStringExtra(VoiceExpenseLauncherHelper.EXTRA_PRESET_TEXT)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        if (fromExtra != null) return fromExtra

        val fromSearchQuery = intent.getStringExtra(android.app.SearchManager.QUERY)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: intent.getStringExtra(android.app.SearchManager.USER_QUERY)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            ?: intent.getStringExtra("android.intent.extra.user_query")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
        if (fromSearchQuery != null) {
            AppOperationalPreferences.recordVoiceAssistantTrace(this, "Intent Google", "\"$fromSearchQuery\"")
            return fromSearchQuery
        }

        val fromMediaTitle = intent.getStringExtra(android.provider.MediaStore.EXTRA_MEDIA_TITLE)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        if (fromMediaTitle != null) {
            AppOperationalPreferences.recordVoiceAssistantTrace(this, "Intent Media", "\"$fromMediaTitle\"")
            return fromMediaTitle
        }

        val fromNoteText = intent.getStringExtra("com.google.android.gms.actions.EXTRA_NOTE_TEXT")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        if (fromNoteText != null) {
            AppOperationalPreferences.recordVoiceAssistantTrace(this, "Intent Nota", "\"$fromNoteText\"")
            return fromNoteText
        }

        val fromPlainText = intent.getStringExtra(Intent.EXTRA_TEXT)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        if (fromPlainText != null) {
            AppOperationalPreferences.recordVoiceAssistantTrace(this, "Intent Texto", "\"$fromPlainText\"")
            return fromPlainText
        }

        val fromSubject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        if (fromSubject != null) return fromSubject

        val fromQuery = intent.data?.getQueryParameter("texto")
            ?: intent.data?.getQueryParameter("text")
            ?: intent.data?.getQueryParameter("q")
        return fromQuery?.trim()?.takeIf { it.isNotEmpty() }
    }
}

@Composable
private fun HandsFreeVoiceExpenseScreen(
    initialPresetText: String?,
    launchCounter: Int,
    onConsumePreset: () -> Unit,
    onOpenMainApp: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val autoSaveEnabled by AppOperationalPreferences.voiceAutoSaveEnabledFlow.collectAsState()
    val ttsEnabled by AppOperationalPreferences.voiceTtsFeedbackEnabledFlow.collectAsState()

    var catalog by remember { mutableStateOf(VoiceExpenseCatalogSnapshot()) }
    var uiState by remember { mutableStateOf<VoiceCaptureUiState>(VoiceCaptureUiState.Listening()) }
    var audioRmsLevel by remember { mutableFloatStateOf(0f) }
    var autoClosePaused by remember { mutableStateOf(false) }

    // Text-to-Speech engine for spoken confirmation while driving
    var ttsReady by remember { mutableStateOf(false) }
    val ttsEngine = remember(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val mxLocale = Locale("es", "MX")
                val res = instance?.setLanguage(mxLocale)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    instance?.setLanguage(Locale("es"))
                }
                instance?.setSpeechRate(1.04f)
                ttsReady = true
            }
        }
        instance
    }

    fun speakIfEnabled(message: String) {
        if (ttsEnabled && ttsReady && message.isNotBlank()) {
            runCatching {
                ttsEngine.speak(message, TextToSpeech.QUEUE_FLUSH, null, "voice_expense_tts")
            }
        }
    }

    // Load user's products & categories in background so spoken items match exact catalog
    LaunchedEffect(Unit) {
        catalog = VoiceExpenseLauncherHelper.loadCatalogSnapshot(context)
    }

    fun handleRecognizedTranscript(rawText: String) {
        val trimmed = rawText.trim()
        if (trimmed.isBlank()) {
            val msg = "No se escuchó ningún gasto. Di por ejemplo: 300 de prensado 4.5 de leche y 2 kg de manteca."
            uiState = VoiceCaptureUiState.Error(msg)
            speakIfEnabled("No escuché el gasto. Intenta de nuevo.")
            return
        }
        val parsedList = VoiceExpenseParser.parseMultiple(
            rawTranscript = trimmed,
            customCategories = catalog.categories,
            investmentProducts = catalog.products
        )
        if (parsedList.isEmpty()) {
            uiState = VoiceCaptureUiState.Error(
                message = "Escuché \"$trimmed\", pero no detecté un monto. Intenta de nuevo o edítalo.",
                lastTranscript = trimmed
            )
            speakIfEnabled("No escuché el monto. Intenta de nuevo.")
        } else {
            uiState = VoiceCaptureUiState.ReviewAndAutoSave(
                items = parsedList,
                isEditing = false,
                rawTranscript = trimmed
            )
        }
    }

    fun executeSave(items: List<ParsedVoiceExpense>) {
        if (uiState is VoiceCaptureUiState.Saving || items.isEmpty()) return
        uiState = VoiceCaptureUiState.Saving(items)
        scope.launch {
            val result = VoiceExpenseLauncherHelper.saveParsedVoiceExpenses(context, items)
            result.fold(
                onSuccess = {
                    val spoken = VoiceExpenseLauncherHelper.buildSpokenConfirmationText(items)
                    autoClosePaused = false
                    uiState = VoiceCaptureUiState.Saved(items = items, spokenConfirmation = spoken)
                    speakIfEnabled(spoken)
                },
                onFailure = { err ->
                    val errMsg = err.localizedMessage ?: "No se pudo guardar el gasto."
                    uiState = VoiceCaptureUiState.Error(errMsg, items.joinToString(", ") { it.rawTranscript })
                    speakIfEnabled("No pude guardar el gasto.")
                }
            )
        }
    }

    // SpeechRecognizer & fallback RecognizerIntent
    val fallbackSpeechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        audioRmsLevel = 0f
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
            handleRecognizedTranscript(spoken)
        } else {
            uiState = VoiceCaptureUiState.Error("Dictado cancelado. Toca el micrófono para intentar de nuevo.")
        }
    }

    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        } else {
            null
        }
    }

    DisposableEffect(speechRecognizer, ttsEngine) {
        val listener = object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                audioRmsLevel = 0.25f
                uiState = VoiceCaptureUiState.Listening()
            }

            override fun onBeginningOfSpeech() {
                audioRmsLevel = 0.5f
            }

            override fun onRmsChanged(rmsdB: Float) {
                audioRmsLevel = ((rmsdB + 2f) / 12f).coerceIn(0.08f, 1f)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                audioRmsLevel = 0f
            }

            override fun onError(error: Int) {
                audioRmsLevel = 0f
                val message = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                        "No escuché ningún gasto. Di por ejemplo: \"Pagué 300 de gasolina\"."
                    SpeechRecognizer.ERROR_AUDIO ->
                        "No se pudo acceder al micrófono."
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Error de red al reconocer voz. Intenta de nuevo."
                    else ->
                        "No se pudo reconocer el audio. Toca el micrófono para reintentar."
                }
                uiState = VoiceCaptureUiState.Error(message)
                speakIfEnabled("No te escuché bien. Intenta de nuevo.")
            }

            override fun onResults(results: Bundle?) {
                audioRmsLevel = 0f
                val best = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                handleRecognizedTranscript(best)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank() && uiState is VoiceCaptureUiState.Listening) {
                    uiState = VoiceCaptureUiState.Listening(partialTranscript = partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        }

        speechRecognizer?.setRecognitionListener(listener)

        onDispose {
            runCatching {
                speechRecognizer?.stopListening()
                speechRecognizer?.destroy()
            }
            runCatching {
                ttsEngine.stop()
                ttsEngine.shutdown()
            }
        }
    }

    fun startListeningNow() {
        runCatching { ttsEngine.stop() }
        val recognitionIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-MX")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "es-MX")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2200L)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Di uno o varios gastos (ej. 300 de prensado 4.5 de leche y 2 kg de manteca)")
        }
        uiState = VoiceCaptureUiState.Listening()
        if (speechRecognizer != null) {
            runCatching {
                speechRecognizer.cancel()
                speechRecognizer.startListening(recognitionIntent)
            }.onFailure {
                runCatching { fallbackSpeechLauncher.launch(recognitionIntent) }.onFailure {
                    uiState = VoiceCaptureUiState.Error("Servicio de reconocimiento de voz no disponible en este teléfono.")
                }
            }
        } else {
            runCatching { fallbackSpeechLauncher.launch(recognitionIntent) }.onFailure {
                uiState = VoiceCaptureUiState.Error("Servicio de reconocimiento de voz no disponible en este teléfono.")
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startListeningNow()
        } else {
            uiState = VoiceCaptureUiState.NeedAudioPermission
        }
    }

    fun checkPermissionAndListen() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startListeningNow()
        } else {
            uiState = VoiceCaptureUiState.NeedAudioPermission
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Trigger automatically on first launch or new intent
    LaunchedEffect(launchCounter, initialPresetText) {
        val currentUser = Firebase.auth.currentUser
        if (currentUser == null) {
            uiState = VoiceCaptureUiState.Error("Abre FinFlow e inicia sesión con Google primero para guardar tus gastos.")
            return@LaunchedEffect
        }
        if (!initialPresetText.isNullOrBlank()) {
            // Wait briefly for catalog if available, then parse preset text immediately
            delay(180L)
            val textToParse = initialPresetText
            onConsumePreset()
            handleRecognizedTranscript(textToParse)
        } else {
            delay(180L)
            checkPermissionAndListen()
        }
    }

    // Hands-free auto-save countdown when in ReviewAndAutoSave (not editing)
    val autoSaveProgress = remember { Animatable(0f) }
    val reviewState = uiState as? VoiceCaptureUiState.ReviewAndAutoSave
    LaunchedEffect(reviewState?.items, reviewState?.isEditing, autoSaveEnabled) {
        autoSaveProgress.snapTo(0f)
        if (reviewState != null && !reviewState.isEditing && autoSaveEnabled && reviewState.items.isNotEmpty()) {
            autoSaveProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 2500, easing = LinearEasing)
            )
            // Confirm we are still on the exact same review batch before saving
            val latest = uiState as? VoiceCaptureUiState.ReviewAndAutoSave
            if (latest != null && !latest.isEditing && latest.items == reviewState.items) {
                executeSave(latest.items)
            }
        }
    }

    // Auto-close after spoken confirmation finishes (unless user paused to dictate another)
    val savedState = uiState as? VoiceCaptureUiState.Saved
    LaunchedEffect(savedState, autoClosePaused) {
        if (savedState != null && !autoClosePaused) {
            delay(2600L)
            if (!autoClosePaused && uiState is VoiceCaptureUiState.Saved) {
                onClose()
            }
        }
    }

    val backgroundBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF0A0F1E),
            Color(0xFF111827),
            Color(0xFF090D18)
        )
    )

    KeyboardDismissOnBackHandler()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .testTag("voice_hands_free_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Bar: Mode badge + TTS toggle + Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF1E293B),
                    border = BorderStroke(1.dp, Color(0xFF334155))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DirectionsCar,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Gasto por Voz",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF1E293B),
                        border = BorderStroke(1.dp, Color(0xFF334155)),
                        modifier = Modifier
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                runCatching { speechRecognizer?.cancel() }
                                onOpenMainApp()
                            }
                            .testTag("voice_open_main_app_button")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Ir a FinFlow",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF7DD3FC)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            AppOperationalPreferences.setVoiceTtsFeedbackEnabled(context, !ttsEnabled)
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1E293B))
                            .testTag("voice_toggle_tts_button")
                    ) {
                        Icon(
                            imageVector = if (ttsEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                            contentDescription = if (ttsEnabled) "Silenciar confirmación hablada" else "Activar confirmación hablada",
                            tint = if (ttsEnabled) Color(0xFF34D399) else Color(0xFF94A3B8)
                        )
                    }
                    IconButton(
                        onClick = {
                            runCatching { speechRecognizer?.cancel() }
                            onClose()
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1E293B))
                            .testTag("voice_close_screen_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar",
                            tint = Color.White
                        )
                    }
                }
            }

            // Center Content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = uiState,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                    label = "voice_state_content"
                ) { state ->
                    when (state) {
                        is VoiceCaptureUiState.NeedAudioPermission -> {
                            VoicePermissionPromptContent(
                                onRequestPermission = {
                                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            )
                        }

                        is VoiceCaptureUiState.Listening -> {
                            VoiceListeningContent(
                                partialTranscript = state.partialTranscript,
                                audioRmsLevel = audioRmsLevel,
                                onStopListening = {
                                    runCatching { speechRecognizer?.stopListening() }
                                },
                                onSelectQuickPhrase = { sample ->
                                    runCatching { speechRecognizer?.cancel() }
                                    handleRecognizedTranscript(sample)
                                }
                            )
                        }

                        is VoiceCaptureUiState.ReviewAndAutoSave -> {
                            if (state.items.size == 1) {
                                VoiceReviewAutoSaveContent(
                                    parsed = state.items.first(),
                                    isEditing = state.isEditing,
                                    autoSaveEnabled = autoSaveEnabled,
                                    autoSaveProgress = autoSaveProgress.value,
                                    onUpdateParsed = { updated ->
                                        uiState = state.copy(items = listOf(updated))
                                    },
                                    onEnterEditMode = {
                                        uiState = state.copy(isEditing = true)
                                    },
                                    onSaveNow = { parsedToSave ->
                                        executeSave(listOf(parsedToSave))
                                    },
                                    onCancelAndRetry = {
                                        checkPermissionAndListen()
                                    }
                                )
                            } else {
                                VoiceMultiReviewAutoSaveContent(
                                    items = state.items,
                                    rawTranscript = state.rawTranscript,
                                    autoSaveEnabled = autoSaveEnabled,
                                    autoSaveProgress = autoSaveProgress.value,
                                    onToggleItemStatus = { idx ->
                                        val updated = state.items.mapIndexed { i, item ->
                                            if (i == idx) {
                                                val nextStatus = if (item.paymentStatus == PaymentStatus.PENDING) {
                                                    PaymentStatus.PAID
                                                } else {
                                                    PaymentStatus.PENDING
                                                }
                                                item.copy(paymentStatus = nextStatus)
                                            } else {
                                                item
                                            }
                                        }
                                        uiState = state.copy(items = updated)
                                    },
                                    onRemoveItem = { idx ->
                                        val remaining = state.items.filterIndexed { i, _ -> i != idx }
                                        if (remaining.isEmpty()) {
                                            checkPermissionAndListen()
                                        } else {
                                            uiState = state.copy(items = remaining)
                                        }
                                    },
                                    onSaveAllNow = { itemsToSave ->
                                        executeSave(itemsToSave)
                                    },
                                    onCancelAndRetry = {
                                        checkPermissionAndListen()
                                    }
                                )
                            }
                        }

                        is VoiceCaptureUiState.Saving -> {
                            val totalSaving = roundQuantity2Decimals(state.items.sumOf { it.amount })
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = Color(0xFF34D399),
                                    strokeWidth = 4.dp,
                                    modifier = Modifier.size(56.dp)
                                )
                                Text(
                                    text = if (state.items.size == 1) {
                                        "Guardando $${LedgerViewModel.formatAmount(totalSaving)}..."
                                    } else {
                                        "Guardando ${state.items.size} gastos ($${LedgerViewModel.formatAmount(totalSaving)})..."
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        is VoiceCaptureUiState.Saved -> {
                            VoiceSavedConfirmationContent(
                                items = state.items,
                                onDictateAnother = {
                                    autoClosePaused = true
                                    checkPermissionAndListen()
                                },
                                onCloseNow = onClose
                            )
                        }

                        is VoiceCaptureUiState.Error -> {
                            VoiceErrorContent(
                                message = state.message,
                                lastTranscript = state.lastTranscript,
                                onRetryVoice = { checkPermissionAndListen() },
                                onEditManually = {
                                    val fallbackParsed = VoiceExpenseParser.parse(
                                        rawTranscript = state.lastTranscript,
                                        customCategories = catalog.categories,
                                        investmentProducts = catalog.products
                                    )
                                    uiState = VoiceCaptureUiState.ReviewAndAutoSave(
                                        items = listOf(fallbackParsed),
                                        isEditing = true,
                                        rawTranscript = state.lastTranscript
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // Bottom subtle hint
            Text(
                text = if (autoSaveEnabled) {
                    "Modo manos libres activo • Guarda automáticamente en 2.5s"
                } else {
                    "Modo confirmación manual • Revisa antes de guardar"
                },
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF94A3B8),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
    }
}

@Composable
private fun VoicePermissionPromptContent(
    onRequestPermission: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.padding(16.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = Color(0xFF1E293B),
            modifier = Modifier.size(88.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.MicOff,
                    contentDescription = null,
                    tint = Color(0xFFF59E0B),
                    modifier = Modifier.size(40.dp)
                )
            }
        }
        Text(
            text = "Se necesita permiso de micrófono",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Autoriza el micrófono una sola vez para dictar gastos manos libres mientras manejas.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFFCBD5E1),
            textAlign = TextAlign.Center
        )
        Button(
            onClick = onRequestPermission,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("voice_grant_permission_button")
        ) {
            Text("Permitir micrófono", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
private fun VoiceListeningContent(
    partialTranscript: String,
    audioRmsLevel: Float,
    onStopListening: () -> Unit,
    onSelectQuickPhrase: (String) -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "voice_pulse_waves")
    val pulseA by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_a"
    )
    val pulseB by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, delayMillis = 550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_b"
    )
    val smoothRms by animateFloatAsState(
        targetValue = audioRmsLevel.coerceIn(0f, 1f),
        animationSpec = tween(120),
        label = "smooth_rms"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "Escuchando...",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White
        )

        // Pulsing Radar + Giant Microphone Button
        Box(
            modifier = Modifier.size(210.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val baseRadius = 56.dp.toPx()
                val maxRadius = size.minDimension / 2f

                val radiusA = baseRadius + (maxRadius - baseRadius) * pulseA
                drawCircle(
                    color = Color(0xFF38BDF8).copy(alpha = (1f - pulseA) * 0.32f),
                    radius = radiusA,
                    center = center
                )
                val radiusB = baseRadius + (maxRadius - baseRadius) * pulseB
                drawCircle(
                    color = Color(0xFF6366F1).copy(alpha = (1f - pulseB) * 0.28f),
                    radius = radiusB,
                    center = center
                )
                drawCircle(
                    color = Color(0xFF38BDF8).copy(alpha = 0.25f + smoothRms * 0.25f),
                    radius = baseRadius + smoothRms * 26.dp.toPx(),
                    center = center
                )
            }

            Surface(
                shape = CircleShape,
                color = Color(0xFFEF4444),
                shadowElevation = 14.dp,
                modifier = Modifier
                    .size(104.dp)
                    .scale(1f + smoothRms * 0.08f)
                    .clip(CircleShape)
                    .clickable { onStopListening() }
                    .testTag("voice_active_mic_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "Escuchando gasto",
                        tint = Color.White,
                        modifier = Modifier.size(46.dp)
                    )
                }
            }
        }

        // Live transcription or example hint
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF1E293B).copy(alpha = 0.85f),
            border = BorderStroke(1.dp, Color(0xFF334155)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (partialTranscript.isNotBlank()) {
                    Text(
                        text = "\"$partialTranscript\"",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF38BDF8),
                        textAlign = TextAlign.Center
                    )
                } else {
                    Text(
                        text = "Di por ejemplo:",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF94A3B8)
                    )
                    Text(
                        text = "\"300 de prensado 4.5 de leche y 2 kg de manteca\"",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Puedes dictar 1 o varios gastos en la misma frase",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFCBD5E1),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // 1-tap quick test chips when parked
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            listOf("4 de leche", "Pagué 300 de gasolina").forEachIndexed { idx, phrase ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1E293B),
                    border = BorderStroke(1.dp, Color(0xFF334155)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectQuickPhrase(phrase) }
                        .testTag("voice_car_quick_chip_$idx")
                ) {
                    Text(
                        text = phrase,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFCBD5E1),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceReviewAutoSaveContent(
    parsed: ParsedVoiceExpense,
    isEditing: Boolean,
    autoSaveEnabled: Boolean,
    autoSaveProgress: Float,
    onUpdateParsed: (ParsedVoiceExpense) -> Unit,
    onEnterEditMode: () -> Unit,
    onSaveNow: (ParsedVoiceExpense) -> Unit,
    onCancelAndRetry: () -> Unit
) {
    var editReason by remember(parsed.rawTranscript, isEditing) { mutableStateOf(parsed.reason) }
    var editAmount by remember(parsed.rawTranscript, isEditing) {
        mutableStateOf(
            if (parsed.amount > 0.0) {
                if (parsed.amount % 1.0 == 0.0) parsed.amount.toLong().toString()
                else String.format(Locale.US, "%.2f", parsed.amount)
            } else {
                ""
            }
        )
    }
    var editCategory by remember(parsed.rawTranscript, isEditing) { mutableStateOf(parsed.category) }
    var editStatus by remember(parsed.rawTranscript, isEditing) { mutableStateOf(parsed.paymentStatus) }

    val isPending = parsed.paymentStatus == PaymentStatus.PENDING
    val statusBadgeColor = if (isPending) AmberPending else VoiceSuccessGreen

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .testTag("voice_review_card"),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
        border = BorderStroke(1.5.dp, if (isPending) AmberPending.copy(alpha = 0.6f) else VoiceSuccessGreen.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!isEditing) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = statusBadgeColor.copy(alpha = 0.18f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                val nextStatus = if (isPending) PaymentStatus.PAID else PaymentStatus.PENDING
                                onUpdateParsed(parsed.copy(paymentStatus = nextStatus))
                            }
                    ) {
                        Text(
                            text = if (isPending) "Pendiente" else "Pagado",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = statusBadgeColor,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF0F172A)
                    ) {
                        Text(
                            text = parsed.category,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF93C5FD),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = parsed.reason,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "$${LedgerViewModel.formatAmount(parsed.amount)}",
                        style = MaterialTheme.typography.displaySmall,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFF87171)
                    )
                    if (parsed.calculationSummary.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF0F172A),
                            border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = parsed.calculationSummary,
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF7DD3FC),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    if (parsed.rawTranscript.isNotBlank()) {
                        Text(
                            text = "\"${parsed.rawTranscript}\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF94A3B8),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                if (autoSaveEnabled) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { autoSaveProgress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = VoiceSuccessGreen,
                            trackColor = Color(0xFF0F172A),
                            strokeCap = StrokeCap.Round
                        )
                        Text(
                            text = "Guardando automáticamente...",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF34D399),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Giant car-friendly action buttons
                Button(
                    onClick = { onSaveNow(parsed) },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoiceSuccessGreen,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("voice_save_now_button")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Guardar ahora", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancelAndRetry,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, Color(0xFFEF4444)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFCA5A5)),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("voice_cancel_retry_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cancelar", fontWeight = FontWeight.Bold)
                    }

                    FilledTonalButton(
                        onClick = onEnterEditMode,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("voice_edit_parsed_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Editar", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Text(
                    text = "Ajustar gasto",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                OutlinedTextField(
                    value = editReason,
                    onValueChange = { editReason = it },
                    label = { Text("Concepto") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = editAmount,
                    onValueChange = { editAmount = it },
                    label = { Text("Monto ($)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = editCategory,
                    onValueChange = { editCategory = it },
                    label = { Text("Categoría") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = editStatus == PaymentStatus.PAID,
                        onClick = { editStatus = PaymentStatus.PAID },
                        label = { Text("Pagado") }
                    )
                    FilterChip(
                        selected = editStatus == PaymentStatus.PENDING,
                        onClick = { editStatus = PaymentStatus.PENDING },
                        label = { Text("Pendiente") }
                    )
                }

                val parsedEditAmount = roundQuantity2Decimals(
                    editAmount.replace(",", "").trim().toDoubleOrNull() ?: 0.0
                )
                Button(
                    onClick = {
                        val prod = parsed.matchedProduct
                        val updatedQty = if (prod != null && !prod.isFreeSale && prod.pricePerUnit > 0.0) {
                            roundQuantity2Decimals(parsedEditAmount / prod.pricePerUnit)
                        } else {
                            parsed.quantity
                        }
                        val updatedSummary = if (prod != null && !prod.isFreeSale && prod.pricePerUnit > 0.0 && updatedQty > 0.0) {
                            val qtyStr = formatQuantityMax2Decimals(updatedQty)
                            val unitPlural = translateUnitToSpanish(prod.unit, updatedQty)
                            val unitBase = translateUnitToSpanish(prod.unit, 1.0)
                            "$qtyStr $unitPlural • $${LedgerViewModel.formatAmount(prod.pricePerUnit)}/$unitBase"
                        } else {
                            parsed.calculationSummary
                        }
                        onSaveNow(
                            parsed.copy(
                                reason = editReason.trim().ifBlank { "Gasto por voz" },
                                amount = parsedEditAmount,
                                category = editCategory.trim().ifBlank { "Transporte" },
                                paymentStatus = editStatus,
                                quantity = updatedQty,
                                calculationSummary = updatedSummary
                            )
                        )
                    },
                    enabled = parsedEditAmount > 0.0 && editReason.isNotBlank(),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VoiceSuccessGreen),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Guardar gasto", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }
    }
}

@Composable
private fun VoiceMultiReviewAutoSaveContent(
    items: List<ParsedVoiceExpense>,
    rawTranscript: String,
    autoSaveEnabled: Boolean,
    autoSaveProgress: Float,
    onToggleItemStatus: (Int) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onSaveAllNow: (List<ParsedVoiceExpense>) -> Unit,
    onCancelAndRetry: () -> Unit
) {
    val totalAmount = roundQuantity2Decimals(items.sumOf { it.amount })

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .testTag("voice_multi_review_card"),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
        border = BorderStroke(1.5.dp, Color(0xFF38BDF8).copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF38BDF8).copy(alpha = 0.18f)
                ) {
                    Text(
                        text = "${items.size} gastos detectados",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF7DD3FC),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Text(
                    text = "Total $${LedgerViewModel.formatAmount(totalAmount)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFF87171)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items.forEachIndexed { idx, item ->
                    val isPending = item.paymentStatus == PaymentStatus.PENDING
                    val badgeColor = if (isPending) AmberPending else VoiceSuccessGreen
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF0F172A),
                        border = BorderStroke(1.dp, Color(0xFF334155)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = item.reason,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (item.calculationSummary.isNotBlank()) {
                                    Text(
                                        text = item.calculationSummary,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = Color(0xFF7DD3FC)
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = badgeColor.copy(alpha = 0.18f),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onToggleItemStatus(idx) }
                                    ) {
                                        Text(
                                            text = if (isPending) "Pendiente" else "Pagado",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = badgeColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Text(
                                        text = item.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF94A3B8)
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "$${LedgerViewModel.formatAmount(item.amount)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFFF87171)
                                )
                                IconButton(
                                    onClick = { onRemoveItem(idx) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Quitar gasto",
                                        tint = Color(0xFF94A3B8),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (rawTranscript.isNotBlank()) {
                Text(
                    text = "\"$rawTranscript\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF94A3B8),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (autoSaveEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(
                        progress = { autoSaveProgress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = VoiceSuccessGreen,
                        trackColor = Color(0xFF0F172A),
                        strokeCap = StrokeCap.Round
                    )
                    Text(
                        text = "Guardando ${items.size} gastos automáticamente...",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF34D399),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Button(
                onClick = { onSaveAllNow(items) },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VoiceSuccessGreen,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("voice_save_all_now_button")
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Guardar ${items.size} gastos", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            }

            OutlinedButton(
                onClick = onCancelAndRetry,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.2.dp, Color(0xFFEF4444)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFCA5A5)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("voice_multi_cancel_retry_button")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Cancelar y dictar de nuevo", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun VoiceSavedConfirmationContent(
    items: List<ParsedVoiceExpense>,
    onDictateAnother: () -> Unit,
    onCloseNow: () -> Unit
) {
    val totalAmount = roundQuantity2Decimals(items.sumOf { it.amount })
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .testTag("voice_saved_confirmation")
    ) {
        Surface(
            shape = CircleShape,
            color = VoiceSuccessGreen,
            shadowElevation = 14.dp,
            modifier = Modifier.size(92.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Gastos guardados",
                    tint = Color.White,
                    modifier = Modifier.size(48.dp)
                )
            }
        }

        Text(
            text = if (items.size == 1) "¡Gasto guardado!" else "¡${items.size} gastos guardados!",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF34D399)
        )

        if (items.size == 1) {
            val parsed = items.first()
            Text(
                text = "${parsed.reason} • $${LedgerViewModel.formatAmount(parsed.amount)}",
                style = MaterialTheme.typography.titleLarge,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            if (parsed.calculationSummary.isNotBlank()) {
                Text(
                    text = parsed.calculationSummary,
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = JetBrainsMonoFamily,
                    color = Color(0xFF7DD3FC),
                    textAlign = TextAlign.Center
                )
            }

            Text(
                text = "${parsed.category} • ${if (parsed.paymentStatus == PaymentStatus.PENDING) "Pendiente" else "Pagado"}",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF94A3B8)
            )
        } else {
            Text(
                text = "Total $${LedgerViewModel.formatAmount(totalAmount)}",
                style = MaterialTheme.typography.titleLarge,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF1E293B),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.reason,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "${item.category} • ${if (item.paymentStatus == PaymentStatus.PENDING) "Pendiente" else "Pagado"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                            Text(
                                text = "$${LedgerViewModel.formatAmount(item.amount)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF34D399)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onDictateAnother,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.2.dp, Color(0xFF38BDF8)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF7DD3FC)),
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .testTag("voice_dictate_another_button")
            ) {
                Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Dictar otro", fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = onCloseNow,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334155)),
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
            ) {
                Text("Listo", fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

@Composable
private fun VoiceErrorContent(
    message: String,
    lastTranscript: String,
    onRetryVoice: () -> Unit,
    onEditManually: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = Color(0xFF7F1D1D),
            modifier = Modifier.size(84.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = null,
                    tint = Color(0xFFFCA5A5),
                    modifier = Modifier.size(38.dp)
                )
            }
        }

        Text(
            text = message,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            textAlign = TextAlign.Center
        )

        Button(
            onClick = onRetryVoice,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8), contentColor = Color(0xFF0F172A)),
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .testTag("voice_retry_button")
        ) {
            Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Hablar de nuevo", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
        }

        if (lastTranscript.isNotBlank()) {
            OutlinedButton(
                onClick = onEditManually,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color(0xFF475569)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFCBD5E1)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Completar manualmente")
            }
        }
    }
}
