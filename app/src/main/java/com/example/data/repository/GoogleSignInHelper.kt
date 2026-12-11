package com.example.data.repository

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.domain.ai.AppCheckTokenProvider
import com.example.domain.ai.DefaultAppCheckTokenProvider
import com.example.domain.ai.DefaultFirebaseAuthTokenProvider
import com.example.domain.ai.FirebaseAuthTokenProvider
import com.example.domain.ai.FirebaseIdTokenResult
import com.example.domain.ai.GatewayAppCheckTokenResult
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

enum class SignInStage(val stepNumber: Int, val label: String) {
    CREDENTIAL_REQUEST(1, "Credential Manager account selection"),
    EXTRACT_GOOGLE_ID_TOKEN(2, "Google ID token extraction and validation"),
    CREATE_FIREBASE_CREDENTIAL(3, "Firebase GoogleAuthProvider credential creation"),
    FIREBASE_SIGN_IN(4, "FirebaseAuth.signInWithCredential execution"),
    VERIFY_CURRENT_USER(6, "FirebaseAuth.currentUser verification"),
    UPDATE_APP_STATE(7, "App authentication state and UI update"),
    POST_SIGN_IN_TOKENS(8, "Post-sign-in Firebase ID & App Check token retrieval")
}

sealed interface GoogleSignInOutcome {
    data class Success(
        val idTokenVerified: Boolean,
        val appCheckTokenVerified: Boolean,
        val postSignInWarning: String? = null
    ) : GoogleSignInOutcome

    data class Cancelled(val message: String) : GoogleSignInOutcome

    data class Error(
        val stage: SignInStage,
        val message: String
    ) : GoogleSignInOutcome
}

data class GoogleCredentialPayload(
    val credential: Credential? = null,
    val directIdToken: String? = null,
    val credentialClassName: String = credential?.javaClass?.simpleName ?: "Unknown",
    val credentialType: String = credential?.type ?: TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
)

fun interface GoogleCredentialRequester {
    suspend fun requestGoogleCredential(activity: Activity, webClientId: String): GoogleCredentialPayload
}

interface FirebaseSignInGateway {
    fun currentUser(): FirebaseUser?
    fun isUserSignedIn(): Boolean = currentUser()?.uid?.isNotBlank() == true
    suspend fun signInWithGoogleIdToken(googleIdToken: String): Boolean
}

class DefaultGoogleCredentialRequester(
    private val credentialManager: CredentialManager
) : GoogleCredentialRequester {
    override suspend fun requestGoogleCredential(
        activity: Activity,
        webClientId: String
    ): GoogleCredentialPayload {
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = webClientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
        val response = credentialManager.getCredential(activity, request)
        return GoogleCredentialPayload(credential = response.credential)
    }
}

class DefaultFirebaseSignInGateway(
    private val context: Context,
    private val firebaseAuth: FirebaseAuth = ensureFirebaseAuth(context)
) : FirebaseSignInGateway {
    override fun currentUser(): FirebaseUser? = firebaseAuth.currentUser

    override suspend fun signInWithGoogleIdToken(googleIdToken: String): Boolean {
        val firebaseCred: AuthCredential = GoogleAuthProvider.getCredential(googleIdToken, null)
        Log.i(GoogleSignInHelper.TAG, "Stage 3 complete: Created GoogleAuthProvider credential.")
        Log.i(GoogleSignInHelper.TAG, "Stage 4-5: Calling FirebaseAuth.signInWithCredential and awaiting result.")
        val result = firebaseAuth.signInWithCredential(firebaseCred).await()
        val activeUser = firebaseAuth.currentUser
        val resultUser = result.user
        return activeUser != null && activeUser.uid.isNotBlank() && resultUser != null
    }
}

