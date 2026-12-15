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
import androidx.compose.ui.test.performTextInput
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
    fun `available real debug token separates retrieve, copy, restore comparison, and connection test`() {
        val realToken = "11223344-5566-7788-99aa-bbccddeeff00"
        var copiedCallbackMsg: String? = null
        var retrieveCount = 0
        var connectionTestCount = 0

        val snapshot = AppCheckSetupSnapshot(
            isDebugBuild = true,
            appCheckStatusLabel = "App Check Active (Debug Provider)",
            debugProviderStatus = DebugProviderInitStatus.INITIALIZED,
            providerName = "DebugAppCheckProviderFactory",
            registrationStatus = DeviceRegistrationStatus.NOT_REGISTERED,
            registrationDetail = "Not registered yet in Firebase Console.",
            tokenReadState = DebugTokenReadState.AVAILABLE,
            debugToken = realToken,
            tokenOriginStatus = "Active SDK Token • Not Registered in Console (Not Restored)",
            sdkMechanismExplanation = "Reads SDK store.",
            projectId = "gen-lang-client-0969845568",
            applicationId = "com.aistudio.linguamaster.phkwqz"
        )

        composeRule.setContent {
            LinguaMasterTheme(themeMode = ThemeMode.LIGHT, fontSizeOption = FontSizeOption.STANDARD) {
                FirebaseAppCheckSetupScreen(
                    snapshot = snapshot,
                    onRetrieveCurrentToken = { retrieveCount++ },
                    onTestConnection = { connectionTestCount++ },
                    onCopySuccessMessage = { copiedCallbackMsg = it },
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Initial launch retrieves current token only (does not run forced connection test)
        assertEquals(1, retrieveCount)
        assertEquals(0, connectionTestCount)

        // Renamed screen title, warning, provider, project ID, application ID, and token status displayed
        composeRule.onNodeWithTag("app_check_diagnostics_title").assertIsDisplayed()
        composeRule.onNodeWithText("Firebase App Check Diagnostics").assertIsDisplayed()
        composeRule.onNodeWithTag("app_check_confidential_warning").assertIsDisplayed()
        composeRule.onNodeWithTag("app_check_status_card").assertIsDisplayed()
        composeRule.onNodeWithTag("app_check_provider_status").assertIsDisplayed()
        composeRule.onNodeWithTag("app_check_project_id").assertIsDisplayed()
        composeRule.onNodeWithTag("app_check_application_id").assertIsDisplayed()
        composeRule.onNodeWithTag("app_check_token_status").assertIsDisplayed()

        // Secret is masked by default before clicking Show Debug Token
        composeRule.onNodeWithTag("app_check_diagnostics_list")
            .performScrollToNode(hasTestTag("debug_token_masked"))
        composeRule.onNodeWithTag("debug_token_masked").assertIsDisplayed()
        composeRule.onNodeWithTag("debug_token_value").assertDoesNotExist()

        // Reveal secret and copy exact raw token
        composeRule.onNodeWithTag("app_check_diagnostics_list")
            .performScrollToNode(hasTestTag("reveal_debug_token_btn"))
        composeRule.onNodeWithTag("reveal_debug_token_btn").performClick()
        composeRule.onNodeWithTag("debug_token_value").assertIsDisplayed()

        composeRule.onNodeWithTag("app_check_diagnostics_list")
            .performScrollToNode(hasTestTag("copy_debug_token_btn"))
        composeRule.onNodeWithTag("copy_debug_token_btn")
            .assertIsEnabled()
            .performClick()

        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        assertEquals(realToken, clipboard.primaryClip?.getItemAt(0)?.text?.toString())
        assertTrue(copiedCallbackMsg.orEmpty().contains("copied", ignoreCase = true))

        // Retrieve Current Token only triggers retrieve callback
        composeRule.onNodeWithTag("app_check_diagnostics_list")
            .performScrollToNode(hasTestTag("retrieve_debug_token_btn"))
        composeRule.onNodeWithTag("retrieve_debug_token_btn").performClick()
        assertEquals(2, retrieveCount)
        assertEquals(0, connectionTestCount)

        // Restore Existing Debug Token card explains SDK limitation and compares pasted token safely
        composeRule.onNodeWithTag("app_check_diagnostics_list")
            .performScrollToNode(hasTestTag("app_check_restore_card"))
        composeRule.onNodeWithTag("restore_not_supported_notice").assertIsDisplayed()
        composeRule.onNodeWithTag("app_check_diagnostics_list")
            .performScrollToNode(hasTestTag("restore_debug_token_input"))
        composeRule.onNodeWithTag("restore_debug_token_input").performTextInput(realToken)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("app_check_diagnostics_list")
            .performScrollToNode(hasTestTag("restore_token_comparison_status"))
        composeRule.onNodeWithTag("restore_token_comparison_status").assertIsDisplayed()

        // Test Firebase App Check Connection triggers only connection test callback
        composeRule.onNodeWithTag("app_check_diagnostics_list")
            .performScrollToNode(hasTestTag("test_app_check_connection_btn"))
        composeRule.onNodeWithTag("test_app_check_connection_btn").performClick()
        assertEquals(2, retrieveCount)
        assertEquals(1, connectionTestCount)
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
            sdkMechanismExplanation = "Public SDK stores token privately.",
            errorMessage = "Simulated SDK failure"
        )

        composeRule.setContent {
            LinguaMasterTheme(themeMode = ThemeMode.LIGHT, fontSizeOption = FontSizeOption.STANDARD) {
                FirebaseAppCheckSetupScreen(
                    snapshot = snapshot,
                    onRetrieveCurrentToken = {},
                    onTestConnection = {},
                    onCopySuccessMessage = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("app_check_diagnostics_list")
            .performScrollToNode(hasTestTag("debug_token_error_state"))
        composeRule.onNodeWithTag("debug_token_error_state").assertIsDisplayed()
        composeRule.onNodeWithTag("app_check_diagnostics_list")
            .performScrollToNode(hasTestTag("copy_debug_token_btn"))
        composeRule.onNodeWithTag("copy_debug_token_btn").assertIsNotEnabled()
        composeRule.onNodeWithTag("reveal_debug_token_btn").assertDoesNotExist()
    }

    @Test
    fun `release build screen hides debug token, reveal button, copy button, and restore card`() {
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
                    onRetrieveCurrentToken = {},
                    onTestConnection = {},
                    onCopySuccessMessage = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("app_check_diagnostics_list")
            .performScrollToNode(hasTestTag("release_mode_locked_notice"))
        composeRule.onNodeWithTag("release_mode_locked_notice").assertIsDisplayed()
        composeRule.onNodeWithTag("reveal_debug_token_btn").assertDoesNotExist()
        composeRule.onNodeWithTag("copy_debug_token_btn").assertDoesNotExist()
        composeRule.onNodeWithTag("debug_token_value").assertDoesNotExist()
        composeRule.onNodeWithTag("app_check_restore_card").assertDoesNotExist()
    }

    @Test
    fun `Settings navigates to Firebase App Check Diagnostics screen and back without breaking existing app`() {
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

            // Navigate to Settings -> Privacy & Security -> Firebase App Check Diagnostics
            composeRule.onNodeWithTag("top_nav_settings").performClick()
            composeRule.onNodeWithTag("settings_lazy_column")
                .performScrollToNode(hasTestTag("privacy_security_card"))
            composeRule.onNodeWithTag("open_app_check_setup_btn").performScrollTo().performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("app_check_diagnostics_title").assertIsDisplayed()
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
