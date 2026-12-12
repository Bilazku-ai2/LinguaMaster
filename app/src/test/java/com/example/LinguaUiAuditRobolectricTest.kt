package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.LinguaDatabase
import com.example.data.preferences.SettingsRepository
import com.example.data.repository.CloudSyncRepository
import com.example.data.repository.DictionaryRepository
import com.example.domain.ai.LinguaAiService
import com.example.domain.pronunciation.PronunciationManager
import com.example.ui.LinguaViewModel
import com.example.ui.theme.FontSizeOption
import com.example.ui.theme.LinguaMasterTheme
import com.example.ui.theme.ThemeMode
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xxhdpi")
class LinguaUiAuditRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: LinguaDatabase
    private lateinit var viewModelStore: ViewModelStore
    private lateinit var viewModel: LinguaViewModel

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        db = Room.inMemoryDatabaseBuilder(context, LinguaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dictRepo = DictionaryRepository(db.dictionaryDao())
        runBlocking {
            dictRepo.ensureInitialized()
        }
        val settingsRepo = SettingsRepository(context)
        val aiService = LinguaAiService(context)
        val tts = PronunciationManager(context)
        val firestore = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
        val cloudSync = CloudSyncRepository(firestore)

        viewModelStore = ViewModelStore()
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return LinguaViewModel(dictRepo, settingsRepo, aiService, tts, cloudSync) as T
            }
        }
        viewModel = ViewModelProvider(viewModelStore, factory)[LinguaViewModel::class.java]
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        db.close()
    }

    @Test
    fun `manifest permissions are least privilege and Firebase config resources are present`() {
        @Suppress("DEPRECATION")
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val requested = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertTrue(requested.contains(Manifest.permission.INTERNET))
        assertTrue(requested.contains(Manifest.permission.ACCESS_NETWORK_STATE))

        val prohibitedDangerousPermissions = setOf(
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.POST_NOTIFICATIONS
        )
        prohibitedDangerousPermissions.forEach { dangerous ->
            assertFalse("Unexpected permission declared: $dangerous", requested.contains(dangerous))
        }

        assertTrue(context.getString(R.string.firestore_database_id).isNotBlank())
        assertTrue(context.getString(R.string.recaptcha_site_key).isNotBlank())
        assertEquals("LinguaMaster", context.getString(R.string.app_name))
    }

    @Test
    fun `light dark theme colors and font scaling apply accurately`() {
        var capturedBgLight: Color? = null
        var capturedBgDark: Color? = null
        var capturedBodyLargeSp = 0f

        composeRule.setContent {
            LinguaMasterTheme(themeMode = ThemeMode.LIGHT, fontSizeOption = FontSizeOption.STANDARD) {
                capturedBgLight = MaterialTheme.colorScheme.background
            }
            LinguaMasterTheme(themeMode = ThemeMode.DARK, fontSizeOption = FontSizeOption.LARGE) {
                capturedBgDark = MaterialTheme.colorScheme.background
                capturedBodyLargeSp = MaterialTheme.typography.bodyLarge.fontSize.value
            }
        }

        assertEquals(Color(0xFFF7F3EA), capturedBgLight)
        assertEquals(Color(0xFF171C24), capturedBgDark)
        assertEquals(16f * 1.30f, capturedBodyLargeSp, 0.05f)
    }

    @Test
    fun `all 8 navigation destinations and core journeys work on a 360dp small phone`() {
        composeRule.setContent {
            LinguaMasterTheme(themeMode = ThemeMode.LIGHT, fontSizeOption = FontSizeOption.LARGE) {
                LinguaMasterApp(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        // 1. Home Screen renders search & Word of the Day
        composeRule.onNodeWithTag("home_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("home_direction_switch").assertIsDisplayed()

        // 2. Dictionary lookup & multi-meaning separation (EN -> TL)
        composeRule.onNodeWithTag("nav_tab_dictionary").performClick()
        composeRule.onNodeWithTag("dict_search_input").performTextInput("right")
        composeRule.waitUntil(timeoutMillis = 5000L) {
            runCatching {
                composeRule.onNodeWithTag("dict_entry_card_en_right").assertExists()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag("dict_entry_card_en_right").performClick()
        composeRule.waitUntil(timeoutMillis = 5000L) {
            runCatching {
                composeRule.onNodeWithTag("entry_detail_back").assertExists()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithText("1. Tama", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("2. Kanan", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("3. Karapatan", substring = true).performScrollTo().assertIsDisplayed()

        // Toggle favorite
        composeRule.onNodeWithTag("entry_favorite_toggle").performClick()
        composeRule.waitUntil(timeoutMillis = 3000L) {
            runCatching {
                composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss)).assertExists()
                true
            }.getOrDefault(false)
        }
        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss))
            .performSemanticsAction(SemanticsActions.Dismiss)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("entry_detail_back").performClick()

        // Switch direction to TL -> EN and search "malasakit"
        composeRule.onNodeWithTag("dict_direction_switch").performClick()
        composeRule.onNodeWithTag("dict_search_input").performTextReplacement("malasakit")
        composeRule.waitUntil(timeoutMillis = 5000L) {
            runCatching {
                composeRule.onNodeWithTag("dict_entry_card_tl_malasakit").assertExists()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag("dict_entry_card_tl_malasakit").performClick()
        composeRule.waitUntil(timeoutMillis = 5000L) {
            runCatching {
                composeRule.onNodeWithTag("entry_detail_back").assertExists()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithText("Deep empathy", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("entry_detail_back").performClick()

        // Offline unavailable word shows exact required message
        composeRule.onNodeWithTag("dict_direction_switch").performClick()
        composeRule.onNodeWithTag("dict_search_input").performTextReplacement("nonexistentwordxyz")
        composeRule.waitUntil(timeoutMillis = 5000L) {
            runCatching {
                composeRule.onNodeWithTag("offline_not_found_message").assertExists()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithText("Word not found in the downloaded offline dictionary.")
            .performScrollTo()
            .assertIsDisplayed()

        // 3. Translator screen
        composeRule.onNodeWithTag("nav_tab_translator").performClick()
        composeRule.onNodeWithTag("translator_input").assertIsDisplayed()
        composeRule.onNodeWithTag("translator_lazy_column")
            .performScrollToNode(hasTestTag("translate_submit_button"))
        composeRule.onNodeWithTag("translate_submit_button").assertIsDisplayed()

        // 4. Grammar screen (EN & FIL offline check)
        composeRule.onNodeWithTag("nav_tab_grammar").performClick()
        composeRule.onNodeWithTag("grammar_input").performTextInput("She go to market")
        composeRule.onNodeWithTag("grammar_lazy_column")
            .performScrollToNode(hasTestTag("grammar_offline_check_btn"))
        composeRule.onNodeWithTag("grammar_offline_check_btn").performClick()
        composeRule.onNodeWithTag("grammar_lazy_column")
            .performScrollToNode(hasTestTag("grammar_corrected_sentence"))
        composeRule.onNodeWithTag("grammar_corrected_sentence").assertIsDisplayed()

        composeRule.onNodeWithTag("grammar_lazy_column")
            .performScrollToNode(hasTestTag("grammar_lang_tl"))
        composeRule.onNodeWithTag("grammar_lang_tl").performClick()
        composeRule.onNodeWithTag("grammar_lazy_column")
            .performScrollToNode(hasTestTag("grammar_input"))
        composeRule.onNodeWithTag("grammar_input").performTextReplacement("Tumakbo siya ng mabilis")
        composeRule.onNodeWithTag("grammar_lazy_column")
            .performScrollToNode(hasTestTag("grammar_offline_check_btn"))
        composeRule.onNodeWithTag("grammar_offline_check_btn").performClick()
        composeRule.onNodeWithTag("grammar_lazy_column")
            .performScrollToNode(hasTestTag("grammar_corrected_sentence"))
        composeRule.onNodeWithTag("grammar_corrected_sentence").assertIsDisplayed()

        // 5. Vocabulary screen tabs
        composeRule.onNodeWithTag("nav_tab_vocabulary").performClick()
        composeRule.onNodeWithTag("vocab_tab_flashcards").performClick()
        composeRule.onNodeWithTag("flashcard_surface").assertIsDisplayed()
        composeRule.onNodeWithTag("vocab_tab_quiz").performClick()
        composeRule.onNodeWithTag("quiz_option_0").performScrollTo().assertIsDisplayed()

        // 6. Top bar secondary screens: Favorites, History, Settings
        composeRule.onNodeWithTag("top_nav_favorites").performClick()
        composeRule.onNodeWithTag("favorite_card_en_right").assertIsDisplayed()

        composeRule.onNodeWithTag("top_nav_history").performClick()
        composeRule.onNodeWithText("Search History").assertIsDisplayed()

        composeRule.onNodeWithTag("top_nav_settings").performClick()
        composeRule.onNodeWithTag("theme_chip_dark").performClick()
        composeRule.onNodeWithTag("font_chip_large").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theme_chip_dark").assertIsDisplayed()
        composeRule.onNodeWithTag("font_chip_large").assertIsDisplayed()

        // 7. Return Home
        composeRule.onNodeWithTag("nav_tab_home").performClick()
        composeRule.onNodeWithTag("home_search_input").assertIsDisplayed()
    }
}
