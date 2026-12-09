package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.LinguaDatabase
import com.example.data.database.entities.FavoriteWordEntity
import com.example.data.database.entities.VocabularyProgressEntity
import com.example.data.preferences.LanguageDirection
import com.example.data.repository.DictionaryRepository
import com.example.domain.pronunciation.PronunciationManager
import com.example.domain.search.QueryClassification
import com.example.domain.search.SmartSearchEngine
import com.example.domain.translation.ImportantVocabularyItem
import com.example.domain.translation.StructuredTranslationResult
import com.example.domain.translation.AccuracyPipelineStages
import com.example.domain.vocabulary.VocabularyStudyEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LinguaSmartFeaturesTest {

    private lateinit var context: Context
    private lateinit var database: LinguaDatabase
    private lateinit var repository: DictionaryRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, LinguaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = DictionaryRepository(database.dictionaryDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `smart contextual search handles single words, phrases, sentences, inflections, and typos cleanly`() = runTest {
        repository.ensureInitialized()
        repository.importBundledPack(context, "filipino_verb_aspects_v1.json").getOrThrow()

        // 1. Single exact word
        val singleAnalysis = repository.analyzeSmartSearchOnce("right", LanguageDirection.EN_TO_TL)
        assertEquals(QueryClassification.SINGLE_WORD, singleAnalysis.classification)
        assertTrue(singleAnalysis.exactMatches.any { it.entry.headword == "right" })

        // 2. Context-aware phrase disambiguation: "right hand" -> Kanan; "human right" -> Karapatan
        val handPhrase = repository.analyzeSmartSearchOnce("right hand", LanguageDirection.EN_TO_TL)
        val rightMatchInHand = handPhrase.contextualMatches.firstOrNull { it.entry.entry.headword == "right" }
        assertNotNull(rightMatchInHand)
        assertEquals("Kanan", rightMatchInHand!!.bestSense?.primaryTranslation)

        val legalPhrase = repository.analyzeSmartSearchOnce("human right", LanguageDirection.EN_TO_TL)
        val rightMatchInLaw = legalPhrase.contextualMatches.firstOrNull { it.entry.entry.headword == "right" }
        assertNotNull(rightMatchInLaw)
        assertEquals("Karapatan", rightMatchInLaw!!.bestSense?.primaryTranslation)

        // 3. Complete Tagalog sentence with inflected verb
        val sentenceAnalysis = repository.analyzeSmartSearchOnce(
            "Kumakain ang bata sa bahay.",
            LanguageDirection.TL_TO_EN
        )
        assertEquals(QueryClassification.COMPLETE_SENTENCE, sentenceAnalysis.classification)
        assertTrue(sentenceAnalysis.contextualMatches.any { it.entry.entry.headword == "kain" })
        assertTrue(sentenceAnalysis.contextualMatches.any { it.entry.entry.headword == "bata" })

        // 4. Misspelled word yields offline spelling suggestions without fake exact match
        val typoAnalysis = repository.analyzeSmartSearchOnce("rihgt", LanguageDirection.EN_TO_TL)
        assertTrue(typoAnalysis.exactMatches.isEmpty())
        assertTrue(typoAnalysis.spellingSuggestions.contains("right"))
    }

    @Test
    fun `word of the day rotates deterministically offline with complete curated bilingual data`() = runTest {
        repository.ensureInitialized()

        val englishEntries = repository.observeEntriesByLanguage("en").first()
        val dayOne = repository.selectWordOfTheDayForDay(englishEntries, epochDay = 20000L)
        val dayTwo = repository.selectWordOfTheDayForDay(englishEntries, epochDay = 20001L)

        assertNotNull(dayOne)
        assertNotNull(dayTwo)
        assertTrue(dayOne!!.entry.id != dayTwo!!.entry.id)
        assertTrue(dayOne.entry.partOfSpeech.isNotBlank())
        assertTrue(dayOne.definitions.isNotEmpty())
        assertTrue(dayOne.definitions.first().primaryTranslation.isNotBlank())
        assertTrue(dayOne.examples.any { it.sourceSentence.isNotBlank() && it.translatedSentence.isNotBlank() })

        // Save Word of the Day to notebook offline
        val saved = repository.toggleFavorite(dayOne, "General")
        assertTrue(saved)
        assertTrue(repository.getFavoritesOnce().any { it.entryId == dayOne.entry.id })
    }

    @Test
    fun `personal vocabulary notebook supports custom folders, notes, explicit learning status, and removal`() = runTest {
        repository.ensureInitialized()
        val right = repository.searchOfflineOnce("right", LanguageDirection.EN_TO_TL).first()

        // Create custom folder & save favorite
        val createdFolder = repository.createNotebookFolder("Medical Terms")
        assertEquals("Medical Terms", createdFolder)
        repository.toggleFavorite(right, createdFolder!!)

        // Add personal note and verify default status is STILL_LEARNING (never auto-learned)
        repository.updateFavoriteNote(right.entry.id, "Useful in hospital directions: turn right")
        var fav = repository.getFavoritesOnce().first { it.entryId == right.entry.id }
        assertEquals("Medical Terms", fav.folderTag)
        assertEquals("Useful in hospital directions: turn right", fav.personalNote)
        assertEquals(FavoriteWordEntity.LEARNING_STATUS_STILL_LEARNING, fav.learningStatus)

        // Explicitly toggle to LEARNED
        repository.updateFavoriteLearningStatus(right.entry.id, FavoriteWordEntity.LEARNING_STATUS_LEARNED)
        fav = repository.getFavoritesOnce().first { it.entryId == right.entry.id }
        assertEquals(FavoriteWordEntity.LEARNING_STATUS_LEARNED, fav.learningStatus)

        // Custom folder persisted in notebook_folders
        assertTrue(repository.getNotebookFoldersOnce().any { it.name == "Medical Terms" })

        // Remove favorite
        repository.removeFavorite(right.entry.id)
        assertTrue(repository.getFavoritesOnce().none { it.entryId == right.entry.id })
    }

    @Test
    fun `spaced repetition and study modes generate curated exercises without auto-learning on display`() = runTest {
        repository.ensureInitialized()
        val all = repository.observeAllEntries().first()

        // SM-2 spaced repetition progression
        val now = 1_700_000_000_000L
        val firstSuccess = VocabularyStudyEngine.computeNextSchedule(
            existing = VocabularyProgressEntity(entryId = "en_right"),
            isCorrect = true,
            nowMs = now
        )
        assertEquals(1, firstSuccess.intervalDays)
        assertFalse(firstSuccess.needsReview)

        val secondSuccess = VocabularyStudyEngine.computeNextSchedule(
            existing = firstSuccess,
            isCorrect = true,
            nowMs = now
        )
        assertEquals(3, secondSuccess.intervalDays)

        val missed = VocabularyStudyEngine.computeNextSchedule(
            existing = secondSuccess,
            isCorrect = false,
            nowMs = now
        )
        assertEquals(1, missed.intervalDays)
        assertTrue(missed.needsReview)
        assertEquals(now, missed.nextReviewAt)

        // Fill-in-the-blank uses real curated sentences containing the headword
        val fillBlank = VocabularyStudyEngine.generateFillInBlankQuestion(all, seed = 0)
        assertNotNull(fillBlank)
        assertTrue(fillBlank!!.blankedSentence.contains("_____"))
        assertTrue(fillBlank.options.contains(fillBlank.answerWord))

        // Meaning recognition
        val meaningQ = VocabularyStudyEngine.generateMeaningRecognitionQuestion(all, seed = 0)
        assertNotNull(meaningQ)
        assertTrue(meaningQ!!.options.contains(meaningQ.correctMeaning))

        // Spelling normalization & hint
        assertTrue(VocabularyStudyEngine.isSpellingMatch("  RÍght ", "right"))
        assertFalse(VocabularyStudyEngine.isSpellingMatch("wrong", "right"))
        assertTrue(VocabularyStudyEngine.buildSpellingHint("right", 2).startsWith("r i _"))
    }

    @Test
    fun `translation history stores offline dictionary comparison, bookmark toggle, and delete controls`() = runTest {
        repository.ensureInitialized()
        val source = "She has the right to speak with respect."
        val comparisons = repository.buildDictionaryComparison(source, LanguageDirection.EN_TO_TL)
        assertTrue(comparisons.any { it.headword == "right" })
        assertTrue(comparisons.any { it.headword == "respect" })

        val result = StructuredTranslationResult(
            originalText = source,
            detectedLanguage = "English",
            targetLanguage = "Filipino/Tagalog",
            translatedText = "May karapatan siyang magsalita nang may paggalang.",
            literalTranslation = "Siya ay may karapatan na magsalita nang may paggalang.",
            explanationOfMeaning = "Contextual use of 'right' as legal entitlement.",
            importantVocabulary = listOf(
                ImportantVocabularyItem("right", "karapatan", "Entitlement sense"),
                ImportantVocabularyItem("respect", "paggalang", "Dignified regard")
            ),
            alternativeTranslations = emptyList(),
            grammarNotes = emptyList(),
            ambiguityWarning = null,
            confidenceLevel = "High",
            referenceSources = listOf("KWF"),
            pipelineStages = AccuracyPipelineStages("EN", "Formal", "Yes", "Valid", "Natural", "OK")
        )

        val id = repository.recordTranslationHistory(
            result = result,
            direction = LanguageDirection.EN_TO_TL,
            registerLabel = "Formal",
            comparisons = comparisons
        )
        var history = repository.getTranslationHistoryOnce()
        assertEquals(1, history.size)
        val decoded = SmartSearchEngine.decodeComparisonsJson(history.first().dictionaryComparisonJson)
        assertTrue(decoded.any { it.headword == "right" && it.verifiedMeaning.isNotBlank() })
        assertFalse(history.first().isSaved)

        repository.updateTranslationSaved(id, true)
        history = repository.getTranslationHistoryOnce()
        assertTrue(history.first().isSaved)

        repository.deleteTranslationHistoryItem(id)
        assertTrue(repository.getTranslationHistoryOnce().isEmpty())
    }

    @Test
    fun `pronunciation manager handles speech rate clamping and missing engine safely`() {
        val manager = PronunciationManager(context)
        manager.setSpeechRate(0.3f)
        assertEquals(0.6f, manager.state.value.speechRate, 0.001f)
        manager.setSpeechRate(2.0f)
        assertEquals(1.5f, manager.state.value.speechRate, 0.001f)

        // Calling speak before TTS engine connects reports non-crashing readiness status
        manager.speak("malasakit", "tl")
        assertFalse(manager.state.value.isSpeaking)
        manager.shutdown()
    }

    @Test
    fun `migration from database version 2 to 3 preserves favorites, history, progress and creates notebook and translation tables`() = runTest {
        val dbName = "migration_2_to_3_test.db"
        context.deleteDatabase(dbName)

        val v2Callback = object : SupportSQLiteOpenHelper.Callback(2) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS dictionary_entries (
                        id TEXT NOT NULL PRIMARY KEY,
                        headword TEXT NOT NULL,
                        normalizedHeadword TEXT NOT NULL,
                        language TEXT NOT NULL,
                        targetLanguage TEXT NOT NULL,
                        partOfSpeech TEXT NOT NULL,
                        register TEXT NOT NULL,
                        inflections TEXT NOT NULL,
                        commonPhrases TEXT NOT NULL,
                        sourceAttribution TEXT NOT NULL,
                        packId TEXT NOT NULL,
                        isWordOfDay INTEGER NOT NULL,
                        isDailyVocab INTEGER NOT NULL,
                        relatedWords TEXT NOT NULL DEFAULT '',
                        searchableForms TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_dictionary_entries_normalizedHeadword ON dictionary_entries(normalizedHeadword)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_dictionary_entries_language_targetLanguage ON dictionary_entries(language, targetLanguage)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_dictionary_entries_packId ON dictionary_entries(packId)")
                db.execSQL("CREATE TABLE IF NOT EXISTS word_definitions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, entryId TEXT NOT NULL, senseNumber INTEGER NOT NULL, partOfSpeech TEXT NOT NULL, definitionText TEXT NOT NULL, primaryTranslation TEXT NOT NULL, registerLabel TEXT NOT NULL, contextUsage TEXT NOT NULL DEFAULT '', FOREIGN KEY(entryId) REFERENCES dictionary_entries(id) ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_word_definitions_entryId ON word_definitions(entryId)")
                db.execSQL("CREATE TABLE IF NOT EXISTS translations (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, entryId TEXT NOT NULL, senseNumber INTEGER NOT NULL, translatedWord TEXT NOT NULL, meaningNote TEXT NOT NULL, isPrimary INTEGER NOT NULL, registerLabel TEXT NOT NULL, FOREIGN KEY(entryId) REFERENCES dictionary_entries(id) ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_translations_entryId ON translations(entryId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_translations_translatedWord ON translations(translatedWord)")
                db.execSQL("CREATE TABLE IF NOT EXISTS example_sentences (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, entryId TEXT NOT NULL, senseNumber INTEGER NOT NULL, sourceSentence TEXT NOT NULL, translatedSentence TEXT NOT NULL, registerLabel TEXT NOT NULL, FOREIGN KEY(entryId) REFERENCES dictionary_entries(id) ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_example_sentences_entryId ON example_sentences(entryId)")
                db.execSQL("CREATE TABLE IF NOT EXISTS synonyms (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, entryId TEXT NOT NULL, senseNumber INTEGER NOT NULL, word TEXT NOT NULL, FOREIGN KEY(entryId) REFERENCES dictionary_entries(id) ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_synonyms_entryId ON synonyms(entryId)")
                db.execSQL("CREATE TABLE IF NOT EXISTS antonyms (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, entryId TEXT NOT NULL, senseNumber INTEGER NOT NULL, word TEXT NOT NULL, FOREIGN KEY(entryId) REFERENCES dictionary_entries(id) ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_antonyms_entryId ON antonyms(entryId)")
                db.execSQL("CREATE TABLE IF NOT EXISTS pronunciations (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, entryId TEXT NOT NULL, ipa TEXT, syllabication TEXT NOT NULL, localeTag TEXT NOT NULL, isIpaVerified INTEGER NOT NULL, FOREIGN KEY(entryId) REFERENCES dictionary_entries(id) ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_pronunciations_entryId ON pronunciations(entryId)")
                db.execSQL("CREATE TABLE IF NOT EXISTS usage_notes (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, entryId TEXT NOT NULL, category TEXT NOT NULL, noteText TEXT NOT NULL, FOREIGN KEY(entryId) REFERENCES dictionary_entries(id) ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_usage_notes_entryId ON usage_notes(entryId)")
                db.execSQL("CREATE TABLE IF NOT EXISTS favorite_words (entryId TEXT NOT NULL PRIMARY KEY, headword TEXT NOT NULL, primaryTranslation TEXT NOT NULL, language TEXT NOT NULL, folderTag TEXT NOT NULL, addedAt INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS search_history (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, query TEXT NOT NULL, entryId TEXT, direction TEXT NOT NULL, searchedAt INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_search_history_searchedAt ON search_history(searchedAt)")
                db.execSQL("CREATE TABLE IF NOT EXISTS downloaded_dictionary_packs (packId TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, version TEXT NOT NULL, languageDirection TEXT NOT NULL, sourceAttribution TEXT NOT NULL, licenseInfo TEXT NOT NULL, entryCount INTEGER NOT NULL, checksumSha256 TEXT NOT NULL, installedAt INTEGER NOT NULL, isBundled INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS vocabulary_progress (entryId TEXT NOT NULL PRIMARY KEY, masteryLevel INTEGER NOT NULL, correctCount INTEGER NOT NULL, incorrectCount INTEGER NOT NULL, needsReview INTEGER NOT NULL, lastReviewedAt INTEGER NOT NULL)")

                db.execSQL("INSERT INTO favorite_words VALUES ('en_respect', 'respect', 'Paggalang', 'en', 'Cultural', 55555)")
                db.execSQL("INSERT INTO vocabulary_progress VALUES ('en_respect', 2, 3, 0, 0, 55555)")
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(v2Callback)
                .build()
        )
        helper.writableDatabase.close()
        helper.close()

        val migratedDb = Room.databaseBuilder(context, LinguaDatabase::class.java, dbName)
            .addMigrations(LinguaDatabase.MIGRATION_1_2, LinguaDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        val migratedRepo = DictionaryRepository(migratedDb.dictionaryDao())
        migratedRepo.ensureInitialized()

        val fav = migratedRepo.getFavoritesOnce().first { it.entryId == "en_respect" }
        assertEquals("Cultural", fav.folderTag)
        assertEquals("", fav.personalNote)
        assertEquals(FavoriteWordEntity.LEARNING_STATUS_STILL_LEARNING, fav.learningStatus)

        val progress = migratedRepo.getAllVocabularyProgressOnce().first { it.entryId == "en_respect" }
        assertEquals(2, progress.masteryLevel)
        assertEquals(1, progress.intervalDays)
        assertEquals(2.5, progress.easeFactor, 0.01)

        assertTrue(migratedRepo.getNotebookFoldersOnce().any { it.name == "General" })

        migratedDb.close()
        context.deleteDatabase(dbName)
    }
}