internal fun ensureFirebaseAuth(context: Context): FirebaseAuth {
    val appCtx = context.applicationContext
    if (FirebaseApp.getApps(appCtx).isEmpty()) {
        FirebaseApp.initializeApp(appCtx)
    }
    return Firebase.auth
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Coordinates the 8-stage Credential Manager -> FirebaseAuth Google Sign-In flow.
 * Never invokes Anonymous Auth, never bypasses Firebase Auth or App Check, and
 * never logs tokens, API keys, or personal account details.
 */
class GoogleSignInCoordinator(
    private val webClientIdProvider: () -> String?,
    private val credentialRequester: GoogleCredentialRequester,
    private val firebaseSignInGateway: FirebaseSignInGateway,
    private val authTokenProvider: FirebaseAuthTokenProvider,
    private val appCheckTokenProvider: AppCheckTokenProvider,
    private val onStateRefreshRequested: () -> Unit = {}
) {
    suspend fun executeSignIn(activity: Activity?): GoogleSignInOutcome {
        // Stage 1 pre-checks: valid Web Client ID and non-null Activity
        val webClientId = webClientIdProvider()?.trim().orEmpty()
        if (webClientId.isEmpty() || webClientId.contains("YOUR_", ignoreCase = true)) {
            Log.e(TAG, "Stage 1 failed: default_web_client_id is missing or invalid.")
            return GoogleSignInOutcome.Error(
                stage = SignInStage.CREDENTIAL_REQUEST,
                message = "Google Sign-In configuration missing: default_web_client_id is not configured."
            )
        }
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            Log.e(TAG, "Stage 1 failed: active Activity window is unavailable for Credential Manager.")
            return GoogleSignInOutcome.Error(
                stage = SignInStage.CREDENTIAL_REQUEST,
                message = "Google Sign-In requires an active screen window. Please try again from Settings."
            )
        }

        // Stage 1: Credential Manager returns selected Google credential
        Log.i(TAG, "Stage 1: Requesting Google credential via CredentialManager.")
        val payload = try {
            credentialRequester.requestGoogleCredential(activity, webClientId)
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Stage 1 cancelled: Credential Manager picker was cancelled (${e.javaClass.simpleName}).")
            return GoogleSignInOutcome.Cancelled(
                "Google Sign-In was cancelled before completion. If the account picker closed immediately after selecting an account, verify Google Play Services and the app signing SHA-1."
            )
        } catch (e: NoCredentialException) {
            Log.w(TAG, "Stage 1 failed: No eligible Google credential available on device.")
            return GoogleSignInOutcome.Error(
                stage = SignInStage.CREDENTIAL_REQUEST,
                message = "No Google account credential found on this device. Add a Google account in device Settings and verify Play Services / Web Client ID configuration."
            )
        } catch (e: GetCredentialProviderConfigurationException) {
            Log.e(TAG, "Stage 1 failed: Credential provider configuration exception (${e.type}).")
            return GoogleSignInOutcome.Error(
                stage = SignInStage.CREDENTIAL_REQUEST,
                message = "Google Sign-In provider is not configured on this device. Ensure Google Play Services is installed and up to date."
            )
        } catch (e: GetCredentialUnsupportedException) {
            Log.e(TAG, "Stage 1 failed: Credential Manager unsupported on this device.")
            return GoogleSignInOutcome.Error(
                stage = SignInStage.CREDENTIAL_REQUEST,
                message = "Credential Manager is unsupported on this device."
            )
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Stage 1 failed: GetCredentialException (${e.type}, ${e.javaClass.simpleName}).")
            return GoogleSignInOutcome.Error(
                stage = SignInStage.CREDENTIAL_REQUEST,
                message = e.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                    ?: "Google account selection failed (${e.javaClass.simpleName})."
            )
        } catch (e: CancellationException) {
            Log.w(TAG, "Stage 1 coroutine cancelled while Credential Manager picker was active.")
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Stage 1 failed unexpectedly (${e.javaClass.simpleName}).")
            return GoogleSignInOutcome.Error(
                stage = SignInStage.CREDENTIAL_REQUEST,
                message = "Unable to launch Google Sign-In (${e.javaClass.simpleName})."
            )
        }

        Log.i(
            TAG,
            "Stage 1 complete: Credential received (class=${payload.credentialClassName}, type=${payload.credentialType})."
        )

        // Once Credential Manager returns a credential, protect Stages 2-8 from transient UI lifecycle cancellation.
        return withContext(NonCancellable) {
            // Stage 2: Extract and validate the Google ID token
            Log.i(TAG, "Stage 2: Extracting and validating Google ID token.")
            val googleIdToken = extractAndValidateGoogleIdToken(payload)
            if (googleIdToken == null) {
                Log.e(
                    TAG,
                    "Stage 2 failed: Missing, invalid, or unsupported credential type (${payload.credentialType})."
                )
                return@withContext GoogleSignInOutcome.Error(
                    stage = SignInStage.EXTRACT_GOOGLE_ID_TOKEN,
                    message = "Selected credential did not provide a valid Google ID token (type=${payload.credentialType})."
                )
            }
            Log.i(TAG, "Stage 2 complete: Valid non-empty Google ID token extracted.")

            // Stages 3-6: Create GoogleAuthProvider credential, sign in with FirebaseAuth, await & verify currentUser
            val verifiedSignedIn = try {
                Log.i(TAG, "Stage 3: Preparing Firebase GoogleAuthProvider credential.")
                firebaseSignInGateway.signInWithGoogleIdToken(googleIdToken)
            } catch (e: FirebaseAuthException) {
                Log.e(TAG, "Stage 4-5 failed: FirebaseAuthException (errorCode=${e.errorCode}).")
                return@withContext GoogleSignInOutcome.Error(
                    stage = SignInStage.FIREBASE_SIGN_IN,
                    message = "Firebase Google Sign-In failed (${e.errorCode}). Verify Google Sign-In is enabled in Firebase Authentication and SHA-1/Web Client ID match."
                )
            } catch (e: Exception) {
                Log.e(TAG, "Stage 4-5 failed: ${e.javaClass.simpleName}.")
                return@withContext GoogleSignInOutcome.Error(
                    stage = SignInStage.FIREBASE_SIGN_IN,
                    message = "Firebase sign-in failed (${e.javaClass.simpleName}). Check internet connectivity and Firebase configuration."
                )
            }

            if (!verifiedSignedIn || !firebaseSignInGateway.isUserSignedIn()) {
                Log.e(TAG, "Stage 6 failed: FirebaseAuth.currentUser remained null after signInWithCredential.")
                return@withContext GoogleSignInOutcome.Error(
                    stage = SignInStage.VERIFY_CURRENT_USER,
                    message = "Google account was selected, but Firebase failed to establish a current user session."
                )
            }
            Log.i(TAG, "Stage 6 complete: Verified FirebaseAuth.currentUser is non-null.")

            // Stage 7: Immediately notify app authentication state listeners / ViewModel
            Log.i(TAG, "Stage 7: Refreshing app authentication state and UI.")
            onStateRefreshRequested()

            // Stage 8: Only after successful Firebase sign-in, retrieve Firebase ID token & App Check token
            Log.i(TAG, "Stage 8: Verifying post-sign-in Firebase ID token and App Check token.")
            val idTokenReady = when (val idTokenResult = authTokenProvider.getIdToken(false)) {
                is FirebaseIdTokenResult.Success -> {
                    Log.i(TAG, "Stage 8a complete: Firebase ID token retrieved cleanly.")
                    true
                }
                is FirebaseIdTokenResult.NotSignedIn -> {
                    Log.e(TAG, "Stage 8a failed: FirebaseAuth reported NotSignedIn right after sign-in.")
                    false
                }
                is FirebaseIdTokenResult.Failure -> {
                    Log.e(TAG, "Stage 8a failed: Firebase ID token retrieval failed after sign-in.")
                    false
                }
            }

            if (!idTokenReady) {
                return@withContext GoogleSignInOutcome.Error(
                    stage = SignInStage.POST_SIGN_IN_TOKENS,
                    message = "Signed in to Google credential, but Firebase ID token verification failed. Please check network connectivity and try signing in again."
                )
            }

            var warningMessage: String? = null
            val appCheckReady = when (appCheckTokenProvider.getAppCheckToken(false)) {
                is GatewayAppCheckTokenResult.Success -> {
                    Log.i(TAG, "Stage 8b complete: Firebase App Check token retrieved cleanly.")
                    true
                }
                is GatewayAppCheckTokenResult.Failure -> {
                    Log.w(TAG, "Stage 8b warning: Firebase App Check token could not be retrieved yet.")
                    warningMessage = "Signed in with Google. Warning: Firebase App Check token could not be verified yet; check Settings → Privacy & Security → Firebase App Check Setup before using Cloudflare AI Gateway."
                    false
                }
            }

            Log.i(
                TAG,
                "Stage 8 summary: signInComplete=true, idTokenVerified=$idTokenReady, appCheckVerified=$appCheckReady"
            )

            GoogleSignInOutcome.Success(
                idTokenVerified = idTokenReady,
                appCheckTokenVerified = appCheckReady,
                postSignInWarning = warningMessage
            )
        }
    }

    private fun extractAndValidateGoogleIdToken(payload: GoogleCredentialPayload): String? {
        val rawToken = payload.directIdToken ?: when (val cred = payload.credential) {
            is GoogleIdTokenCredential -> cred.idToken
            is CustomCredential -> {
                val isSupportedGoogleIdType =
                    cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL ||
                        cred.type == TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL
                if (!isSupportedGoogleIdType) {
                    return null
                }
                try {
                    GoogleIdTokenCredential.createFrom(cred.data).idToken
                } catch (e: GoogleIdTokenParsingException) {
                    Log.e(TAG, "Stage 2 failed: GoogleIdTokenParsingException (${e.javaClass.simpleName}).")
                    return null
                } catch (e: Exception) {
                    Log.e(TAG, "Stage 2 failed: Failed parsing GoogleIdTokenCredential (${e.javaClass.simpleName}).")
                    return null
                }
            }
            else -> return null
        }

        val normalized = rawToken.trim()
        if (normalized.isEmpty()) {
            return null
        }
        return normalized
    }

    companion object {
        private const val TAG = GoogleSignInHelper.TAG
    }
}

