package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.LinguaDatabase
import com.example.data.preferences.LanguageDirection
import com.example.data.preferences.SettingsRepository
import com.example.data.repository.CloudSyncRepository
import com.example.data.repository.DictionaryRepository
import com.example.domain.ai.AiProviderSelection
import com.example.domain.ai.LinguaAiService
import com.example.domain.grammar.GrammarCheckResult
import com.example.domain.grammar.GrammarFinding
import com.example.domain.grammar.GrammarLanguage
import com.example.domain.grammar.IssueSeverity
import com.example.domain.pronunciation.PronunciationManager
import com.example.domain.translation.AccuracyPipelineStages
import com.example.domain.translation.ImportantVocabularyItem
import com.example.domain.translation.StructuredTranslationResult
import com.example.domain.translation.TranslationRegister
import com.example.ui.AsyncUiState
import com.example.ui.LinguaViewModel
import com.example.ui.screens.GrammarScreen
import com.example.ui.screens.TranslatorScreen
import com.example.ui.theme.LinguaMasterTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.runBlocking
import org.junit.After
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
class TranslatorAndGrammarLayoutTest {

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
        runBlocking { dictRepo.ensureInitialized() }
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
    fun translatorScreen_removesSuggestions_placesAiProviderAboveSubmit_andPreservesScrollOnResult() {
        val longResult = StructuredTranslationResult(
            originalText = "Please guide the community peacefully during tomorrow's assembly.",
            detectedLanguage = "English",
            targetLanguage = "Filipino/Tagalog",
            translatedText = "Mangyaring gabayan nang mapayapa ang komunidad sa pagtitipon bukas.",
            literalTranslation = "Pakiusap gabayan ang komunidad nang mapayapa sa pagtitipon bukas.",
            explanationOfMeaning = "Polite and respectful instruction suitable for civic gatherings.",
            importantVocabulary = (1..6).map { idx ->
                ImportantVocabularyItem(
                    term = "word_$idx",
                    equivalent = "katumbas_$idx",
                    note = "Contextual note $idx explaining nuance."
                )
            },
            alternativeTranslations = listOf(
                "Pakigabayan po nang maayos ang komunidad sa pulong bukas.",
                "Gabayan sana natin nang mapayapa ang ating komunidad bukas."
            ),
            grammarNotes = (1..4).map { idx -> "Grammar note $idx detailing verb focus." },
            ambiguityWarning = null,
            confidenceLevel = "High",
            referenceSources = listOf("KWF Manwal"),
            pipelineStages = AccuracyPipelineStages(
                languageIdentification = "English input verified",
                contextAnalysis = "Formal civic register",
                meaningPreservation = "Full semantic fidelity",
                grammarValidation = "Valid Filipino actor/object focus",
                naturalnessAssessment = "Natural phrasing",
                consistencyValidation = "Consistent terminology"
            )
        )

        composeRule.setContent {
            var input by remember { mutableStateOf("") }
            var hint by remember { mutableStateOf("") }
            var provider by remember { mutableStateOf(AiProviderSelection.AUTOMATIC) }
            var state by remember { mutableStateOf<AsyncUiState<StructuredTranslationResult>>(AsyncUiState.Idle) }

            LinguaMasterTheme {
                TranslatorScreen(
                    inputText = input,
                    contextHint = hint,
                    direction = LanguageDirection.EN_TO_TL,
                    register = TranslationRegister.AUTO,
                    translationState = state,
                    isOnline = true,
                    onInputChange = { input = it },
                    onContextHintChange = { hint = it },
                    onFlipDirection = {},
                    onRegisterChange = {},
                    onTranslate = { state = AsyncUiState.Success(longResult, "Verified") },
                    onSpeak = { _, _ -> },
                    aiProvider = provider,
                    isGatewayConfigured = true,
                    onAiProviderChange = { provider = it }
                )
            }
        }

        // Suggested Example Sentences must be completely gone.
        composeRule.onNodeWithText("Could you please explain", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Break a leg", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("visit my grandmother", substring = true).assertDoesNotExist()

        // Verify exact vertical order: Input -> Optional Context -> AI Provider Mode -> Translate Button.
        val inputBounds = composeRule.onNodeWithTag("translator_input").getUnclippedBoundsInRoot()
        val contextBounds = composeRule.onNodeWithTag("translator_context_input").getUnclippedBoundsInRoot()
        val providerBoundsBefore = composeRule.onNodeWithTag("translator_ai_provider_card").getUnclippedBoundsInRoot()
        assertTrue(inputBounds.bottom <= contextBounds.top)
        assertTrue(contextBounds.bottom <= providerBoundsBefore.top)

        composeRule.onNodeWithTag("translator_lazy_column")
            .performScrollToNode(hasTestTag("translate_submit_button"))
        val providerBoundsScrolled = composeRule.onNodeWithTag("translator_ai_provider_card").getUnclippedBoundsInRoot()
        val submitBoundsScrolled = composeRule.onNodeWithTag("translate_submit_button").getUnclippedBoundsInRoot()
        assertTrue(providerBoundsScrolled.bottom <= submitBoundsScrolled.top)

        // Scroll back to top, type text, select provider, then submit: scroll stays anchored (no jump to bottom).
        composeRule.onNodeWithTag("translator_lazy_column").performScrollToIndex(0)
        composeRule.onNodeWithTag("translator_input").performTextInput("Please guide the community peacefully.")
        composeRule.onNodeWithTag("translator_lazy_column")
            .performScrollToNode(hasTestTag("ai_provider_chip_groq"))
        composeRule.onNodeWithTag("ai_provider_chip_groq").performClick()
        composeRule.onNodeWithTag("translator_lazy_column")
            .performScrollToNode(hasTestTag("translate_submit_button"))
        val submitBoundsAtTap = composeRule.onNodeWithTag("translate_submit_button").getUnclippedBoundsInRoot()
        composeRule.onNodeWithTag("translate_submit_button").performClick()
        composeRule.waitForIdle()

        // Submitting & receiving a long result does not jump to the bottom; provider card & submit button remain at the same position.
        composeRule.onNodeWithTag("translator_ai_provider_card").assertIsDisplayed()
        composeRule.onNodeWithTag("translate_submit_button").assertIsDisplayed()
        val submitBoundsAfterResult = composeRule.onNodeWithTag("translate_submit_button").getUnclippedBoundsInRoot()
        assertEquals(submitBoundsAtTap.top.value, submitBoundsAfterResult.top.value, 1.5f)

        // Result is placed below the submit button; user can scroll manually to inspect it.
        composeRule.onNodeWithTag("translator_lazy_column")
            .performScrollToNode(hasTestTag("translation_result_text"))
        composeRule.onNodeWithTag("translation_result_text").assertIsDisplayed()
    }

    @Test
    fun grammarScreen_removesSuggestions_placesAiProviderAboveButtons_andPreservesScrollOnResult() {
        val longGrammarResult = GrammarCheckResult(
            language = GrammarLanguage.ENGLISH,
            originalSentence = "She go to the market every Sunday with her friends.",
            correctedSentence = "She goes to the market every Sunday with her friends.",
            isGrammaticallyCorrect = false,
            findings = (1..5).map { idx ->
                GrammarFinding(
                    category = "Rule $idx",
                    severity = IssueSeverity.GRAMMAR_ERROR,
                    problematicSegment = "go",
                    explanation = "Detailed explanation $idx for subject-verb agreement.",
                    suggestion = "goes"
                )
            },
            suggestedImprovement = "She goes to the market every Sunday with her friends.",
            translationToOtherLanguage = "Pumupunta siya sa palengke tuwing Linggo kasama ang kanyang mga kaibigan.",
            registerLabel = "Standard",
            referenceSources = listOf("English Grammar Rules"),
            isOfflineHeuristicOnly = true
        )

        composeRule.setContent {
            var input by remember { mutableStateOf("") }
            var provider by remember { mutableStateOf(AiProviderSelection.AUTOMATIC) }
            var state by remember { mutableStateOf<AsyncUiState<GrammarCheckResult>>(AsyncUiState.Idle) }

            LinguaMasterTheme {
                GrammarScreen(
                    language = GrammarLanguage.ENGLISH,
                    inputSentence = input,
                    grammarState = state,
                    isOnline = true,
                    onLanguageChange = {},
                    onInputChange = { input = it },
                    onInspectWithAi = { state = AsyncUiState.Success(longGrammarResult, "AI Check") },
                    onRunOfflineCheck = { state = AsyncUiState.Success(longGrammarResult, "Offline Check") },
                    onSpeak = { _, _ -> },
                    aiProvider = provider,
                    isGatewayConfigured = true,
                    onAiProviderChange = { provider = it }
                )
            }
        }

        // Suggested Example Sentences must be completely gone.
        composeRule.onNodeWithText("library every morning", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("bought a umbrella", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("submitted its final report", substring = true).assertDoesNotExist()

        // Verify exact vertical order: Grammar Input -> AI Provider Mode -> Action Buttons.
        val inputBounds = composeRule.onNodeWithTag("grammar_input").getUnclippedBoundsInRoot()
        val providerBoundsBefore = composeRule.onNodeWithTag("grammar_ai_provider_card").getUnclippedBoundsInRoot()
        assertTrue(inputBounds.bottom <= providerBoundsBefore.top)

        composeRule.onNodeWithTag("grammar_lazy_column")
            .performScrollToNode(hasTestTag("grammar_offline_check_btn"))
        val providerBoundsScrolled = composeRule.onNodeWithTag("grammar_ai_provider_card").getUnclippedBoundsInRoot()
        val aiBtnBounds = composeRule.onNodeWithTag("grammar_ai_check_btn").getUnclippedBoundsInRoot()
        val offlineBtnBounds = composeRule.onNodeWithTag("grammar_offline_check_btn").getUnclippedBoundsInRoot()
        assertTrue(providerBoundsScrolled.bottom <= aiBtnBounds.top)
        assertTrue(providerBoundsScrolled.bottom <= offlineBtnBounds.top)

        // Scroll back to top, enter text, select OpenRouter, and run check: scroll stays anchored (no jump to bottom).
        composeRule.onNodeWithTag("grammar_lazy_column").performScrollToIndex(0)
        composeRule.onNodeWithTag("grammar_input").performTextInput("She go to the market.")
        composeRule.onNodeWithTag("grammar_lazy_column")
            .performScrollToNode(hasTestTag("ai_provider_chip_openrouter"))
        composeRule.onNodeWithTag("ai_provider_chip_openrouter").performClick()
        composeRule.onNodeWithTag("grammar_lazy_column")
            .performScrollToNode(hasTestTag("grammar_offline_check_btn"))
        val btnBoundsAtTap = composeRule.onNodeWithTag("grammar_offline_check_btn").getUnclippedBoundsInRoot()
        composeRule.onNodeWithTag("grammar_offline_check_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("grammar_ai_provider_card").assertIsDisplayed()
        composeRule.onNodeWithTag("grammar_offline_check_btn").assertIsDisplayed()
        val btnBoundsAfterResult = composeRule.onNodeWithTag("grammar_offline_check_btn").getUnclippedBoundsInRoot()
        assertEquals(btnBoundsAtTap.top.value, btnBoundsAfterResult.top.value, 1.5f)

        // Result renders below action buttons and is manually scrollable.
        composeRule.onNodeWithTag("grammar_lazy_column")
            .performScrollToNode(hasTestTag("grammar_corrected_sentence"))
        composeRule.onNodeWithTag("grammar_corrected_sentence").assertIsDisplayed()
    }

    @Test
    fun translatorGrammarAndSettings_shareSynchronizedAiProviderPreference() {
        composeRule.setContent {
            LinguaMasterTheme {
                LinguaMasterApp(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        // Select Groq on Translator -> synchronized on Grammar Checker.
        composeRule.onNodeWithTag("nav_tab_translator").performClick()
        composeRule.onNodeWithTag("translator_lazy_column")
            .performScrollToNode(hasTestTag("ai_provider_chip_groq"))
        composeRule.onNodeWithTag("ai_provider_chip_groq").performClick()
        awaitAiProvider(AiProviderSelection.GROQ)

        composeRule.onNodeWithTag("nav_tab_grammar").performClick()
        composeRule.onNodeWithTag("grammar_lazy_column")
            .performScrollToNode(hasTestTag("ai_provider_chip_groq"))
        composeRule.onNodeWithTag("ai_provider_chip_groq").assertIsSelected()

        // Change to OpenRouter on Grammar Checker -> synchronized back on Translator & Settings.
        composeRule.onNodeWithTag("grammar_lazy_column")
            .performScrollToNode(hasTestTag("ai_provider_chip_openrouter"))
        composeRule.onNodeWithTag("ai_provider_chip_openrouter").performClick()
        awaitAiProvider(AiProviderSelection.OPENROUTER)

        composeRule.onNodeWithTag("nav_tab_translator").performClick()
        composeRule.onNodeWithTag("translator_lazy_column")
            .performScrollToNode(hasTestTag("ai_provider_chip_openrouter"))
        composeRule.onNodeWithTag("ai_provider_chip_openrouter").assertIsSelected()

        composeRule.onNodeWithTag("top_nav_settings").performClick()
        composeRule.onNodeWithTag("settings_lazy_column")
            .performScrollToNode(hasTestTag("settings_ai_provider_chip_openrouter"))
        composeRule.onNodeWithTag("settings_ai_provider_chip_openrouter").assertIsSelected()
    }

    private fun awaitAiProvider(expected: AiProviderSelection) {
        composeRule.waitForIdle()
        runBlocking {
            val deadline = System.currentTimeMillis() + 5000L
            while (System.currentTimeMillis() < deadline) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                if (viewModel.userSettings.value.aiProvider == expected) return@runBlocking
                Thread.sleep(25)
            }
        }
        assertEquals(expected, viewModel.userSettings.value.aiProvider)
    }
}
