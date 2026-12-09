package com.example.domain.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.IOException
import java.net.UnknownHostException
import kotlin.coroutines.resume

enum class DebugProviderInitStatus {
    INITIALIZED,
    NOT_INITIALIZED,
    DISABLED_IN_RELEASE,
    ERROR
}

enum class DeviceRegistrationStatus {
    CHECKING,
    REGISTERED_VERIFIED,
    NOT_REGISTERED,
    OFFLINE_OR_UNVERIFIED,
    UNAVAILABLE_IN_RELEASE
}

enum class DebugTokenReadState {
    AVAILABLE,
    MISSING_FROM_STORE,
    UNAVAILABLE_IN_RELEASE,
    ERROR
}

sealed interface AppCheckExchangeOutcome {
    data object Registered : AppCheckExchangeOutcome
    data class RejectedOrUnregistered(val detail: String) : AppCheckExchangeOutcome
    data class OfflineOrTransientError(val detail: String) : AppCheckExchangeOutcome
}

data class AppCheckSetupSnapshot(
    val isDebugBuild: Boolean = BuildConfig.DEBUG,
    val appCheckStatusLabel: String = if (BuildConfig.DEBUG) "Pending Inspection" else "App Check Active (Release)",
    val debugProviderStatus: DebugProviderInitStatus = if (BuildConfig.DEBUG) {
        if (AppCheckRuntimeState.isConfigured) DebugProviderInitStatus.INITIALIZED
        else DebugProviderInitStatus.NOT_INITIALIZED
    } else {
        DebugProviderInitStatus.DISABLED_IN_RELEASE
    },
    val providerName: String = AppCheckRuntimeState.providerName,
    val registrationStatus: DeviceRegistrationStatus = if (BuildConfig.DEBUG) {
        DeviceRegistrationStatus.CHECKING
    } else {
        DeviceRegistrationStatus.UNAVAILABLE_IN_RELEASE
    },
    val registrationDetail: String = "",
    val tokenReadState: DebugTokenReadState = if (BuildConfig.DEBUG) {
        DebugTokenReadState.MISSING_FROM_STORE
    } else {
        DebugTokenReadState.UNAVAILABLE_IN_RELEASE
    },
    val debugToken: String? = null,
    val sdkMechanismExplanation: String = "",
    val errorMessage: String? = null,
    val projectId: String = DEFAULT_FIREBASE_PROJECT_ID,
    val applicationId: String = BuildConfig.APPLICATION_ID,
    val isLoading: Boolean = false,
    val lastCheckedAtMillis: Long? = null
)

internal const val DEFAULT_FIREBASE_PROJECT_ID = "gen-lang-client-0969845568"

private const val SDK_STORAGE_WAIT_ATTEMPTS = 10
private const val SDK_STORAGE_WAIT_STEP_MS = 50L

private const val PUBLIC_API_EXPLANATION =
    "Firebase's public App Check Android API (DebugAppCheckProviderFactory) has no official getter method " +
        "for the Debug Secret (getAppCheckToken() returns a short-lived signed App Check JWT, not the Debug Secret). " +
        "By default, DebugAppCheckProvider generates a UUID once, persists it privately via StorageHelper in MODE_PRIVATE " +
        "SharedPreferences, and prints it to Logcat. In debug builds only, LinguaMaster reads that persisted SDK value directly " +
        "on your phone so no computer or ADB is required."

/**
 * Coordinates safe, debug-only inspection of the official Firebase Android Debug Provider
 * (`com.google.firebase:firebase-appcheck-debug`).
 *
 * Security invariants:
 * - Never generates or fabricates a fallback UUID token.
 * - Never exposes or reads the debug secret in release builds ([isDebugBuild] == false).
 * - Never treats the signed App Check JWT returned by [FirebaseAppCheck.getAppCheckToken] as the Debug Secret.
 * - Never logs the Debug Secret via `Log.*` or transmits it off-device.
 */
