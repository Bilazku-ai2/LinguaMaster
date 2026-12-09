package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.LinguaDatabase
import com.example.data.preferences.LanguageDirection
import com.example.data.repository.DictionaryRepository
import com.example.domain.grammar.GrammarLanguage
import com.example.domain.grammar.GrammarRuleEngine
import com.example.domain.translation.TranslationQualityEvaluator
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LinguaTranslationBenchmarkTest {

    private lateinit var context: Context
    private lateinit var database: LinguaDatabase
    private lateinit var repository: DictionaryRepository

    @Before
    fun setUp() = runTest {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, LinguaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = DictionaryRepository(database.dictionaryDao())
        repository.ensureInitialized()
        repository.listAvailableAssetPacks(context).forEach { pack ->
            repository.importBundledPack(context, pack.assetFileName).getOrThrow()
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `benchmark en to tl has at least 200 verified cases passing evaluator and catching idiom calques`() {
        val raw = context.assets.open("benchmarks/benchmark_en_to_tl.json").bufferedReader().use { it.readText() }
        val cases = JSONObject(raw).getJSONArray("cases")
        assertTrue("Expected >= 200 EN->TL cases, got ${cases.length()}", cases.length() >= 200)

        val failures = mutableListOf<String>()
        var calqueTrapsTested = 0

        for (i in 0 until cases.length()) {
            val obj = cases.getJSONObject(i)
            val id = obj.getString("id")
            val source = obj.getString("source")
            val ref = obj.getString("reference_translation")
            val acceptedArr = obj.getJSONArray("accepted_translations")
            val allRefs = buildList {
                add(ref)
                for (j in 0 until acceptedArr.length()) add(acceptedArr.getString(j))
            }

            allRefs.forEach { candidate ->
                val report = TranslationQualityEvaluator.evaluateTranslation(
                    sourceText = source,
                    candidateTranslation = candidate,
                    acceptedReferences = allRefs,
                    targetLanguageCode = "tl",
                    checkKwfOrthography = true
                )
                if (!report.meaningPreserved || !report.grammarPassed || !report.orthographyPassed || report.idiomCalqueDetected) {
                    failures.add("$id ($candidate) -> ${report.issues.joinToString("; ")}")
                }
            }

            val literalTrap = obj.optString("literal_trap", "").trim()
            if (literalTrap.isNotEmpty()) {
                calqueTrapsTested++
                val trapReport = TranslationQualityEvaluator.evaluateTranslation(
                    sourceText = source,
                    candidateTranslation = literalTrap,
                    acceptedReferences = allRefs,
                    targetLanguageCode = "tl",
                    checkKwfOrthography = true
                )
                if (trapReport.meaningPreserved) {
                    failures.add("$id literal trap '$literalTrap' unexpectedly passed meaningPreserved")
                }
            }
        }

        assertTrue("Expected idiom literal calque traps in EN->TL benchmark", calqueTrapsTested >= 4)
        assertTrue("EN->TL benchmark failures:\n${failures.joinToString("\n")}", failures.isEmpty())
    }

    @Test
    fun `benchmark tl to en has at least 200 verified cases passing meaning and grammar validation`() {
        val raw = context.assets.open("benchmarks/benchmark_tl_to_en.json").bufferedReader().use { it.readText() }
        val cases = JSONObject(raw).getJSONArray("cases")
        assertTrue("Expected >= 200 TL->EN cases, got ${cases.length()}", cases.length() >= 200)

        val failures = mutableListOf<String>()

        for (i in 0 until cases.length()) {
            val obj = cases.getJSONObject(i)
            val id = obj.getString("id")
            val source = obj.getString("source")
            val ref = obj.getString("reference_translation")
            val acceptedArr = obj.getJSONArray("accepted_translations")
            val allRefs = buildList {
                add(ref)
                for (j in 0 until acceptedArr.length()) add(acceptedArr.getString(j))
            }

            allRefs.forEach { candidate ->
                val report = TranslationQualityEvaluator.evaluateTranslation(
                    sourceText = source,
                    candidateTranslation = candidate,
                    acceptedReferences = allRefs,
                    targetLanguageCode = "en",
                    checkKwfOrthography = false
                )
                if (!report.meaningPreserved || !report.grammarPassed) {
                    failures.add("$id ($candidate) -> ${report.issues.joinToString("; ")}")
                }
            }
        }

        assertTrue("TL->EN benchmark failures:\n${failures.joinToString("\n")}", failures.isEmpty())
    }

    @Test
    fun `benchmark contextual polysemy has at least 100 cases resolving distinct senses accurately offline`() = runTest {
        val raw = context.assets.open("benchmarks/benchmark_contextual_polysemy.json").bufferedReader().use { it.readText() }
        val cases = JSONObject(raw).getJSONArray("cases")
        assertTrue("Expected >= 100 polysemy cases, got ${cases.length()}", cases.length() >= 100)

        val failures = mutableListOf<String>()
        for (i in 0 until cases.length()) {
            val obj = cases.getJSONObject(i)
            val id = obj.getString("id")
            val hw = obj.getString("headword")
            val lang = obj.getString("language")
            val expectedSenseNum = obj.getInt("expected_sense_number")
            val expectedTrans = obj.getString("expected_primary_translation")
            val wrongArr = obj.getJSONArray("wrong_sense_translations")

            val dir = if (lang.equals("en", ignoreCase = true)) {
                LanguageDirection.EN_TO_TL
            } else {
                LanguageDirection.TL_TO_EN
            }

            val hits = repository.searchOfflineOnce(hw, dir)
            val exact = hits.firstOrNull { it.entry.headword.equals(hw, ignoreCase = true) }
            if (exact == null) {
                failures.add("$id: missing headword '$hw' ($lang)")
                continue
            }

            val targetSense = exact.definitions.firstOrNull { it.senseNumber == expectedSenseNum }
            if (targetSense == null) {
                failures.add("$id: '$hw' missing sense #$expectedSenseNum")
                continue
            }

            if (targetSense.primaryTranslation != expectedTrans) {
                failures.add("$id: '$hw' sense #$expectedSenseNum got '${targetSense.primaryTranslation}', expected '$expectedTrans'")
            }

            for (j in 0 until wrongArr.length()) {
                val wrong = wrongArr.getString(j)
                if (targetSense.primaryTranslation.equals(wrong, ignoreCase = true)) {
                    failures.add("$id: '$hw' sense #$expectedSenseNum collided with wrong sense '$wrong'")
                }
            }
        }

        assertTrue("Polysemy benchmark failures:\n${failures.joinToString("\n")}", failures.isEmpty())
    }

    @Test
    fun `benchmark filipino grammar and bilingual morphology has at least 100 passing cases and fast indexed lookup`() = runTest {
        val raw = context.assets.open("benchmarks/benchmark_filipino_grammar_morphology.json").bufferedReader().use { it.readText() }
        val root = JSONObject(raw)
        val grammarCases = root.getJSONArray("grammar_cases")
        val morphologyCases = root.getJSONArray("morphology_cases")
        val combinedCount = grammarCases.length() + morphologyCases.length()
        assertTrue("Expected >= 100 grammar & morphology cases, got $combinedCount", combinedCount >= 100)

        val failures = mutableListOf<String>()

        for (i in 0 until grammarCases.length()) {
            val obj = grammarCases.getJSONObject(i)
            val id = obj.getString("id")
            val lang = if (obj.getString("language").equals("en", ignoreCase = true)) {
                GrammarLanguage.ENGLISH
            } else {
                GrammarLanguage.FILIPINO
            }
            val expectCorrect = obj.getBoolean("expect_is_grammatically_correct")
            val input = obj.getString("input_sentence")
            val expectedCorrected = obj.getString("expected_corrected_sentence")

            val result = GrammarRuleEngine.runOfflineRulePrecheck(input, lang)
            if (result.isGrammaticallyCorrect != expectCorrect) {
                failures.add("$id correctness mismatch on '$input': got ${result.isGrammaticallyCorrect}, expected $expectCorrect (findings=${result.findings.map { it.category }})")
            }
            if (!result.correctedSentence.equals(expectedCorrected, ignoreCase = false)) {
                failures.add("$id correction mismatch on '$input': got '${result.correctedSentence}', expected '$expectedCorrected'")
            }
        }

        val startNs = System.nanoTime()
        for (i in 0 until morphologyCases.length()) {
            val obj = morphologyCases.getJSONObject(i)
            val id = obj.getString("id")
            val dir = LanguageDirection.valueOf(obj.getString("direction"))
            val query = obj.getString("inflected_query")
            val expectedHw = obj.getString("expected_headword")

            val hits = repository.searchOfflineOnce(query, dir)
            if (hits.none { it.entry.headword.equals(expectedHw, ignoreCase = true) }) {
                failures.add("$id morphology '$query' ($dir) failed to resolve headword '$expectedHw'; hits=${hits.map { it.entry.headword }}")
            }
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
        val avgMs = elapsedMs / morphologyCases.length().coerceAtLeast(1)

        assertTrue("Grammar & Morphology benchmark failures:\n${failures.joinToString("\n")}", failures.isEmpty())
        assertTrue("Expected fast indexed offline lookup (< 100ms avg), got ${"%.2f".format(avgMs)}ms", avgMs < 100.0)
        assertFalse(false)
    }
}
