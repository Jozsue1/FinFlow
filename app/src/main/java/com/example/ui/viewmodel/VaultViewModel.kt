package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.DecryptedSatProfile
import com.example.data.model.DecryptedVaultAccount
import com.example.data.model.DecryptedVaultDocument
import com.example.data.model.EncryptedVaultAccountRecord
import com.example.data.model.EncryptedVaultItemRecord
import com.example.data.model.SatSubAccount
import com.example.data.model.VaultFileRef
import com.example.data.model.VaultItemBucket
import com.example.data.model.VaultMasterConfig
import com.example.data.model.VaultSection
import com.example.data.repository.VaultConfigSnapshot
import com.example.data.repository.VaultRepository
import com.example.security.VaultBiometricKeystoreManager
import com.example.security.VaultCryptoEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Arrays

enum class VaultLockStatus {
    LOADING,
    NEEDS_MASTER_KEY_SETUP,
    LOCKED,
    UNLOCKED
}

enum class SatFileSlot {
    FIEL_CER,
    FIEL_KEY,
    CSD_CER,
    CSD_KEY,
    EXTRA_DOC
}

data class VaultUiState(
    val status: VaultLockStatus = VaultLockStatus.LOADING,
    val activeSection: VaultSection = VaultSection.GALLERY,
    val selectedSatSubAccount: SatSubAccount = SatSubAccount.MARLEN,
    val isSearchExpanded: Boolean = false,
    val showSettingsDialog: Boolean = false,
    val isBusy: Boolean = false,
    val accounts: List<DecryptedVaultAccount> = emptyList(),
    val satProfiles: Map<SatSubAccount, DecryptedSatProfile> = emptyMap(),
    val identityDocuments: List<DecryptedVaultDocument> = emptyList(),
    val propertyDocuments: List<DecryptedVaultDocument> = emptyList(),
    val encryptedCount: Int = 0,
    val searchQuery: String = "",
    val biometricHardwareReady: Boolean = false,
    val biometricEnrolled: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val failedAttempts: Int = 0,
    val lockoutRemainingSeconds: Int = 0
)

/**
 * Stateful zero-knowledge security controller for FinFlow's Password, SAT, & Document Vault.
 *
 * The raw 256-bit Data Encryption Key (DEK) exists ONLY in volatile RAM ([activeDek])
 * while unlocked and is explicitly zeroed on [lockVault], user switch, or [onCleared].
 */
class VaultViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = VaultRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(VaultUiState())
    val uiState: StateFlow<VaultUiState> = _uiState.asStateFlow()

    private var boundUserId: String = ""
    private var masterConfig: VaultMasterConfig? = null
    private var latestEncryptedAccounts: List<EncryptedVaultAccountRecord> = emptyList()
    private var latestEncryptedItems: List<EncryptedVaultItemRecord> = emptyList()
    private var activeDek: ByteArray? = null

    private var configJob: Job? = null
    private var accountsJob: Job? = null
    private var itemsJob: Job? = null
    private var lockoutTimerJob: Job? = null

    fun bindUser(userId: String) {
        if (userId == boundUserId && configJob != null) {
            refreshBiometricFlags()
            return
        }
        lockVault(clearMessages = true)
        configJob?.cancel()
        accountsJob?.cancel()
        itemsJob?.cancel()
        boundUserId = userId
        masterConfig = null
        latestEncryptedAccounts = emptyList()
        latestEncryptedItems = emptyList()

        if (userId.isBlank()) {
            _uiState.value = VaultUiState(
                status = VaultLockStatus.LOADING,
                errorMessage = "Inicia sesión para usar tu bóveda segura."
            )
            return
        }

        val appCtx = getApplication<Application>().applicationContext
        _uiState.value = VaultUiState(
            status = VaultLockStatus.LOADING,
            biometricHardwareReady = VaultBiometricKeystoreManager.isBiometricHardwareReady(appCtx),
            biometricEnrolled = VaultBiometricKeystoreManager.isVaultBiometricEnrolled(appCtx, userId)
        )

        configJob = viewModelScope.launch {
            repository.observeMasterConfig(userId).collectLatest { snapshot ->
                when (snapshot) {
                    VaultConfigSnapshot.Loading -> {
                        if (activeDek == null) {
                            _uiState.update { it.copy(status = VaultLockStatus.LOADING, errorMessage = null) }
                        }
                    }
                    VaultConfigSnapshot.NotConfigured -> {
                        masterConfig = null
                        wipeDekInMemory()
                        VaultBiometricKeystoreManager.clearVaultBiometric(appCtx, userId)
                        _uiState.update {
                            it.copy(
                                status = VaultLockStatus.NEEDS_MASTER_KEY_SETUP,
                                accounts = emptyList(),
                                satProfiles = emptyMap(),
                                identityDocuments = emptyList(),
                                propertyDocuments = emptyList(),
                                biometricEnrolled = false,
                                errorMessage = null
                            )
                        }
                    }
                    is VaultConfigSnapshot.Configured -> {
                        masterConfig = snapshot.config
                        val isCurrentlyUnlocked = activeDek != null
                        _uiState.update {
                            it.copy(
                                status = if (isCurrentlyUnlocked) VaultLockStatus.UNLOCKED else VaultLockStatus.LOCKED,
                                biometricHardwareReady = VaultBiometricKeystoreManager.isBiometricHardwareReady(appCtx),
                                biometricEnrolled = VaultBiometricKeystoreManager.isVaultBiometricEnrolled(appCtx, userId),
                                errorMessage = null
                            )
                        }
                    }
                    is VaultConfigSnapshot.Error -> {
                        _uiState.update { it.copy(errorMessage = snapshot.message) }
                    }
                }
            }
        }

        accountsJob = viewModelScope.launch {
            repository.observeEncryptedAccounts(userId).collectLatest { records ->
                latestEncryptedAccounts = records
                updateEncryptedCount()
                val dek = activeDek
                if (dek != null) {
                    decryptAccountsIntoState(records, dek)
                }
            }
        }

        itemsJob = viewModelScope.launch {
            repository.observeEncryptedItems(userId).collectLatest { records ->
                latestEncryptedItems = records
                updateEncryptedCount()
                val dek = activeDek
                if (dek != null) {
                    decryptItemsIntoState(records, dek)
                }
            }
        }
    }

    private fun updateEncryptedCount() {
        _uiState.update { it.copy(encryptedCount = latestEncryptedAccounts.size + latestEncryptedItems.size) }
    }

    fun selectSection(section: VaultSection) {
        _uiState.update {
            it.copy(
                activeSection = section,
                isSearchExpanded = false,
                searchQuery = "",
                errorMessage = null,
                infoMessage = null
            )
        }
    }

    fun selectSatSubAccount(sub: SatSubAccount) {
        _uiState.update { it.copy(selectedSatSubAccount = sub, errorMessage = null, infoMessage = null) }
    }

    fun toggleSearchBar() {
        _uiState.update { state ->
            val next = !state.isSearchExpanded
            state.copy(
                isSearchExpanded = next,
                searchQuery = if (next) state.searchQuery else ""
            )
        }
    }

    fun closeSearchBar() {
        _uiState.update { it.copy(isSearchExpanded = false, searchQuery = "") }
    }

    fun openSettingsDialog() {
        if (_uiState.value.status == VaultLockStatus.UNLOCKED) {
            _uiState.update { it.copy(showSettingsDialog = true, errorMessage = null) }
        }
    }

    fun closeSettingsDialog() {
        _uiState.update { it.copy(showSettingsDialog = false) }
    }

    fun refreshBiometricFlags() {
        val uid = boundUserId
        if (uid.isBlank()) return
        val appCtx = getApplication<Application>().applicationContext
        _uiState.update {
            it.copy(
                biometricHardwareReady = VaultBiometricKeystoreManager.isBiometricHardwareReady(appCtx),
                biometricEnrolled = VaultBiometricKeystoreManager.isVaultBiometricEnrolled(appCtx, uid)
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    fun setupMasterKey(
        masterKey: String,
        confirmMasterKey: String,
        enableBiometricsAfterSetup: Boolean,
        activityContext: Context
    ) {
        val uid = boundUserId
        if (uid.isBlank()) return
        if (masterKey.length < 8) {
            _uiState.update { it.copy(errorMessage = "La Llave Maestra debe tener al menos 8 caracteres.") }
            return
        }
        if (masterKey != confirmMasterKey) {
            _uiState.update { it.copy(errorMessage = "Las llaves maestras no coinciden.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, infoMessage = null) }
            val chars = masterKey.toCharArray()
            val setupResult = try {
                withContext(Dispatchers.Default) {
                    VaultCryptoEngine.createMasterVaultSetup(uid, chars)
                }
            } finally {
                Arrays.fill(chars, '\u0000')
            }

            val saveResult = repository.saveMasterConfig(setupResult.config, isUpdate = false)
            if (saveResult.isFailure) {
                Arrays.fill(setupResult.rawDek, 0)
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        errorMessage = saveResult.exceptionOrNull()?.message
                            ?: "No se pudo guardar la configuración de la bóveda."
                    )
                }
                return@launch
            }

            masterConfig = setupResult.config
            wipeDekInMemory()
            activeDek = setupResult.rawDek
            decryptAllIntoState(setupResult.rawDek)

            _uiState.update {
                it.copy(
                    status = VaultLockStatus.UNLOCKED,
                    activeSection = VaultSection.GALLERY,
                    isBusy = false,
                    failedAttempts = 0,
                    lockoutRemainingSeconds = 0,
                    infoMessage = "Bóveda cifrada activada correctamente."
                )
            }

            if (enableBiometricsAfterSetup && VaultBiometricKeystoreManager.isBiometricHardwareReady(activityContext)) {
                enrollBiometricsForActiveSession(activityContext)
            }
        }
    }

    fun unlockWithMasterKey(masterKey: String) {
        val uid = boundUserId
        val config = masterConfig ?: return
        if (_uiState.value.lockoutRemainingSeconds > 0) return
        if (masterKey.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Ingresa tu Llave Maestra.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, infoMessage = null) }
            val chars = masterKey.toCharArray()
            val unwrappedDek = try {
                withContext(Dispatchers.Default) {
                    VaultCryptoEngine.unlockWithMasterKey(uid, chars, config)
                }
            } finally {
                Arrays.fill(chars, '\u0000')
            }

            if (unwrappedDek == null) {
                val nextAttempts = _uiState.value.failedAttempts + 1
                val cooldownSecs = when {
                    nextAttempts >= 6 -> 60
                    nextAttempts == 5 -> 30
                    nextAttempts == 4 -> 15
                    nextAttempts == 3 -> 5
                    else -> 0
                }
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        failedAttempts = nextAttempts,
                        lockoutRemainingSeconds = cooldownSecs,
                        errorMessage = if (cooldownSecs > 0) {
                            "Llave Maestra incorrecta. Protección activa ($cooldownSecs s)."
                        } else {
                            "Llave Maestra incorrecta. Intenta nuevamente."
                        }
                    )
                }
                if (cooldownSecs > 0) {
                    startLockoutCountdown(cooldownSecs)
                }
                return@launch
            }

            wipeDekInMemory()
            activeDek = unwrappedDek
            decryptAllIntoState(unwrappedDek)
            _uiState.update {
                it.copy(
                    status = VaultLockStatus.UNLOCKED,
                    activeSection = VaultSection.GALLERY,
                    isBusy = false,
                    failedAttempts = 0,
                    lockoutRemainingSeconds = 0,
                    errorMessage = null
                )
            }
        }
    }

    fun unlockWithBiometrics(activityContext: Context) {
        val uid = boundUserId
        if (uid.isBlank() || masterConfig == null) return
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }

        VaultBiometricKeystoreManager.unlockWithBiometrics(
            context = activityContext,
            userId = uid,
            onUnlocked = { dek ->
                viewModelScope.launch {
                    wipeDekInMemory()
                    activeDek = dek
                    decryptAllIntoState(dek)
                    _uiState.update {
                        it.copy(
                            status = VaultLockStatus.UNLOCKED,
                            activeSection = VaultSection.GALLERY,
                            isBusy = false,
                            failedAttempts = 0,
                            lockoutRemainingSeconds = 0,
                            errorMessage = null
                        )
                    }
                }
            },
            onError = { msg ->
                refreshBiometricFlags()
                _uiState.update { it.copy(errorMessage = msg) }
            },
            onCancelled = {}
        )
    }

    fun enrollBiometricsForActiveSession(activityContext: Context) {
        val uid = boundUserId
        val dek = activeDek
        if (uid.isBlank() || dek == null) {
            _uiState.update { it.copy(errorMessage = "Desbloquea la bóveda primero para configurar biometría.") }
            return
        }
        VaultBiometricKeystoreManager.enrollBiometricUnlock(
            context = activityContext,
            userId = uid,
            rawDek = dek,
            onSuccess = {
                refreshBiometricFlags()
                _uiState.update {
                    it.copy(
                        errorMessage = null,
                        infoMessage = "Desbloqueo biométrico vinculado con Android Keystore."
                    )
                }
            },
            onError = { msg ->
                _uiState.update { it.copy(errorMessage = msg) }
            },
            onCancelled = {}
        )
    }

    fun disableBiometrics() {
        val uid = boundUserId
        if (uid.isBlank()) return
        val appCtx = getApplication<Application>().applicationContext
        VaultBiometricKeystoreManager.clearVaultBiometric(appCtx, uid)
        refreshBiometricFlags()
        _uiState.update {
            it.copy(infoMessage = "Desbloqueo biométrico desactivado para este dispositivo.")
        }
    }

    fun rotateMasterKey(
        currentMasterKey: String,
        newMasterKey: String,
        confirmNewMasterKey: String,
        onComplete: () -> Unit
    ) {
        val uid = boundUserId
        val config = masterConfig ?: return
        val dek = activeDek ?: return

        if (newMasterKey.length < 8) {
            _uiState.update { it.copy(errorMessage = "La nueva Llave Maestra debe tener al menos 8 caracteres.") }
            return
        }
        if (newMasterKey != confirmNewMasterKey) {
            _uiState.update { it.copy(errorMessage = "La confirmación de la nueva Llave Maestra no coincide.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, infoMessage = null) }
            val currentChars = currentMasterKey.toCharArray()
            val verifiedDek = try {
                withContext(Dispatchers.Default) {
                    VaultCryptoEngine.unlockWithMasterKey(uid, currentChars, config)
                }
            } finally {
                Arrays.fill(currentChars, '\u0000')
            }

            if (verifiedDek == null) {
                _uiState.update {
                    it.copy(isBusy = false, errorMessage = "La Llave Maestra actual es incorrecta.")
                }
                return@launch
            }
            Arrays.fill(verifiedDek, 0)

            val newChars = newMasterKey.toCharArray()
            val newConfig = try {
                withContext(Dispatchers.Default) {
                    VaultCryptoEngine.wrapDekWithMasterKey(uid, newChars, dek)
                }
            } finally {
                Arrays.fill(newChars, '\u0000')
            }

            val saveRes = repository.saveMasterConfig(newConfig, isUpdate = true)
            if (saveRes.isSuccess) {
                masterConfig = newConfig
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        infoMessage = "Llave Maestra actualizada con nuevo cifrado."
                    )
                }
                onComplete()
            } else {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        errorMessage = saveRes.exceptionOrNull()?.message
                            ?: "No se pudo actualizar la Llave Maestra."
                    )
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // ACCOUNTS CRUD
    // -------------------------------------------------------------------------

    fun saveAccount(account: DecryptedVaultAccount, onSaved: () -> Unit) {
        val uid = boundUserId
        val dek = activeDek
        if (uid.isBlank() || dek == null) {
            _uiState.update { it.copy(errorMessage = "La bóveda está bloqueada.") }
            return
        }
        if (account.name.isBlank() || account.password.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Nombre y contraseña son obligatorios.") }
            return
        }

        val isUpdate = account.id.isNotBlank()
        val targetId = if (isUpdate) account.id else repository.allocateAccountId()

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, infoMessage = null) }
            val encrypted = withContext(Dispatchers.Default) {
                VaultCryptoEngine.encryptAccount(
                    userId = uid,
                    accountId = targetId,
                    account = account.copy(id = targetId),
                    dek = dek
                )
            }
            val result = repository.saveEncryptedAccount(encrypted, isUpdate = isUpdate)
            if (result.isSuccess) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        infoMessage = if (isUpdate) "Cuenta actualizada y cifrada." else "Cuenta guardada cifrada."
                    )
                }
                onSaved()
            } else {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        errorMessage = result.exceptionOrNull()?.message ?: "No se pudo guardar la cuenta."
                    )
                }
            }
        }
    }

    fun deleteAccount(accountId: String, onDeleted: () -> Unit = {}) {
        if (boundUserId.isBlank() || activeDek == null || accountId.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, infoMessage = null) }
            val result = repository.deleteEncryptedAccount(accountId)
            if (result.isSuccess) {
                _uiState.update { it.copy(isBusy = false, infoMessage = "Cuenta eliminada.") }
                onDeleted()
            } else {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        errorMessage = result.exceptionOrNull()?.message ?: "No se pudo eliminar la cuenta."
                    )
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // SAT PROFILES (MARLEN & JOSUÉ) — e.firma (.cer/.key + FIEL pass) & CSD (.cer/.key + CSD pass)
    // -------------------------------------------------------------------------

    fun getOrCreateSatProfile(sub: SatSubAccount): DecryptedSatProfile {
        return _uiState.value.satProfiles[sub]
            ?: DecryptedSatProfile(profileId = sub.docId, ownerName = sub.displayName)
    }

    fun saveSatProfileMetadata(
        sub: SatSubAccount,
        rfc: String,
        portalPassword: String,
        fielPassword: String,
        csdPassword: String,
        notes: String,
        onSaved: () -> Unit = {}
    ) {
        val current = getOrCreateSatProfile(sub)
        val updated = current.copy(
            rfc = rfc.trim().uppercase(),
            portalPassword = portalPassword,
            fielPassword = fielPassword,
            csdPassword = csdPassword,
            notes = notes.trim(),
            updatedAtMillis = System.currentTimeMillis()
        )
        persistSatProfile(sub, updated, "Datos fiscales de ${sub.displayName} cifrados y guardados.", onSaved)
    }

    fun uploadSatFile(
        context: Context,
        sub: SatSubAccount,
        slot: SatFileSlot,
        uri: Uri
    ) {
        val uid = boundUserId
        val dek = activeDek
        if (uid.isBlank() || dek == null) return

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, infoMessage = null) }
            val readRes = readFileFromUri(context, uri, optimizeImages = slot == SatFileSlot.EXTRA_DOC)
            if (readRes.isFailure) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        errorMessage = readRes.exceptionOrNull()?.message ?: "No se pudo leer el archivo."
                    )
                }
                return@launch
            }
            val (fileName, mimeType, rawBytes) = readRes.getOrThrow()
            val newFileId = repository.allocateFileId()
            val chunks = try {
                withContext(Dispatchers.Default) {
                    VaultCryptoEngine.encryptBinaryFile(uid, newFileId, rawBytes, dek)
                }
            } catch (e: Exception) {
                Arrays.fill(rawBytes, 0)
                _uiState.update { it.copy(isBusy = false, errorMessage = e.message ?: "Error al cifrar archivo.") }
                return@launch
            } finally {
                Arrays.fill(rawBytes, 0)
            }

            val uploadRes = repository.saveEncryptedFileChunks(chunks)
            if (uploadRes.isFailure) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        errorMessage = uploadRes.exceptionOrNull()?.message ?: "No se pudo subir el archivo cifrado."
                    )
                }
                return@launch
            }

            val fileRef = VaultFileRef(
                fileId = newFileId,
                fileName = fileName,
                mimeType = mimeType,
                sizeBytes = rawBytes.size.toLong(),
                totalChunks = chunks.size,
                uploadedAtMillis = System.currentTimeMillis()
            )

            val current = getOrCreateSatProfile(sub)
            val replacedOldFile: VaultFileRef? = when (slot) {
                SatFileSlot.FIEL_CER -> current.fielCerFile
                SatFileSlot.FIEL_KEY -> current.fielKeyFile
                SatFileSlot.CSD_CER -> current.csdCerFile
                SatFileSlot.CSD_KEY -> current.csdKeyFile
                SatFileSlot.EXTRA_DOC -> null
            }

            val updated = when (slot) {
                SatFileSlot.FIEL_CER -> current.copy(fielCerFile = fileRef)
                SatFileSlot.FIEL_KEY -> current.copy(fielKeyFile = fileRef)
                SatFileSlot.CSD_CER -> current.copy(csdCerFile = fileRef)
                SatFileSlot.CSD_KEY -> current.copy(csdKeyFile = fileRef)
                SatFileSlot.EXTRA_DOC -> current.copy(extraFiles = current.extraFiles + fileRef)
            }

            persistSatProfile(sub, updated, "Archivo \"$fileName\" cifrado con AES-256-GCM.") {
                if (replacedOldFile != null && replacedOldFile.fileId.isNotBlank()) {
                    viewModelScope.launch {
                        repository.deleteEncryptedFileChunks(replacedOldFile.fileId, replacedOldFile.totalChunks)
                    }
                }
            }
        }
    }

    fun removeSatFile(sub: SatSubAccount, slot: SatFileSlot, targetFile: VaultFileRef) {
        val current = getOrCreateSatProfile(sub)
        val updated = when (slot) {
            SatFileSlot.FIEL_CER -> current.copy(fielCerFile = null)
            SatFileSlot.FIEL_KEY -> current.copy(fielKeyFile = null)
            SatFileSlot.CSD_CER -> current.copy(csdCerFile = null)
            SatFileSlot.CSD_KEY -> current.copy(csdKeyFile = null)
            SatFileSlot.EXTRA_DOC -> current.copy(extraFiles = current.extraFiles.filterNot { it.fileId == targetFile.fileId })
        }
        persistSatProfile(sub, updated, "Archivo eliminado de ${sub.displayName}.") {
            viewModelScope.launch {
                repository.deleteEncryptedFileChunks(targetFile.fileId, targetFile.totalChunks)
            }
        }
    }

    private fun persistSatProfile(
        sub: SatSubAccount,
        profile: DecryptedSatProfile,
        successMsg: String,
        onSaved: () -> Unit = {}
    ) {
        val uid = boundUserId
        val dek = activeDek
        if (uid.isBlank() || dek == null) return
        val existsInFirestore = latestEncryptedItems.any { it.id == sub.docId }

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, infoMessage = null) }
            val encrypted = withContext(Dispatchers.Default) {
                VaultCryptoEngine.encryptSatProfile(uid, profile, dek)
            }
            val saveRes = repository.saveEncryptedItem(encrypted, isUpdate = existsInFirestore)
            if (saveRes.isSuccess) {
                _uiState.update { it.copy(isBusy = false, infoMessage = successMsg) }
                onSaved()
            } else {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        errorMessage = saveRes.exceptionOrNull()?.message ?: "No se pudo guardar el perfil SAT."
                    )
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // IDENTITY & PROPERTY/CONTRACT DOCUMENTS CRUD
    // -------------------------------------------------------------------------

    fun saveVaultDocument(
        context: Context,
        document: DecryptedVaultDocument,
        pendingFileUri: Uri?,
        removeExistingFile: Boolean,
        onSaved: () -> Unit
    ) {
        val uid = boundUserId
        val dek = activeDek
        if (uid.isBlank() || dek == null) return
        if (document.title.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Ingresa un título para el documento.") }
            return
        }

        val isUpdate = document.id.isNotBlank()
        val targetDocId = if (isUpdate) document.id else repository.allocateItemId()

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, infoMessage = null) }

            var finalFileRef = if (removeExistingFile) null else document.attachedFile
            val oldFileToCleanup = if (removeExistingFile || pendingFileUri != null) document.attachedFile else null

            if (pendingFileUri != null) {
                val readRes = readFileFromUri(context, pendingFileUri, optimizeImages = true)
                if (readRes.isFailure) {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = readRes.exceptionOrNull()?.message ?: "No se pudo leer el archivo adjunto."
                        )
                    }
                    return@launch
                }
                val (fileName, mimeType, rawBytes) = readRes.getOrThrow()
                val newFileId = repository.allocateFileId()
                val chunks = try {
                    withContext(Dispatchers.Default) {
                        VaultCryptoEngine.encryptBinaryFile(uid, newFileId, rawBytes, dek)
                    }
                } catch (e: Exception) {
                    Arrays.fill(rawBytes, 0)
                    _uiState.update { it.copy(isBusy = false, errorMessage = e.message ?: "Error al cifrar archivo.") }
                    return@launch
                } finally {
                    Arrays.fill(rawBytes, 0)
                }

                val uploadRes = repository.saveEncryptedFileChunks(chunks)
                if (uploadRes.isFailure) {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = uploadRes.exceptionOrNull()?.message ?: "No se pudo subir el archivo cifrado."
                        )
                    }
                    return@launch
                }

                finalFileRef = VaultFileRef(
                    fileId = newFileId,
                    fileName = fileName,
                    mimeType = mimeType,
                    sizeBytes = rawBytes.size.toLong(),
                    totalChunks = chunks.size,
                    uploadedAtMillis = System.currentTimeMillis()
                )
            }

            val finalDoc = document.copy(
                id = targetDocId,
                attachedFile = finalFileRef,
                updatedAtMillis = System.currentTimeMillis()
            )
            val encrypted = withContext(Dispatchers.Default) {
                VaultCryptoEngine.encryptDocument(uid, targetDocId, finalDoc, dek)
            }
            val saveRes = repository.saveEncryptedItem(encrypted, isUpdate = isUpdate)
            if (saveRes.isSuccess) {
                if (oldFileToCleanup != null && oldFileToCleanup.fileId.isNotBlank()) {
                    repository.deleteEncryptedFileChunks(oldFileToCleanup.fileId, oldFileToCleanup.totalChunks)
                }
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        infoMessage = if (isUpdate) "Documento actualizado y cifrado." else "Documento cifrado y guardado."
                    )
                }
                onSaved()
            } else {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        errorMessage = saveRes.exceptionOrNull()?.message ?: "No se pudo guardar el documento."
                    )
                }
            }
        }
    }

    fun deleteVaultDocument(document: DecryptedVaultDocument, onDeleted: () -> Unit = {}) {
        if (boundUserId.isBlank() || activeDek == null || document.id.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, infoMessage = null) }
            val delRes = repository.deleteEncryptedItem(document.id)
            if (delRes.isSuccess) {
                document.attachedFile?.let { fileRef ->
                    if (fileRef.fileId.isNotBlank()) {
                        repository.deleteEncryptedFileChunks(fileRef.fileId, fileRef.totalChunks)
                    }
                }
                _uiState.update { it.copy(isBusy = false, infoMessage = "Documento eliminado de la bóveda.") }
                onDeleted()
            } else {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        errorMessage = delRes.exceptionOrNull()?.message ?: "No se pudo eliminar el documento."
                    )
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // ON-DEMAND FILE DECRYPTION (PREVIEW IN RAM OR EXPORT TO USER-CHOSEN SAF URI)
    // -------------------------------------------------------------------------

    fun decryptFileInMemory(
        fileRef: VaultFileRef,
        onDecrypted: (ByteArray) -> Unit,
        onError: (String) -> Unit
    ) {
        val uid = boundUserId
        val dek = activeDek
        if (uid.isBlank() || dek == null) {
            onError("La bóveda está bloqueada.")
            return
        }
        viewModelScope.launch {
            val chunksRes = repository.fetchEncryptedFileChunks(fileRef.fileId, fileRef.totalChunks)
            if (chunksRes.isFailure) {
                onError(chunksRes.exceptionOrNull()?.message ?: "No se pudo descargar el archivo cifrado.")
                return@launch
            }
            val decryptedBytes = withContext(Dispatchers.Default) {
                VaultCryptoEngine.decryptBinaryFile(uid, fileRef.fileId, chunksRes.getOrThrow(), dek)
            }
            if (decryptedBytes == null) {
                onError("Error de integridad al descifrar el archivo.")
            } else {
                onDecrypted(decryptedBytes)
            }
        }
    }

    fun exportDecryptedFileToUri(
        context: Context,
        fileRef: VaultFileRef,
        destinationUri: Uri
    ) {
        _uiState.update { it.copy(isBusy = true, errorMessage = null, infoMessage = null) }
        decryptFileInMemory(
            fileRef = fileRef,
            onDecrypted = { bytes ->
                viewModelScope.launch {
                    val writeRes = withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                                out.write(bytes)
                                out.flush()
                            } ?: throw IllegalStateException("No se pudo abrir el destino seleccionado.")
                        }
                    }
                    Arrays.fill(bytes, 0)
                    if (writeRes.isSuccess) {
                        _uiState.update {
                            it.copy(
                                isBusy = false,
                                infoMessage = "Copia de \"${fileRef.fileName}\" guardada correctamente."
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                isBusy = false,
                                errorMessage = writeRes.exceptionOrNull()?.message ?: "Error al guardar el archivo."
                            )
                        }
                    }
                }
            },
            onError = { err ->
                _uiState.update { it.copy(isBusy = false, errorMessage = err) }
            }
        )
    }

    private suspend fun readFileFromUri(
        context: Context,
        uri: Uri,
        optimizeImages: Boolean
    ): Result<Triple<String, String, ByteArray>> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            var displayName = "archivo_seguro"
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val candidate = cursor.getString(idx)
                        if (!candidate.isNullOrBlank()) displayName = candidate
                    }
                }
            }
            val mimeType = resolver.getType(uri)
                ?: inferMimeTypeFromFileName(displayName)

            val rawBytes = resolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(chunk)
                    if (read <= 0) break
                    total += read
                    if (total > 12 * 1024 * 1024) {
                        throw IllegalArgumentException("El archivo seleccionado supera los 12 MB.")
                    }
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            } ?: throw IllegalStateException("No se pudo abrir el archivo seleccionado.")

            if (rawBytes.isEmpty()) {
                throw IllegalArgumentException("El archivo seleccionado está vacío.")
            }

            // Never modify .cer / .key / PDF files — only gently optimize oversized photos
            val isImage = mimeType.startsWith("image/", ignoreCase = true)
            if (optimizeImages && isImage && rawBytes.size > 450 * 1024) {
                val compressed = compressImageForVault(rawBytes)
                if (compressed != null && compressed.size < rawBytes.size) {
                    val jpegName = if (displayName.contains('.')) {
                        displayName.substringBeforeLast('.') + ".jpg"
                    } else {
                        "$displayName.jpg"
                    }
                    return@runCatching Triple(jpegName, "image/jpeg", compressed)
                }
            }

            if (rawBytes.size > VaultCryptoEngine.MAX_VAULT_FILE_BYTES) {
                throw IllegalArgumentException("El archivo supera el límite cifrado de 5 MB.")
            }
            Triple(displayName, mimeType, rawBytes)
        }
    }

    private fun compressImageForVault(rawBytes: ByteArray): ByteArray? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            var sample = 1
            while (maxDim / sample > 1800) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return null
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
            bitmap.recycle()
            out.toByteArray()
        } catch (_: Exception) {
            null
        }
    }

    private fun inferMimeTypeFromFileName(name: String): String {
        val lower = name.lowercase()
        return when {
            lower.endsWith(".cer") -> "application/pkix-cert"
            lower.endsWith(".key") -> "application/octet-stream"
            lower.endsWith(".pdf") -> "application/pdf"
            lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
            lower.endsWith(".png") -> "image/png"
            lower.endsWith(".webp") -> "image/webp"
            else -> "application/octet-stream"
        }
    }

    // -------------------------------------------------------------------------
    // LOCK & MEMORY ZEROIZATION
    // -------------------------------------------------------------------------

    fun lockVault(clearMessages: Boolean = false) {
        wipeDekInMemory()
        val nextStatus = when {
            boundUserId.isBlank() -> VaultLockStatus.LOADING
            masterConfig != null -> VaultLockStatus.LOCKED
            _uiState.value.status == VaultLockStatus.NEEDS_MASTER_KEY_SETUP -> VaultLockStatus.NEEDS_MASTER_KEY_SETUP
            else -> VaultLockStatus.LOADING
        }
        _uiState.update {
            it.copy(
                status = nextStatus,
                activeSection = VaultSection.GALLERY,
                isSearchExpanded = false,
                showSettingsDialog = false,
                accounts = emptyList(),
                satProfiles = emptyMap(),
                identityDocuments = emptyList(),
                propertyDocuments = emptyList(),
                searchQuery = "",
                isBusy = false,
                errorMessage = if (clearMessages) null else it.errorMessage,
                infoMessage = if (clearMessages) null else it.infoMessage
            )
        }
    }

    private suspend fun decryptAllIntoState(dek: ByteArray) {
        decryptAccountsIntoState(latestEncryptedAccounts, dek)
        decryptItemsIntoState(latestEncryptedItems, dek)
    }

    private suspend fun decryptAccountsIntoState(
        records: List<EncryptedVaultAccountRecord>,
        dek: ByteArray
    ) {
        val uid = boundUserId
        val decrypted = withContext(Dispatchers.Default) {
            records.mapNotNull { record ->
                VaultCryptoEngine.decryptAccount(uid, record, dek)
            }.sortedBy { it.name.lowercase() }
        }
        if (activeDek != null) {
            _uiState.update { it.copy(accounts = decrypted) }
        }
    }

    private suspend fun decryptItemsIntoState(
        records: List<EncryptedVaultItemRecord>,
        dek: ByteArray
    ) {
        val uid = boundUserId
        val (satMap, identityList, propertyList) = withContext(Dispatchers.Default) {
            val sat = mutableMapOf<SatSubAccount, DecryptedSatProfile>()
            val identity = mutableListOf<DecryptedVaultDocument>()
            val property = mutableListOf<DecryptedVaultDocument>()

            for (record in records) {
                when (VaultItemBucket.fromId(record.section)) {
                    VaultItemBucket.SAT -> {
                        val sub = SatSubAccount.fromDocId(record.id)
                        if (sub != null) {
                            VaultCryptoEngine.decryptSatProfile(uid, record, dek)?.let {
                                sat[sub] = it
                            }
                        }
                    }
                    VaultItemBucket.IDENTITY -> {
                        VaultCryptoEngine.decryptDocument(uid, record, dek)?.let {
                            identity.add(it)
                        }
                    }
                    VaultItemBucket.PROPERTY -> {
                        VaultCryptoEngine.decryptDocument(uid, record, dek)?.let {
                            property.add(it)
                        }
                    }
                }
            }
            Triple(
                sat.toMap(),
                identity.sortedBy { it.title.lowercase() },
                property.sortedBy { it.title.lowercase() }
            )
        }
        if (activeDek != null) {
            _uiState.update {
                it.copy(
                    satProfiles = satMap,
                    identityDocuments = identityList,
                    propertyDocuments = propertyList
                )
            }
        }
    }

    private fun startLockoutCountdown(seconds: Int) {
        lockoutTimerJob?.cancel()
        lockoutTimerJob = viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0) {
                delay(1000L)
                remaining--
                _uiState.update { it.copy(lockoutRemainingSeconds = remaining) }
            }
        }
    }

    private fun wipeDekInMemory() {
        activeDek?.let { Arrays.fill(it, 0) }
        activeDek = null
    }

    override fun onCleared() {
        wipeDekInMemory()
        lockoutTimerJob?.cancel()
        configJob?.cancel()
        accountsJob?.cancel()
        itemsJob?.cancel()
        super.onCleared()
    }
}
