package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import com.example.assistant.AssistantChatMessage
import com.example.assistant.CustomAssistantPrompt
import com.example.assistant.QuickCommandFloatingIconStyle
import com.example.assistant.QuickCommandNotificationManager
import com.example.assistant.WhatsAppAssistantMessage
import com.example.assistant.WhatsAppAssistantStorage
import com.example.assistant.WhatsAppCommandProcessor
import com.example.assistant.WhatsAppConnectionConfig
import com.example.assistant.WhatsAppNotificationListenerService
import com.example.data.repository.LedgerRepository
import com.example.ui.components.FloatingCommandIconStylePreviewOrb
import com.example.ui.components.SafeModalDialog
import com.example.ui.viewmodel.LedgerDashboardData
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private val AutoResponderDarkTeal = Color(0xFF075E54)
private val AutoResponderTeal = Color(0xFF128C7E)
private val AutoResponderAccentGreen = Color(0xFF25D366)
private val WhatsAppBubbleIncoming = Color(0xFFFFFFFF)
private val WhatsAppBubbleOutgoing = Color(0xFFDCF8C6)
private val WhatsAppChatBackground = Color(0xFFECE5DD)

@Composable
fun AssistantScreen(
    currentUserId: String,
    data: LedgerDashboardData,
    isProcessing: Boolean = false,
    onSendMessage: suspend (String, WhatsAppConnectionConfig) -> AssistantChatMessage = { _, _ ->
        AssistantChatMessage(text = "", isFromUser = false)
    }
) {
    val context = LocalContext.current
    val repository = remember(context) {
        val databaseId = context.getString(com.example.R.string.firestore_database_id)
        val db = com.google.firebase.firestore.FirebaseFirestore.getInstance(databaseId)
        LedgerRepository.enableOfflinePersistenceSafely(db)
        LedgerRepository(db)
    }
    AssistantScreen(
        currentUserId = currentUserId,
        dashboardData = data,
        repository = repository
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AssistantScreen(
    currentUserId: String,
    dashboardData: LedgerDashboardData,
    repository: LedgerRepository,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var messages by remember(currentUserId) {
        mutableStateOf(WhatsAppAssistantStorage.loadMessages(context, currentUserId))
    }
    var config by remember(currentUserId) {
        mutableStateOf(WhatsAppAssistantStorage.loadConfig(context))
    }
    var customPrompts by remember(currentUserId) {
        mutableStateOf(WhatsAppAssistantStorage.loadCustomPrompts(currentUserId, context))
    }
    var inputText by rememberSaveable { mutableStateOf("") }
    var isProcessing by remember { mutableStateOf(false) }
    var showSettingsDialog by rememberSaveable { mutableStateOf(false) }
    var showPromptsDialog by rememberSaveable { mutableStateOf(false) }
    var editingRuleItem by remember { mutableStateOf<CustomAssistantPrompt?>(null) }
    var scanStatusBanner by remember { mutableStateOf<String?>(null) }

    // 0 = Reglas, 1 = Simulador WA, 2 = Flujo Visual (Cómo funciona)
    var selectedAssistantTab by rememberSaveable { mutableIntStateOf(0) }

    // Rules Filter & Search State
    var rulesSearchQuery by rememberSaveable { mutableStateOf("") }
    var selectedRuleFilter by rememberSaveable { mutableStateOf("ALL") } // ALL, ACTIVE, INACTIVE, CUSTOM
    var inlineVariationPromptId by rememberSaveable { mutableStateOf<String?>(null) }
    var inlineVariationInput by rememberSaveable { mutableStateOf("") }

    var isNotificationListenerEnabled by remember {
        mutableStateOf(WhatsAppAssistantStorage.isNotificationListenerEnabled(context))
    }
    var lastNotificationStatus by remember {
        mutableStateOf(WhatsAppAssistantStorage.loadLastNotificationStatus(context))
    }

    val listState = rememberLazyListState()

    val commandProcessor = remember(currentUserId, repository) {
        WhatsAppCommandProcessor(
            repository = repository,
            currentUserId = currentUserId,
            appContext = context.applicationContext
        )
    }

    val isQuickCommandBarEnabled by QuickCommandNotificationManager.enabledFlow.collectAsState()
    val selectedFloatingIconStyle by QuickCommandNotificationManager.selectedIconStyleFlow.collectAsState()
    val assistantQuickNotifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        QuickCommandNotificationManager.setEnabled(context, granted)
    }

    DisposableEffect(lifecycleOwner, currentUserId) {
        QuickCommandNotificationManager.isEnabled(context)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isNotificationListenerEnabled =
                    WhatsAppAssistantStorage.isNotificationListenerEnabled(context)
                lastNotificationStatus =
                    WhatsAppAssistantStorage.loadLastNotificationStatus(context)
                messages = WhatsAppAssistantStorage.loadMessages(context, currentUserId)
                customPrompts = WhatsAppAssistantStorage.loadCustomPrompts(currentUserId, context)
                QuickCommandNotificationManager.isEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Background sync for incoming WhatsApp notifications
    LaunchedEffect(currentUserId, isNotificationListenerEnabled) {
        while (true) {
            delay(2500L)
            val latestMessages = WhatsAppAssistantStorage.loadMessages(context, currentUserId)
            if (latestMessages.size != messages.size ||
                latestMessages.lastOrNull()?.id != messages.lastOrNull()?.id
            ) {
                messages = latestMessages
            }
            val latestStatus = WhatsAppAssistantStorage.loadLastNotificationStatus(context)
            if (latestStatus != lastNotificationStatus) {
                lastNotificationStatus = latestStatus
            }
        }
    }

    LaunchedEffect(messages.size, selectedAssistantTab) {
        if (messages.isNotEmpty() && selectedAssistantTab == 1) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    fun sendMessage(rawCommand: String) {
        val trimmed = rawCommand.trim()
        if (trimmed.isBlank() || isProcessing) return

        inputText = ""
        isProcessing = true

        val userMsg = WhatsAppAssistantMessage(
            senderPhone = config.personalSenderPhoneNumber,
            senderName = "Tú (Simulador WA)",
            text = trimmed,
            isFromUser = true,
            timestampMillis = System.currentTimeMillis()
        )
        messages = WhatsAppAssistantStorage.appendMessage(currentUserId, userMsg, context)

        coroutineScope.launch {
            try {
                val result = commandProcessor.processIncomingMessage(
                    rawMessage = trimmed,
                    dashboardData = dashboardData,
                    config = config
                )
                val assistantReply = WhatsAppAssistantMessage(
                    senderPhone = config.businessPhoneNumber,
                    senderName = "AutoResponder • Gorditas",
                    text = result.replyText,
                    isFromUser = false,
                    timestampMillis = System.currentTimeMillis(),
                    actionBadges = result.actionBadges,
                    isError = result.isError
                )
                messages = WhatsAppAssistantStorage.appendMessage(currentUserId, assistantReply, context)
            } catch (e: Exception) {
                val errorReply = WhatsAppAssistantMessage(
                    senderPhone = config.businessPhoneNumber,
                    senderName = "AutoResponder • Gorditas",
                    text = "Error al procesar el comando: ${e.localizedMessage ?: "Error desconocido"}",
                    isFromUser = false,
                    timestampMillis = System.currentTimeMillis(),
                    isError = true
                )
                messages = WhatsAppAssistantStorage.appendMessage(currentUserId, errorReply, context)
            } finally {
                isProcessing = false
            }
        }
    }

    fun openNotificationSettings() {
        try {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    fun openWhatsAppBusinessChat() {
        try {
            val digits = config.businessPhoneNumber.filter { it.isDigit() }
            val uri = Uri.parse("https://wa.me/$digits")
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    val activeRulesCount = remember(customPrompts) { customPrompts.count { it.enabled } }
    val inactiveRulesCount = customPrompts.size - activeRulesCount
    val customCreatedCount = remember(customPrompts) {
        customPrompts.count { !it.id.startsWith("default_") }
    }
    val safeSelectedTab = selectedAssistantTab.coerceIn(0, 2)

    val availableCategories = remember(dashboardData.categories) {
        val fromDb = dashboardData.categories.map { it.name.trim() }.filter { it.isNotBlank() }
        (listOf("Inversión", "Operación", "Transporte", "Venta", "Plan de Pagos", "Nómina", "Resumen") + fromDb).distinct()
    }
    val availableConcepts = remember(dashboardData.pointsOfSale, dashboardData.investmentProducts, dashboardData.paymentPlans) {
        val posNames = dashboardData.pointsOfSale.map { it.name.trim() }.filter { it.isNotBlank() }
        val prodNames = dashboardData.investmentProducts.map { it.name.trim() }.filter { it.isNotBlank() }
        val planNames = dashboardData.paymentPlans.map { it.plan.name.trim() }.filter { it.isNotBlank() }
        (listOf("{{concepto}}", "{{punto_venta}}", "{{producto}}") + posNames + prodNames + planNames).distinct()
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("assistant_screen"),
        floatingActionButton = {
            if (safeSelectedTab == 0 || safeSelectedTab == 2) {
                FloatingActionButton(
                    onClick = {
                        editingRuleItem = null
                        showPromptsDialog = true
                    },
                    containerColor = AutoResponderAccentGreen,
                    contentColor = Color(0xFF05382F),
                    modifier = Modifier.testTag("fab_new_assistant_rule")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Nueva Regla")
                        Text(
                            text = "Nueva Regla",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            // 1. Clean 2-Row Top Header
            AutoResponderTopBar(
                config = config,
                isNotificationListenerEnabled = isNotificationListenerEnabled,
                activeRulesCount = activeRulesCount,
                totalRulesCount = customPrompts.size,
                onToggleMasterSwitch = { enabled ->
                    val updated = config.copy(autoProcessNotifications = enabled)
                    config = updated
                    WhatsAppAssistantStorage.saveConfig(context, updated)
                },
                onOpenNewRuleModal = {
                    editingRuleItem = null
                    showPromptsDialog = true
                },
                onOpenSettings = { showSettingsDialog = true },
                onOpenNotificationAccess = { openNotificationSettings() },
                onScanActiveNotifications = {
                    val scanned = WhatsAppNotificationListenerService.triggerActiveNotificationsScan()
                    messages = WhatsAppAssistantStorage.loadMessages(context, currentUserId)
                    scanStatusBanner = if (scanned) {
                        "Escaneo completado: notificaciones activas de WhatsApp revisadas."
                    } else {
                        "Activa primero el permiso de lectura de notificaciones para escanear WhatsApp."
                    }
                },
                onOpenWhatsApp = { openWhatsAppBusinessChat() },
                onClearHistory = {
                    messages = WhatsAppAssistantStorage.clearMessages(currentUserId, context)
                }
            )

            // 2. 3-Tab Navigation Bar: Reglas | Simulador WA | Flujo Visual
            TabRow(
                selectedTabIndex = safeSelectedTab,
                containerColor = AutoResponderDarkTeal,
                contentColor = Color.White,
                indicator = { tabPositions ->
                    if (safeSelectedTab < tabPositions.size) {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[safeSelectedTab]),
                            height = 3.dp,
                            color = AutoResponderAccentGreen
                        )
                    }
                }
            ) {
                Tab(
                    selected = safeSelectedTab == 0,
                    onClick = { selectedAssistantTab = 0 },
                    modifier = Modifier.testTag("tab_assistant_rules"),
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Rule,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Reglas (${customPrompts.size})",
                                fontWeight = if (safeSelectedTab == 0) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                )
                Tab(
                    selected = safeSelectedTab == 1,
                    onClick = { selectedAssistantTab = 1 },
                    modifier = Modifier.testTag("tab_whatsapp_chat"),
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SmartToy,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Simulador WA",
                                fontWeight = if (safeSelectedTab == 1) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                )
                Tab(
                    selected = safeSelectedTab == 2,
                    onClick = { selectedAssistantTab = 2 },
                    modifier = Modifier.testTag("tab_assistant_visual_flow"),
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountTree,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Cómo Funciona",
                                fontWeight = if (safeSelectedTab == 2) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                )
            }

            // Compact control to toggle the Quick-Command box in Android's notification bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("assistant_quick_notif_bar_strip")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FloatingCommandIconStylePreviewOrb(
                            style = selectedFloatingIconStyle,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = "Botón flotante (${selectedFloatingIconStyle.title})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Switch(
                        checked = isQuickCommandBarEnabled,
                        onCheckedChange = { enabled ->
                            QuickCommandNotificationManager.setEnabled(context, enabled)
                            if (enabled && !QuickCommandNotificationManager.canDrawSystemOverlay(context)) {
                                QuickCommandNotificationManager.requestSystemOverlayPermission(context)
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Color(0xFF0284C7)
                        ),
                        modifier = Modifier.testTag("assistant_quick_notif_bar_switch")
                    )
                }
            }

            // Optional Notification Permission Warning Banner
            AnimatedVisibility(visible = !isNotificationListenerEnabled) {
                NotificationPermissionBanner(
                    onActivateClick = { openNotificationSettings() }
                )
            }

            // Optional Scan Status Banner
            AnimatedVisibility(visible = scanStatusBanner != null) {
                scanStatusBanner?.let { bannerText ->
                    Surface(
                        color = Color(0xFFE8F5E9),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = bannerText,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF1B5E20),
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { scanStatusBanner = null }) {
                                Text("OK", fontWeight = FontWeight.Bold, color = AutoResponderDarkTeal)
                            }
                        }
                    }
                }
            }

            // 3. Main Content Area by Selected Tab
            when (safeSelectedTab) {
                0 -> {
                    val filteredRules = remember(customPrompts, rulesSearchQuery, selectedRuleFilter) {
                        customPrompts.filter { rule ->
                            val matchesFilter = when (selectedRuleFilter) {
                                "ACTIVE" -> rule.enabled
                                "INACTIVE" -> !rule.enabled
                                "CUSTOM" -> !rule.id.startsWith("default_")
                                else -> true
                            }
                            if (!matchesFilter) return@filter false
                            if (rulesSearchQuery.isBlank()) return@filter true
                            val q = rulesSearchQuery.trim().lowercase(Locale.getDefault())
                            rule.displayTitle().lowercase(Locale.getDefault()).contains(q) ||
                                rule.triggerExample.lowercase(Locale.getDefault()).contains(q) ||
                                rule.triggerVariations.any { it.lowercase(Locale.getDefault()).contains(q) } ||
                                rule.defaultConcept.lowercase(Locale.getDefault()).contains(q) ||
                                rule.defaultCategory.lowercase(Locale.getDefault()).contains(q) ||
                                rule.expectedResponseTemplate.lowercase(Locale.getDefault()).contains(q)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(Color(0xFFF4F6F8))
                    ) {
                        // Compact Search & Filter Bar
                        Surface(
                            color = Color.White,
                            shadowElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedTextField(
                                    value = rulesSearchQuery,
                                    onValueChange = { rulesSearchQuery = it },
                                    placeholder = {
                                        Text(
                                            "Buscar regla, frase, categoría o respuesta...",
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Search,
                                            contentDescription = null,
                                            tint = AutoResponderDarkTeal,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    trailingIcon = {
                                        if (rulesSearchQuery.isNotBlank()) {
                                            IconButton(onClick = { rulesSearchQuery = "" }) {
                                                Icon(
                                                    Icons.Default.Close,
                                                    contentDescription = "Limpiar búsqueda",
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("rules_search_input")
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilterChip(
                                        selected = selectedRuleFilter == "ALL",
                                        onClick = { selectedRuleFilter = "ALL" },
                                        label = {
                                            Text(
                                                "Todas (${customPrompts.size})",
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = AutoResponderDarkTeal.copy(alpha = 0.14f),
                                            selectedLabelColor = AutoResponderDarkTeal
                                        )
                                    )
                                    FilterChip(
                                        selected = selectedRuleFilter == "ACTIVE",
                                        onClick = { selectedRuleFilter = "ACTIVE" },
                                        label = {
                                            Text(
                                                "Activas ($activeRulesCount)",
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = AutoResponderTeal.copy(alpha = 0.15f),
                                            selectedLabelColor = AutoResponderDarkTeal
                                        )
                                    )
                                    if (customCreatedCount > 0) {
                                        FilterChip(
                                            selected = selectedRuleFilter == "CUSTOM",
                                            onClick = { selectedRuleFilter = "CUSTOM" },
                                            label = {
                                                Text(
                                                    "Mis Reglas ($customCreatedCount)",
                                                    fontSize = 12.sp,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = AutoResponderAccentGreen.copy(alpha = 0.22f),
                                                selectedLabelColor = AutoResponderDarkTeal
                                            )
                                        )
                                    }
                                    if (inactiveRulesCount > 0) {
                                        FilterChip(
                                            selected = selectedRuleFilter == "INACTIVE",
                                            onClick = { selectedRuleFilter = "INACTIVE" },
                                            label = {
                                                Text(
                                                    "Pausadas ($inactiveRulesCount)",
                                                    fontSize = 12.sp,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        )
                                    }
                                    AssistChip(
                                        onClick = {
                                            customPrompts = WhatsAppAssistantStorage.restoreDefaultRules(currentUserId, context)
                                        },
                                        label = {
                                            Text(
                                                "Restaurar base",
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.Refresh,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        // Rules List
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            contentPadding = PaddingValues(top = 10.dp, bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(
                                items = filteredRules,
                                key = { it.id }
                            ) { rule ->
                                AutoResponderRuleCard(
                                    rule = rule,
                                    isInlineAddingVariation = inlineVariationPromptId == rule.id,
                                    inlineVariationText = if (inlineVariationPromptId == rule.id) inlineVariationInput else "",
                                    onInlineVariationTextChange = { inlineVariationInput = it },
                                    onStartInlineAddVariation = {
                                        inlineVariationPromptId = if (inlineVariationPromptId == rule.id) null else rule.id
                                        inlineVariationInput = ""
                                    },
                                    onConfirmInlineAddVariation = { newVar ->
                                        val cleanVar = newVar.trim()
                                        if (cleanVar.isNotBlank()) {
                                            val updatedVars = (rule.triggerVariations + cleanVar).distinct()
                                            val updatedRule = rule.copy(triggerVariations = updatedVars)
                                            customPrompts = WhatsAppAssistantStorage.upsertCustomPrompt(
                                                userId = currentUserId,
                                                prompt = updatedRule,
                                                context = context
                                            )
                                            inlineVariationInput = ""
                                            inlineVariationPromptId = null
                                        }
                                    },
                                    onRemoveVariation = { varToRemove ->
                                        val updatedVars = rule.triggerVariations.filterNot { it == varToRemove }
                                        val updatedRule = rule.copy(triggerVariations = updatedVars)
                                        customPrompts = WhatsAppAssistantStorage.upsertCustomPrompt(
                                            userId = currentUserId,
                                            prompt = updatedRule,
                                            context = context
                                        )
                                    },
                                    onToggleEnabled = { enabled ->
                                        val updatedRule = rule.copy(enabled = enabled)
                                        customPrompts = WhatsAppAssistantStorage.upsertCustomPrompt(
                                            userId = currentUserId,
                                            prompt = updatedRule,
                                            context = context
                                        )
                                    },
                                    onEditRule = {
                                        editingRuleItem = rule
                                        showPromptsDialog = true
                                    },
                                    onDuplicateRule = {
                                        val duplicated = rule.copy(
                                            id = UUID.randomUUID().toString(),
                                            title = "${rule.displayTitle()} (Copia)",
                                            ruleSource = CustomAssistantPrompt.SOURCE_MANUAL
                                        )
                                        editingRuleItem = duplicated
                                        showPromptsDialog = true
                                    },
                                    onTestRuleInSimulator = { phraseToTest ->
                                        selectedAssistantTab = 1
                                        sendMessage(phraseToTest)
                                    },
                                    onDeleteRule = {
                                        customPrompts = WhatsAppAssistantStorage.deleteCustomPrompt(
                                            userId = currentUserId,
                                            promptId = rule.id,
                                            context = context
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                1 -> {
                    // TAB 1: WHATSAPP BUSINESS SIMULATOR WITH LIVE EXECUTION TRACE
                    QuickCommandSuggestionsRow(
                        customPrompts = customPrompts,
                        onSelectCommand = { cmd -> sendMessage(cmd) }
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(WhatsAppChatBackground)
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            contentPadding = PaddingValues(vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(
                                items = messages,
                                key = { it.id }
                            ) { message ->
                                WhatsAppChatBubble(message = message)
                            }
                        }
                    }

                    WhatsAppComposerBar(
                        inputText = inputText,
                        onInputChange = { inputText = it },
                        isProcessing = isProcessing,
                        onSend = { sendMessage(inputText) }
                    )
                }

                else -> {
                    // TAB 2: VISUAL ARCHITECTURE & HOW THE ASSISTANT WORKS
                    AssistantVisualArchitectureView(
                        config = config,
                        isNotificationListenerEnabled = isNotificationListenerEnabled,
                        lastNotificationStatus = lastNotificationStatus,
                        activeRulesCount = activeRulesCount,
                        totalRulesCount = customPrompts.size,
                        customCreatedCount = customCreatedCount,
                        pointsOfSaleCount = dashboardData.pointsOfSale.size,
                        productsCount = dashboardData.investmentProducts.size,
                        plansCount = dashboardData.paymentPlans.size,
                        onOpenNotificationSettings = { openNotificationSettings() },
                        onOpenConnectionSettings = { showSettingsDialog = true },
                        onCreateNewRule = {
                            editingRuleItem = null
                            showPromptsDialog = true
                        },
                        onGoToSimulatorWithCommand = { sampleCmd ->
                            selectedAssistantTab = 1
                            sendMessage(sampleCmd)
                        }
                    )
                }
            }
        }
    }

    if (showSettingsDialog) {
        WhatsAppConnectionSettingsDialog(
            initialConfig = config,
            isNotificationListenerEnabled = isNotificationListenerEnabled,
            onDismiss = { showSettingsDialog = false },
            onOpenNotificationSettings = { openNotificationSettings() },
            onSave = { updatedConfig ->
                config = updatedConfig
                WhatsAppAssistantStorage.saveConfig(context, updatedConfig)
                showSettingsDialog = false
            }
        )
    }

    if (showPromptsDialog) {
        CustomPromptsManagerDialog(
            initialEditingPrompt = editingRuleItem,
            prompts = customPrompts,
            availableCategories = availableCategories,
            availableConcepts = availableConcepts,
            onDismiss = {
                showPromptsDialog = false
                editingRuleItem = null
            },
            onSavePrompt = { prompt ->
                customPrompts = WhatsAppAssistantStorage.upsertCustomPrompt(
                    userId = currentUserId,
                    prompt = prompt,
                    context = context
                )
            },
            onSaveAndTestPrompt = { prompt, testPhrase ->
                customPrompts = WhatsAppAssistantStorage.upsertCustomPrompt(
                    userId = currentUserId,
                    prompt = prompt,
                    context = context
                )
                showPromptsDialog = false
                editingRuleItem = null
                selectedAssistantTab = 1
                sendMessage(testPhrase)
            }
        )
    }
}

/**
 * Visual Step-by-Step Pipeline & Interactive Guide showing how the WhatsApp Assistant operates
 * from notification reception to rule matching, database execution, and automated reply.
 */
@Composable
private fun AssistantVisualArchitectureView(
    config: WhatsAppConnectionConfig,
    isNotificationListenerEnabled: Boolean,
    lastNotificationStatus: String,
    activeRulesCount: Int,
    totalRulesCount: Int,
    customCreatedCount: Int,
    pointsOfSaleCount: Int,
    productsCount: Int,
    plansCount: Int,
    onOpenNotificationSettings: () -> Unit,
    onOpenConnectionSettings: () -> Unit,
    onCreateNewRule: () -> Unit,
    onGoToSimulatorWithCommand: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF4F6F8)),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Live System Pipeline Header Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, AutoResponderTeal.copy(alpha = 0.28f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = AutoResponderDarkTeal.copy(alpha = 0.12f),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.AccountTree,
                                        contentDescription = null,
                                        tint = AutoResponderDarkTeal,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Arquitectura en Tiempo Real",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF05382F)
                                )
                                Text(
                                    text = "Flujo visual de extremo a extremo sin tocar código APK",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF455A64)
                                )
                            }
                        }
                    }

                    if (lastNotificationStatus.isNotBlank()) {
                        Surface(
                            color = Color(0xFFE8F5E9),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = null,
                                    tint = AutoResponderDarkTeal,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Último evento WA: $lastNotificationStatus",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF1B5E20)
                                )
                            }
                        }
                    }

                    // 4-Stage Visual Pipeline
                    VisualPipelineStageCard(
                        stepNumber = "1",
                        title = "Puente de Notificación WhatsApp",
                        subtitle = if (isNotificationListenerEnabled) {
                            "Conectado • Escuchando mensajes entrantes en segundo plano"
                        } else {
                            "Permiso pendiente • Toca para activar lectura de notificaciones"
                        },
                        statusBadge = if (isNotificationListenerEnabled) "ONLINE" else "ACTIVAR",
                        isHealthy = isNotificationListenerEnabled,
                        icon = Icons.Default.NotificationsActive,
                        onClick = onOpenNotificationSettings
                    )

                    VisualPipelineConnector()

                    VisualPipelineStageCard(
                        stepNumber = "2",
                        title = "Filtro de Seguridad y Remitente",
                        subtitle = if (config.restrictToSenderNumber) {
                            "Autorizado: ${config.personalSenderContactName} (${WhatsAppConnectionConfig.formatPhoneDisplay(config.personalSenderPhoneNumber)})"
                        } else {
                            "Modo abierto: procesa cualquier remitente"
                        },
                        statusBadge = if (config.restrictToSenderNumber) "PROTEGIDO" else "ABIERTO",
                        isHealthy = true,
                        icon = Icons.Default.VerifiedUser,
                        onClick = onOpenConnectionSettings
                    )

                    VisualPipelineConnector()

                    VisualPipelineStageCard(
                        stepNumber = "3",
                        title = "Motor de Reglas y Prioridad",
                        subtitle = "$activeRulesCount reglas activas ($customCreatedCount creadas por ti tienen prioridad #1 al pie de la letra)",
                        statusBadge = "SMART + EXACTA",
                        isHealthy = activeRulesCount > 0,
                        icon = Icons.Default.Bolt,
                        onClick = onCreateNewRule
                    )

                    VisualPipelineConnector()

                    VisualPipelineStageCard(
                        stepNumber = "4",
                        title = "Base de Datos + Respuesta Directa",
                        subtitle = "Conectado a $pointsOfSaleCount puntos de venta, $productsCount insumos y $plansCount planes de pago",
                        statusBadge = "SINCRONIZADO",
                        isHealthy = true,
                        icon = Icons.Default.Storage,
                        onClick = null
                    )
                }
            }
        }

        // 2. How Rule Matching Works Visually (Smart vs Contains vs Exact)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE0E0E0)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "¿Cómo interpreta tus mensajes?",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF05382F)
                    )

                    VisualMatchModeExplanationRow(
                        badge = "Smart Match",
                        description = "Entiende variaciones de orden, montos ($), fechas (ayer, lunes, 4 sept) y reemplaza dinámicamente productos o puntos de venta.",
                        exampleIn = "\"pague $300 de manteca\"  ↔  \"manteca 450 pagado\""
                    )
                    HorizontalDivider(color = Color(0xFFEEEEEE))
                    VisualMatchModeExplanationRow(
                        badge = "Contiene",
                        description = "Se activa siempre que el mensaje incluya la palabra o frase clave, sin importar qué más escribas antes o después.",
                        exampleIn = "Frase: \"corte diario\"  →  \"pasame el corte diario por favor\""
                    )
                    HorizontalDivider(color = Color(0xFFEEEEEE))
                    VisualMatchModeExplanationRow(
                        badge = "Exacta",
                        description = "Cumple la orden únicamente cuando el mensaje coincide palabra por palabra (permitiendo cambiar el número o monto).",
                        exampleIn = "Frase: \"asistencia completa\"  →  \"asistencia completa\""
                    )
                }
            }
        }

        // 3. Interactive Quick Test Recipes
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE0E0E0)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Flujos Listos para Probar o Clonar",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF05382F)
                            )
                            Text(
                                text = "Toca cualquier flujo para ver cómo responde en el Simulador",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF546E7A)
                            )
                        }
                        Button(
                            onClick = onCreateNewRule,
                            colors = ButtonDefaults.buttonColors(containerColor = AutoResponderDarkTeal),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Crear Regla", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    val interactiveFlows = listOf(
                        Triple(
                            "Cargo de producción por puntos (Pendiente)",
                            "Jaco 64, Colonia 64, Jacobo 48",
                            "Multiplica piezas × precio del punto y crea los ingresos en espera de confirmación."
                        ),
                        Triple(
                            "Liquidación de punto con sobrantes y taxi",
                            "En la colonia quedaron 4, se fue en taxi",
                            "Descuenta sobrantes, resta almuerzo en Colonia, registra gasto de taxi y confirma venta."
                        ),
                        Triple(
                            "Registro múltiple de insumos",
                            "Anota 4 de leche, 2 de manteca y 350 de prensado",
                            "Calcula unidades × costo de catálogo y registra cada gasto como Pendiente."
                        ),
                        Triple(
                            "Aportación directa a Plan de Pagos",
                            "Aparte 500 para la pitarra",
                            "Localiza el plan por nombre, registra el abono hoy y devuelve el saldo restante."
                        ),
                        Triple(
                            "Asistencia de personal por excepción",
                            "Asistencia de hoy: falto Esau",
                            "Marca falta al empleado indicado y asistencia completa al resto del equipo activo."
                        )
                    )

                    interactiveFlows.forEach { (title, cmd, explanation) ->
                        Surface(
                            color = Color(0xFFF1F8F6),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, AutoResponderTeal.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onGoToSimulatorWithCommand(cmd) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = AutoResponderDarkTeal
                                    )
                                    Text(
                                        text = "\"$cmd\"",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF05382F)
                                    )
                                    Text(
                                        text = explanation,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF455A64)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = AutoResponderDarkTeal,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "Probar",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VisualPipelineStageCard(
    stepNumber: String,
    title: String,
    subtitle: String,
    statusBadge: String,
    isHealthy: Boolean,
    icon: ImageVector,
    onClick: (() -> Unit)?
) {
    Surface(
        color = if (isHealthy) Color(0xFFF1F8F6) else Color(0xFFFFF8E1),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (isHealthy) AutoResponderTeal.copy(alpha = 0.35f) else Color(0xFFFFB300)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .let { mod -> if (onClick != null) mod.clickable { onClick() } else mod }
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = if (isHealthy) AutoResponderDarkTeal else Color(0xFFF57C00),
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "$stepNumber. $title",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF05382F),
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        color = if (isHealthy) AutoResponderAccentGreen.copy(alpha = 0.25f) else Color(0xFFFFE082),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = statusBadge,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF05382F),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF37474F)
                )
            }
        }
    }
}

@Composable
private fun VisualPipelineConnector() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 26.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .height(14.dp)
                .background(AutoResponderTeal.copy(alpha = 0.45f))
        )
    }
}

