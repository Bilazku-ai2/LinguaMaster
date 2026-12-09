package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.DictionaryPackImporter
import com.example.data.database.LinguaDatabase
import com.example.data.preferences.LanguageDirection
import com.example.data.repository.DictionaryRepository
import com.example.domain.grammar.GrammarLanguage
import com.example.domain.grammar.GrammarRuleEngine
import com.example.domain.translation.TranslationAccuracyEngine
import com.example.domain.translation.TranslationQualityEvaluator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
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
class LinguaDictionaryQualityTest {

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
    fun `all 16 categorized packs and starter core have zero duplicate headwords and complete linguistic data`() = runTest {
        repository.ensureInitialized()
        val availablePacks = repository.listAvailableAssetPacks(context)
        assertEquals(16, availablePacks.size)

        availablePacks.forEach { pack ->
            val importRes = repository.importBundledPack(context, pack.assetFileName).getOrThrow()
            assertEquals(
                "Pack ${pack.packId} should have zero duplicate collisions",
                0,
                importRes.skippedDuplicates
            )
            assertTrue("Pack ${pack.packId} must import entries", importRes.importedCount > 0)
        }

        val allEntries = repository.observeAllEntries().first()
        assertTrue("Expected >= 450 verified entries total, got ${allEntries.size}", allEntries.size >= 450)

        // Ensure uniqueness of (normalizedHeadword, language) across the entire corpus
        val seenKeys = mutableSetOf<String>()
        allEntries.forEach { item ->
            val key = "${item.entry.normalizedHeadword}|${item.entry.language}"
            assertTrue("Duplicate (headword, language) found: $key", seenKeys.add(key))
            assertTrue("Entry ${item.entry.id} missing POS", item.entry.partOfSpeech.isNotBlank())
            assertTrue("Entry ${item.entry.id} missing definitions", item.definitions.isNotEmpty())
            assertTrue("Entry ${item.entry.id} missing translations", item.translations.isNotEmpty())
            assertTrue("Entry ${item.entry.id} missing examples", item.examples.isNotEmpty())
            item.definitions.forEach { def ->
                assertTrue("Blank definition on ${item.entry.id}", def.definitionText.isNotBlank())
                assertTrue("Blank primary translation on ${item.entry.id}", def.primaryTranslation.isNotBlank())
                assertTrue("Blank POS on ${item.entry.id} sense ${def.senseNumber}", def.partOfSpeech.isNotBlank())
            }
        }
    }