class AppCheckDebugTokenManager(
    private val context: Context,
    private val isDebugBuild: Boolean = BuildConfig.DEBUG,
    private val initEnsureAction: (Context) -> Unit = ::ensureAppCheckConfigured,
    private val exchangeChecker: (suspend (Boolean) -> AppCheckExchangeOutcome)? = null,
    private val sdkStoreReader: ((Context, String) -> String?)? = null
) {

    fun initialSnapshot(): AppCheckSetupSnapshot {
        if (!isDebugBuild) {
            return releaseDisabledSnapshot()
        }
        val state = AppCheckRuntimeState.statusSnapshot()
        val initStatus = when {
            state.initializationError != null -> DebugProviderInitStatus.ERROR
            state.isConfigured && state.providerName == "DebugAppCheckProviderFactory" ->
                DebugProviderInitStatus.INITIALIZED
            else -> DebugProviderInitStatus.NOT_INITIALIZED
        }
        return AppCheckSetupSnapshot(
            isDebugBuild = true,
            appCheckStatusLabel = if (state.isConfigured) {
                "App Check Active (Debug Provider)"
            } else {
                "Not Yet Initialized"
            },
            debugProviderStatus = initStatus,
            providerName = state.providerName,
            registrationStatus = DeviceRegistrationStatus.CHECKING,
            registrationDetail = "Tap Refresh / Retrieve Token to verify whether Firebase Console recognizes this device.",
            tokenReadState = DebugTokenReadState.MISSING_FROM_STORE,
            debugToken = null,
            sdkMechanismExplanation = PUBLIC_API_EXPLANATION,
            errorMessage = state.initializationError,
            projectId = resolveProjectId(),
            applicationId = state.applicationId,
            isLoading = false
        )
    }

    suspend fun refreshDebugSetup(forceRefreshExchange: Boolean = true): AppCheckSetupSnapshot {
        if (!isDebugBuild) {
            return releaseDisabledSnapshot()
        }

        val appContext = context.applicationContext
        val ensureResult = runCatching { initEnsureAction(appContext) }
        val runtimeState = AppCheckRuntimeState.statusSnapshot()
        val initFailure = ensureResult.exceptionOrNull()?.let {
            it.localizedMessage?.takeIf { msg -> msg.isNotBlank() } ?: it.javaClass.simpleName
        } ?: runtimeState.initializationError

        if (initFailure != null || !runtimeState.isConfigured ||
            runtimeState.providerName != "DebugAppCheckProviderFactory"
        ) {
            val errDetail = initFailure
                ?: "DebugAppCheckProviderFactory is not installed (active: ${runtimeState.providerName})."
            return AppCheckSetupSnapshot(
                isDebugBuild = true,
                appCheckStatusLabel = "App Check Initialization Error",
                debugProviderStatus = if (initFailure != null) {
                    DebugProviderInitStatus.ERROR
                } else {
                    DebugProviderInitStatus.NOT_INITIALIZED
                },
                providerName = runtimeState.providerName,
                registrationStatus = DeviceRegistrationStatus.OFFLINE_OR_UNVERIFIED,
                registrationDetail = "Registration cannot be checked until DebugAppCheckProviderFactory initializes cleanly.",
                tokenReadState = DebugTokenReadState.ERROR,
                debugToken = null,
                sdkMechanismExplanation = PUBLIC_API_EXPLANATION,
                errorMessage = errDetail,
                projectId = resolveProjectId(),
                applicationId = runtimeState.applicationId,
                isLoading = false,
                lastCheckedAtMillis = System.currentTimeMillis()
            )
        }

        // Trigger/query the official App Check provider first. In DebugAppCheckProvider, this awaits
        // `debugSecretTask` completion (generating/reading the secret in StorageHelper) and attempts
        // token exchange against Firebase App Check servers so registration status is tested honestly.
        val exchangeOutcome = if (exchangeChecker != null) {
            exchangeChecker.invoke(forceRefreshExchange)
        } else {
            verifyTokenExchangeWithFirebase(appContext, forceRefreshExchange)
        }

        val persistenceKey = resolvePersistenceKey()
        val sdkToken = if (!persistenceKey.isNullOrBlank()) {
            readSdkPersistedDebugSecret(appContext, persistenceKey)
        } else {
            null
        }

        val (regStatus, regDetail) = when (exchangeOutcome) {
            AppCheckExchangeOutcome.Registered ->
                DeviceRegistrationStatus.REGISTERED_VERIFIED to
                    "Verified: Firebase exchanged this device's debug secret for a valid App Check token. " +
                    "Online Gemini AI requests are authorized."

            is AppCheckExchangeOutcome.RejectedOrUnregistered ->
                DeviceRegistrationStatus.NOT_REGISTERED to
                    "Not yet registered in Firebase Console (${exchangeOutcome.detail}). Copy the Debug Token below " +
                    "and register it in Firebase Console → App Check → Apps → Manage debug tokens, then tap Refresh."

            is AppCheckExchangeOutcome.OfflineOrTransientError ->
                DeviceRegistrationStatus.OFFLINE_OR_UNVERIFIED to
                    "Could not verify registration with Firebase (${exchangeOutcome.detail}). " +
                    "Check internet access or wait 30 seconds after saving in Firebase Console, then tap Refresh."
        }

        val tokenReadState: DebugTokenReadState
        val errorMsg: String?
        if (!sdkToken.isNullOrBlank()) {
            tokenReadState = DebugTokenReadState.AVAILABLE
            errorMsg = null
        } else {
            tokenReadState = DebugTokenReadState.MISSING_FROM_STORE
            errorMsg = "No Debug Secret was found in the Firebase SDK's private StorageHelper store on this device. " +
                "Because the public SDK does not provide a getter API and LinguaMaster never generates fake tokens, " +
                "tap Refresh / Retrieve Token while initialized or check Logcat tag 'DebugAppCheckProvider'."
        }

        return AppCheckSetupSnapshot(
            isDebugBuild = true,
            appCheckStatusLabel = "App Check Active (Debug Provider)",
            debugProviderStatus = DebugProviderInitStatus.INITIALIZED,
            providerName = runtimeState.providerName,
            registrationStatus = regStatus,
            registrationDetail = regDetail,
            tokenReadState = tokenReadState,
            debugToken = sdkToken,
            sdkMechanismExplanation = PUBLIC_API_EXPLANATION,
            errorMessage = errorMsg,
            projectId = resolveProjectId(),
            applicationId = runtimeState.applicationId,
            isLoading = false,
            lastCheckedAtMillis = System.currentTimeMillis()
        )
    }

    private fun releaseDisabledSnapshot(): AppCheckSetupSnapshot = AppCheckSetupSnapshot(
        isDebugBuild = false,
        appCheckStatusLabel = if (AppCheckRuntimeState.isConfigured) {
            "App Check Active (Release Build)"
        } else {
            "Release Build Security"
        },
        debugProviderStatus = DebugProviderInitStatus.DISABLED_IN_RELEASE,
        providerName = AppCheckRuntimeState.providerName.takeUnless {
            it == "DebugAppCheckProviderFactory"
        } ?: "RecaptchaAppCheckProviderFactory",
        registrationStatus = DeviceRegistrationStatus.UNAVAILABLE_IN_RELEASE,
        registrationDetail = "Debug token inspection and DebugAppCheckProviderFactory are strictly disabled in release builds.",
        tokenReadState = DebugTokenReadState.UNAVAILABLE_IN_RELEASE,
        debugToken = null,
        sdkMechanismExplanation = "Release builds never enable DebugAppCheckProviderFactory or expose debug secrets.",
        errorMessage = null,
        projectId = resolveProjectId(),
        applicationId = BuildConfig.APPLICATION_ID,
        isLoading = false,
        lastCheckedAtMillis = System.currentTimeMillis()
    )

    private suspend fun readSdkPersistedDebugSecret(
        appContext: Context,
        persistenceKey: String
    ): String? {
        // Strict safety guard: never touch debug secret storage outside debug builds.
        if (!isDebugBuild) return null

        val readOnce: () -> String? = {
            if (sdkStoreReader != null) {
                sdkStoreReader.invoke(appContext, persistenceKey)
            } else {
                appContext.getSharedPreferences(
                    "$APP_CHECK_DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                ).getString(APP_CHECK_DEBUG_SECRET_KEY, null)
            }?.trim()?.takeIf { it.isNotEmpty() }
        }

        readOnce()?.let { return it }

        // Firebase DebugAppCheckProvider.StorageHelper writes via SharedPreferences.Editor.apply()
        // on Firebase's background executor; yield briefly for it to flush before concluding missing.
        repeat(SDK_STORAGE_WAIT_ATTEMPTS) {
            delay(SDK_STORAGE_WAIT_STEP_MS)
            readOnce()?.let { return it }
        }
        return null
    }

    private fun resolvePersistenceKey(): String? {
        AppCheckRuntimeState.persistenceKey?.takeIf { it.isNotBlank() }?.let { return it }
        return runCatching {
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                FirebaseApp.getInstance().persistenceKey
            } else {
                null
            }
        }.getOrNull()
    }

    private fun resolveProjectId(): String {
        AppCheckRuntimeState.projectId?.takeIf { it.isNotBlank() }?.let { return it }
        return runCatching {
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                FirebaseApp.getInstance().options.projectId
            } else {
                null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: DEFAULT_FIREBASE_PROJECT_ID
    }

    private suspend fun verifyTokenExchangeWithFirebase(
        appContext: Context,
        forceRefresh: Boolean
    ): AppCheckExchangeOutcome {
        if (!hasInternetConnection(appContext)) {
            return AppCheckExchangeOutcome.OfflineOrTransientError("Device appears offline")
        }
        return suspendCancellableCoroutine { cont ->
            try {
                FirebaseAppCheck.getInstance()
                    .getAppCheckToken(forceRefresh)
                    .addOnSuccessListener {
                        // We do NOT store or return the signed AppCheckToken JWT here; we only confirm
                        // Firebase accepted our device's Debug Secret during token exchange.
                        if (cont.isActive) cont.resume(AppCheckExchangeOutcome.Registered)
                    }
                    .addOnFailureListener { err ->
                        val fullMsg = generateSequence<Throwable>(err) { it.cause }
                            .joinToString(" ") { it.message.orEmpty() }
                        val lower = fullMsg.lowercase()
                        val outcome = when {
                            err is UnknownHostException || err is IOException ||
                                "network" in lower || "unable to resolve host" in lower ||
                                !hasInternetConnection(appContext) ->
                                AppCheckExchangeOutcome.OfflineOrTransientError(
                                    err.localizedMessage?.takeIf { it.isNotBlank() } ?: "Network unavailable"
                                )
                            "403" in lower || "attestation" in lower || "app check" in lower ||
                                "token is invalid" in lower || "not allowed" in lower ||
                                "permission" in lower ->
                                AppCheckExchangeOutcome.RejectedOrUnregistered(
                                    err.localizedMessage?.takeIf { it.isNotBlank() } ?: "HTTP 403 / Unregistered token"
                                )
                            else ->
                                AppCheckExchangeOutcome.RejectedOrUnregistered(
                                    err.localizedMessage?.takeIf { it.isNotBlank() } ?: err.javaClass.simpleName
                                )
                        }
                        if (cont.isActive) cont.resume(outcome)
                    }
            } catch (e: Exception) {
                if (cont.isActive) {
                    cont.resume(
                        AppCheckExchangeOutcome.OfflineOrTransientError(
                            e.localizedMessage?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
                        )
                    )
                }
            }
        }
    }

    private fun hasInternetConnection(appContext: Context): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
