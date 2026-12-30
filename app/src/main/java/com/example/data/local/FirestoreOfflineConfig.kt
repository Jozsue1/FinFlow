package com.example.data.local

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Centralized offline-first Firestore configuration & live connectivity tracker.
 *
 * Ensures the named Firestore database (R.string.firestore_database_id) is ALWAYS
 * initialized with unlimited persistent local SQLite disk cache BEFORE any read or write,
 * and exposes non-blocking network state so repositories can commit immediately to local
 * cache when offline without stalling UI coroutines.
 */
object FirestoreOfflineConfig {

    private val initialized = AtomicBoolean(false)
    private val networkCallbackRegistered = AtomicBoolean(false)

    @Volatile
    private var appContextRef: Context? = null

    private val _isOnline = MutableStateFlow(true)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    fun ensureInitialized(context: Context) {
        val appCtx = context.applicationContext
        appContextRef = appCtx
        registerNetworkMonitorIfNeeded(appCtx)
        if (initialized.compareAndSet(false, true)) {
            val dbId = appCtx.getString(R.string.firestore_database_id)
            val firestore = FirebaseFirestore.getInstance(dbId)
            applyUnlimitedPersistentCache(firestore)
        }
    }

    fun getConfiguredFirestore(context: Context): FirebaseFirestore {
        val appCtx = context.applicationContext
        ensureInitialized(appCtx)
        val dbId = appCtx.getString(R.string.firestore_database_id)
        return FirebaseFirestore.getInstance(dbId).also { db ->
            applyUnlimitedPersistentCache(db)
        }
    }

    fun applyUnlimitedPersistentCache(firestore: FirebaseFirestore) {
        try {
            val settings = FirebaseFirestoreSettings.Builder(firestore.firestoreSettings)
                .setLocalCacheSettings(
                    PersistentCacheSettings.newBuilder()
                        .setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                        .build()
                )
                .build()
            firestore.firestoreSettings = settings
        } catch (_: Exception) {
            // Firestore instance already active; persistent cache remains enabled on Android
        }
    }

    fun isCurrentlyOnline(context: Context? = appContextRef): Boolean {
        val ctx = context?.applicationContext ?: return _isOnline.value
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return _isOnline.value
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        val connected = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
        _isOnline.value = connected
        return connected
    }

    private fun registerNetworkMonitorIfNeeded(appCtx: Context) {
        if (!networkCallbackRegistered.compareAndSet(false, true)) return
        val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        _isOnline.value = isCurrentlyOnline(appCtx)
        try {
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    _isOnline.value = true
                }

                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    _isOnline.value = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                }

                override fun onLost(network: Network) {
                    val current = cm.activeNetwork
                    val caps = cm.getNetworkCapabilities(current)
                    _isOnline.value = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
                }
            })
        } catch (_: Exception) {
            // Ignore in local JVM / Robolectric test environments
        }
    }
}