    @Test
    fun `audited and expanded polysemous EN and TL entries keep senses strictly separate`() = runTest {
        repository.ensureInitialized()
        repository.importBundledPack(context, "filipino_verb_aspects_v1.json").getOrThrow()
        repository.importBundledPack(context, "everyday_expressions_v1.json").getOrThrow()

        // time: Oras, Panahon, Beses
        val timeEntry = repository.searchOfflineOnce("time", LanguageDirection.EN_TO_TL)
            .first { it.entry.headword == "time" }
        assertEquals(
            listOf("Oras", "Panahon", "Beses"),
            timeEntry.definitions.sortedBy { it.senseNumber }.map { it.primaryTranslation }
        )

        // old: Matanda (people) vs Luma (objects)
        val oldEntry = repository.searchOfflineOnce("old", LanguageDirection.EN_TO_TL)
            .first { it.entry.headword == "old" }
        assertEquals(
            listOf("Matanda", "Luma"),
            oldEntry.definitions.sortedBy { it.senseNumber }.map { it.primaryTranslation }
        )

        // hot: Mainit (temperature) vs Maanghang (spicy)
        val hotEntry = repository.searchOfflineOnce("hot", LanguageDirection.EN_TO_TL)
            .first { it.entry.headword == "hot" }
        assertEquals(
            listOf("Mainit", "Maanghang"),
            hotEntry.definitions.sortedBy { it.senseNumber }.map { it.primaryTranslation }
        )

        // bukas: Tomorrow (adv) vs Open (adj)
        val bukasEntry = repository.searchOfflineOnce("bukas", LanguageDirection.TL_TO_EN)
            .first { it.entry.headword == "bukas" }
        assertEquals(
            listOf("Tomorrow", "Open"),
            bukasEntry.definitions.sortedBy { it.senseNumber }.map { it.primaryTranslation }
        )

        // bago: New (adj) vs Before (conj)
        val bagoEntry = repository.searchOfflineOnce("bago", LanguageDirection.TL_TO_EN)
            .first { it.entry.headword == "bago" }
        assertEquals(
            listOf("New", "Before"),
            bagoEntry.definitions.sortedBy { it.senseNumber }.map { it.primaryTranslation }
        )

        // Corrected pack entries: tl_tulong (Noun & Verb), tl_tanong (Noun & Verb), en_welcome (3 senses)
        val tulongEntry = repository.searchOfflineOnce("tulong", LanguageDirection.TL_TO_EN)
            .first { it.entry.headword == "tulong" }
        assertEquals(2, tulongEntry.definitions.size)
        assertEquals(listOf("Help / assistance", "Help / assist"), tulongEntry.definitions.sortedBy { it.senseNumber }.map { it.primaryTranslation })

        val tanongEntry = repository.searchOfflineOnce("tanong", LanguageDirection.TL_TO_EN)
            .first { it.entry.headword == "tanong" }
        assertEquals(2, tanongEntry.definitions.size)

        val welcomeEntry = repository.searchOfflineOnce("welcome", LanguageDirection.EN_TO_TL)
            .first { it.entry.headword == "welcome" }
        assertEquals(3, welcomeEntry.definitions.size)
    }

    @Test
    fun `morphological inflections match base headwords and exact results rank first`() = runTest {
        repository.ensureInitialized()
        repository.importBundledPack(context, "filipino_verb_aspects_v1.json").getOrThrow()

        // English inflections
        val studied = repository.searchOfflineOnce("studied", LanguageDirection.EN_TO_TL)
        assertTrue(studied.any { it.entry.headword == "study" })

        val rights = repository.searchOfflineOnce("rights", LanguageDirection.EN_TO_TL)
        assertEquals("right", rights.first().entry.headword)

        // Tagalog affixes, infixes, and plural markers
        val kumakain = repository.searchOfflineOnce("kumakain", LanguageDirection.TL_TO_EN)
        assertTrue(kumakain.any { it.entry.headword == "kain" })

        val naglalakad = repository.searchOfflineOnce("naglalakad", LanguageDirection.TL_TO_EN)
        assertTrue(naglalakad.any { it.entry.headword == "lakad" })

        val tumakbo = repository.searchOfflineOnce("tumakbo", LanguageDirection.TL_TO_EN)
        assertTrue(tumakbo.any { it.entry.headword == "takbo" })

        val mgaBata = repository.searchOfflineOnce("mga bata", LanguageDirection.TL_TO_EN)
        assertTrue(mgaBata.any { it.entry.headword == "bata" })

        // Exact ranking: "light" comes before "light"-containing translations or inflections
        val lightResults = repository.searchOfflineOnce("light", LanguageDirection.EN_TO_TL)
        assertEquals("light", lightResults.first().entry.headword)

        // Expanded English irregulars & Filipino reduplication / nasal assimilation / o->u restoration
        repository.importBundledPack(context, "everyday_core_verbs_irregulars_v1.json").getOrThrow()
        repository.importBundledPack(context, "daily_life_nature_kinship_v1.json").getOrThrow()
        assertTrue(repository.searchOfflineOnce("went", LanguageDirection.EN_TO_TL).any { it.entry.headword == "go" })
        assertTrue(repository.searchOfflineOnce("children", LanguageDirection.EN_TO_TL).any { it.entry.headword == "child" })
        assertTrue(repository.searchOfflineOnce("feet", LanguageDirection.EN_TO_TL).any { it.entry.headword == "foot" })
        assertTrue(repository.searchOfflineOnce("teeth", LanguageDirection.EN_TO_TL).any { it.entry.headword == "tooth" })
        assertTrue(repository.searchOfflineOnce("araw-araw", LanguageDirection.TL_TO_EN).any { it.entry.headword == "araw" })
        assertTrue(repository.searchOfflineOnce("namili", LanguageDirection.TL_TO_EN).any { it.entry.headword == "bili" })
        assertTrue(repository.searchOfflineOnce("tinulungan", LanguageDirection.TL_TO_EN).any { it.entry.headword == "tulong" })
    }

