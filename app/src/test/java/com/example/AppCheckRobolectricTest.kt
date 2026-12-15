package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.domain.ai.APP_CHECK_DEBUG_SECRET_KEY
import com.example.domain.ai.APP_CHECK_DEBUG_STORE_PREFIX
import com.example.domain.ai.AppCheckDebugTokenManager
import com.example.domain.ai.AppCheckExchangeOutcome
import com.example.domain.ai.AppCheckRuntimeState
import com.example.domain.ai.DebugProviderInitStatus
import com.example.domain.ai.DebugTokenReadState
import com.example.domain.ai.DeviceRegistrationStatus
import com.example.domain.ai.LinguaAiService
import com.example.domain.ai.configureAppCheck
import com.example.domain.ai.ensureAppCheckConfigured
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AppCheckRobolectricTest {

    private lateinit var context: Context
    private lateinit var persistenceKey: String

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        persistenceKey = FirebaseApp.getInstance().persistenceKey
        context.getSharedPreferences(
            "$APP_CHECK_DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        ).edit().clear().commit()
        AppCheckRuntimeState.isConfigured = false
        AppCheckRuntimeState.providerName = "Uninitialized"
        AppCheckRuntimeState.initializationError = null
        AppCheckRuntimeState.persistenceKey = persistenceKey
    }

    @Test
    fun `debug build installs DebugAppCheckProviderFactory and does not bundle Play Integrity`() {
        assertTrue(BuildConfig.DEBUG)

        configureAppCheck(context, intent = null)

        val status = AppCheckRuntimeState.statusSnapshot()
        assertTrue(status.isConfigured)
        assertTrue(status.isDebugBuild)
        assertEquals("DebugAppCheckProviderFactory", status.providerName)
        assertFalse(status.playIntegrityRequired)
        assertNull(status.initializationError)
        assertEquals(BuildConfig.APPLICATION_ID, status.applicationId)

        val playIntegrityPresent = runCatching {
            Class.forName("com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory")
            true
        }.getOrDefault(false)
        assertFalse("Play Integrity provider should not be bundled for personal debug APK", playIntegrityPresent)
    }

    @Test
    fun `intent extra debug secret is committed synchronously and preserved across personal relaunch`() {
        val sdkTestUuid = UUID.randomUUID().toString()
        val intent = Intent().putExtra("FIREBASE_APPCHECK_DEBUG_TOKEN", sdkTestUuid)

        configureAppCheck(context, intent)

        val prefs = context.getSharedPreferences(
            "$APP_CHECK_DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        )
        assertEquals(sdkTestUuid, prefs.getString(APP_CHECK_DEBUG_SECRET_KEY, null))

        // Subsequent normal launcher launch (no Intent extra) must preserve persisted secret
        configureAppCheck(context, intent = null)
        assertEquals(sdkTestUuid, prefs.getString(APP_CHECK_DEBUG_SECRET_KEY, null))
    }

    @Test
    fun `ensureAppCheckConfigured initializes once before Firebase AI and does not re-init unnecessarily`() {
        var initCalls = 0
        val manager = AppCheckDebugTokenManager(
            context = context,
            isDebugBuild = true,
            initEnsureAction = {
                if (!AppCheckRuntimeState.isConfigured) {
                    initCalls++
                    configureAppCheck(it, null)
                }
            },
            exchangeChecker = { AppCheckExchangeOutcome.RejectedOrUnregistered("HTTP 403") }
        )

        assertFalse(AppCheckRuntimeState.isConfigured)
        ensureAppCheckConfigured(context)
        assertTrue(AppCheckRuntimeState.isConfigured)

        // Calling refresh after configureAppCheck already ran must NOT trigger a second init
        runBlocking { manager.refreshDebugSetup(forceRefreshExchange = true) }
        assertEquals(0, initCalls)
    }

    @Test
    fun `debug token manager reads only real SDK persisted secret and never fabricates when missing`() = runBlocking {
        configureAppCheck(context, intent = null)

        // Case 1: SDK StorageHelper store has NO persisted secret -> must return null and MISSING_FROM_STORE
        val missingManager = AppCheckDebugTokenManager(
            context = context,
            isDebugBuild = true,
            exchangeChecker = { AppCheckExchangeOutcome.RejectedOrUnregistered("HTTP 403") },
            sdkStoreReader = { _, _ -> null }
        )
        val missingSnapshot = missingManager.refreshDebugSetup()
        assertEquals(DebugProviderInitStatus.INITIALIZED, missingSnapshot.debugProviderStatus)
        assertEquals(DebugTokenReadState.MISSING_FROM_STORE, missingSnapshot.tokenReadState)
        assertEquals(DeviceRegistrationStatus.NOT_REGISTERED, missingSnapshot.registrationStatus)
        assertNull("Must never generate fake/random debug token", missingSnapshot.debugToken)

        // Case 2: Real SDK StorageHelper store holds persisted secret + registered exchange succeeds
        val persistedSecret = "sdk-persisted-${UUID.randomUUID()}"
        context.getSharedPreferences(
            "$APP_CHECK_DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        ).edit().putString(APP_CHECK_DEBUG_SECRET_KEY, persistedSecret).commit()

        val validManager = AppCheckDebugTokenManager(
            context = context,
            isDebugBuild = true,
            exchangeChecker = { AppCheckExchangeOutcome.Registered }
        )
        val validSnapshot = validManager.refreshDebugSetup()
        assertEquals(DebugTokenReadState.AVAILABLE, validSnapshot.tokenReadState)
        assertEquals(DeviceRegistrationStatus.REGISTERED_VERIFIED, validSnapshot.registrationStatus)
        assertEquals(persistedSecret, validSnapshot.debugToken)
    }

    @Test
    fun `initialization error state surfaces clearly without returning a token`() = runBlocking {
        val manager = AppCheckDebugTokenManager(
            context = context,
            isDebugBuild = true,
            initEnsureAction = {
                AppCheckRuntimeState.isConfigured = false
                AppCheckRuntimeState.initializationError = "Simulated App Check setup exception"
            }
        )

        val errSnapshot = manager.refreshDebugSetup()
        assertEquals(DebugProviderInitStatus.ERROR, errSnapshot.debugProviderStatus)
        assertEquals(DebugTokenReadState.ERROR, errSnapshot.tokenReadState)
        assertNull(errSnapshot.debugToken)
        assertTrue(errSnapshot.errorMessage.orEmpty().contains("Simulated App Check setup exception"))
    }

    @Test
    fun `release build strictly disables debug provider and never exposes persisted debug secret`() = runBlocking {
        // Seed debug secret in StorageHelper SharedPreferences
        val persistedSecret = "secret-must-never-leak-${UUID.randomUUID()}"
        context.getSharedPreferences(
            "$APP_CHECK_DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        ).edit().putString(APP_CHECK_DEBUG_SECRET_KEY, persistedSecret).commit()

        val releaseManager = AppCheckDebugTokenManager(
            context = context,
            isDebugBuild = false
        )

        val initSnap = releaseManager.initialSnapshot()
        assertFalse(initSnap.isDebugBuild)
        assertEquals(DebugProviderInitStatus.DISABLED_IN_RELEASE, initSnap.debugProviderStatus)
        assertEquals(DebugTokenReadState.UNAVAILABLE_IN_RELEASE, initSnap.tokenReadState)
        assertNull(initSnap.debugToken)

        val refreshedSnap = releaseManager.refreshDebugSetup()
        assertFalse(refreshedSnap.isDebugBuild)
        assertEquals(DebugProviderInitStatus.DISABLED_IN_RELEASE, refreshedSnap.debugProviderStatus)
        assertEquals(DeviceRegistrationStatus.UNAVAILABLE_IN_RELEASE, refreshedSnap.registrationStatus)
        assertEquals(DebugTokenReadState.UNAVAILABLE_IN_RELEASE, refreshedSnap.tokenReadState)
        assertNull("Release builds must NEVER expose debug secret", refreshedSnap.debugToken)
    }

    @Test
    fun `LinguaAiService classifies App Check 403 as non-transient and surfaces debug Logcat guidance`() {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val shadowCm = org.robolectric.Shadows.shadowOf(cm)
        cm.activeNetwork?.let { net ->
            val caps = org.robolectric.shadows.ShadowNetworkCapabilities.newInstance()
            org.robolectric.Shadows.shadowOf(caps)
                .addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
            shadowCm.setNetworkCapabilities(net, caps)
        }

        val service = LinguaAiService(context)
        val appCheckException = IllegalStateException("HTTP 403 Forbidden: App Check token is invalid.")

        assertFalse(
            "App Check rejections must not silently fall back across models",
            service.isTransientAiFailure(appCheckException)
        )

        val nestedCause = RuntimeException("Request failed", appCheckException)
        val (message, isOffline) = service.classifyAiErrorMessage(nestedCause, "Fallback error")
        assertFalse(isOffline)
        assertTrue(message.contains("App Check", ignoreCase = true))
        assertTrue(message.contains("Manage debug tokens"))
    }

    @Test
    fun `retrieveCurrentToken and testAppCheckConnection are separated and redact secrets in errors`() = runBlocking {
        configureAppCheck(context, intent = null)
        val persistedSecret = "11112222-3333-4444-5555-666677778888"
        context.getSharedPreferences(
            "$APP_CHECK_DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        ).edit().putString(APP_CHECK_DEBUG_SECRET_KEY, persistedSecret).commit()

        val observedForceFlags = mutableListOf<Boolean>()
        val manager = AppCheckDebugTokenManager(
            context = context,
            isDebugBuild = true,
            exchangeChecker = { force ->
                observedForceFlags.add(force)
                if (force) {
                    AppCheckExchangeOutcome.RejectedOrUnregistered(
                        "HTTP 403 for token $persistedSecret"
                    )
                } else {
                    AppCheckExchangeOutcome.Registered
                }
            }
        )

        val retrieved = manager.retrieveCurrentToken()
        assertEquals(listOf(false), observedForceFlags)
        assertFalse(retrieved.supportsRuntimeTokenRestore)
        assertEquals(persistedSecret, retrieved.debugToken)
        assertTrue(retrieved.tokenOriginStatus.contains("Not Restored"))

        val tested = manager.testAppCheckConnection()
        assertEquals(listOf(false, true), observedForceFlags)
        assertEquals(DeviceRegistrationStatus.NOT_REGISTERED, tested.registrationStatus)
        assertFalse(
            "Error detail must never expose active Debug Token",
            tested.registrationDetail.contains(persistedSecret, ignoreCase = true)
        )
        assertTrue(tested.registrationDetail.contains("[REDACTED]"))
    }

    @Test
    fun `compareSavedTokenWithActive validates UUID format and detects match vs mismatch without modifying SDK store`() {
        val activeUuid = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee"
        val differentUuid = "99999999-8888-7777-6666-555555555555"

        assertEquals(
            com.example.domain.ai.SavedTokenComparison.Blank,
            AppCheckDebugTokenManager.compareSavedTokenWithActive("   ", activeUuid)
        )
        assertEquals(
            com.example.domain.ai.SavedTokenComparison.InvalidUuidFormat,
            AppCheckDebugTokenManager.compareSavedTokenWithActive("not-a-uuid", activeUuid)
        )
        assertEquals(
            com.example.domain.ai.SavedTokenComparison.ActiveTokenUnavailable,
            AppCheckDebugTokenManager.compareSavedTokenWithActive(activeUuid, null)
        )
        assertEquals(
            com.example.domain.ai.SavedTokenComparison.MatchesActiveToken,
            AppCheckDebugTokenManager.compareSavedTokenWithActive("  $activeUuid  ", activeUuid)
        )
        assertEquals(
            com.example.domain.ai.SavedTokenComparison.DiffersFromActiveToken,
            AppCheckDebugTokenManager.compareSavedTokenWithActive(differentUuid, activeUuid)
        )
    }
}
