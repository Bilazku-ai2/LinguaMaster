package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.LinguaDatabase
import com.example.data.preferences.LanguageDirection
import com.example.data.repository.DictionaryRepository
import com.example.domain.grammar.GrammarLanguage
import com.example.domain.grammar.GrammarRuleEngine
import com.example.domain.translation.TranslationAccuracyEngine
import com.example.domain.translation.TranslationQualityEvaluator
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
class LinguaAccuracyQualityGateTest {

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
    fun `full curated dictionary corpus passes integrity, IPA honesty, and repaired-entry verification gate`() = runTest {
        val allEntries = repository.observeAllEntries().first()
        assertTrue("Expected at least 455 curated entries, got ${allEntries.size}", allEntries.size >= 455)

        val forbiddenPlaceholders = listOf("placeholder", "lorem", "tbd", "example.com", "synthetic", "fake")
        val failures = mutableListOf<String>()

        for (item in allEntries) {
            val e = item.entry
            if (e.headword.isBlank()) failures.add("${e.id}: blank headword")
            if (e.language !in listOf("en", "tl")) failures.add("${e.id}: invalid language '${e.language}'")
            if (e.partOfSpeech.isBlank()) failures.add("${e.id}: blank partOfSpeech")
            if (e.sourceAttribution.isBlank()) failures.add("${e.id}: blank sourceAttribution")
            if (item.definitions.isEmpty()) failures.add("${e.id}: missing definitions")
            if (item.examples.isEmpty()) failures.add("${e.id}: missing examples")

            item.pronunciations.forEach { pron ->
                if (pron.isIpaVerified && pron.ipa.isNullOrBlank()) {
                    failures.add("${e.id}: isIpaVerified=true but ipa is null/blank")
                }
                if (!pron.isIpaVerified && !pron.ipa.isNullOrBlank()) {
                    failures.add("${e.id}: unverified IPA '${pron.ipa}' must not be marked isIpaVerified=false with text")
                }
            }

            item.definitions.forEach { def ->
                val textBlob = "${def.definitionText} ${def.primaryTranslation}".lowercase()
                if (forbiddenPlaceholders.any { it in textBlob }) {
                    failures.add("${e.id} sense ${def.senseNumber}: contains forbidden placeholder token")
                }
                val hasExample = item.examples.any {
                    it.senseNumber == def.senseNumber &&
                        it.sourceSentence.isNotBlank() &&
                        it.translatedSentence.isNotBlank()
                }
                if (!hasExample) {
                    failures.add("${e.id} sense ${def.senseNumber}: missing bilingual example pair")
                }
            }
        }

        assertTrue("Dictionary corpus gate failures:\n${failures.joinToString("\n")}", failures.isEmpty())

        // Verify repaired pack entries specifically
        val makeEntry = repository.searchOfflineOnce("make", LanguageDirection.EN_TO_TL).first { it.entry.headword == "make" }
        assertEquals("Gumawa / Gawin", makeEntry.definitions.first { it.senseNumber == 1 }.primaryTranslation)

        val comeEntry = repository.searchOfflineOnce("come", LanguageDirection.EN_TO_TL).first { it.entry.headword == "come" }
        assertTrue(comeEntry.entry.inflections.contains("come"))

        val courtEntry = repository.searchOfflineOnce("court", LanguageDirection.EN_TO_TL).first { it.entry.headword == "court" }
        assertEquals("Palaruan / Korte (pang-isports)", courtEntry.definitions.first { it.senseNumber == 2 }.primaryTranslation)

        val billEntry = repository.searchOfflineOnce("bill", LanguageDirection.EN_TO_TL).first { it.entry.headword == "bill" }
        assertEquals(4, billEntry.definitions.size)
        assertEquals("Papel na pera", billEntry.definitions.first { it.senseNumber == 3 }.primaryTranslation)
        assertEquals("Tuka", billEntry.definitions.first { it.senseNumber == 4 }.primaryTranslation)
    }

