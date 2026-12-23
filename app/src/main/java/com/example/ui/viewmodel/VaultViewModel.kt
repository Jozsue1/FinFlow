package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.DecryptedVaultAccount
import com.example.data.model.EncryptedVaultAccountRecord
import com.example.data.model.VaultMasterConfig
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
import java.util.Arrays

enum class VaultLockStatus {
    LOADING,
    NEEDS_MASTER_KEY_SETUP,
    LOCKED,
    UNLOCKED
}

data class VaultUiState(
    val status: VaultLockStatus = VaultLockStatus.LOADING,
    val isBusy: Boolean = false,
    val accounts: List<DecryptedVaultAccount> = emptyList(),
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
 * Stateful security controller for the FinFlow Password & Account Vault.
 *
 * The raw 256-bit Data Encryption Key (DEK) is held ONLY inside volatile RAM ([activeDek])
 * while unlocked, and is explicitly wiped with zeroes on [lockVault], user switch, or [onCleared].
 */
class VaultViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = VaultRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(VaultUiState())
    val uiState: StateFlow<VaultUiState> = _uiState.asStateFlow()

    private var boundUserId: String = ""
    private var masterConfig: VaultMasterConfig? = null
    private var latestEncryptedRecords: List<EncryptedVaultAccountRecord> = emptyList()
    private var activeDek: ByteArray? = null

    private var configJob: Job? = null
    private var accountsJob: Job? = null
    private var lockoutTimerJob: Job? = null

    fun bindUser(userId: String) {
        if (userId == boundUserId && configJob != null) {
            refreshBiometricFlags()
            return
        }
        lockVault(clearMessages = true)
        configJob?.cancel()
        accountsJob?.cancel()
        boundUserId = userId
        masterConfig = null
        latestEncryptedRecords = emptyList()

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
                latestEncryptedRecords = records
                _uiState.update { it.copy(encryptedCount = records.size) }
                val dek = activeDek
                if (dek != null) {
                    decryptRecordsIntoState(records, dek)
                }
            }
        }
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

    /**
     * Creates a brand-new Master Key + 256-bit DEK and saves the zero-knowledge config to Firestore.
     * Optionally enrolls device biometrics immediately while the DEK is unlocked.
     */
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
            decryptRecordsIntoState(latestEncryptedRecords, setupResult.rawDek)

            _uiState.update {
                it.copy(
                    status = VaultLockStatus.UNLOCKED,
                    isBusy = false,
                    failedAttempts = 0,
                    lockoutRemainingSeconds = 0,
                    infoMessage = "Bóveda cifrada AES-256-GCM activada correctamente."
                )
            }

            if (enableBiometricsAfterSetup && VaultBiometricKeystoreManager.isBiometricHardwareReady(activityContext)) {
                enrollBiometricsForActiveSession(activityContext)
            }
        }
    }

    /**
     * Unlocks the vault using the Master Key via PBKDF2-HMAC-SHA256 + AES-256-GCM verification.
     * Applies progressive brute-force cooldown after 3 consecutive failed attempts.
     */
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
                            "Llave Maestra incorrecta. Protección anti-fuerza bruta activa ($cooldownSecs s)."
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
            decryptRecordsIntoState(latestEncryptedRecords, unwrappedDek)
            _uiState.update {
                it.copy(
                    status = VaultLockStatus.UNLOCKED,
                    isBusy = false,
                    failedAttempts = 0,
                    lockoutRemainingSeconds = 0,
                    errorMessage = null
                )
            }
        }
    }

    /**
     * Prompts device Biometrics (Fingerprint / Face) to unwrap the Keystore-sealed DEK.
     */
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
                    decryptRecordsIntoState(latestEncryptedRecords, dek)
                    _uiState.update {
                        it.copy(
                            status = VaultLockStatus.UNLOCKED,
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
            onCancelled = {
                // Keep quiet on user cancel so they can type Master Key or tap biometric again
            }
        )
    }

    /**
     * Enrolls or re-enrolls hardware-backed biometric unlock using the currently unlocked DEK.
     */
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

    /**
     * Rotates the Master Key by verifying [currentMasterKey] and re-wrapping the active DEK
     * under [newMasterKey] with a brand-new 256-bit salt and fresh GCM IVs.
     */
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

    /**
     * Encrypts and stores a new or updated vault account in Firestore.
     */
    fun saveAccount(account: DecryptedVaultAccount, onSaved: () -> Unit) {
        val uid = boundUserId
        val dek = activeDek
        if (uid.isBlank() || dek == null) {
            _uiState.update { it.copy(errorMessage = "La bóveda está bloqueada. Desbloquéala primero.") }
            return
        }
        if (account.name.isBlank()) {
            _uiState.update { it.copy(errorMessage = "El nombre de la cuenta es obligatorio.") }
            return
        }
        if (account.password.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Ingresa o genera una contraseña para la cuenta.") }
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
                        infoMessage = if (isUpdate) "Cuenta actualizada y cifrada." else "Cuenta guardada con cifrado AES-256."
                    )
                }
                onSaved()
            } else {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        errorMessage = result.exceptionOrNull()?.message
                            ?: "No se pudo guardar la cuenta cifrada."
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
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        infoMessage = "Cuenta eliminada de la bóveda."
                    )
                }
                onDeleted()
            } else {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        errorMessage = result.exceptionOrNull()?.message
                            ?: "No se pudo eliminar la cuenta."
                    )
                }
            }
        }
    }

    /**
     * Immediately locks the vault, clears all decrypted accounts from state, and zeroes the DEK in RAM.
     */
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
                accounts = emptyList(),
                searchQuery = "",
                isBusy = false,
                errorMessage = if (clearMessages) null else it.errorMessage,
                infoMessage = if (clearMessages) null else it.infoMessage
            )
        }
    }

    private suspend fun decryptRecordsIntoState(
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
        super.onCleared()
    }
}
