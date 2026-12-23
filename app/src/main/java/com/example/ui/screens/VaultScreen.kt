package com.example.ui.screens

import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.DecryptedVaultAccount
import com.example.data.model.DecryptedVaultDocument
import com.example.data.model.PasswordStrengthLevel
import com.example.data.model.VaultItemBucket
import com.example.data.model.VaultSection
import com.example.security.SecurePasswordGenerator
import com.example.ui.auth.BiometricAuthManager
import com.example.ui.viewmodel.VaultLockStatus
import com.example.ui.viewmodel.VaultUiState
import com.example.ui.viewmodel.VaultViewModel

private val VaultObsidianTop = Color(0xFF070D19)
private val VaultObsidianMid = Color(0xFF0C1528)
private val VaultObsidianBottom = Color(0xFF080F1E)
private val VaultCardSurface = Color(0xFF121F36)
private val VaultCardBorder = Color(0xFF23385B)
private val VaultEmerald = Color(0xFF10E58A)
private val VaultCyan = Color(0xFF22D3EE)
private val VaultAmber = Color(0xFFF59E0B)
private val VaultDanger = Color(0xFFF87171)
private val VaultTextLight = Color(0xFFF8FAFC)
private val VaultTextSubtle = Color(0xFF94A3B8)

/**
 * Ultra-secure Zero-Knowledge Vault Screen housing:
 * - Gallery Menu (Cuentas, SAT [Marlen & Josué], Documentos de Identidad, Propiedades y Contratos)
 * - Master Key + Hardware-Backed Device Biometric Unlock
 * - Expandable search bar controlled by the top-bar magnifying glass icon
 * - FLAG_SECURE screenshot blocking + automatic lock & DEK zeroization on exit/background
 */
