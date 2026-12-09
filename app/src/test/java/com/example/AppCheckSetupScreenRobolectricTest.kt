package com.example

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.LinguaDatabase
import com.example.data.preferences.SettingsRepository
import com.example.data.repository.CloudSyncRepository
import com.example.data.repository.DictionaryRepository
import com.example.domain.ai.AppCheckSetupSnapshot
import com.example.domain.ai.DebugProviderInitStatus
import com.example.domain.ai.DebugTokenReadState
import com.example.domain.ai.DeviceRegistrationStatus
import com.example.domain.ai.LinguaAiService
import com.example.domain.pronunciation.PronunciationManager
import com.example.ui.LinguaViewModel
import com.example.ui.navigation.LinguaDestination
import com.example.ui.screens.FirebaseAppCheckSetupScreen
import com.example.ui.theme.FontSizeOption
import com.example.ui.theme.LinguaMasterTheme
import com.example.ui.theme.ThemeMode
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xxhdpi")
class AppCheckSetupScreenRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
    }

    @Test
    fun `available real debug token is masked until revealed and copy copies exact raw token`() {
        val realToken = "11223344-5566-7788-99aa-bbccddeeff00"
        var copiedCallbackMsg: String? = null
        var refreshCount = 0

        val snapshot = AppCheckSetupSnapshot(
            isDebugBuild = true,
            appCheckStatusLabel = "App Check Active (Debug Provider)",
            debugProviderStatus = DebugProviderInitStatus.INITIALIZED,
            providerName = "DebugAppCheckProviderFactory",
            registrationStatus = DeviceRegistrationStatus.NOT_REGISTERED,
            registrationDetail = "Not registered yet in Firebase Console.",
            tokenReadState = DebugTokenReadState.AVAILABLE,
            debugToken = realToken,
            sdkMechanismExplanation = "Reads SDK StorageHelper store.",
            projectId = "gen-lang-client-0969845568",
            applicationId = "com.aistudio.linguamaster.phkwqz"
        )

        composeRule.setContent {
            LinguaMasterTheme(themeMode = ThemeMode.LIGHT, fontSizeOption = FontSizeOption.STANDARD) {
                FirebaseAppCheckSetupScreen(
                    snapshot = snapshot,
                    onRefreshToken = { refreshCount++ },
                    onCopySuccessMessage = { copiedCallbackMsg = it },
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        // LaunchedEffect fires initial check
        assertEquals(1, refreshCount)

        // Confidentiality warning & status are displayed
        composeRule.onNodeWithTag("app_check_confidential_warning").assertIsDisplayed()
        composeRule.onNodeWithTag("app_check_status_card").assertIsDisplayed()

        // Secret is masked by default before clicking reveal
        composeRule.onNodeWithTag("debug_token_masked").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("debug_token_value").assertDoesNotExist()

        // Reveal secret after warning acknowledgment
        composeRule.onNodeWithTag("reveal_debug_token_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("debug_token_value").performScrollTo().assertIsDisplayed()

        // Copy copies ONLY the exact raw token
        composeRule.onNodeWithTag("copy_debug_token_btn")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()

        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        assertEquals(realToken, clipboard.primaryClip?.getItemAt(0)?.text?.toString())
        assertTrue(copiedCallbackMsg.orEmpty().contains("copied", ignoreCase = true))

        // Refresh triggers retrieval action
        composeRule.onNodeWithTag("refresh_debug_token_btn").performScrollTo().performClick()
        assertEquals(2, refreshCount)
    }

    @Test
    fun `missing token and error states disable copy button and display diagnostics`() {
        val snapshot = AppCheckSetupSnapshot(
            isDebugBuild = true,
            appCheckStatusLabel = "App Check Initialization Error",
            debugProviderStatus = DebugProviderInitStatus.ERROR,
            providerName = "Uninitialized",
            registrationStatus = DeviceRegistrationStatus.OFFLINE_OR_UNVERIFIED,
            registrationDetail = "Initialization failed",
            tokenReadState = DebugTokenReadState.ERROR,
            debugToken = null,
            sdkMechanismExplanation = "Public SDK uses StorageHelper.",
            errorMessage = "Simulated SDK failure"
        )

        composeRule.setContent {
            LinguaMasterTheme(themeMode = ThemeMode.LIGHT, fontSizeOption = FontSizeOption.STANDARD) {
                FirebaseAppCheckSetupScreen(
                    snapshot = snapshot,
                    onRefreshToken = {},
                    onCopySuccessMessage = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("debug_token_error_state").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("copy_debug_token_btn").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("reveal_debug_token_btn").assertDoesNotExist()
    }

    @Test
    fun `release build screen hides debug token, reveal button, and copy button`() {
        val releaseSnapshot = AppCheckSetupSnapshot(
            isDebugBuild = false,
            appCheckStatusLabel = "App Check Active (Release Build)",
            debugProviderStatus = DebugProviderInitStatus.DISABLED_IN_RELEASE,
            providerName = "RecaptchaAppCheckProviderFactory",
            registrationStatus = DeviceRegistrationStatus.UNAVAILABLE_IN_RELEASE,
            registrationDetail = "Disabled in release builds.",
            tokenReadState = DebugTokenReadState.UNAVAILABLE_IN_RELEASE,
            debugToken = null,
            sdkMechanismExplanation = "Release builds disable DebugAppCheckProviderFactory."
        )

        composeRule.setContent {
            LinguaMasterTheme(themeMode = ThemeMode.LIGHT, fontSizeOption = FontSizeOption.STANDARD) {
                FirebaseAppCheckSetupScreen(
                    snapshot = releaseSnapshot,
                    onRefreshToken = {},
                    onCopySuccessMessage = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("release_mode_locked_notice").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("reveal_debug_token_btn").assertDoesNotExist()
        composeRule.onNodeWithTag("copy_debug_token_btn").assertDoesNotExist()
        composeRule.onNodeWithTag("debug_token_value").assertDoesNotExist()
    }

    @Test
    fun `Settings navigates to Firebase App Check Setup screen and back without breaking existing app`() {
        assertEquals(LinguaDestination.APP_CHECK_SETUP, LinguaDestination.fromRoute("settings/app_check_setup"))
        assertEquals(LinguaDestination.SETTINGS, LinguaDestination.fromRoute("settings"))

        val db = Room.inMemoryDatabaseBuilder(context, LinguaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dictRepo = DictionaryRepository(db.dictionaryDao())
            runBlocking { dictRepo.ensureInitialized() }
            val vm = LinguaViewModel(
                dictionaryRepo = dictRepo,
                settingsRepo = SettingsRepository(context),
                aiService = LinguaAiService(context),
                pronunciationManager = PronunciationManager(context),
                cloudSyncRepo = CloudSyncRepository(
                    FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
                )
            )

            composeRule.setContent {
                LinguaMasterTheme(themeMode = ThemeMode.LIGHT, fontSizeOption = FontSizeOption.STANDARD) {
                    LinguaMasterApp(viewModel = vm)
                }
            }
            composeRule.waitForIdle()

            // Navigate to Settings -> Privacy & Security -> Firebase App Check Setup
            composeRule.onNodeWithTag("top_nav_settings").performClick()
            composeRule.onNodeWithTag("settings_lazy_column")
                .performScrollToNode(hasTestTag("privacy_security_card"))
            composeRule.onNodeWithTag("open_app_check_setup_btn").performScrollTo().performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithText("Firebase App Check Setup").assertIsDisplayed()
            composeRule.onNodeWithTag("app_check_confidential_warning").assertIsDisplayed()

            // Back returns cleanly to Settings (preserving LazyColumn scroll state)
            composeRule.onNodeWithTag("app_check_setup_back").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_lazy_column").assertIsDisplayed()
            composeRule.onNodeWithTag("open_app_check_setup_btn").assertIsDisplayed()
        } finally {
            db.close()
        }
    }
}