@Composable
private fun VisualMatchModeExplanationRow(
    badge: String,
    description: String,
    exampleIn: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = AutoResponderDarkTeal.copy(alpha = 0.12f),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = AutoResponderDarkTeal,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF37474F)
        )
        Text(
            text = exampleIn,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = AutoResponderTeal,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun AutoResponderTopBar(
    config: WhatsAppConnectionConfig,
    isNotificationListenerEnabled: Boolean,
    activeRulesCount: Int,
    totalRulesCount: Int,
    onToggleMasterSwitch: (Boolean) -> Unit,
    onOpenNewRuleModal: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onScanActiveNotifications: () -> Unit,
    onOpenWhatsApp: () -> Unit,
    onClearHistory: () -> Unit
) {
    Surface(
        color = AutoResponderDarkTeal,
        contentColor = Color.White,
        shadowElevation = 3.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Row 1: Identity & Status on Left, Master Switch & Settings on Right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                if (config.autoProcessNotifications) AutoResponderAccentGreen
                                else Color.White.copy(alpha = 0.2f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SmartToy,
                            contentDescription = "AutoResponder Bot",
                            tint = if (config.autoProcessNotifications) Color(0xFF05382F) else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Asistente WhatsApp",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                color = if (config.autoProcessNotifications) AutoResponderAccentGreen else Color(0xFFFFB300),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = if (config.autoProcessNotifications) "ACTIVO" else "PAUSADO",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    color = Color(0xFF05382F),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "$activeRulesCount/$totalRulesCount reglas activas • ${config.personalSenderContactName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Switch(
                        checked = config.autoProcessNotifications,
                        onCheckedChange = onToggleMasterSwitch,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF05382F),
                            checkedTrackColor = AutoResponderAccentGreen,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Color.White.copy(alpha = 0.3f)
                        ),
                        modifier = Modifier.testTag("master_autoresponder_switch")
                    )
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("whatsapp_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Configurar conexión",
                            tint = Color.White
                        )
                    }
                }
            }

            // Row 2: Scrollable Action & Status Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = if (isNotificationListenerEnabled) {
                        AutoResponderAccentGreen.copy(alpha = 0.22f)
                    } else {
                        Color(0xFFFFB300).copy(alpha = 0.28f)
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.clickable { onOpenNotificationAccess() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (isNotificationListenerEnabled) {
                                Icons.Default.CheckCircle
                            } else {
                                Icons.Default.Warning
                            },
                            contentDescription = null,
                            tint = if (isNotificationListenerEnabled) AutoResponderAccentGreen else Color(0xFFFFE082),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isNotificationListenerEnabled) {
                                "Puente WA Conectado"
                            } else {
                                "Permiso Pendiente"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                TopBarActionPill(
                    icon = Icons.Default.Add,
                    label = "Nueva Regla",
                    testTag = "add_custom_prompt_button",
                    onClick = onOpenNewRuleModal
                )

                TopBarActionPill(
                    icon = Icons.Default.Sync,
                    label = "Escanear WA",
                    testTag = "scan_active_whatsapp_notifications_button",
                    onClick = onScanActiveNotifications
                )

                TopBarActionPill(
                    icon = Icons.Default.OpenInNew,
                    label = "Abrir WA",
                    testTag = "open_whatsapp_direct_button",
                    onClick = onOpenWhatsApp
                )

                TopBarActionPill(
                    icon = Icons.Default.DeleteSweep,
                    label = "Limpiar Chat",
                    testTag = "clear_assistant_chat_button",
                    onClick = onClearHistory
                )
            }
        }
    }
}

