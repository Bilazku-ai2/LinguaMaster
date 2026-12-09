package com.example

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.DictionaryPackImporter
import com.example.data.database.LinguaDatabase
import com.example.data.preferences.LanguageDirection
import com.example.data.repository.DictionaryRepository
import com.example.domain.ai.AiServiceResult
import com.example.domain.ai.LinguaAiService
import com.example.domain.grammar.GrammarLanguage
import com.example.domain.translation.TranslationRegister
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
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LinguaDatabaseRobolectricTest {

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
    fun `starter seed provides separate senses for polysemous english and tagalog words`() = runTest {
        repository.ensureInitialized()

        // English polysemous word: right
        val rightResults = repository.searchOfflineOnce("right", LanguageDirection.EN_TO_TL)
        val rightEntry = rightResults.firstOrNull { it.entry.headword.equals("right", ignoreCase = true) }
        assertNotNull(rightEntry)
        val rightDefs = rightEntry!!.definitions.sortedBy { it.senseNumber }
        assertEquals(3, rightDefs.size)
        assertEquals("Tama", rightDefs[0].primaryTranslation)
        assertEquals("Kanan", rightDefs[1].primaryTranslation)
        assertEquals("Karapatan", rightDefs[2].primaryTranslation)
        assertTrue(rightEntry.pronunciations.first().isIpaVerified)

        // English polysemous words: light, bat, bank
        val lightEntry = repository.searchOfflineOnce("light", LanguageDirection.EN_TO_TL)
            .first { it.entry.headword == "light" }
        assertEquals(listOf("Liwanag", "Magaan", "Mapusyaw"), lightEntry.definitions.sortedBy { it.senseNumber }.map { it.primaryTranslation })

        val batEntry = repository.searchOfflineOnce("bat", LanguageDirection.EN_TO_TL)
            .first { it.entry.headword == "bat" }
        assertEquals(listOf("Paniki", "Pamalo", "Pumalo"), batEntry.definitions.sortedBy { it.senseNumber }.map { it.primaryTranslation })

        // Tagalog polysemous words: bata, buhay
        val bataEntry = repository.searchOfflineOnce("bata", LanguageDirection.TL_TO_EN)
            .first { it.entry.headword == "bata" }
        assertEquals(3, bataEntry.definitions.size)
        assertEquals(listOf("Child", "Young", "Endurance / suffering"), bataEntry.definitions.sortedBy { it.senseNumber }.map { it.primaryTranslation })

        val buhayEntry = repository.searchOfflineOnce("buhay", LanguageDirection.TL_TO_EN)
            .first { it.entry.headword == "buhay" }
        assertEquals(listOf("Life", "Alive"), buhayEntry.definitions.sortedBy { it.senseNumber }.map { it.primaryTranslation })
    }

    @Test
    fun `every bundled starter and expansion entry has valid definitions and bilingual examples`() = runTest {
        repository.ensureInitialized()
        repository.listAvailableAssetPacks(context).forEach { pack ->
            repository.importBundledPack(context, pack.assetFileName).getOrThrow()
        }

        val all = repository.observeAllEntries().first()
        assertTrue("Expected at least 120 entries across starter + 6 packs", all.size >= 120)

        all.forEach { item ->
            assertTrue("Entry ${item.entry.id} missing definitions", item.definitions.isNotEmpty())
            assertTrue("Entry ${item.entry.id} missing translations", item.translations.isNotEmpty())
            assertTrue("Entry ${item.entry.id} missing examples", item.examples.isNotEmpty())
            item.definitions.forEach { def ->
                assertTrue("Blank definition on ${item.entry.id}", def.definitionText.isNotBlank())
                assertTrue("Blank primaryTranslation on ${item.entry.id}", def.primaryTranslation.isNotBlank())
            }
            item.examples.forEach { ex ->
                assertTrue("Blank source example on ${item.entry.id}", ex.sourceSentence.isNotBlank())
                assertTrue("Blank translated example on ${item.entry.id}", ex.translatedSentence.isNotBlank())
            }
        }
    }

    @Test
    fun `offline spelling suggestions cover prefixes and misspelled queries`() = runTest {
        repository.ensureInitialized()

        val prefixSuggestions = repository.observeSuggestions("ri", LanguageDirection.EN_TO_TL).first()
        assertTrue(prefixSuggestions.any { it.equals("right", ignoreCase = true) })

        val typoEnglish = repository.observeSuggestions("rihgt", LanguageDirection.EN_TO_TL).first()
        assertTrue("Expected fuzzy suggestion 'right' for 'rihgt', got $typoEnglish", typoEnglish.contains("right"))

        val typoTagalog = repository.observeSuggestions("malaskit", LanguageDirection.TL_TO_EN).first()
        assertTrue("Expected fuzzy suggestion 'malasakit' for 'malaskit', got $typoTagalog", typoTagalog.contains("malasakit"))
    }

    @Test
    fun `offline tagalog search finds exact word and never fabricates missing entries`() = runTest {
        repository.ensureInitialized()

        val tagalogMatches = repository.searchOfflineOnce("malasakit", LanguageDirection.TL_TO_EN)
        assertTrue(tagalogMatches.any { it.entry.headword.equals("malasakit", ignoreCase = true) })

        val missingMatches = repository.searchOfflineOnce("xyzzquackword", LanguageDirection.EN_TO_TL)
        assertTrue(missingMatches.isEmpty())

        val blankMatches = repository.searchOfflineOnce("   ", LanguageDirection.EN_TO_TL)
        assertTrue(blankMatches.isEmpty())
    }

    @Test
    fun `favorites, history, and vocabulary mastery progress persist across database reopens`() = runTest {
        val dbName = "persist_audit_test.db"
        context.deleteDatabase(dbName)
        var fileDb = Room.databaseBuilder(context, LinguaDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        var fileRepo = DictionaryRepository(fileDb.dictionaryDao())
        fileRepo.ensureInitialized()

        val entry = fileRepo.searchOfflineOnce("right", LanguageDirection.EN_TO_TL).first()
        assertTrue(fileRepo.toggleFavorite(entry, "Core"))
        fileRepo.updateFavoriteFolder(entry.entry.id, "Academic")
        fileRepo.recordSearch("right", entry.entry.id, LanguageDirection.EN_TO_TL)
        fileRepo.recordSearch("right", entry.entry.id, LanguageDirection.EN_TO_TL)
        fileRepo.recordVocabularyAnswer(entry.entry.id, isCorrect = false)
        fileDb.close()

        // Reopen database and confirm Room persistence survived
        fileDb = Room.databaseBuilder(context, LinguaDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        fileRepo = DictionaryRepository(fileDb.dictionaryDao())

        val persistedFavs = fileRepo.getFavoritesOnce()
        assertEquals(1, persistedFavs.size)
        assertEquals("Academic", persistedFavs.first().folderTag)

        val persistedHistory = fileRepo.observeSearchHistory().first()
        assertEquals(1, persistedHistory.size)
        assertEquals("right", persistedHistory.first().query)

        val persistedVocab = fileRepo.getAllVocabularyProgressOnce().first { it.entryId == entry.entry.id }
        assertTrue(persistedVocab.needsReview)
        assertEquals(1, persistedVocab.incorrectCount)

        fileRepo.recordVocabularyAnswer(entry.entry.id, isCorrect = true)
        assertFalse(fileRepo.getAllVocabularyProgressOnce().first { it.entryId == entry.entry.id }.needsReview)

        fileDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `offline mode blocks online AI calls cleanly without fabricating translations`() = runTest {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val shadowCm = Shadows.shadowOf(cm)
        shadowCm.setActiveNetworkInfo(null)
        // Ensure activeNetwork has no internet capability
        cm.activeNetwork?.let { net ->
            val caps = ShadowNetworkCapabilities.newInstance()
            Shadows.shadowOf(caps).removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            shadowCm.setNetworkCapabilities(net, caps)
        }

        val aiService = LinguaAiService(context)
        assertFalse(aiService.isOnline())

        val transResult = aiService.translateContextual(
            "Good morning",
            LanguageDirection.EN_TO_TL,
            TranslationRegister.AUTO
        )
        assertTrue(transResult is AiServiceResult.Error && transResult.isOffline)

        val grammarResult = aiService.checkGrammar("She go home.", GrammarLanguage.ENGLISH)
        assertTrue(grammarResult is AiServiceResult.Error && grammarResult.isOffline)

        val assistResult = aiService.lookupOnlineWordAssist("serendipity", LanguageDirection.EN_TO_TL)
        assertTrue(assistResult is AiServiceResult.Error && assistResult.isOffline)

        // Input validation on empty / oversized inputs also errors cleanly
        val emptyTrans = aiService.translateContextual("   ", LanguageDirection.EN_TO_TL, TranslationRegister.AUTO)
        assertTrue(emptyTrans is AiServiceResult.Error && !emptyTrans.isOffline)
    }

    @Test
    fun `dictionary pack importer installs bundled assets, rejects bad checksums, and skips duplicates`() = runTest {
        repository.ensureInitialized()

        val available = repository.listAvailableAssetPacks(context)
        assertTrue(available.any { it.assetFileName == "filipino_verb_aspects_v1.json" })
        assertTrue(available.any { it.assetFileName == "everyday_expressions_v1.json" })

        val installRes = repository.importBundledPack(context, "filipino_verb_aspects_v1.json")
        assertTrue(installRes.isSuccess)
        assertTrue(installRes.getOrThrow().importedCount > 0)

        val tamperedPack = """
            {
              "pack_id": "tampered_pack_v1",
              "name": "Tampered Pack",
              "version": "1.0.0",
              "language_direction": "EN -> TL",
              "source_attribution": "Test Source",
              "license_info": "CC0",
              "checksum_sha256": "0000000000000000000000000000000000000000000000000000000000000000",
              "entries": [
                {
                  "id": "custom_test_1",
                  "headword": "serendipity",
                  "language": "en",
                  "target_language": "tl",
                  "part_of_speech": "Noun",
                  "senses": [
                    {
                      "sense_number": 1,
                      "definition": "Finding valuable things by chance.",
                      "primary_translation": "Mapalad na pagkatuklas"
                    }
                  ]
                }
              ]
            }
        """.trimIndent()
        assertTrue(repository.importPackFromJson(tamperedPack).isFailure)

        val entriesJson = """
            [
              {
                "id": "en_right",
                "headword": "right",
                "language": "en",
                "target_language": "tl",
                "part_of_speech": "Noun",
                "senses": [{"sense_number": 1, "definition": "Dup", "primary_translation": "Tama"}]
              },
              {
                "id": "custom_unique_1",
                "headword": "solitude",
                "language": "en",
                "target_language": "tl",
                "part_of_speech": "Noun",
                "senses": [{"sense_number": 1, "definition": "State of being alone peacefully.", "primary_translation": "Pag-iisa"}]
              }
            ]
        """.trimIndent()
        val digest = DictionaryPackImporter.sha256Hex(org.json.JSONArray(entriesJson).toString())
        val validPack = """
            {
              "pack_id": "custom_verified_v1",
              "name": "Verified Custom Pack",
              "version": "1.0.0",
              "language_direction": "EN -> TL",
              "source_attribution": "Curated Community Reference",
              "license_info": "CC BY-SA 4.0",
              "checksum_sha256": "$digest",
              "entries": $entriesJson
            }
        """.trimIndent()
        val customRes = repository.importPackFromJson(validPack).getOrThrow()
        assertEquals(1, customRes.importedCount)
        assertEquals(1, customRes.skippedDuplicates)
        assertTrue(repository.searchOfflineOnce("solitude", LanguageDirection.EN_TO_TL).isNotEmpty())

        // Regression test: failed v1.1.0 update must NOT delete previously installed v1.0.0 pack entries
        val malformedUpdateEntries = """
            [
              {
                "id": "custom_unique_1",
                "headword": "solitude",
                "language": "en",
                "target_language": "tl",
                "part_of_speech": "Noun",
                "senses": []
              }
            ]
        """.trimIndent()
        val updateDigest = DictionaryPackImporter.sha256Hex(org.json.JSONArray(malformedUpdateEntries).toString())
        val malformedUpdatePack = """
            {
              "pack_id": "custom_verified_v1",
              "name": "Verified Custom Pack",
              "version": "1.1.0",
              "language_direction": "EN -> TL",
              "source_attribution": "Curated Community Reference",
              "license_info": "CC BY-SA 4.0",
              "checksum_sha256": "$updateDigest",
              "entries": $malformedUpdateEntries
            }
        """.trimIndent()
        assertTrue(repository.importPackFromJson(malformedUpdatePack).isFailure)
        assertTrue(
            "Existing v1.0.0 entry 'solitude' must survive failed v1.1.0 pack update",
            repository.searchOfflineOnce("solitude", LanguageDirection.EN_TO_TL).isNotEmpty()
        )
        assertEquals(
            "1.0.0",
            database.dictionaryDao().getPackById("custom_verified_v1")?.version
        )
    }

    @Test
    fun `live searchOffline flow matches inflected forms with same recall as searchOfflineOnce`() = runTest {
        repository.ensureInitialized()
        val liveResults = repository.searchOffline("nagmalasakit", LanguageDirection.TL_TO_EN).first()
        assertTrue(
            "Expected live Flow searchOffline to match root 'malasakit' for 'nagmalasakit'",
            liveResults.any { it.entry.headword.equals("malasakit", ignoreCase = true) }
        )
    }
}