object GoogleSignInHelper {

    internal const val TAG = "LinguaGoogleSignIn"

    fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
        trySend(currentUser)
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser)
        }
        addAuthStateListener(listener)
        awaitClose { removeAuthStateListener(listener) }
    }

    fun createCoordinator(
        context: Context,
        credentialManager: CredentialManager = CredentialManager.create(context),
        onStateRefreshRequested: () -> Unit = {}
    ): GoogleSignInCoordinator {
        val appCtx = context.applicationContext
        return GoogleSignInCoordinator(
            webClientIdProvider = {
                try {
                    appCtx.getString(R.string.default_web_client_id)
                } catch (_: Exception) {
                    null
                }
            },
            credentialRequester = DefaultGoogleCredentialRequester(credentialManager),
            firebaseSignInGateway = DefaultFirebaseSignInGateway(appCtx),
            authTokenProvider = DefaultFirebaseAuthTokenProvider(appCtx),
            appCheckTokenProvider = DefaultAppCheckTokenProvider(appCtx),
            onStateRefreshRequested = onStateRefreshRequested
        )
    }

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onUnauthenticated: () -> Unit,
        scope: CoroutineScope
    ) {
        val auth = ensureFirebaseAuth(context)
        if (auth.currentUser != null) {
            onAuthSuccess()
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id).trim()
        } catch (_: Exception) {
            onUnauthenticated()
            return
        }
        if (clientId.isEmpty()) {
            onUnauthenticated()
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        val hostContext = context.findActivity() ?: context
        scope.launch {
            try {
                val cred = credentialManager.getCredential(hostContext, request).credential
                val token = when {
                    cred is GoogleIdTokenCredential -> cred.idToken.trim()
                    cred is CustomCredential &&
                        (cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL ||
                            cred.type == TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL) ->
                        GoogleIdTokenCredential.createFrom(cred.data).idToken.trim()
                    else -> ""
                }
                if (token.isNotEmpty()) {
                    withContext(NonCancellable) {
                        auth.signInWithCredential(
                            GoogleAuthProvider.getCredential(token, null)
                        ).await()
                    }
                    if (auth.currentUser != null) {
                        onAuthSuccess()
                    } else {
                        onUnauthenticated()
                    }
                } else {
                    onUnauthenticated()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Auto sign-in skipped (${e.javaClass.simpleName}).")
                onUnauthenticated()
            }
        }
    }

    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        scope: CoroutineScope,
        onAuthCancelled: (String) -> Unit = {}
    ) {
        val coordinator = createCoordinator(context = context, credentialManager = credentialManager)
        val activity = context.findActivity()
        scope.launch {
            when (val outcome = coordinator.executeSignIn(activity)) {
                is GoogleSignInOutcome.Success -> onAuthSuccess()
                is GoogleSignInOutcome.Cancelled -> onAuthCancelled(outcome.message)
                is GoogleSignInOutcome.Error -> onAuthError(outcome.message)
            }
        }
    }

    suspend fun signOutSuspend(
        context: Context,
        credentialManager: CredentialManager = CredentialManager.create(context)
    ) {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state (${e.javaClass.simpleName}).")
            } finally {
                ensureFirebaseAuth(context).signOut()
                Log.i(TAG, "Sign out complete: FirebaseAuth session cleared.")
            }
        }
    }

    fun signOut(
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onSignOutComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to clear credential state (${e.javaClass.simpleName}).")
                } finally {
                    Firebase.auth.signOut()
                    onSignOutComplete()
                }
            }
        }
    }
}
