package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.credentials.CustomCredential
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.LinguaDatabase
import com.example.data.preferences.SettingsRepository
import com.example.data.preferences.UserSettings
import com.example.data.repository.CloudSyncRepository
import com.example.data.repository.DictionaryRepository
import com.example.data.repository.FirebaseSignInGateway
import com.example.data.repository.GoogleCredentialPayload
import com.example.data.repository.GoogleCredentialRequester
import com.example.data.repository.GoogleSignInCoordinator
import com.example.data.repository.GoogleSignInOutcome
import com.example.data.repository.SignInStage
import com.example.data.repository.findActivity
import com.example.domain.ai.AppCheckTokenProvider
import com.example.domain.ai.FirebaseAuthTokenProvider
import com.example.domain.ai.FirebaseIdTokenResult
import com.example.domain.ai.GatewayAppCheckTokenResult
import com.example.domain.ai.LinguaAiService
import com.example.domain.pronunciation.PronunciationManager
import com.example.domain.pronunciation.PronunciationState
import com.example.ui.LinguaViewModel
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LinguaMasterTheme
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GoogleSignInFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var activity: Activity

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        activity = Robolectric.buildActivity(Activity::class.java).create().get()
    }

    @Test
    fun `findActivity unwraps nested ContextWrappers cleanly`() {
        val wrapped = ContextWrapper(ContextWrapper(activity))
        assertSame(activity, wrapped.findActivity())
        assertNull(context.findActivity())
    }

    @Test
    fun `app configures non-placeholder default_web_client_id matching Firebase project`() {
        val webClientId = context.getString(R.string.default_web_client_id)
        assertTrue(webClientId.isNotBlank())
        assertTrue(webClientId.endsWith(".apps.googleusercontent.com"))
        assertFalse(webClientId.contains("YOUR_", ignoreCase = true))
    }

    @Test
    fun `Stage 1 cancellation and missing credential errors never trigger Firebase sign-in or Stage 8 tokens`() = runBlocking {
        val events = mutableListOf<String>()

        val cancelCoordinator = GoogleSignInCoordinator(
            webClientIdProvider = { "186326017335-test.apps.googleusercontent.com" },
            credentialRequester = GoogleCredentialRequester { _, _ ->
                events += "stage1_cancel"
                throw GetCredentialCancellationException("User cancelled")
            },
            firebaseSignInGateway = object : FirebaseSignInGateway {
                override fun currentUser(): FirebaseUser? = null
                override suspend fun signInWithGoogleIdToken(googleIdToken: String): Boolean {
                    events += "unexpected_firebase_signin"
                    return false
                }
            },
            authTokenProvider = object : FirebaseAuthTokenProvider {
                override suspend fun getIdToken(forceRefresh: Boolean): FirebaseIdTokenResult {
                    events += "unexpected_stage8_id_token"
                    return FirebaseIdTokenResult.Failure("Should not run")
                }
            },
            appCheckTokenProvider = object : AppCheckTokenProvider {
                override suspend fun getAppCheckToken(forceRefresh: Boolean): GatewayAppCheckTokenResult {
                    events += "unexpected_stage8_app_check"
                    return GatewayAppCheckTokenResult.Failure("Should not run")
                }
            }
        )

        val cancelOutcome = cancelCoordinator.executeSignIn(activity)
        assertTrue(cancelOutcome is GoogleSignInOutcome.Cancelled)
        assertEquals(listOf("stage1_cancel"), events)

        val noCredCoordinator = GoogleSignInCoordinator(
            webClientIdProvider = { "186326017335-test.apps.googleusercontent.com" },
            credentialRequester = GoogleCredentialRequester { _, _ ->
                throw NoCredentialException("No credential found")
            },
            firebaseSignInGateway = object : FirebaseSignInGateway {
                override fun currentUser(): FirebaseUser? = null
                override suspend fun signInWithGoogleIdToken(googleIdToken: String): Boolean = false
            },
            authTokenProvider = object : FirebaseAuthTokenProvider {
                override suspend fun getIdToken(forceRefresh: Boolean) = error("Must not run")
            },
            appCheckTokenProvider = object : AppCheckTokenProvider {
                override suspend fun getAppCheckToken(forceRefresh: Boolean) = error("Must not run")
            }
        )

        val noCredOutcome = noCredCoordinator.executeSignIn(activity)
        assertTrue(noCredOutcome is GoogleSignInOutcome.Error)
        assertEquals(SignInStage.CREDENTIAL_REQUEST, (noCredOutcome as GoogleSignInOutcome.Error).stage)
        assertTrue(noCredOutcome.message.contains("Google account", ignoreCase = true))
    }

    @Test
    fun `Stage 2 accepts both TYPE_GOOGLE_ID_TOKEN_CREDENTIAL and TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL and rejects unsupported or blank tokens`() = runBlocking {
        val sampleCred = GoogleIdTokenCredential(
            id = "learner@example.com",
            idToken = "google.idtoken.sample",
            displayName = "Lingua Learner",
            familyName = "Learner",
            givenName = "Lingua",
            profilePictureUri = null,
            phoneNumber = null
        )

        val customStandard = CustomCredential(TYPE_GOOGLE_ID_TOKEN_CREDENTIAL, sampleCred.data)
        val customSiwg = CustomCredential(TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL, sampleCred.data)
        val unsupported = CustomCredential("com.example.UNSUPPORTED", Bundle())

        suspend fun runWithPayload(payload: GoogleCredentialPayload): GoogleSignInOutcome {
            var signedIn = false
            val coordinator = GoogleSignInCoordinator(
                webClientIdProvider = { "186326017335-test.apps.googleusercontent.com" },
                credentialRequester = GoogleCredentialRequester { _, _ -> payload },
                firebaseSignInGateway = object : FirebaseSignInGateway {
                    override fun currentUser(): FirebaseUser? = null
                    override fun isUserSignedIn(): Boolean = signedIn
                    override suspend fun signInWithGoogleIdToken(googleIdToken: String): Boolean {
                        assertEquals("google.idtoken.sample", googleIdToken)
                        signedIn = true
                        return true
                    }
                },
                authTokenProvider = object : FirebaseAuthTokenProvider {
                    override suspend fun getIdToken(forceRefresh: Boolean) =
                        FirebaseIdTokenResult.Success("firebase-id-token")
                },
                appCheckTokenProvider = object : AppCheckTokenProvider {
                    override suspend fun getAppCheckToken(forceRefresh: Boolean) =
                        GatewayAppCheckTokenResult.Success("app-check-token")
                }
            )
            return coordinator.executeSignIn(activity)
        }

        assertTrue(runWithPayload(GoogleCredentialPayload(credential = sampleCred)) is GoogleSignInOutcome.Success)
        assertTrue(runWithPayload(GoogleCredentialPayload(credential = customStandard)) is GoogleSignInOutcome.Success)
        assertTrue(runWithPayload(GoogleCredentialPayload(credential = customSiwg)) is GoogleSignInOutcome.Success)

        val unsupportedOutcome = runWithPayload(GoogleCredentialPayload(credential = unsupported))
        assertTrue(unsupportedOutcome is GoogleSignInOutcome.Error)
        assertEquals(SignInStage.EXTRACT_GOOGLE_ID_TOKEN, (unsupportedOutcome as GoogleSignInOutcome.Error).stage)

        val blankOutcome = runWithPayload(GoogleCredentialPayload(directIdToken = "   "))
        assertTrue(blankOutcome is GoogleSignInOutcome.Error)
        assertEquals(SignInStage.EXTRACT_GOOGLE_ID_TOKEN, (blankOutcome as GoogleSignInOutcome.Error).stage)
    }

    @Test
    fun `Stage 6 failure when FirebaseAuth currentUser remains null blocks Stage 7 and Stage 8`() = runBlocking {
        val events = mutableListOf<String>()
        val coordinator = GoogleSignInCoordinator(
            webClientIdProvider = { "186326017335-test.apps.googleusercontent.com" },
            credentialRequester = GoogleCredentialRequester { _, _ ->
                events += "stage1_cred"
                GoogleCredentialPayload(directIdToken = "google.id.token.value")
            },
            firebaseSignInGateway = object : FirebaseSignInGateway {
                override fun currentUser(): FirebaseUser? = null
                override fun isUserSignedIn(): Boolean = false
                override suspend fun signInWithGoogleIdToken(googleIdToken: String): Boolean {
                    events += "stage4_5_signin_returned_false"
                    return false
                }
            },
            authTokenProvider = object : FirebaseAuthTokenProvider {
                override suspend fun getIdToken(forceRefresh: Boolean): FirebaseIdTokenResult {
                    events += "unexpected_stage8_id_token"
                    return FirebaseIdTokenResult.Success("nope")
                }
            },
            appCheckTokenProvider = object : AppCheckTokenProvider {
                override suspend fun getAppCheckToken(forceRefresh: Boolean): GatewayAppCheckTokenResult {
                    events += "unexpected_stage8_app_check"
                    return GatewayAppCheckTokenResult.Success("nope")
                }
            },
            onStateRefreshRequested = {
                events += "unexpected_stage7_refresh"
            }
        )

        val outcome = coordinator.executeSignIn(activity)
        assertTrue(outcome is GoogleSignInOutcome.Error)
        assertEquals(SignInStage.VERIFY_CURRENT_USER, (outcome as GoogleSignInOutcome.Error).stage)
        assertEquals(listOf("stage1_cred", "stage4_5_signin_returned_false"), events)
    }

    @Test
    fun `successful 8-stage sign-in refreshes state before retrieving Firebase ID token and App Check token and leaks no tokens`() = runBlocking {
        val events = mutableListOf<String>()
        var fakeSignedIn = false
        val sensitiveGoogleIdToken = "eyJ.secret.google-id-token-do-not-leak"
        val sensitiveFirebaseIdToken = "eyJ.secret.firebase-id-token-do-not-leak"
        val sensitiveAppCheckToken = "secret-app-check-token-do-not-leak"

        val coordinator = GoogleSignInCoordinator(
            webClientIdProvider = { "186326017335-test.apps.googleusercontent.com" },
            credentialRequester = GoogleCredentialRequester { _, webClientId ->
                events += "stage1_request:$webClientId"
                GoogleCredentialPayload(directIdToken = sensitiveGoogleIdToken)
            },
            firebaseSignInGateway = object : FirebaseSignInGateway {
                override fun currentUser(): FirebaseUser? = null
                override fun isUserSignedIn(): Boolean = fakeSignedIn
                override suspend fun signInWithGoogleIdToken(googleIdToken: String): Boolean {
                    events += "stage3_6_firebase_signin"
                    assertEquals(sensitiveGoogleIdToken, googleIdToken)
                    fakeSignedIn = true
                    return true
                }
            },
            authTokenProvider = object : FirebaseAuthTokenProvider {
                override suspend fun getIdToken(forceRefresh: Boolean): FirebaseIdTokenResult {
                    assertTrue("Stage 8 ID token must run only after sign-in", fakeSignedIn)
                    assertFalse(forceRefresh)
                    events += "stage8a_firebase_id_token"
                    return FirebaseIdTokenResult.Success(sensitiveFirebaseIdToken)
                }
            },
            appCheckTokenProvider = object : AppCheckTokenProvider {
                override suspend fun getAppCheckToken(forceRefresh: Boolean): GatewayAppCheckTokenResult {
                    assertTrue("Stage 8 App Check must run only after sign-in", fakeSignedIn)
                    assertFalse(forceRefresh)
                    events += "stage8b_app_check_token"
                    return GatewayAppCheckTokenResult.Failure("App Check debug token not yet registered.")
                }
            },
            onStateRefreshRequested = {
                assertTrue("Stage 7 state refresh must run after Stage 6", fakeSignedIn)
                events += "stage7_refresh_state"
            }
        )

        val outcome = coordinator.executeSignIn(activity)
        assertTrue(outcome is GoogleSignInOutcome.Success)
        val success = outcome as GoogleSignInOutcome.Success
        assertTrue(success.idTokenVerified)
        assertFalse(success.appCheckTokenVerified)
        val warning = success.postSignInWarning
        assertNotNull(warning)
        if (warning != null) {
            assertFalse(warning.contains(sensitiveGoogleIdToken))
            assertFalse(warning.contains(sensitiveFirebaseIdToken))
            assertFalse(warning.contains(sensitiveAppCheckToken))
        }
        assertEquals(
            listOf(
                "stage1_request:186326017335-test.apps.googleusercontent.com",
                "stage3_6_firebase_signin",
                "stage7_refresh_state",
                "stage8a_firebase_id_token",
                "stage8b_app_check_token"
            ),
            events
        )
    }

    @Test
    fun `LinguaViewModel startGoogleSignIn updates signInError and statusBanner on failure without silent swallow`() {
        val db = Room.inMemoryDatabaseBuilder(context, LinguaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repository = DictionaryRepository(db.dictionaryDao())
        runBlocking { repository.ensureInitialized() }

        val settingsRepo = SettingsRepository(context)
        val aiService = LinguaAiService(context)
        val tts = PronunciationManager(context)
        val firestore = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
        val cloudSync = CloudSyncRepository(firestore)

        val failingCoordinatorFactory: (Context, () -> Unit) -> GoogleSignInCoordinator = { _, onRefresh ->
            GoogleSignInCoordinator(
                webClientIdProvider = { "186326017335-test.apps.googleusercontent.com" },
                credentialRequester = GoogleCredentialRequester { _, _ ->
                    GoogleCredentialPayload(directIdToken = "fake.google.token")
                },
                firebaseSignInGateway = object : FirebaseSignInGateway {
                    override fun currentUser(): FirebaseUser? = null
                    override fun isUserSignedIn(): Boolean = false
                    override suspend fun signInWithGoogleIdToken(googleIdToken: String): Boolean = false
                },
                authTokenProvider = object : FirebaseAuthTokenProvider {
                    override suspend fun getIdToken(forceRefresh: Boolean) = error("Must not run")
                },
                appCheckTokenProvider = object : AppCheckTokenProvider {
                    override suspend fun getAppCheckToken(forceRefresh: Boolean) = error("Must not run")
                },
                onStateRefreshRequested = onRefresh
            )
        }

        val store = ViewModelStore()
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return LinguaViewModel(
                    dictionaryRepo = repository,
                    settingsRepo = settingsRepo,
                    aiService = aiService,
                    pronunciationManager = tts,
                    cloudSyncRepo = cloudSync,
                    appCheckDebugManager = null,
                    signInCoordinatorFactory = failingCoordinatorFactory
                ) as T
            }
        }
        val vm = ViewModelProvider(store, factory)[LinguaViewModel::class.java]

        try {
            vm.startGoogleSignIn(activity)

            val deadline = System.currentTimeMillis() + 5000L
            while (System.currentTimeMillis() < deadline && (vm.signInInProgress.value || vm.signInError.value == null)) {
                ShadowLooper.idleMainLooper()
                Thread.sleep(20L)
            }
            ShadowLooper.idleMainLooper()

            assertFalse(vm.signInInProgress.value)
            assertNull(vm.currentUser.value)
            val errMsg = vm.signInError.value
            assertNotNull(errMsg)
            assertTrue(errMsg!!.contains("Firebase failed to establish", ignoreCase = true))
            assertEquals(errMsg, vm.statusBanner.value)

            composeRule.setContent {
                LinguaMasterTheme {
                    SettingsScreen(
                        settings = UserSettings(),
                        pronunciationState = PronunciationState(),
                        installedPacks = emptyList(),
                        availableBundledPacks = emptyList(),
                        currentUser = null,
                        syncInProgress = false,
                        onLoadBundledPacks = {},
                        onThemeModeChange = {},
                        onFontSizeChange = {},
                        onDefaultDirectionChange = {},
                        onSpeechRateChange = {},
                        onInstallBundledPack = {},
                        onImportPackJson = {},
                        onRemovePack = {},
                        onClearCache = {},
                        onSyncNow = {},
                        signInInProgress = vm.signInInProgress.value,
                        signInError = vm.signInError.value,
                        onGoogleSignIn = { vm.startGoogleSignIn(activity) },
                        onGoogleSignOut = { vm.signOutGoogle(activity) }
                    )
                }
            }

            composeRule.onNodeWithTag("settings_lazy_column")
                .performScrollToNode(hasTestTag("google_sign_in_error"))
            composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
            composeRule.onNodeWithTag("google_sign_in_error").assertIsDisplayed()
        } finally {
            store.clear()
            db.close()
        }
    }
}