@Composable
private fun TopBarActionPill(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * Visual Flow Rule Card:
 * Shows a transparent 3-stage pipeline for every rule:
 * [1. CUANDO RECIBAS (Disparador + Variaciones)] -> [2. ACCIÓN EN LA APP (Base de datos)] -> [3. RESPUESTA WA]
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AutoResponderRuleCard(
    rule: CustomAssistantPrompt,
    isInlineAddingVariation: Boolean,
    inlineVariationText: String,
    onInlineVariationTextChange: (String) -> Unit,
    onStartInlineAddVariation: () -> Unit,
    onConfirmInlineAddVariation: (String) -> Unit,
    onRemoveVariation: (String) -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onEditRule: () -> Unit,
    onDuplicateRule: () -> Unit,
    onTestRuleInSimulator: (String) -> Unit,
    onDeleteRule: () -> Unit
) {
    var showAllVariations by rememberSaveable(rule.id) { mutableStateOf(false) }
    val isUserCustom = !rule.id.startsWith("default_")
    val borderAccentColor = if (rule.enabled) AutoResponderTeal else Color(0xFFB0BEC5)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rule_card_${rule.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (rule.enabled) Color.White else Color(0xFFF8F9FA)
        ),
        border = BorderStroke(
            width = if (isUserCustom && rule.enabled) 1.4.dp else 1.dp,
            color = borderAccentColor.copy(alpha = if (rule.enabled) 0.38f else 0.2f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (rule.enabled) 1.dp else 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Header Row: Badges + Title on Left, Active Switch on Right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = AutoResponderDarkTeal.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = formatActionTypeBadgeLabel(rule.actionType),
                                style = MaterialTheme.typography.labelSmall,
                                color = AutoResponderDarkTeal,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }

                        Surface(
                            color = Color(0xFFECEFF1),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = when (rule.matchMode) {
                                    CustomAssistantPrompt.MATCH_EXACT -> "Exacta"
                                    CustomAssistantPrompt.MATCH_CONTAINS -> "Contiene"
                                    else -> "Smart Match"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF455A64),
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }

                        if (isUserCustom) {
                            Surface(
                                color = AutoResponderAccentGreen.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "Prioridad #1",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF05382F),
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = rule.displayTitle(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (rule.enabled) Color(0xFF1C1B1F) else Color.Gray,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Switch(
                    checked = rule.enabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = AutoResponderTeal
                    ),
                    modifier = Modifier.testTag("rule_toggle_${rule.id}")
                )
            }

            // STEP 1: CUANDO RECIBAS (Trigger & Variations)
            Surface(
                color = Color(0xFFF1F8F6),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "1. SI RECIBES EN WHATSAPP (${rule.allTriggerPatterns().size} frases):",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = AutoResponderDarkTeal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isInlineAddingVariation) "Cerrar" else "+ Variación",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = AutoResponderTeal,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .clickable { onStartInlineAddVariation() }
                                .testTag("quick_add_variation_${rule.id}")
                        )
                    }

                    Text(
                        text = "\"${rule.triggerExample}\"",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF05382F),
                        modifier = Modifier.clickable { onTestRuleInSimulator(rule.triggerExample) }
                    )

                    if (rule.triggerVariations.isNotEmpty()) {
                        val visibleVariations = if (showAllVariations) {
                            rule.triggerVariations
                        } else {
                            rule.triggerVariations.take(3)
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            visibleVariations.forEach { variation ->
                                Surface(
                                    color = Color.White,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.border(
                                        1.dp,
                                        AutoResponderTeal.copy(alpha = 0.35f),
                                        RoundedCornerShape(50)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = variation,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF1F2937),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .widthIn(max = 220.dp)
                                                .clickable { onTestRuleInSimulator(variation) }
                                        )
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Quitar variación",
                                            tint = Color.Gray,
                                            modifier = Modifier
                                                .size(13.dp)
                                                .clickable { onRemoveVariation(variation) }
                                        )
                                    }
                                }
                            }

                            if (rule.triggerVariations.size > 3) {
                                Surface(
                                    color = AutoResponderDarkTeal.copy(alpha = 0.1f),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { showAllVariations = !showAllVariations }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = if (showAllVariations) {
                                                "Ver menos"
                                            } else {
                                                "+${rule.triggerVariations.size - 3} más"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = AutoResponderDarkTeal
                                        )
                                        Icon(
                                            imageVector = if (showAllVariations) {
                                                Icons.Default.ExpandLess
                                            } else {
                                                Icons.Default.ExpandMore
                                            },
                                            contentDescription = null,
                                            tint = AutoResponderDarkTeal,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = isInlineAddingVariation) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = inlineVariationText,
                                onValueChange = onInlineVariationTextChange,
                                placeholder = {
                                    Text(
                                        "Nueva variación (ej: manteca 300 pagado)",
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("inline_variation_input_${rule.id}")
                            )
                            Button(
                                onClick = { onConfirmInlineAddVariation(inlineVariationText) },
                                enabled = inlineVariationText.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = AutoResponderDarkTeal),
                                modifier = Modifier.testTag("inline_variation_save_${rule.id}")
                            ) {
                                Text("Añadir", fontSize = 12.sp, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }

            // STEP 2: QUÉ HACE EL ASISTENTE EN LA BASE DE DATOS (Visual Action Flow)
            Surface(
                color = Color(0xFFEEF2F6),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "2. ACCIÓN AUTOMÁTICA EN LA APP:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF1E3A8A)
                    )
                    Text(
                        text = rule.actionDescription.ifBlank { explainActionBehavior(rule) },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF1F2937),
                        fontWeight = FontWeight.Medium
                    )

                    val metadataPills = remember(rule) {
                        buildList {
                            if (rule.defaultConcept.isNotBlank()) add("Concepto: ${rule.defaultConcept}")
                            if (rule.defaultCategory.isNotBlank()) add("Categoría: ${rule.defaultCategory}")
                            if (rule.actionType == CustomAssistantPrompt.ACTION_CREATE_EXPENSE ||
                                rule.actionType == CustomAssistantPrompt.ACTION_CREATE_INCOME ||
                                rule.actionType == CustomAssistantPrompt.ACTION_POS_SETTLEMENT ||
                                rule.actionType == CustomAssistantPrompt.ACTION_UPDATE_STATUS_PAID ||
                                rule.actionType == CustomAssistantPrompt.ACTION_UPDATE_DAY_RECORD_AMOUNT
                            ) {
                                val statusEs = if (rule.defaultPaymentStatus.equals("PAID", ignoreCase = true)) {
                                    "Pagado / Confirmado"
                                } else {
                                    "Pendiente"
                                }
                                add("Estatus: $statusEs")
                            }
                        }
                    }

                    if (metadataPills.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            metadataPills.forEach { pill ->
                                Surface(
                                    color = Color.White,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(0.8.dp, Color(0xFFCBD5E1))
                                ) {
                                    Text(
                                        text = pill,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF334155),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // STEP 3: RESPUESTA DE WHATSAPP (Response Template)
            Surface(
                color = WhatsAppBubbleOutgoing.copy(alpha = 0.55f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, AutoResponderTeal.copy(alpha = 0.22f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "3. RESPUESTA ENVIADA A WHATSAPP:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = AutoResponderDarkTeal
                    )
                    Text(
                        text = rule.expectedResponseTemplate,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF1F2937),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 4. Card Footer Actions: Editar | Duplicar | Probar | Eliminar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onEditRule,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("edit_rule_${rule.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Editar",
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    OutlinedButton(
                        onClick = onDuplicateRule,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("duplicate_rule_${rule.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Clonar",
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    TextButton(
                        onClick = { onTestRuleInSimulator(rule.triggerExample) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("test_rule_${rule.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = AutoResponderDarkTeal,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "Probar",
                            fontSize = 12.sp,
                            color = AutoResponderDarkTeal,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                IconButton(
                    onClick = onDeleteRule,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("delete_rule_${rule.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Eliminar regla",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private fun explainActionBehavior(rule: CustomAssistantPrompt): String {
    return when (rule.actionType) {
        CustomAssistantPrompt.ACTION_CREATE_EXPENSE ->
            "Extrae el monto o cantidad × precio del catálogo y guarda el gasto en '${rule.defaultCategory.ifBlank { "Inversión" }}' con estado ${if (rule.defaultPaymentStatus == "PAID") "Pagado" else "Pendiente"}."
        CustomAssistantPrompt.ACTION_CREATE_INCOME ->
            "Multiplica las piezas indicadas por el precio del punto de venta y crea el registro de ingreso."
        CustomAssistantPrompt.ACTION_POS_SETTLEMENT ->
            "Liquida la venta del punto restando sobrantes (y taxi/almuerzo si aplica) y cambia el ingreso a Confirmado."
        CustomAssistantPrompt.ACTION_BATCH_POS_SALES_OK ->
            "Procesa múltiples puntos con 'ok' en la fecha indicada y registra sus ventas como Confirmadas."
        CustomAssistantPrompt.ACTION_UPDATE_STATUS_PAID ->
            "Busca el gasto pendiente del día para ese concepto y actualiza su estado a Pagado."
        CustomAssistantPrompt.ACTION_UPDATE_DAY_RECORD_AMOUNT ->
            "Actualiza el importe del registro del día y su estado de pago en un solo paso."
        CustomAssistantPrompt.ACTION_UPDATE_PRODUCT_PRICE ->
            "Actualiza el costo unitario del insumo en el catálogo para siguientes compras."
        CustomAssistantPrompt.ACTION_ADD_PLAN_CONTRIBUTION ->
            "Busca el Plan de Pago por nombre, abona el monto indicado hoy y recalcula la cuota sugerida."
        CustomAssistantPrompt.ACTION_CREATE_PAYMENT_PLAN ->
            "Inicia o completa la creación de un Plan de Pago con frecuencia, monto y fecha de vencimiento."
        CustomAssistantPrompt.ACTION_EMPLOYEE_ATTENDANCE ->
            "Actualiza la asistencia diaria del equipo activo en la semana actual de Nómina."
        CustomAssistantPrompt.ACTION_CONVERSATIONAL_EXPENSE_CYCLE ->
            "Inicia una pregunta de confirmación en WhatsApp antes de guardar el estatus final del gasto."
        else ->
            "Consulta datos en vivo (ventas, gastos, pendientes o resúmenes) y responde con la plantilla configurada."
    }
}

private fun formatActionTypeBadgeLabel(actionType: String): String {
    return when (actionType) {
        CustomAssistantPrompt.ACTION_CREATE_EXPENSE -> "Registrar Gasto"
        CustomAssistantPrompt.ACTION_CREATE_INCOME -> "Registrar Venta"
        CustomAssistantPrompt.ACTION_POS_SETTLEMENT -> "Liquidación Punto"
        CustomAssistantPrompt.ACTION_BATCH_POS_SALES_OK -> "Lote Ventas OK"
        CustomAssistantPrompt.ACTION_UPDATE_STATUS_PAID -> "Marcar Pagado"
        CustomAssistantPrompt.ACTION_UPDATE_DAY_RECORD_AMOUNT -> "Editar Monto"
        CustomAssistantPrompt.ACTION_UPDATE_PRODUCT_PRICE -> "Precio Insumo"
        CustomAssistantPrompt.ACTION_ADD_PLAN_CONTRIBUTION -> "Aportar a Plan"
        CustomAssistantPrompt.ACTION_CREATE_PAYMENT_PLAN -> "Crear Plan Pago"
        CustomAssistantPrompt.ACTION_EMPLOYEE_ATTENDANCE -> "Asistencia"
        CustomAssistantPrompt.ACTION_CONVERSATIONAL_EXPENSE_CYCLE -> "Ciclo Conversacional"
        else -> "Consulta / Función"
    }
}

@Composable
private fun NotificationPermissionBanner(
    onActivateClick: () -> Unit
) {
    Surface(
        color = Color(0xFFFFF8E1),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = Color(0xFFF57C00),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Activa el Acceso a Notificaciones para procesar tus mensajes de WhatsApp automáticamente.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF4E342E)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onActivateClick,
                colors = ButtonDefaults.buttonColors(containerColor = AutoResponderDarkTeal),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("enable_notification_listener_button")
            ) {
                Text("Activar", fontSize = 12.sp, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun QuickCommandSuggestionsRow(
    customPrompts: List<CustomAssistantPrompt>,
    onSelectCommand: (String) -> Unit
) {
    val builtInSuggestions = listOf(
        "pague $300 de manteca",
        "Anota 4 de leche, 2 de manteca y 350 de prensado",
        "¿Cuánto tengo que aportar hoy?",
        "Resumen diario",
        "Jaco 64, Colonia 64, Jacobo 48"
    )
    val customSuggestions = customPrompts
        .filter { it.enabled && it.triggerExample.isNotBlank() }
        .sortedBy { it.id.startsWith("default_") } // Show user-created rules first!
        .map { it.triggerExample }
    val allSuggestions = remember(customPrompts) {
        (customSuggestions + builtInSuggestions).distinct()
    }

    Surface(
        color = Color(0xFFF7F9FA),
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Probar rápido:",
                style = MaterialTheme.typography.labelSmall,
                color = AutoResponderDarkTeal,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
            allSuggestions.forEachIndexed { idx, cmd ->
                AssistChip(
                    onClick = { onSelectCommand(cmd) },
                    label = {
                        Text(
                            text = cmd,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 220.dp)
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = Color.White
                    ),
                    modifier = Modifier.testTag("quick_cmd_$idx")
                )
            }
        }
    }
}

@Composable
private fun WhatsAppChatBubble(message: WhatsAppAssistantMessage) {
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val formattedTime = remember(message.timestampMillis) {
        timeFormatter.format(Date(message.timestampMillis))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isFromUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (message.isFromUser) WhatsAppBubbleOutgoing else WhatsAppBubbleIncoming,
            shape = RoundedCornerShape(
                topStart = 14.dp,
                topEnd = 14.dp,
                bottomStart = if (message.isFromUser) 14.dp else 4.dp,
                bottomEnd = if (message.isFromUser) 4.dp else 14.dp
            ),
            shadowElevation = 1.dp,
            modifier = Modifier.widthIn(max = 335.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = message.senderName,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (message.isFromUser) AutoResponderDarkTeal else AutoResponderTeal
                )
                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (message.isError) Color(0xFFB71C1C) else Color(0xFF1F1F1F)
                )

                // Visual Execution Trace Pill List inside Assistant Reply Bubble
                if (message.actionBadges.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = AutoResponderDarkTeal.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(0.8.dp, AutoResponderTeal.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "TRAZA DE EJECUCIÓN EN LA APP:",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = AutoResponderDarkTeal
                            )
                            message.actionBadges.forEach { badge ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = AutoResponderTeal,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF05382F),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = formattedTime,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = Color.Gray,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

@Composable
private fun WhatsAppComposerBar(
    inputText: String,
    onInputChange: (String) -> Unit,
    isProcessing: Boolean,
    onSend: () -> Unit
) {
    Surface(
        color = Color(0xFFF0F0F0),
        tonalElevation = 3.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = onInputChange,
                modifier = Modifier
                    .weight(1f)
                    .testTag("whatsapp_command_input"),
                placeholder = {
                    Text(
                        text = "Escribe un comando o prueba una regla...",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = AutoResponderTeal,
                    unfocusedBorderColor = Color.Transparent
                ),
                maxLines = 3,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend() })
            )

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = CircleShape,
                color = AutoResponderDarkTeal,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(enabled = !isProcessing && inputText.isNotBlank()) { onSend() }
                    .testTag("whatsapp_send_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isProcessing) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Enviar comando",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

/**
 * Visual Rule Studio Modal (SafeModalDialog):
 * Allows creating or editing rules that execute "al pie de la letra" without touching APK code.
 * Includes:
 * - Pre-built Action Blocks (1-tap templates)
 * - Step 1: Trigger phrase, match mode, and auto-generated/custom variations
 * - Step 2: Action selector (11 real database & query actions) + quick concept/category pickers from live app data
 * - Step 3: Response template builder with 1-tap dynamic tokens AND a real-time WhatsApp preview bubble
 * - Pinned footer with "Cancelar", "Guardar y Probar", and "Guardar"
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomPromptsManagerDialog(
    initialEditingPrompt: CustomAssistantPrompt?,
    prompts: List<CustomAssistantPrompt>,
    availableCategories: List<String>,
    availableConcepts: List<String>,
    onDismiss: () -> Unit,
    onSavePrompt: (CustomAssistantPrompt) -> Unit,
    onSaveAndTestPrompt: (CustomAssistantPrompt, String) -> Unit
) {
    var editingId by remember { mutableStateOf(initialEditingPrompt?.id) }
    var titleInput by remember { mutableStateOf(initialEditingPrompt?.title ?: "") }
    var triggerInput by remember { mutableStateOf(initialEditingPrompt?.triggerExample ?: "") }
    var variationsList by remember {
        mutableStateOf(initialEditingPrompt?.triggerVariations ?: emptyList())
    }
    var newVariationInput by remember { mutableStateOf("") }
    var matchModeInput by remember {
        mutableStateOf(initialEditingPrompt?.matchMode ?: CustomAssistantPrompt.MATCH_SMART)
    }
    var actionTypeInput by remember {
        mutableStateOf(initialEditingPrompt?.actionType ?: CustomAssistantPrompt.ACTION_CREATE_EXPENSE)
    }
    var actionDescriptionInput by remember {
        mutableStateOf(initialEditingPrompt?.actionDescription ?: "")
    }
    var defaultConceptInput by remember { mutableStateOf(initialEditingPrompt?.defaultConcept ?: "") }
    var defaultCategoryInput by remember { mutableStateOf(initialEditingPrompt?.defaultCategory ?: "Inversión") }
    var defaultStatusInput by remember { mutableStateOf(initialEditingPrompt?.defaultPaymentStatus ?: "PENDING") }
    var responseInput by remember {
        mutableStateOf(
            initialEditingPrompt?.expectedResponseTemplate
                ?: "✅ Registré *{{monto}}* de *{{concepto}}* ({{estatus}}) en *{{categoria}}*."
        )
    }
    var selectedParamGroup by remember { mutableStateOf("Todos") }
    var showQuickTemplates by remember { mutableStateOf(initialEditingPrompt == null) }

    val paramGroups = listOf("Todos", "Ventas", "Gastos", "Registro", "Balance y Planes")
    val filteredElements = remember(selectedParamGroup) {
        if (selectedParamGroup == "Todos") {
            WhatsAppAssistantStorage.availablePromptElements
        } else {
            WhatsAppAssistantStorage.availablePromptElements.filter { it.category == selectedParamGroup }
        }
    }

    // Live preview rendering with sample values
    val livePreviewText = remember(responseInput, defaultConceptInput, defaultCategoryInput, defaultStatusInput, triggerInput) {
        val sampleNum = Regex("""\d+(?:\.\d+)?""").find(triggerInput)?.value ?: "300.00"
        val sampleConcept = defaultConceptInput.takeIf { it.isNotBlank() && !it.startsWith("{{") } ?: "Manteca"
        val sampleStatus = if (defaultStatusInput == "PAID") "Pagado" else "Pendiente"
        var preview = responseInput
            .replace("{{concepto}}", sampleConcept)
            .replace("{{producto}}", sampleConcept)
            .replace("{{punto_venta}}", sampleConcept)
            .replace("{{monto}}", "$$sampleNum")
            .replace("{{cantidad}}", "2 unidades")
            .replace("{{categoria}}", defaultCategoryInput.ifBlank { "Inversión" })
            .replace("{{estatus}}", sampleStatus)
            .replace("{{fecha}}", "Hoy")
        WhatsAppAssistantStorage.availablePromptElements.forEach { el ->
            preview = preview.replace(el.token, el.exampleValue)
        }
        preview
    }

    fun buildPromptObject(): CustomAssistantPrompt {
        val trig = triggerInput.trim()
        val resp = responseInput.trim()
        val existing = prompts.firstOrNull { it.id == editingId }
        val isExistingDefault = existing?.id?.startsWith("default_") == true
        return CustomAssistantPrompt(
            id = editingId ?: UUID.randomUUID().toString(),
            title = titleInput.trim().ifBlank { trig.take(42) },
            triggerExample = trig,
            triggerVariations = variationsList,
            matchMode = matchModeInput,
            expectedResponseTemplate = resp,
            enabled = existing?.enabled ?: true,
            actionType = actionTypeInput,
            actionDescription = actionDescriptionInput.trim(),
            defaultCategory = defaultCategoryInput.trim().ifBlank { "Operación" },
            defaultConcept = defaultConceptInput.trim(),
            defaultPaymentStatus = defaultStatusInput,
            createdByGemini = false,
            ruleSource = if (isExistingDefault) CustomAssistantPrompt.SOURCE_AI_STUDIO else CustomAssistantPrompt.SOURCE_MANUAL
        )
    }

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 580.dp
    ) { maxAvailableHeight ->
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(maxAvailableHeight)
                .testTag("custom_prompts_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Pinned Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AutoResponderDarkTeal)
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = AutoResponderAccentGreen
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (editingId != null) "Editar Regla del Asistente" else "Constructor Visual de Regla",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Se ejecuta al pie de la letra sin reprogramar el APK",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White)
                    }
                }

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Quick Pre-built Action Templates Accordion
                    Surface(
                        color = Color(0xFFF1F8F6),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, AutoResponderTeal.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showQuickTemplates = !showQuickTemplates }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = AutoResponderDarkTeal,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Plantillas Rápidas (1 toque para rellenar)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = AutoResponderDarkTeal
                                    )
                                }
                                Icon(
                                    imageVector = if (showQuickTemplates) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    tint = AutoResponderDarkTeal
                                )
                            }

                            AnimatedVisibility(
                                visible = showQuickTemplates,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    WhatsAppAssistantStorage.availableActionBlocks.forEach { block ->
                                        Surface(
                                            color = Color.White,
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(0.8.dp, AutoResponderTeal.copy(alpha = 0.25f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    if (titleInput.isBlank()) titleInput = block.title.drop(2).trim()
                                                    responseInput = block.instructionText
                                                    actionDescriptionInput = block.description
                                                    showQuickTemplates = false
                                                }
                                        ) {
                                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                                                Text(
                                                    text = block.title,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF05382F)
                                                )
                                                Text(
                                                    text = block.description,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFF546E7A)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Title Input
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("Nombre de la regla") },
                        placeholder = { Text("Ej: Gasto fijo de Gasolina") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("prompt_title_input")
                    )

                    // STEP 1: CUANDO RECIBAS EN WHATSAPP
                    Surface(
                        color = Color(0xFFF8FAFC),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "PASO 1 • ¿QUÉ MENSAJE ACTIVA LA REGLA?",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = AutoResponderDarkTeal
                            )

                            OutlinedTextField(
                                value = triggerInput,
                                onValueChange = { triggerInput = it },
                                label = { Text("Frase disparadora principal") },
                                placeholder = { Text("Ej: pague $300 de gasolina") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("prompt_trigger_input"),
                                maxLines = 2
                            )

                            // Match Mode Selector with clear explanation
                            Text(
                                text = "Modo de coincidencia:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF334155)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    CustomAssistantPrompt.MATCH_SMART to "Smart (Orden flexible y montos)",
                                    CustomAssistantPrompt.MATCH_CONTAINS to "Contiene frase",
                                    CustomAssistantPrompt.MATCH_EXACT to "Exacta (Al pie de la letra)"
                                ).forEach { (modeKey, modeLabel) ->
                                    FilterChip(
                                        selected = matchModeInput == modeKey,
                                        onClick = { matchModeInput = modeKey },
                                        label = { Text(modeLabel, fontSize = 11.sp, maxLines = 1, softWrap = false) }
                                    )
                                }
                            }

                            // Variations Box
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Sinónimos o variaciones (${variationsList.size}):",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = AutoResponderDarkTeal,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        val generated = WhatsAppAssistantStorage.generateSuggestedVariations(
                                            triggerPhrase = triggerInput.ifBlank { "pague $300 de manteca" },
                                            defaultConcept = defaultConceptInput
                                        )
                                        variationsList = (variationsList + generated).distinct()
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("auto_generate_variations_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = AutoResponderTeal,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Sugerir variaciones",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AutoResponderTeal
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedTextField(
                                    value = newVariationInput,
                                    onValueChange = { newVariationInput = it },
                                    placeholder = { Text("Ej: gasolina 300 pagado", fontSize = 12.sp) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("variation_input")
                                )
                                Button(
                                    onClick = {
                                        val clean = newVariationInput.trim()
                                        if (clean.isNotBlank()) {
                                            variationsList = (variationsList + clean).distinct()
                                            newVariationInput = ""
                                        }
                                    },
                                    enabled = newVariationInput.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = AutoResponderDarkTeal),
                                    modifier = Modifier.testTag("add_variation_button")
                                ) {
                                    Text("+ Añadir", fontSize = 12.sp, maxLines = 1, softWrap = false)
                                }
                            }

                            if (variationsList.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    variationsList.forEach { variation ->
                                        Surface(
                                            color = Color.White,
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.border(
                                                1.dp,
                                                AutoResponderTeal.copy(alpha = 0.5f),
                                                RoundedCornerShape(50)
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Text(
                                                    text = variation,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFF1F2937)
                                                )
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Eliminar variación",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier
                                                        .size(14.dp)
                                                        .clickable {
                                                            variationsList = variationsList.filterNot { it == variation }
                                                        }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // STEP 2: QUÉ ACCIÓN EJECUTA EN LA BASE DE DATOS
                    Surface(
                        color = Color(0xFFF8FAFC),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "PASO 2 • ¿QUÉ ACCIÓN HACE EN LA APLICACIÓN?",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF1E3A8A)
                            )

                            val actionOptions = listOf(
                                CustomAssistantPrompt.ACTION_CREATE_EXPENSE to "Registrar Gasto",
                                CustomAssistantPrompt.ACTION_CREATE_INCOME to "Registrar Venta (PV)",
                                CustomAssistantPrompt.ACTION_POS_SETTLEMENT to "Liquidar Punto de Venta",
                                CustomAssistantPrompt.ACTION_BATCH_POS_SALES_OK to "Ventas Lote con 'OK'",
                                CustomAssistantPrompt.ACTION_UPDATE_STATUS_PAID to "Marcar Gasto Pagado",
                                CustomAssistantPrompt.ACTION_UPDATE_DAY_RECORD_AMOUNT to "Modificar Monto Hoy",
                                CustomAssistantPrompt.ACTION_UPDATE_PRODUCT_PRICE to "Actualizar Precio Insumo",
                                CustomAssistantPrompt.ACTION_ADD_PLAN_CONTRIBUTION to "Abonar a Plan de Pago",
                                CustomAssistantPrompt.ACTION_CREATE_PAYMENT_PLAN to "Crear Plan de Pago",
                                CustomAssistantPrompt.ACTION_EMPLOYEE_ATTENDANCE to "Registrar Asistencia",
                                CustomAssistantPrompt.ACTION_CONVERSATIONAL_EXPENSE_CYCLE to "Ciclo Pregunta Pago",
                                CustomAssistantPrompt.ACTION_QUERY_OR_INSTRUCTION to "Consulta / Resumen"
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                actionOptions.forEach { (actKey, actLabel) ->
                                    FilterChip(
                                        selected = actionTypeInput == actKey,
                                        onClick = { actionTypeInput = actKey },
                                        label = { Text(actLabel, fontSize = 11.sp, maxLines = 1, softWrap = false) }
                                    )
                                }
                            }

                            if (actionTypeInput != CustomAssistantPrompt.ACTION_QUERY_OR_INSTRUCTION) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = defaultConceptInput,
                                        onValueChange = { defaultConceptInput = it },
                                        label = { Text("Concepto / Punto / Plan") },
                                        placeholder = { Text("Ej: Manteca o {{concepto}}") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("prompt_concept_input")
                                    )
                                    OutlinedTextField(
                                        value = defaultCategoryInput,
                                        onValueChange = { defaultCategoryInput = it },
                                        label = { Text("Categoría") },
                                        placeholder = { Text("Inversión / Operación") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("prompt_category_input")
                                    )
                                }

                                // Quick chips from live app catalog (Points of sale, Products, Plans)
                                if (availableConcepts.isNotEmpty()) {
                                    Text(
                                        text = "Conceptos de tu app (toca para elegir):",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF475569)
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        availableConcepts.take(16).forEach { conceptItem ->
                                            AssistChip(
                                                onClick = { defaultConceptInput = conceptItem },
                                                label = { Text(conceptItem, fontSize = 11.sp, maxLines = 1) }
                                            )
                                        }
                                    }
                                }

                                // Quick category chips
                                if (availableCategories.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        availableCategories.forEach { catItem ->
                                            FilterChip(
                                                selected = defaultCategoryInput.equals(catItem, ignoreCase = true),
                                                onClick = { defaultCategoryInput = catItem },
                                                label = { Text(catItem, fontSize = 11.sp, maxLines = 1) }
                                            )
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Estatus al guardar:",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    FilterChip(
                                        selected = defaultStatusInput == "PENDING",
                                        onClick = { defaultStatusInput = "PENDING" },
                                        label = { Text("Pendiente", fontSize = 11.sp, maxLines = 1, softWrap = false) }
                                    )
                                    FilterChip(
                                        selected = defaultStatusInput == "PAID",
                                        onClick = { defaultStatusInput = "PAID" },
                                        label = { Text("Pagado / Confirmado", fontSize = 11.sp, maxLines = 1, softWrap = false) }
                                    )
                                }
                            }
                        }
                    }

                    // STEP 3: RESPUESTA DE WHATSAPP Y VISTA PREVIA EN VIVO
                    Surface(
                        color = Color(0xFFF8FAFC),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "PASO 3 • ¿QUÉ RESPONDE EL ASISTENTE EN WHATSAPP?",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = AutoResponderDarkTeal
                            )

                            OutlinedTextField(
                                value = responseInput,
                                onValueChange = { responseInput = it },
                                label = { Text("Plantilla de respuesta o instrucción") },
                                placeholder = {
                                    Text("Ej: ✅ Registré {{monto}} de {{concepto}} ({{estatus}})")
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("prompt_response_input"),
                                maxLines = 4
                            )

                            // Live WhatsApp Bubble Preview
                            Surface(
                                color = WhatsAppBubbleOutgoing,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, AutoResponderTeal.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "VISTA PREVIA DE RESPUESTA EN WHATSAPP:",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = AutoResponderDarkTeal
                                    )
                                    Text(
                                        text = livePreviewText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF1F2937)
                                    )
                                }
                            }

                            Text(
                                text = "Variables dinámicas en vivo (toca para insertar):",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = AutoResponderDarkTeal
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                paramGroups.forEach { grp ->
                                    FilterChip(
                                        selected = selectedParamGroup == grp,
                                        onClick = { selectedParamGroup = grp },
                                        label = { Text(grp, fontSize = 10.sp, maxLines = 1, softWrap = false) }
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                filteredElements.forEach { element ->
                                    Surface(
                                        color = Color(0xFFE0F2F1),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .clickable {
                                                responseInput = if (responseInput.endsWith(" ") || responseInput.isEmpty()) {
                                                    responseInput + element.token
                                                } else {
                                                    "$responseInput ${element.token}"
                                                }
                                            }
                                            .testTag("param_chip_${element.token.trim('{', '}')}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = element.token,
                                                fontSize = 11.sp,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                color = AutoResponderDarkTeal
                                            )
                                            Text(
                                                text = "${element.label} (${element.exampleValue})",
                                                fontSize = 9.sp,
                                                color = Color(0xFF004D40)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Pinned Footer Buttons (Never clipped)
                val canSave = triggerInput.isNotBlank() && responseInput.isNotBlank()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(0.8f)
                            .height(48.dp)
                    ) {
                        Text(
                            text = "Cerrar",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            if (canSave) {
                                val built = buildPromptObject()
                                onSaveAndTestPrompt(built, built.triggerExample)
                            }
                        },
                        enabled = canSave,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1.1f)
                            .height(48.dp)
                            .testTag("save_and_test_prompt_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Probar",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = {
                            if (canSave) {
                                onSavePrompt(buildPromptObject())
                                onDismiss()
                            }
                        },
                        enabled = canSave,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AutoResponderDarkTeal),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1.1f)
                            .height(48.dp)
                            .testTag("save_custom_prompt_button")
                    ) {
                        Text(
                            text = "Guardar",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WhatsAppConnectionSettingsDialog(
    initialConfig: WhatsAppConnectionConfig,
    isNotificationListenerEnabled: Boolean,
    onDismiss: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onSave: (WhatsAppConnectionConfig) -> Unit
) {
    var businessNumber by remember { mutableStateOf(initialConfig.businessPhoneNumber) }
    var personalNumber by remember { mutableStateOf(initialConfig.personalSenderPhoneNumber) }
    var personalContactName by remember { mutableStateOf(initialConfig.personalSenderContactName) }
    var restrictSender by remember { mutableStateOf(initialConfig.restrictToSenderNumber) }
    var autoProcess by remember { mutableStateOf(initialConfig.autoProcessNotifications) }
    var defaultPosPrice by remember {
        mutableStateOf(initialConfig.defaultPosSellingPrice.toInt().toString())
    }

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 540.dp
    ) { maxAvailableHeight ->
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxAvailableHeight),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AutoResponderDarkTeal)
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Seguridad y Conexión WhatsApp",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = if (isNotificationListenerEnabled) Color(0xFFE8F5E9) else Color(0xFFFFF3E0),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = if (isNotificationListenerEnabled) {
                                    "✓ Permiso de lectura de notificaciones ACTIVO"
                                } else {
                                    "⚠ Permiso de lectura de notificaciones INACTIVO"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isNotificationListenerEnabled) Color(0xFF1B5E20) else Color(0xFFE65100)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "El asistente escucha notificaciones de WhatsApp en segundo plano y responde automáticamente usando las reglas establecidas.",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(onClick = onOpenNotificationSettings) {
                                Text("Abrir Ajustes de Acceso a Notificaciones")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = businessNumber,
                        onValueChange = { businessNumber = it },
                        label = { Text("Número WhatsApp Business (Receptor)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("business_phone_input")
                    )

                    OutlinedTextField(
                        value = personalNumber,
                        onValueChange = { personalNumber = it },
                        label = { Text("Número Personal Autorizado (Emisor)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("personal_phone_input")
                    )

                    OutlinedTextField(
                        value = personalContactName,
                        onValueChange = { personalContactName = it },
                        label = { Text("Nombre del Contacto Autorizado en WhatsApp") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("personal_contact_name_input")
                    )

                    OutlinedTextField(
                        value = defaultPosPrice,
                        onValueChange = { defaultPosPrice = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Precio de venta por gordita en nuevos puntos ($)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Restringir sólo a mi número/contacto autorizado",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Ignora mensajes de otros clientes o grupos",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Gray
                            )
                        }
                        Switch(
                            checked = restrictSender,
                            onCheckedChange = { restrictSender = it }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Procesamiento automático activo",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Registrar movimientos y responder al recibir notificación",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Gray
                            )
                        }
                        Switch(
                            checked = autoProcess,
                            onCheckedChange = { autoProcess = it }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Cancelar", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            val parsedPrice = defaultPosPrice.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 15.0
                            onSave(
                                WhatsAppConnectionConfig(
                                    businessPhoneNumber = businessNumber.trim().ifBlank { "+528713850126" },
                                    personalSenderPhoneNumber = personalNumber.trim().ifBlank { "+525655236577" },
                                    personalSenderContactName = personalContactName.trim().ifBlank { "Josué Silva" },
                                    restrictToSenderNumber = restrictSender,
                                    autoProcessNotifications = autoProcess,
                                    defaultPosSellingPrice = parsedPrice
                                )
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AutoResponderDarkTeal),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_whatsapp_settings_button")
                    ) {
                        Text("Guardar", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