    @Test
    fun `uninstalled pack discovery identifies downloadable offline pack for missing words`() = runTest {
        repository.ensureInitialized()

        // Before installing Tech/Science/Health pack, "algorithm" is absent offline
        assertTrue(repository.searchOfflineOnce("algorithm", LanguageDirection.EN_TO_TL).isEmpty())

        val matchingBefore = repository.findMatchingUninstalledPacks(
            context = context,
            query = "algorithm",
            direction = LanguageDirection.EN_TO_TL,
            installedPackIds = setOf("kwf_starter_core_v1")
        )
        assertTrue(matchingBefore.any { it.packId == "kwf_tech_science_medicine_v1" })

        // Install the matching pack -> now offline search succeeds and pack no longer appears as missing
        repository.importBundledPack(context, "technology_science_medicine_v1.json").getOrThrow()
        val offlineHit = repository.searchOfflineOnce("algorithm", LanguageDirection.EN_TO_TL)
        assertTrue(offlineHit.any { it.entry.headword == "algorithm" })

        val matchingAfter = repository.findMatchingUninstalledPacks(
            context = context,
            query = "algorithm",
            direction = LanguageDirection.EN_TO_TL,
            installedPackIds = setOf("kwf_starter_core_v1", "kwf_tech_science_medicine_v1")
        )
        assertTrue(matchingAfter.none { it.packId == "kwf_tech_science_medicine_v1" })
    }

    @Test
    fun `importer rejects semantic headword language duplicates even with a different id`() = runTest {
        repository.ensureInitialized()

        val entriesJson = """
            [
              {
                "id": "custom_dup_right_id",
                "headword": "right",
                "language": "en",
                "target_language": "tl",
                "part_of_speech": "Adjective",
                "senses": [{"sense_number": 1, "definition": "Dup", "primary_translation": "Tama"}]
              },
              {
                "id": "custom_new_serenity",
                "headword": "serenity",
                "language": "en",
                "target_language": "tl",
                "part_of_speech": "Noun",
                "senses": [{"sense_number": 1, "definition": "Calm peacefulness.", "primary_translation": "Kapanatagan ng loob"}]
              }
            ]
        """.trimIndent()
        val digest = DictionaryPackImporter.sha256Hex(JSONArray(entriesJson).toString())
        val packJson = """
            {
              "pack_id": "semantic_dedupe_pack_v1",
              "name": "Semantic Dedupe Pack",
              "version": "1.0.0",
              "language_direction": "EN -> TL",
              "source_attribution": "Curated Test Reference",
              "license_info": "CC0",
              "checksum_sha256": "$digest",
              "entries": $entriesJson
            }
        """.trimIndent()

        val res = repository.importPackFromJson(packJson).getOrThrow()
        assertEquals(1, res.importedCount)
        assertEquals(1, res.skippedDuplicates)
        assertTrue(repository.searchOfflineOnce("serenity", LanguageDirection.EN_TO_TL).isNotEmpty())
    }

