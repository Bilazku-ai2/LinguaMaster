package com.example.domain.ai

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

sealed interface FirebaseIdTokenResult {
    data class Success(val idToken: String) : FirebaseIdTokenResult
    data class NotSignedIn(val message: String) : FirebaseIdTokenResult
    data class Failure(val message: String) : FirebaseIdTokenResult
}

interface FirebaseAuthTokenProvider {
    suspend fun getIdToken(forceRefresh: Boolean = false): FirebaseIdTokenResult
}

sealed interface GatewayAppCheckTokenResult {
    data class Success(val token: String) : GatewayAppCheckTokenResult
    data class Failure(val message: String) : GatewayAppCheckTokenResult
}

interface AppCheckTokenProvider {
    suspend fun getAppCheckToken(forceRefresh: Boolean = false): GatewayAppCheckTokenResult
}

/**
 * Retrieves the Firebase Authentication ID token from the currently signed-in Google user.
 * Never uses GoogleIdTokenCredential directly and never logs or persists tokens.
 */
class DefaultFirebaseAuthTokenProvider(
    private val context: Context
) : FirebaseAuthTokenProvider {

    companion object {
        private const val TAG = "GatewayAuthTokens"
        internal const val SIGN_IN_REQUIRED_MESSAGE =
            "Please sign in with Google in Settings before using the AI translation gateway."
        internal const val AUTH_SESSION_EXPIRED_MESSAGE =
            "Your Google sign-in session has expired or could not be verified. Please sign in with Google again in Settings."
    }

    override suspend fun getIdToken(forceRefresh: Boolean): FirebaseIdTokenResult {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val currentUser = FirebaseAuth.getInstance().currentUser
            ?: return FirebaseIdTokenResult.NotSignedIn(SIGN_IN_REQUIRED_MESSAGE)

        return try {
            val tokenResult = currentUser.getIdToken(forceRefresh).await()
            val idToken = tokenResult.token?.trim().orEmpty()
            if (idToken.isEmpty()) {
                Log.w(TAG, "Firebase ID token retrieval returned empty token.")
                FirebaseIdTokenResult.Failure(AUTH_SESSION_EXPIRED_MESSAGE)
            } else {
                FirebaseIdTokenResult.Success(idToken)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthInvalidUserException) {
            Log.w(TAG, "Firebase user account is invalid or disabled (${e.errorCode}).")
            FirebaseIdTokenResult.Failure(AUTH_SESSION_EXPIRED_MESSAGE)
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            Log.w(TAG, "Firebase credentials expired (${e.errorCode}).")
            FirebaseIdTokenResult.Failure(AUTH_SESSION_EXPIRED_MESSAGE)
        } catch (e: Exception) {
            Log.w(TAG, "Firebase ID token retrieval failed (${e.javaClass.simpleName}).")
            FirebaseIdTokenResult.Failure(AUTH_SESSION_EXPIRED_MESSAGE)
        }
    }
}

/**
 * Retrieves the Firebase App Check token via the configured Debug or Release App Check provider.
 * Never bypasses verification and never logs or persists tokens.
 */
class DefaultAppCheckTokenProvider(
    private val context: Context
) : AppCheckTokenProvider {

    companion object {
        private const val TAG = "GatewayAppCheckTokens"
        internal const val APP_CHECK_FAILURE_MESSAGE =
            "Firebase App Check verification failed. Confirm App Check is configured and active for this build."
    }

    override suspend fun getAppCheckToken(forceRefresh: Boolean): GatewayAppCheckTokenResult {
        ensureAppCheckConfigured(context)
        return try {
            val appCheckToken = FirebaseAppCheck.getInstance()
                .getAppCheckToken(forceRefresh)
                .await()
            val token = appCheckToken.token.trim()
            if (token.isEmpty()) {
                Log.w(TAG, "Firebase App Check returned empty token.")
                GatewayAppCheckTokenResult.Failure(APP_CHECK_FAILURE_MESSAGE)
            } else {
                GatewayAppCheckTokenResult.Success(token)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Firebase App Check token retrieval failed (${e.javaClass.simpleName}).")
            GatewayAppCheckTokenResult.Failure(APP_CHECK_FAILURE_MESSAGE)
        }
    }
}