@Composable
fun VaultScreen(
    userId: String,
    isActiveTab: Boolean,
    vaultViewModel: VaultViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by vaultViewModel.uiState.collectAsStateWithLifecycle()

    var selectedAccountForDetail by remember { mutableStateOf<DecryptedVaultAccount?>(null) }
    var accountBeingEdited by remember { mutableStateOf<DecryptedVaultAccount?>(null) }
    var showAccountEditorDialog by remember { mutableStateOf(false) }

    var selectedDocumentForDetail by remember { mutableStateOf<DecryptedVaultDocument?>(null) }
    var documentBeingEdited by remember { mutableStateOf<DecryptedVaultDocument?>(null) }
    var showDocumentEditorDialog by remember { mutableStateOf(false) }

    var hasAutoPromptedBiometric by remember { mutableStateOf(false) }

    // Bind VaultViewModel to authenticated Firebase user
    LaunchedEffect(userId) {
        vaultViewModel.bindUser(userId)
    }

    // System back button inside a vault sub-section returns cleanly to the Vault Gallery Menu
    BackHandler(
        enabled = isActiveTab &&
            uiState.status == VaultLockStatus.UNLOCKED &&
            uiState.activeSection != VaultSection.GALLERY
    ) {
        vaultViewModel.selectSection(VaultSection.GALLERY)
    }

    // Lock vault & close open credential modals whenever user leaves this tab
    LaunchedEffect(isActiveTab) {
        if (!isActiveTab) {
            selectedAccountForDetail = null
            accountBeingEdited = null
            showAccountEditorDialog = false
            selectedDocumentForDetail = null
            documentBeingEdited = null
            showDocumentEditorDialog = false
            hasAutoPromptedBiometric = false
            vaultViewModel.lockVault(clearMessages = true)
        } else {
            vaultViewModel.refreshBiometricFlags()
        }
    }

    // Enforce FLAG_SECURE (block screenshots/screen-capture/recents preview) while Vault tab is active
    DisposableEffect(isActiveTab, context) {
        val window = BiometricAuthManager.findFragmentActivity(context)?.window
        if (isActiveTab) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    // Auto-lock vault when app goes to background (ON_STOP)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                selectedAccountForDetail = null
                accountBeingEdited = null
                showAccountEditorDialog = false
                selectedDocumentForDetail = null
                documentBeingEdited = null
                showDocumentEditorDialog = false
                hasAutoPromptedBiometric = false
                vaultViewModel.lockVault(clearMessages = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Auto-launch device BiometricPrompt on entering locked vault if biometrics are enrolled
    LaunchedEffect(isActiveTab, uiState.status, uiState.biometricEnrolled, uiState.biometricHardwareReady) {
        if (isActiveTab &&
            uiState.status == VaultLockStatus.LOCKED &&
            uiState.biometricEnrolled &&
            uiState.biometricHardwareReady &&
            !hasAutoPromptedBiometric
        ) {
            hasAutoPromptedBiometric = true
            vaultViewModel.unlockWithBiometrics(context)
        }
    }

    // Sync open detail dialogs if Firestore updates
    LaunchedEffect(uiState.accounts) {
        val openId = selectedAccountForDetail?.id
        if (!openId.isNullOrBlank()) {
            selectedAccountForDetail = uiState.accounts.find { it.id == openId }
        }
    }
    LaunchedEffect(uiState.identityDocuments, uiState.propertyDocuments) {
        val openDocId = selectedDocumentForDetail?.id
        if (!openDocId.isNullOrBlank()) {
            selectedDocumentForDetail = (uiState.identityDocuments + uiState.propertyDocuments)
                .find { it.id == openDocId }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(VaultObsidianTop, VaultObsidianMid, VaultObsidianBottom)
                )
            )
            .testTag("vault_screen_root")
    ) {
        when (uiState.status) {
            VaultLockStatus.LOADING -> {
                VaultLoadingState()
            }

            VaultLockStatus.NEEDS_MASTER_KEY_SETUP -> {
                VaultMasterKeySetupView(
                    uiState = uiState,
                    onSetupMasterKey = { key, confirm, enableBio ->
                        vaultViewModel.setupMasterKey(
                            masterKey = key,
                            confirmMasterKey = confirm,
                            enableBiometricsAfterSetup = enableBio,
                            activityContext = context
                        )
                    }
                )
            }

            VaultLockStatus.LOCKED -> {
                VaultLockedGateView(
                    uiState = uiState,
                    onUnlockWithMasterKey = { vaultViewModel.unlockWithMasterKey(it) },
                    onUnlockWithBiometrics = { vaultViewModel.unlockWithBiometrics(context) }
                )
            }

            VaultLockStatus.UNLOCKED -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Compact back-to-gallery strip when inside a sub-section
                    AnimatedVisibility(
                        visible = uiState.activeSection != VaultSection.GALLERY,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = { vaultViewModel.selectSection(VaultSection.GALLERY) },
                                shape = RoundedCornerShape(12.dp),
                                color = VaultCardSurface,
                                border = BorderStroke(1.dp, VaultCardBorder),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("vault_back_to_gallery_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Volver a galería de bóveda",
                                        tint = VaultCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Galería",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = VaultCyan
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = uiState.activeSection.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = VaultTextLight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Expandable Search Bar (hidden behind top-bar magnifying glass icon)
                    AnimatedVisibility(
                        visible = uiState.isSearchExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        OutlinedTextField(
                            value = uiState.searchQuery,
                            onValueChange = { vaultViewModel.updateSearchQuery(it) },
                            placeholder = {
                                Text(
                                    text = when (uiState.activeSection) {
                                        VaultSection.ACCOUNTS -> "Buscar por cuenta o correo..."
                                        VaultSection.IDENTITY -> "Buscar documento de identidad..."
                                        VaultSection.PROPERTY -> "Buscar propiedad o contrato..."
                                        else -> "Buscar en la bóveda..."
                                    },
                                    color = VaultTextSubtle
                                )
                            },
                            leadingIcon = { Icon(Icons.Default.Search, null, tint = VaultCyan) },
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        if (uiState.searchQuery.isNotEmpty()) {
                                            vaultViewModel.updateSearchQuery("")
                                        } else {
                                            vaultViewModel.closeSearchBar()
                                        }
                                    },
                                    modifier = Modifier.testTag("vault_search_close_button")
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Cerrar buscador", tint = VaultTextSubtle)
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = VaultTextLight,
                                unfocusedTextColor = VaultTextLight,
                                focusedBorderColor = VaultCyan,
                                unfocusedBorderColor = VaultCardBorder,
                                focusedContainerColor = VaultCardSurface,
                                unfocusedContainerColor = VaultCardSurface,
                                cursorColor = VaultCyan
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .testTag("vault_search_input")
                        )
                    }

                    // Status / Error banners
                    val bannerError = uiState.errorMessage
                    val bannerInfo = uiState.infoMessage
                    AnimatedVisibility(
                        visible = bannerInfo != null || bannerError != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            if (bannerError != null) {
                                VaultErrorBanner(
                                    message = bannerError,
                                    onDismiss = { vaultViewModel.clearMessages() }
                                )
                            } else if (bannerInfo != null) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = VaultEmerald.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, VaultEmerald.copy(alpha = 0.4f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.CheckCircle, null, tint = VaultEmerald, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = bannerInfo,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = VaultTextLight,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = { vaultViewModel.clearMessages() }) {
                                            Icon(Icons.Default.Close, contentDescription = "Ocultar aviso", tint = VaultTextSubtle, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Active Section Content
                    Box(modifier = Modifier.weight(1f)) {
                        when (uiState.activeSection) {
                            VaultSection.GALLERY -> {
                                VaultGalleryMenuView(
                                    uiState = uiState,
                                    onSelectSection = { vaultViewModel.selectSection(it) }
                                )
                            }

                            VaultSection.ACCOUNTS -> {
                                VaultAccountsSectionContent(
                                    uiState = uiState,
                                    onAccountClick = { selectedAccountForDetail = it },
                                    onCreateAccountClick = {
                                        vaultViewModel.clearMessages()
                                        accountBeingEdited = null
                                        showAccountEditorDialog = true
                                    }
                                )
                            }

                            VaultSection.SAT -> {
                                VaultSatSectionView(
                                    uiState = uiState,
                                    onSelectSubAccount = { vaultViewModel.selectSatSubAccount(it) },
                                    onSaveMetadata = { sub, rfc, portalPass, fielPass, csdPass, notes ->
                                        vaultViewModel.saveSatProfileMetadata(
                                            sub = sub,
                                            rfc = rfc,
                                            portalPassword = portalPass,
                                            fielPassword = fielPass,
                                            csdPassword = csdPass,
                                            notes = notes
                                        )
                                    },
                                    onUploadFile = { sub, slot, uri ->
                                        vaultViewModel.uploadSatFile(context, sub, slot, uri)
                                    },
                                    onRemoveFile = { sub, slot, ref ->
                                        vaultViewModel.removeSatFile(sub, slot, ref)
                                    },
                                    onExportFile = { ref, destUri ->
                                        vaultViewModel.exportDecryptedFileToUri(context, ref, destUri)
                                    }
                                )
                            }

                            VaultSection.IDENTITY -> {
                                VaultDocumentsSectionView(
                                    bucket = VaultItemBucket.IDENTITY,
                                    documents = uiState.identityDocuments,
                                    searchQuery = uiState.searchQuery,
                                    isBusy = uiState.isBusy,
                                    onAddDocumentClick = {
                                        vaultViewModel.clearMessages()
                                        documentBeingEdited = null
                                        showDocumentEditorDialog = true
                                    },
                                    onDocumentClick = { selectedDocumentForDetail = it }
                                )
                            }

                            VaultSection.PROPERTY -> {
                                VaultDocumentsSectionView(
                                    bucket = VaultItemBucket.PROPERTY,
                                    documents = uiState.propertyDocuments,
                                    searchQuery = uiState.searchQuery,
                                    isBusy = uiState.isBusy,
                                    onAddDocumentClick = {
                                        vaultViewModel.clearMessages()
                                        documentBeingEdited = null
                                        showDocumentEditorDialog = true
                                    },
                                    onDocumentClick = { selectedDocumentForDetail = it }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Account Detail Modal (only shown after user taps an account in Cuentas)
    val detailAccount = selectedAccountForDetail
    if (uiState.status == VaultLockStatus.UNLOCKED && detailAccount != null) {
        VaultAccountDetailDialog(
            account = detailAccount,
            onDismiss = { selectedAccountForDetail = null },
            onEdit = { acc ->
                selectedAccountForDetail = null
                accountBeingEdited = acc
                showAccountEditorDialog = true
            },
            onDelete = { acc ->
                vaultViewModel.deleteAccount(acc.id) {
                    selectedAccountForDetail = null
                }
            }
        )
    }

    // Create / Edit Account Modal
    if (uiState.status == VaultLockStatus.UNLOCKED && showAccountEditorDialog) {
        VaultAccountEditorDialog(
            initialAccount = accountBeingEdited,
            isBusy = uiState.isBusy,
            onDismiss = {
                showAccountEditorDialog = false
                accountBeingEdited = null
            },
            onSave = { accountToSave ->
                vaultViewModel.saveAccount(accountToSave) {
                    showAccountEditorDialog = false
                    accountBeingEdited = null
                }
            }
        )
    }

    // Document Detail Modal (Identity / Property)
    val detailDoc = selectedDocumentForDetail
    if (uiState.status == VaultLockStatus.UNLOCKED && detailDoc != null) {
        VaultDocumentDetailDialog(
            document = detailDoc,
            onDismiss = { selectedDocumentForDetail = null },
            onEdit = { doc ->
                selectedDocumentForDetail = null
                documentBeingEdited = doc
                showDocumentEditorDialog = true
            },
            onDelete = { doc ->
                vaultViewModel.deleteVaultDocument(doc) {
                    selectedDocumentForDetail = null
                }
            },
            onDecryptFileForPreview = { ref, onBytes, onErr ->
                vaultViewModel.decryptFileInMemory(ref, onBytes, onErr)
            },
            onExportFile = { ref, destUri ->
                vaultViewModel.exportDecryptedFileToUri(context, ref, destUri)
            }
        )
    }

    // Document Create / Edit Modal (Identity / Property)
    if (uiState.status == VaultLockStatus.UNLOCKED && showDocumentEditorDialog) {
        val activeBucket = when (uiState.activeSection) {
            VaultSection.PROPERTY -> VaultItemBucket.PROPERTY
            else -> documentBeingEdited?.bucket ?: VaultItemBucket.IDENTITY
        }
        VaultDocumentEditorDialog(
            bucket = activeBucket,
            initialDocument = documentBeingEdited,
            isBusy = uiState.isBusy,
            onDismiss = {
                showDocumentEditorDialog = false
                documentBeingEdited = null
            },
            onSave = { doc, pendingUri, removeExisting ->
                vaultViewModel.saveVaultDocument(
                    context = context,
                    document = doc,
                    pendingFileUri = pendingUri,
                    removeExistingFile = removeExisting
                ) {
                    showDocumentEditorDialog = false
                    documentBeingEdited = null
                }
            }
        )
    }

    // Vault-Specific Security Settings Modal (opened from Top Bar gear icon)
    if (uiState.status == VaultLockStatus.UNLOCKED && uiState.showSettingsDialog) {
        VaultSecuritySettingsDialog(
            biometricHardwareReady = uiState.biometricHardwareReady,
            biometricEnrolled = uiState.biometricEnrolled,
            isBusy = uiState.isBusy,
            onDismiss = { vaultViewModel.closeSettingsDialog() },
            onEnableBiometrics = { vaultViewModel.enrollBiometricsForActiveSession(context) },
            onDisableBiometrics = { vaultViewModel.disableBiometrics() },
            onRotateMasterKey = { cur, next, conf, done ->
                vaultViewModel.rotateMasterKey(cur, next, conf, done)
            }
        )
    }
}

@Composable
private fun VaultAccountsSectionContent(
    uiState: VaultUiState,
    onAccountClick: (DecryptedVaultAccount) -> Unit,
    onCreateAccountClick: () -> Unit
) {
    val filteredAccounts = remember(uiState.accounts, uiState.searchQuery) {
        val q = uiState.searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            uiState.accounts
        } else {
            uiState.accounts.filter { acc ->
                acc.name.lowercase().contains(q) || acc.email.lowercase().contains(q)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (uiState.accounts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(VaultEmerald.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = VaultEmerald,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Sin cuentas registradas",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = VaultTextLight
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Registra tus cuentas y contraseñas cifradas. Solo verás el nombre y correo a primera vista.",
                        style = MaterialTheme.typography.bodySmall,
                        color = VaultTextSubtle,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = onCreateAccountClick,
                        modifier = Modifier
                            .heightIn(min = 50.dp)
                            .testTag("vault_empty_add_account_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VaultEmerald,
                            contentColor = Color(0xFF042216)
                        )
                    ) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Registrar primera cuenta", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        } else if (filteredAccounts.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No se encontraron cuentas para \"${uiState.searchQuery}\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VaultTextSubtle
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
                    .testTag("vault_accounts_list"),
                contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(items = filteredAccounts, key = { it.id }) { account ->
                    VaultAccountListCard(
                        account = account,
                        onClick = { onAccountClick(account) }
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onCreateAccountClick,
            containerColor = VaultEmerald,
            contentColor = Color(0xFF042216),
            shape = RoundedCornerShape(18.dp),
            icon = { Icon(Icons.Default.Add, contentDescription = null) },
            text = { Text("Nueva cuenta", fontWeight = FontWeight.ExtraBold) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 20.dp)
                .testTag("vault_add_account_fab")
        )
    }
}

@Composable
private fun VaultLoadingState() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = VaultEmerald)
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Preparando bóveda cifrada...",
                style = MaterialTheme.typography.bodyMedium,
                color = VaultTextSubtle
            )
        }
    }
}

@Composable
private fun VaultMasterKeySetupView(
    uiState: VaultUiState,
    onSetupMasterKey: (masterKey: String, confirmKey: String, enableBiometric: Boolean) -> Unit
) {
    var masterKey by remember { mutableStateOf("") }
    var confirmKey by remember { mutableStateOf("") }
    var showKeys by remember { mutableStateOf(false) }
    var enableBiometric by remember(uiState.biometricHardwareReady) {
        mutableStateOf(uiState.biometricHardwareReady)
    }

    val strength = remember(masterKey) { SecurePasswordGenerator.analyzeStrength(masterKey) }
    val strengthCol = when (strength.level) {
        PasswordStrengthLevel.FORTRESS -> VaultEmerald
        PasswordStrengthLevel.STRONG -> VaultCyan
        PasswordStrengthLevel.FAIR -> VaultAmber
        PasswordStrengthLevel.WEAK -> VaultDanger
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = VaultTextLight,
        unfocusedTextColor = VaultTextLight,
        focusedBorderColor = VaultEmerald,
        unfocusedBorderColor = VaultCardBorder,
        focusedLabelColor = VaultEmerald,
        unfocusedLabelColor = VaultTextSubtle,
        cursorColor = VaultEmerald,
        focusedContainerColor = VaultObsidianMid,
        unfocusedContainerColor = VaultObsidianMid
    )

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(VaultEmerald.copy(alpha = 0.28f), Color.Transparent)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.VerifiedUser,
                    contentDescription = "Bóveda Segura",
                    tint = VaultEmerald,
                    modifier = Modifier.size(46.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Crear Bóveda Segura",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = VaultTextLight,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Establece tu Llave Maestra para proteger todas tus cuentas, certificados SAT y documentos.",
                style = MaterialTheme.typography.bodySmall,
                color = VaultTextSubtle,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(18.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = VaultCardSurface),
                border = BorderStroke(1.dp, VaultCardBorder)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    OutlinedTextField(
                        value = masterKey,
                        onValueChange = { masterKey = it },
                        label = { Text("Llave Maestra (mín. 8 caracteres)") },
                        leadingIcon = { Icon(Icons.Default.Key, null, tint = VaultEmerald) },
                        trailingIcon = {
                            IconButton(onClick = { showKeys = !showKeys }) {
                                Icon(
                                    imageVector = if (showKeys) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Mostrar llave maestra",
                                    tint = VaultTextSubtle
                                )
                            }
                        },
                        visualTransformation = if (showKeys) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_setup_master_key_input")
                    )

                    if (masterKey.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { strength.scoreFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = strengthCol,
                            trackColor = VaultCardBorder
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${strength.level.label} • ${strength.crackResistanceSummary}",
                            style = MaterialTheme.typography.labelSmall,
                            color = strengthCol
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = confirmKey,
                        onValueChange = { confirmKey = it },
                        label = { Text("Confirmar Llave Maestra") },
                        leadingIcon = { Icon(Icons.Default.Lock, null, tint = VaultCyan) },
                        visualTransformation = if (showKeys) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_setup_confirm_key_input")
                    )

                    if (uiState.biometricHardwareReady) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = VaultObsidianMid,
                            border = BorderStroke(1.dp, VaultCyan.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Fingerprint,
                                    contentDescription = null,
                                    tint = VaultCyan,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Vincular Huella o Rostro",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = VaultTextLight
                                    )
                                    Text(
                                        text = "Desbloqueo biométrico protegido por hardware",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VaultTextSubtle
                                    )
                                }
                                Switch(
                                    checked = enableBiometric,
                                    onCheckedChange = { enableBiometric = it },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color(0xFF042216),
                                        checkedTrackColor = VaultEmerald
                                    ),
                                    modifier = Modifier.testTag("vault_setup_biometric_switch")
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = VaultAmber.copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, VaultAmber.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Warning, null, tint = VaultAmber, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Memoriza tu Llave Maestra. Por seguridad real (Zero-Knowledge), nunca se envía ni se puede recuperar si se olvida.",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFDE68A)
                            )
                        }
                    }

                    if (uiState.errorMessage != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        VaultErrorBanner(message = uiState.errorMessage)
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = { onSetupMasterKey(masterKey, confirmKey, enableBiometric) },
                        enabled = !uiState.isBusy && masterKey.length >= 8 && confirmKey.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("vault_setup_submit_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VaultEmerald,
                            contentColor = Color(0xFF042216)
                        )
                    ) {
                        if (uiState.isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF042216)
                            )
                        } else {
                            Icon(Icons.Default.Shield, null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Activar Bóveda Blindada",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultLockedGateView(
    uiState: VaultUiState,
    onUnlockWithMasterKey: (String) -> Unit,
    onUnlockWithBiometrics: () -> Unit
) {
    var masterKeyInput by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = VaultTextLight,
        unfocusedTextColor = VaultTextLight,
        focusedBorderColor = VaultEmerald,
        unfocusedBorderColor = VaultCardBorder,
        focusedLabelColor = VaultEmerald,
        unfocusedLabelColor = VaultTextSubtle,
        cursorColor = VaultEmerald,
        focusedContainerColor = VaultObsidianMid,
        unfocusedContainerColor = VaultObsidianMid
    )

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                VaultEmerald.copy(alpha = 0.25f),
                                VaultCyan.copy(alpha = 0.1f),
                                Color.Transparent
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Bóveda Bloqueada",
                    tint = VaultEmerald,
                    modifier = Modifier.size(44.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Bóveda Segura",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = VaultTextLight
            )

            Spacer(modifier = Modifier.height(16.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = VaultCardSurface),
                border = BorderStroke(1.dp, VaultCardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (uiState.biometricEnrolled && uiState.biometricHardwareReady) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(VaultEmerald.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Fingerprint, null, tint = VaultEmerald, modifier = Modifier.size(26.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(VaultCyan.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Face, null, tint = VaultCyan, modifier = Modifier.size(24.dp))
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = onUnlockWithBiometrics,
                            enabled = !uiState.isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("vault_biometric_unlock_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VaultEmerald,
                                contentColor = Color(0xFF042216)
                            )
                        ) {
                            Icon(Icons.Default.Fingerprint, null, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Desbloquear con Huella o Rostro",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HorizontalDivider(modifier = Modifier.weight(1f), color = VaultCardBorder)
                            Text(
                                text = "  o usa tu Llave Maestra  ",
                                style = MaterialTheme.typography.labelSmall,
                                color = VaultTextSubtle
                            )
                            HorizontalDivider(modifier = Modifier.weight(1f), color = VaultCardBorder)
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                    } else {
                        Text(
                            text = "Ingresa tu Llave Maestra",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = VaultTextLight
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    OutlinedTextField(
                        value = masterKeyInput,
                        onValueChange = { masterKeyInput = it },
                        label = { Text("Llave Maestra") },
                        leadingIcon = { Icon(Icons.Default.Key, null, tint = VaultCyan) },
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    imageVector = if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Mostrar llave maestra",
                                    tint = VaultTextSubtle
                                )
                            }
                        },
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (!uiState.isBusy && uiState.lockoutRemainingSeconds == 0) {
                                    onUnlockWithMasterKey(masterKeyInput)
                                }
                            }
                        ),
                        colors = fieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_unlock_master_key_input")
                    )

                    if (uiState.errorMessage != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        VaultErrorBanner(message = uiState.errorMessage)
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = { onUnlockWithMasterKey(masterKeyInput) },
                        enabled = !uiState.isBusy && masterKeyInput.isNotBlank() && uiState.lockoutRemainingSeconds == 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("vault_unlock_master_key_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (uiState.biometricEnrolled) VaultCyan else VaultEmerald,
                            contentColor = Color(0xFF042216)
                        )
                    ) {
                        if (uiState.isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF042216)
                            )
                        } else if (uiState.lockoutRemainingSeconds > 0) {
                            Text(
                                text = "Bloqueado (${uiState.lockoutRemainingSeconds}s)",
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Icon(Icons.Default.Security, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Desbloquear Bóveda",
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * First-glance Vault Account Card (shows ONLY Account Name + Email + subtle 2FA badge).
 */
@Composable
private fun VaultAccountListCard(
    account: DecryptedVaultAccount,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("vault_account_card_${account.id}"),
        shape = RoundedCornerShape(18.dp),
        color = VaultCardSurface,
        border = BorderStroke(1.dp, VaultCardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                VaultEmerald.copy(alpha = 0.22f),
                                VaultCyan.copy(alpha = 0.16f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = account.name.trim().take(2).uppercase().ifEmpty { "CT" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = VaultEmerald
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = account.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = VaultTextLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (account.hasTwoFactor) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = VaultCyan.copy(alpha = 0.16f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhonelinkLock,
                                    contentDescription = "2FA Activo",
                                    tint = VaultCyan,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = "2FA",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = VaultCyan,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AlternateEmail,
                        contentDescription = null,
                        tint = VaultTextSubtle,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = account.email.ifBlank { "Sin correo registrado" },
                        style = MaterialTheme.typography.bodySmall,
                        color = VaultTextSubtle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Ver detalle cifrado",
                tint = VaultTextSubtle,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun VaultErrorBanner(
    message: String,
    onDismiss: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF3A141C),
        border = BorderStroke(1.dp, VaultDanger.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(
                start = 12.dp,
                top = 8.dp,
                bottom = 8.dp,
                end = if (onDismiss != null) 4.dp else 12.dp
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Warning, null, tint = VaultDanger, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFFECACA),
                modifier = Modifier.weight(1f)
            )
            if (onDismiss != null) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Ocultar error", tint = VaultDanger, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