    @Test
    fun `migration from database version 1 to 2 preserves user favorites, history, and progress`() = runTest {
        val dbName = "migration_1_to_2_test.db"
        context.deleteDatabase(dbName)

        // Build a v1 SQLite database directly without v2 columns (relatedWords, searchableForms, contextUsage)
        val callback = object : SupportSQLiteOpenHelper.Callback(1) {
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
                        isDailyVocab INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_dictionary_entries_normalizedHeadword ON dictionary_entries(normalizedHeadword)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_dictionary_entries_language_targetLanguage ON dictionary_entries(language, targetLanguage)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_dictionary_entries_packId ON dictionary_entries(packId)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS word_definitions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        entryId TEXT NOT NULL,
                        senseNumber INTEGER NOT NULL,
                        partOfSpeech TEXT NOT NULL,
                        definitionText TEXT NOT NULL,
                        primaryTranslation TEXT NOT NULL,
                        registerLabel TEXT NOT NULL,
                        FOREIGN KEY(entryId) REFERENCES dictionary_entries(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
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

                // Seed v1 rows (starter pack v1.0.0 + user favorite + history + progress)
                db.execSQL("INSERT INTO downloaded_dictionary_packs VALUES ('kwf_starter_core_v1', 'Starter Core', '1.0.0', 'EN <-> TL', 'KWF', 'Curated', 1, 'abc', 1000, 1)")
                db.execSQL("INSERT INTO dictionary_entries VALUES ('en_right', 'right', 'right', 'en', 'tl', 'Adjective', 'Standard', '', '', 'KWF', 'kwf_starter_core_v1', 0, 1)")
                db.execSQL("INSERT INTO favorite_words VALUES ('en_right', 'right', 'Tama', 'en', 'Academic', 12345)")
                db.execSQL("INSERT INTO search_history (query, entryId, direction, searchedAt) VALUES ('right', 'en_right', 'EN_TO_TL', 12345)")
                db.execSQL("INSERT INTO vocabulary_progress VALUES ('en_right', 3, 5, 1, 0, 12345)")
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }

        val v1Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build()
        )
        v1Helper.writableDatabase.close()
        v1Helper.close()

        // Open with Room v3 + MIGRATION_1_2, MIGRATION_2_3
        val migratedDb = Room.databaseBuilder(context, LinguaDatabase::class.java, dbName)
            .addMigrations(LinguaDatabase.MIGRATION_1_2, LinguaDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        val migratedRepo = DictionaryRepository(migratedDb.dictionaryDao())
        migratedRepo.ensureInitialized()

        // Confirm user records survived v1 -> v2 migration + starter core refresh
        val favs = migratedRepo.getFavoritesOnce()
        assertEquals(1, favs.size)
        assertEquals("Academic", favs.first().folderTag)

        val hist = migratedRepo.observeSearchHistory().first()
        assertEquals(1, hist.size)
        assertEquals("right", hist.first().query)

        val vocab = migratedRepo.getAllVocabularyProgressOnce().first { it.entryId == "en_right" }
        assertEquals(3, vocab.masteryLevel)

        // Confirm v2 columns & starter 1.1.0 upgrade landed
        val upgradedBat = migratedRepo.searchOfflineOnce("bat", LanguageDirection.EN_TO_TL)
            .first { it.entry.headword == "bat" }
        assertEquals(3, upgradedBat.definitions.size)
        assertNotNull(upgradedBat.entry.relatedWords)

        migratedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `translation validator strips fabricated citations while keeping legitimate linguistics sources`() {
        val sampleJson = """
            {
              "original_text": "Break a leg!",
              "detected_language": "English",
              "target_language": "Filipino/Tagalog",
              "translated_text": "Galingan mo!",
              "literal_translation": "Mabalian ng binti (hindi angkop sa konteksto)",
              "explanation_of_meaning": "Idiomatic expression wishing someone success before a performance.",
              "important_vocabulary": [
                {"term": "break a leg", "equivalent": "galingan mo", "note": "Theatrical idiom for good luck"}
              ],
              "alternative_translations": ["Pagbutihin mo!"],
              "grammar_notes": ["Imperative idiomatic wish rather than physical injury."],
              "ambiguity_warning": "",
              "confidence_level": "High",
              "reference_sources": [
                "KWF Ortograpiyang Pambansa",
                "Synthetic made-up source example.com",
                "Unverified Blog"
              ],
              "verification_checks": {
                "language_identification": "English idiom",
                "context_analysis": "Performance encouragement",
                "meaning_preservation": "Communicative meaning preserved",
                "grammar_validation": "Natural imperative Filipino",
                "naturalness_assessment": "Idiomatic",
                "consistency_validation": "Verified"
              }
            }
        """.trimIndent()

        val parsed = TranslationAccuracyEngine.parseAndValidate(sampleJson, "Break a leg!").getOrThrow()
        assertEquals("Galingan mo!", parsed.translatedText)
        assertEquals(listOf("KWF Ortograpiyang Pambansa"), parsed.referenceSources)
        assertFalse(parsed.referenceSources.any { "synthetic" in it.lowercase() || "unverified" in it.lowercase() })
    }

    @Test
    fun `expanded Filipino and English grammar rules detect key errors and preserve KWF exceptions`() {
        val kongError = GrammarRuleEngine.runOfflineRulePrecheck("Kong hindi ka abala, mag-usap tayo.", GrammarLanguage.FILIPINO)
        assertFalse(kongError.isGrammaticallyCorrect)
        assertEquals("Kung hindi ka abala, mag-usap tayo.", kongError.correctedSentence)

        val mayError = GrammarRuleEngine.runOfflineRulePrecheck("Mayroon trabaho siya ngayon.", GrammarLanguage.FILIPINO)
        assertFalse(mayError.isGrammaticallyCorrect)
        assertEquals("May trabaho siya ngayon.", mayError.correctedSentence)

        val repeatVerbError = GrammarRuleEngine.runOfflineRulePrecheck("Takbo ng takbo ang bata.", GrammarLanguage.FILIPINO)
        assertFalse(repeatVerbError.isGrammaticallyCorrect)
        assertEquals("Takbo nang takbo ang bata.", repeatVerbError.correctedSentence)

        val hyphenError = GrammarRuleEngine.runOfflineRulePrecheck("Gusto niyang magaral ng agham.", GrammarLanguage.FILIPINO)
        assertFalse(hyphenError.isGrammaticallyCorrect)
        assertEquals("Gusto niyang mag-aral ng agham.", hyphenError.correctedSentence)

        val kwfRException = GrammarRuleEngine.runOfflineRulePrecheck("Maaari din tayong maglakad.", GrammarLanguage.FILIPINO)
        assertTrue(kwfRException.isGrammaticallyCorrect)
        assertTrue(kwfRException.findings.isEmpty())

        val enDontError = GrammarRuleEngine.runOfflineRulePrecheck("He don't like cold weather.", GrammarLanguage.ENGLISH)
        assertFalse(enDontError.isGrammaticallyCorrect)
        assertEquals("He doesn't like cold weather.", enDontError.correctedSentence)
    }

    @Test
    fun `translation evaluator catches literal idiom calques and passes natural translations`() {
        val good = TranslationQualityEvaluator.evaluateTranslation(
            sourceText = "Break a leg tonight!",
            candidateTranslation = "Galingan mo mamayang gabi!",
            acceptedReferences = listOf("Galingan mo mamayang gabi!"),
            targetLanguageCode = "tl"
        )
        assertTrue(good.meaningPreserved)
        assertTrue(good.grammarPassed)
        assertTrue(good.orthographyPassed)
        assertFalse(good.idiomCalqueDetected)

        val calque = TranslationQualityEvaluator.evaluateTranslation(
            sourceText = "Break a leg!",
            candidateTranslation = "Mabalian ng binti!",
            acceptedReferences = listOf("Galingan mo!"),
            targetLanguageCode = "tl"
        )
        assertTrue(calque.idiomCalqueDetected)
        assertFalse(calque.meaningPreserved)
    }
}