    @Test
    fun `english grammar suite detects auxiliary tense, participle, articles, uncountables, prepositions, spelling, and duplicates`() {
        val cases = listOf(
            "She didn't went to the store." to "She didn't go to the store.",
            "He has went to Cebu twice." to "He has gone to Cebu twice.",
            "They have wrote the final report." to "They have written the final report.",
            "We waited for a hour." to "We waited for an hour.",
            "He bought an useful guide." to "He bought a useful guide.",
            "She gave me an book." to "She gave me a book.",
            "Let us discuss about the schedule." to "Let us discuss the schedule.",
            "Please return back the borrowed pen." to "Please return the borrowed pen.",
            "Explain me how this works." to "Explain to me how this works.",
            "Listen me carefully." to "Listen to me carefully.",
            "She is married with Carlos." to "She is married to Carlos.",
            "Thank you for the informations." to "Thank you for the information.",
            "The childrens played outside." to "The children played outside.",
            "I recieve your message." to "I receive your message.",
            "Check the the spelling." to "Check the spelling."
        )

        cases.forEach { (bad, expectedFixed) ->
            val res = GrammarRuleEngine.runOfflineRulePrecheck(bad, GrammarLanguage.ENGLISH)
            assertFalse("Expected grammar error on '$bad'", res.isGrammaticallyCorrect)
            assertEquals("Correction mismatch for '$bad'", expectedFixed, res.correctedSentence)
        }

        // Valid English sentences must pass cleanly without false positives
        val validCases = listOf(
            "An honest official respects public trust.",
            "She studies at a university in Quezon City.",
            "They had had enough time before the deadline.",
            "He said that that example was clear."
        )
        validCases.forEach { valid ->
            val res = GrammarRuleEngine.runOfflineRulePrecheck(valid, GrammarLanguage.ENGLISH)
            assertTrue("Unexpected error on valid English '$valid': ${res.findings}", res.isGrammaticallyCorrect)
        }
    }

    @Test
    fun `filipino grammar suite enforces KWF ng-nang, kong-kung, may-mayroon, pang-angkop, pronouns, particles, and hyphenation`() {
        val cases = listOf(
            "Hindi ko alam kong ano ang plano." to "Hindi ko alam kung ano ang plano.",
            "Binasa nang guro ang liham." to "Binasa ng guro ang liham.",
            "Mataas ang bubong nang bahay." to "Mataas ang bubong ng bahay.",
            "Mag-aral ka ng makapasa sa pagsusulit." to "Mag-aral ka nang makapasa sa pagsusulit.",
            "Uminom siya ng gamot ng tatlong beses." to "Uminom siya ng gamot nang tatlong beses.",
            "Ikaw parin ang pinili nila." to "Ikaw pa rin ang pinili nila.",
            "Magpahinga ka nalang muna." to "Magpahinga ka na lang muna.",
            "May akong dalang pasalubong." to "Mayroon akong dalang pasalubong.",
            "Ito ay para kay siya." to "Ito ay para sa kaniya.",
            "Ibinigay niya iyon para sa ako." to "Ibinigay niya iyon para sa akin.",
            "Masarapng ulam ang inihain ni Nanay." to "Masarap na ulam ang inihain ni Nanay.",
            "Mahal namin ang tahananng ito." to "Mahal namin ang tahanang ito.",
            "Nagumpisa na ang paligsahan at naguwi siya ng tropeo." to "Nag-umpisa na ang paligsahan at nag-uwi siya ng tropeo."
        )

        cases.forEach { (bad, expectedFixed) ->
            val res = GrammarRuleEngine.runOfflineRulePrecheck(bad, GrammarLanguage.FILIPINO)
            assertFalse("Expected Filipino grammar error on '$bad'", res.isGrammaticallyCorrect)
            assertEquals("Correction mismatch for '$bad'", expectedFixed, res.correctedSentence)
        }

        val validCases = listOf(
            "Nag-aral nang mabuti ang mga mag-aaral sa aklatan.",
            "Para sa kaniya ang bagong aklat na binili ko.",
            "Maaari din tayong maglakad papunta sa palengke.",
            "Masarap pa rin ang luto ni Lola sa probinsya."
        )
        validCases.forEach { valid ->
            val res = GrammarRuleEngine.runOfflineRulePrecheck(valid, GrammarLanguage.FILIPINO)
            assertTrue("Unexpected error on valid Filipino '$valid': ${res.findings}", res.isGrammaticallyCorrect)
        }
    }

