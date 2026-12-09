package com.example.domain.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

// App Check contract keys defined by the Firebase SDK and runtime harness.
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
internal const val APP_CHECK_DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
internal const val APP_CHECK_DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

data class AppCheckStatusInfo(
    val isConfigured: Boolean,
    val isDebugBuild: Boolean,
    val providerName: String,
    val applicationId: String,
    val playIntegrityRequired: Boolean = false,
    val initializationError: String? = null
)

object AppCheckRuntimeState {
    @Volatile
    var isConfigured: Boolean = false
        internal set

    @Volatile
    var providerName: String = "Uninitialized"
        internal set

    @Volatile
    var initializationError: String? = null
        internal set

    @Volatile
    var persistenceKey: String? = null
        internal set

    @Volatile
    var projectId: String? = null
        internal set

    fun statusSnapshot(): AppCheckStatusInfo = AppCheckStatusInfo(
        isConfigured = isConfigured,
        isDebugBuild = BuildConfig.DEBUG,
        providerName = providerName,
        applicationId = BuildConfig.APPLICATION_ID,
        playIntegrityRequired = false,
        initializationError = initializationError
    )
}

/**
 * Ensures Firebase App Check is configured before any Firebase AI Logic, Firestore, or Auth request executes.
 * When launched via MainActivity, [configureAppCheck] runs first with the launch Intent so
 * any runtime debug token extra is persisted synchronously before provider initialization.
 */
fun ensureAppCheckConfigured(context: Context) {
    if (!AppCheckRuntimeState.isConfigured) {
        configureAppCheck(context.applicationContext, intent = null)
    }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        AppCheckRuntimeState.initializationError = null
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val app = FirebaseApp.getInstance()
        AppCheckRuntimeState.persistenceKey = app.persistenceKey
        AppCheckRuntimeState.projectId = app.options.projectId

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            if (!debugToken.isNullOrEmpty()) {
                val prefs = context.getSharedPreferences(
                    "$APP_CHECK_DEBUG_STORE_PREFIX${app.persistenceKey}",
                    Context.MODE_PRIVATE
                )
                // Synchronous commit() ensures the debug secret is persisted before DebugAppCheckProviderFactory reads it.
                prefs.edit()
                    .putString(APP_CHECK_DEBUG_SECRET_KEY, debugToken)
                    .commit()
                Log.d(TAG, "App Check debug secret persisted from launch Intent extra.")
            } else {
                Log.i(
                    TAG,
                    "Debug build initialized with DebugAppCheckProviderFactory; Firebase SDK persists the device secret privately."
                )
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            AppCheckRuntimeState.providerName = "DebugAppCheckProviderFactory"
            AppCheckRuntimeState.isConfigured = true
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
        } else {
            val resId = context.resources.getIdentifier(
                RECAPTCHA_SITE_KEY_RES,
                "string",
                context.packageName
            )
            if (resId != 0) {
                val siteKey = context.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    AppCheckRuntimeState.providerName = "RecaptchaAppCheckProviderFactory"
                    AppCheckRuntimeState.isConfigured = true
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    val msg = "recaptcha_site_key resource string is blank."
                    AppCheckRuntimeState.initializationError = msg
                    Log.e(TAG, msg)
                }
            } else {
                val msg = "recaptcha_site_key string resource not found in package."
                AppCheckRuntimeState.initializationError = msg
                Log.e(TAG, msg)
            }
        }
    } catch (e: Exception) {
        val msg = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
        AppCheckRuntimeState.initializationError = msg
        AppCheckRuntimeState.isConfigured = false
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
