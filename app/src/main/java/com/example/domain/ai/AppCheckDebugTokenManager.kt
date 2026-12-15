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

sealed interface SavedTokenComparison {
    data object Blank : SavedTokenComparison
    data object InvalidUuidFormat : SavedTokenComparison
    data object ActiveTokenUnavailable : SavedTokenComparison
    data object MatchesActiveToken : SavedTokenComparison
    data object DiffersFromActiveToken : SavedTokenComparison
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
    val tokenOriginStatus: String = if (BuildConfig.DEBUG) {
        "Active SDK Token Not Yet Loaded"
    } else {
        "Disabled in Release Build"
    },
    val supportsRuntimeTokenRestore: Boolean = false,
    val sdkVersionLabel: String = FIREBASE_APPCHECK_DEBUG_SDK_VERSION,
    val restoreSupportExplanation: String = RESTORE_LIMITATION_EXPLANATION,
    val sdkMechanismExplanation: String = "",
    val errorMessage: String? = null,
    val projectId: String = DEFAULT_FIREBASE_PROJECT_ID,
    val applicationId: String = BuildConfig.APPLICATION_ID,
    val isLoading: Boolean = false,
    val isTestingConnection: Boolean = false,
    val lastCheckedAtMillis: Long? = null
)

internal const val DEFAULT_FIREBASE_PROJECT_ID = "gen-lang-client-0969845568"
internal const val FIREBASE_APPCHECK_DEBUG_SDK_VERSION = "com.google.firebase:firebase-appcheck-debug:20.0.0"

private const val SDK_STORAGE_WAIT_ATTEMPTS = 10
private const val SDK_STORAGE_WAIT_STEP_MS = 50L
private val UUID_TOKEN_REGEX = Regex(
    "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"
)

private const val PUBLIC_API_EXPLANATION =
    "Firebase's public App Check Android API ($FIREBASE_APPCHECK_DEBUG_SDK_VERSION) uses " +
        "DebugAppCheckProviderFactory, which generates one UUID secret per installation, stores it in app-private " +
        "storage, and provides no public getter method (getAppCheckToken() returns a short-lived signed JWT, not the " +
        "Debug Token). Refreshing or testing connection reuses this active token and does not regenerate it."

private const val RESTORE_LIMITATION_EXPLANATION =
    "Not supported by $FIREBASE_APPCHECK_DEBUG_SDK_VERSION: DebugAppCheckProviderFactory.getInstance() provides no " +
        "documented public API or configuration method to inject or restore a previously saved Debug Token at runtime. " +
        "Saving a token in app DataStore or SharedPreferences cannot make the Firebase SDK use it, and app-local storage " +
        "is cleared when an app is uninstalled. You can paste a previously saved token below to compare it against the " +
        "currently active token."