    @Test
    fun `translation evaluator enforces meaning preservation, natural VSO order, and idiom calque rejection`() {
        val idiomTests = listOf(
            Triple(
                "Let us break the ice before the workshop starts.",
                "Magpakilala muna tayo upang gumaan ang usapan bago magsimula ang palihan.",
                "Basagin natin ang yelo bago magsimula ang palihan."
            ),
            Triple(
                "It is raining cats and dogs outside.",
                "Napakalakas ng ulan sa labas.",
                "Umuulan ng mga pusa at aso sa labas."
            ),
            Triple(
                "He got cold feet before the speech.",
                "Bigla siyang kinabahan bago ang talumpati.",
                "Nagkaroon siya ng malamig na paa bago ang talumpati."
            ),
            Triple(
                "You hit the nail on the head.",
                "Tumpak na tumpak ang sinabi mo.",
                "Tamaan ang pako sa ulo."
            )
        )

        idiomTests.forEach { (src, goodTl, badCalqueTl) ->
            val passReport = TranslationQualityEvaluator.evaluateTranslation(
                sourceText = src,
                candidateTranslation = goodTl,
                acceptedReferences = listOf(goodTl),
                targetLanguageCode = "tl"
            )
            assertTrue("Good idiomatic translation failed for '$src': ${passReport.issues}", passReport.meaningPreserved && passReport.grammarPassed)

            val failReport = TranslationQualityEvaluator.evaluateTranslation(
                sourceText = src,
                candidateTranslation = badCalqueTl,
                acceptedReferences = listOf(goodTl),
                targetLanguageCode = "tl"
            )
            assertTrue("Expected calque detection on '$badCalqueTl'", failReport.idiomCalqueDetected)
            assertFalse("Literal calque must not pass meaningPreserved", failReport.meaningPreserved)
        }
    }

    @Test
    fun `ai accuracy engine enforces context-needed warnings on uncertain outputs and rejects 100-percent claims`() {
        val mediumConfidenceMissingWarningJson = """
            {
              "original_text": "We need to see the bill.",
              "detected_language": "English",
              "target_language": "Filipino/Tagalog",
              "translated_text": "Kailangan nating makita ang singil.",
              "literal_translation": "Kailangan nating tingnan ang bill.",
              "explanation_of_meaning": "Could refer to a restaurant check, legislative proposal, or banknote depending on context.",
              "important_vocabulary": [],
              "alternative_translations": [
                "Kailangan nating suriin ang panukalang batas."
              ],
              "grammar_notes": ["Natural Filipino object-focus construction."],
              "ambiguity_warning": "",
              "confidence_level": "Medium",
              "reference_sources": [
                "KWF Ortograpiyang Pambansa",
                "100% guaranteed accurate certified"
              ],
              "verification_checks": {
                "language_identification": "English",
                "context_analysis": "Underspecified polysemous noun 'bill'",
                "meaning_preservation": "Primary restaurant/payment reading selected",
                "grammar_validation": "Valid Tagalog",
                "naturalness_assessment": "Natural",
                "consistency_validation": "Verified"
              }
            }
        """.trimIndent()

        val parsed = TranslationAccuracyEngine.parseAndValidate(
            mediumConfidenceMissingWarningJson,
            "We need to see the bill."
        ).getOrThrow()

        assertEquals("Medium", parsed.confidenceLevel)
        assertNotNull("Uncertain translations must disclose context requirement", parsed.ambiguityWarning)
        assertTrue(parsed.ambiguityWarning!!.contains("context", ignoreCase = true))
        assertEquals(listOf("KWF Ortograpiyang Pambansa"), parsed.referenceSources)
    }
}
