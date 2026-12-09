package com.example

import com.example.data.database.DictionaryPackImporter
import com.example.domain.grammar.GrammarLanguage
import com.example.domain.grammar.GrammarRuleEngine
import com.example.domain.grammar.IssueSeverity
import com.example.domain.translation.TranslationAccuracyEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LinguaEngineUnitTest {

    @Test
    fun `translation engine parses valid 6-stage JSON and filters fabricated sources`() {
        val sampleJson = """
            {
              "original_text": "Break a leg!",
              "detected_language": "English",
              "target_language": "Filipino/Tagalog",
              "translated_text": "Galingan mo!",
              "literal_translation": "Balihin ang isang binti!",
              "explanation_of_meaning": "An English theater idiom wishing someone good luck.",
              "important_vocabulary": [
                {"term": "Break a leg", "equivalent": "Galingan mo / Suwertihin ka", "note": "Idiomatic expression"}
              ],
              "alternative_translations": ["Good luck sa iyo!", "Pagbutihin mo!"],
              "grammar_notes": ["Uses natural Tagalog imperative particle 'mo'."],
              "ambiguity_warning": "Literal translation would sound alarming in Filipino.",
              "confidence_level": "High",
              "reference_sources": [
                "Komisyon sa Wikang Filipino (KWF) Standard Usage",
                "https://example.com/fake-citation"
              ],
              "verification_checks": {
                "language_identification": "English idiom to natural Filipino.",
                "context_analysis": "Encouraging tone before performance.",
                "meaning_preservation": "Preserves supportive intent rather than literal words.",
                "grammar_validation": "Valid Tagalog actor-focus imperative.",
                "naturalness_assessment": "Natural everyday Filipino encouragement.",
                "consistency_validation": "Output aligns with idiomatic intent."
              }
            }
        """.trimIndent()

        val result = TranslationAccuracyEngine.parseAndValidate(sampleJson, "Break a leg!")
        assertTrue(result.isSuccess)
        val parsed = result.getOrThrow()
        assertEquals("Galingan mo!", parsed.translatedText)
        assertEquals("High", parsed.confidenceLevel)
        assertNotNull(parsed.ambiguityWarning)
        assertEquals(1, parsed.referenceSources.size)
        assertEquals("Komisyon sa Wikang Filipino (KWF) Standard Usage", parsed.referenceSources.first())
    }

    @Test
    fun `translation engine rejects empty or invalid confidence responses`() {
        assertTrue(TranslationAccuracyEngine.parseAndValidate("", "Hello").isFailure)

        val badConfidenceJson = """
            {
              "original_text": "Hello",
              "detected_language": "English",
              "target_language": "Filipino/Tagalog",
              "translated_text": "Kumusta",
              "literal_translation": "Kumusta",
              "explanation_of_meaning": "Greeting.",
              "confidence_level": "100% Certain",
              "verification_checks": {}
            }
        """.trimIndent()
        assertTrue(TranslationAccuracyEngine.parseAndValidate(badConfidenceJson, "Hello").isFailure)
    }

    @Test
    fun `english offline grammar rule engine catches SVA, articles, and missing punctuation`() {
        val res = GrammarRuleEngine.runOfflineRulePrecheck(
            "She go to school with a umbrella",
            GrammarLanguage.ENGLISH
        )
        assertFalse(res.isGrammaticallyCorrect)
        assertEquals("She goes to school with an umbrella.", res.correctedSentence)
        assertTrue(res.findings.any { it.category == "Subject-Verb Agreement" })
        assertTrue(res.findings.any { it.category == "Articles" })
        assertTrue(res.findings.any { it.category == "Punctuation" })
    }

    @Test
    fun `english offline grammar rule engine passes clean sentence`() {
        val res = GrammarRuleEngine.runOfflineRulePrecheck(
            "The committee submitted its final report.",
            GrammarLanguage.ENGLISH
        )
        assertTrue(res.isGrammaticallyCorrect)
        assertTrue(res.findings.isEmpty())
        assertNull(res.findings.firstOrNull())
    }

    @Test
    fun `filipino offline grammar engine detects ng vs nang and stylistic kamusta`() {
        val res = GrammarRuleEngine.runOfflineRulePrecheck(
            "Tumakbo siya ng mabilis sa parke.",
            GrammarLanguage.FILIPINO
        )
        assertFalse(res.isGrammaticallyCorrect)
        assertEquals("Tumakbo siya nang mabilis sa parke.", res.correctedSentence)
        assertTrue(res.findings.any { it.severity == IssueSeverity.GRAMMAR_ERROR })

        val colloquial = GrammarRuleEngine.runOfflineRulePrecheck(
            "Kamusta ka na?",
            GrammarLanguage.FILIPINO
        )
        // 'Kamusta' is stylistic improvement rather than hard ungrammatical error
        assertTrue(colloquial.isGrammaticallyCorrect)
        assertTrue(colloquial.findings.any { it.severity == IssueSeverity.STYLISTIC_IMPROVEMENT })
    }

    @Test
    fun `ai grammar parser distinguishes regional usage from grammar errors`() {
        val rawJson = """
            {
              "original_sentence": "Tara kain tayo sa kanto!",
              "corrected_sentence": "Tara, kumain tayo sa kanto!",
              "is_grammatically_correct": true,
              "register_label": "Conversational / Everyday Filipino",
              "findings": [
                {
                  "category": "Colloquial / Elliptical Usage",
                  "severity": "regional_or_colloquial",
                  "problematic_segment": "Tara kain",
                  "explanation": "Widely accepted conversational Tagalog invitation.",
                  "suggestion": "Tara, kumain (for formal contexts)"
                }
              ],
              "suggested_improvement": "Use 'kumain' in formal writing.",
              "other_language_translation": "Let's eat at the street corner!",
              "reference_sources": ["KWF Ortograpiyang Pambansa"]
            }
        """.trimIndent()

        val parsed = GrammarRuleEngine.parseAiGrammarJson(
            rawJson,
            GrammarLanguage.FILIPINO,
            "Tara kain tayo sa kanto!"
        ).getOrThrow()

        assertTrue(parsed.isGrammaticallyCorrect)
        assertEquals(IssueSeverity.REGIONAL_OR_COLLOQUIAL, parsed.findings.first().severity)
        assertEquals("Let's eat at the street corner!", parsed.translationToOtherLanguage)
    }

    @Test
    fun `semantic version comparison and normalization behave accurately`() {
        assertTrue(DictionaryPackImporter.compareSemanticVersions("1.2.0", "1.1.9") > 0)
        assertEquals(0, DictionaryPackImporter.compareSemanticVersions("1.0.0", "1.0"))
        assertEquals("paalam", DictionaryPackImporter.normalizeSearchTerm("  Paálam  "))
    }

    @Test
    fun `firestore error serializer omits user email and tenant PII`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        if (com.google.firebase.FirebaseApp.getApps(context).isEmpty()) {
            com.google.firebase.FirebaseApp.initializeApp(context)
        }
        val payload = com.example.data.repository.handleFirestoreError(
            exception = IllegalStateException("PERMISSION_DENIED"),
            operationType = com.example.data.repository.OperationType.WRITE,
            path = "users/test_uid/favorites/en_right"
        )
        val obj = org.json.JSONObject(payload)
        assertEquals("write", obj.getString("operationType"))
        assertEquals("users/test_uid/favorites/en_right", obj.getString("path"))
        val authInfo = obj.getJSONObject("authInfo")
        assertFalse("Error payload must not contain email PII", authInfo.has("email"))
        assertFalse("Error payload must not contain tenantId", authInfo.has("tenantId"))
    }
}