/**
 * Coordinates safe, debug-only diagnostics of the official Firebase Android Debug Provider
 * (`com.google.firebase:firebase-appcheck-debug:20.0.0`).
 *
 * Security invariants:
 * - Never generates or fabricates a fallback UUID token.
 * - Never exposes or reads the debug secret in release builds ([isDebugBuild] == false).
 * - Never treats the signed App Check JWT returned by [FirebaseAppCheck.getAppCheckToken] as the Debug Secret.
 * - Never writes user-entered restore tokens into internal Firebase SDK SharedPreferences keys.
 * - Never logs the Debug Secret via `Log.*`, exposes it in error messages, or transmits it off-device.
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
            registrationDetail = "Use 'Retrieve Current Token' to inspect the active token, or 'Test Firebase App Check Connection' to verify server acceptance.",
            tokenReadState = DebugTokenReadState.MISSING_FROM_STORE,
            debugToken = null,
            tokenOriginStatus = "Pending retrieval (active installation token, not restored)",
            supportsRuntimeTokenRestore = false,
            sdkVersionLabel = FIREBASE_APPCHECK_DEBUG_SDK_VERSION,
            restoreSupportExplanation = RESTORE_LIMITATION_EXPLANATION,
            sdkMechanismExplanation = PUBLIC_API_EXPLANATION,
            errorMessage = state.initializationError,
            projectId = resolveProjectId(),
            applicationId = state.applicationId,
            isLoading = false,
            isTestingConnection = false
        )
    }

    /**
     * Retrieves the currently active Debug Token for this installation without forcing
     * token regeneration or claiming restoration.
     */
    suspend fun retrieveCurrentToken(): AppCheckSetupSnapshot =
        inspectDebugState(forceRefreshExchange = false, isConnectionTest = false)

    /**
     * Tests whether Firebase App Check servers currently accept this installation's active Debug Token
     * by requesting a fresh App Check token exchange (`forceRefresh = true`).
     */
    suspend fun testAppCheckConnection(): AppCheckSetupSnapshot =
        inspectDebugState(forceRefreshExchange = true, isConnectionTest = true)

    suspend fun refreshDebugSetup(forceRefreshExchange: Boolean = true): AppCheckSetupSnapshot =
        inspectDebugState(forceRefreshExchange = forceRefreshExchange, isConnectionTest = forceRefreshExchange)

    private suspend fun inspectDebugState(
        forceRefreshExchange: Boolean,
        isConnectionTest: Boolean
    ): AppCheckSetupSnapshot {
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
                registrationDetail = "Connection test cannot run until DebugAppCheckProviderFactory initializes cleanly.",
                tokenReadState = DebugTokenReadState.ERROR,
                debugToken = null,
                tokenOriginStatus = "Unavailable (Provider Initialization Error)",
                supportsRuntimeTokenRestore = false,
                sdkVersionLabel = FIREBASE_APPCHECK_DEBUG_SDK_VERSION,
                restoreSupportExplanation = RESTORE_LIMITATION_EXPLANATION,
                sdkMechanismExplanation = PUBLIC_API_EXPLANATION,
                errorMessage = errDetail,
                projectId = resolveProjectId(),
                applicationId = runtimeState.applicationId,
                isLoading = false,
                isTestingConnection = false,
                lastCheckedAtMillis = System.currentTimeMillis()
            )
        }

        // Trigger/query the official App Check provider first. In DebugAppCheckProvider, this awaits
        // `debugSecretTask` completion (generating/reading the installation secret) and performs
        // token exchange against Firebase App Check servers so connection status is verified honestly.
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
                    if (isConnectionTest) {
                        "Connection test passed: Firebase App Check accepted this installation's active Debug Token " +
                            "and issued a valid App Check token."
                    } else {
                        "Verified: Firebase exchanged this installation's active debug secret for a valid App Check token."
                    }

            is AppCheckExchangeOutcome.RejectedOrUnregistered ->
                DeviceRegistrationStatus.NOT_REGISTERED to
                    "Not yet registered in Firebase Console (${sanitizeErrorDetail(exchangeOutcome.detail, sdkToken)}). " +
                    "Copy the active Debug Token below and register it in Firebase Console → App Check → Apps → " +
                    "Manage debug tokens, then run Test Firebase App Check Connection."

            is AppCheckExchangeOutcome.OfflineOrTransientError ->
                DeviceRegistrationStatus.OFFLINE_OR_UNVERIFIED to
                    "Could not verify registration with Firebase (${sanitizeErrorDetail(exchangeOutcome.detail, sdkToken)}). " +
                    "Check internet access or wait up to 30 seconds after saving in Firebase Console, then test connection again."
        }

        val tokenReadState: DebugTokenReadState
        val errorMsg: String?
        val tokenOrigin: String
        if (!sdkToken.isNullOrBlank()) {
            tokenReadState = DebugTokenReadState.AVAILABLE
            errorMsg = null
            tokenOrigin = when (regStatus) {
                DeviceRegistrationStatus.REGISTERED_VERIFIED ->
                    "Active SDK Token • Registered & Verified (Not Restored)"
                DeviceRegistrationStatus.NOT_REGISTERED ->
                    "Active SDK Token • Not Registered in Console (Not Restored)"
                else ->
                    "Active SDK Token • Registration Unverified (Not Restored)"
            }
        } else {
            tokenReadState = DebugTokenReadState.MISSING_FROM_STORE
            tokenOrigin = "No Active SDK Token Found (Not Restored)"
            errorMsg = "No Debug Secret was found for this installation yet. " +
                "Because the public SDK does not provide a getter API and LinguaMaster never generates fake tokens, " +
                "tap Retrieve Current Token while initialized or check Logcat tag 'DebugAppCheckProvider'."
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
            tokenOriginStatus = tokenOrigin,
            supportsRuntimeTokenRestore = false,
            sdkVersionLabel = FIREBASE_APPCHECK_DEBUG_SDK_VERSION,
            restoreSupportExplanation = RESTORE_LIMITATION_EXPLANATION,
            sdkMechanismExplanation = PUBLIC_API_EXPLANATION,
            errorMessage = errorMsg,
            projectId = resolveProjectId(),
            applicationId = runtimeState.applicationId,
            isLoading = false,
            isTestingConnection = false,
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
        registrationDetail = "Debug token inspection, restoration, and DebugAppCheckProviderFactory are strictly disabled in release builds.",
        tokenReadState = DebugTokenReadState.UNAVAILABLE_IN_RELEASE,
        debugToken = null,
        tokenOriginStatus = "Disabled in Release Build",
        supportsRuntimeTokenRestore = false,
        sdkVersionLabel = FIREBASE_APPCHECK_DEBUG_SDK_VERSION,
        restoreSupportExplanation = "Release builds enforce real app attestation and never allow debug token injection.",
        sdkMechanismExplanation = "Release builds never enable DebugAppCheckProviderFactory or expose debug secrets.",
        errorMessage = null,
        projectId = resolveProjectId(),
        applicationId = BuildConfig.APPLICATION_ID,
        isLoading = false,
        isTestingConnection = false,
        lastCheckedAtMillis = System.currentTimeMillis()
    )

    companion object {
        /**
         * Compares a user-pasted saved token against the active SDK token without logging or storing it.
         */
        fun compareSavedTokenWithActive(
            savedTokenInput: String,
            activeToken: String?
        ): SavedTokenComparison {
            val trimmed = savedTokenInput.trim()
            if (trimmed.isEmpty()) return SavedTokenComparison.Blank
            if (!UUID_TOKEN_REGEX.matches(trimmed)) return SavedTokenComparison.InvalidUuidFormat
            val active = activeToken?.trim()?.takeIf { it.isNotEmpty() }
                ?: return SavedTokenComparison.ActiveTokenUnavailable
            return if (trimmed.equals(active, ignoreCase = true)) {
                SavedTokenComparison.MatchesActiveToken
            } else {
                SavedTokenComparison.DiffersFromActiveToken
            }
        }

        private fun sanitizeErrorDetail(rawDetail: String, activeToken: String?): String {
            val token = activeToken?.trim()?.takeIf { it.length >= 8 } ?: return rawDetail
            return rawDetail.replace(token, "[REDACTED]", ignoreCase = true)
        }
    }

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
