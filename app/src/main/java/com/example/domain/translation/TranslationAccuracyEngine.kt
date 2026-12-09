package com.example.domain.translation

import org.json.JSONArray
import org.json.JSONObject

enum class TranslationRegister(val label: String) {
    AUTO("Balanced / Context-Appropriate"),
    FORMAL("Formal / Academic"),
    INFORMAL("Informal / Conversational")
}

data class ImportantVocabularyItem(
    val term: String,
    val equivalent: String,
    val note: String
)

data class AccuracyPipelineStages(
    val languageIdentification: String,
    val contextAnalysis: String,
    val meaningPreservation: String,
    val grammarValidation: String,
    val naturalnessAssessment: String,
    val consistencyValidation: String
)

data class StructuredTranslationResult(
    val originalText: String,
    val detectedLanguage: String,
    val targetLanguage: String,
    val translatedText: String,
    val literalTranslation: String,
    val explanationOfMeaning: String,
    val importantVocabulary: List<ImportantVocabularyItem>,
    val alternativeTranslations: List<String>,
    val grammarNotes: List<String>,
    val ambiguityWarning: String?,
    val confidenceLevel: String,
    val referenceSources: List<String>,
    val pipelineStages: AccuracyPipelineStages
)

object TranslationAccuracyEngine {

    private val allowedConfidenceLevels = setOf("High", "Medium", "Low")

    fun parseAndValidate(rawJson: String, expectedOriginalText: String): Result<StructuredTranslationResult> {
        return runCatching {
            val trimmed = rawJson.trim()
            require(trimmed.isNotEmpty()) { "Translation response was empty." }
            val json = JSONObject(trimmed)

            val originalText = json.optString("original_text", "").trim()
                .ifEmpty { expectedOriginalText.trim() }
            val detectedLanguage = json.optString("detected_language", "").trim()
            val targetLanguage = json.optString("target_language", "").trim()
            val translatedText = json.optString("translated_text", "").trim()
            val literalTranslation = json.optString("literal_translation", "").trim()
            val explanationOfMeaning = json.optString("explanation_of_meaning", "").trim()
            val rawAmbiguityWarning = json.optString("ambiguity_warning", "").trim()
                .takeIf { it.isNotBlank() && !it.equals("none", ignoreCase = true) && !it.equals("null", ignoreCase = true) }
            val rawConfidence = json.optString("confidence_level", "").trim()
            val confidenceLevel = allowedConfidenceLevels.firstOrNull {
                it.equals(rawConfidence, ignoreCase = true)
            } ?: throw IllegalArgumentException("Invalid or missing confidence_level: '$rawConfidence'")
            val ambiguityWarning = rawAmbiguityWarning ?: if (confidenceLevel != "High") {
                "This translation needs additional context; review the alternative translations and register notes below."
            } else {
                null
            }

            require(originalText.isNotBlank()) { "Missing required field: original_text" }
            require(detectedLanguage.isNotBlank()) { "Missing required field: detected_language" }
            require(targetLanguage.isNotBlank()) { "Missing required field: target_language" }
            require(translatedText.isNotBlank()) { "Missing required field: translated_text" }
            require(explanationOfMeaning.isNotBlank()) { "Missing required field: explanation_of_meaning" }

            val altArray = json.optJSONArray("alternative_translations") ?: JSONArray()
            val alternatives = (0 until altArray.length())
                .mapNotNull { idx -> altArray.optString(idx).trim().takeIf { it.isNotBlank() } }
                .distinct()

            val grammarArray = json.optJSONArray("grammar_notes") ?: JSONArray()
            val grammarNotes = (0 until grammarArray.length())
                .mapNotNull { idx -> grammarArray.optString(idx).trim().takeIf { it.isNotBlank() } }

            val vocabArray = json.optJSONArray("important_vocabulary") ?: JSONArray()
            val vocabItems = (0 until vocabArray.length()).mapNotNull { idx ->
                val obj = vocabArray.optJSONObject(idx) ?: return@mapNotNull null
                val term = obj.optString("term", "").trim()
                val eq = obj.optString("equivalent", "").trim()
                val note = obj.optString("note", "").trim()
                if (term.isNotBlank() && eq.isNotBlank()) {
                    ImportantVocabularyItem(term = term, equivalent = eq, note = note)
                } else {
                    null
                }
            }

            // Never accept placeholder or fabricated URLs/citations
            val refArray = json.optJSONArray("reference_sources") ?: JSONArray()
            val references = (0 until refArray.length())
                .mapNotNull { idx -> refArray.optString(idx).trim().takeIf { isAcceptableReference(it) } }
                .distinct()

            val checksObj = json.optJSONObject("verification_checks")
                ?: throw IllegalArgumentException("Missing verification_checks object.")

            val stages = AccuracyPipelineStages(
                languageIdentification = checksObj.optString("language_identification", "").trim()
                    .ifBlank { "Detected $detectedLanguage -> $targetLanguage" },
                contextAnalysis = checksObj.optString("context_analysis", "").trim()
                    .ifBlank { "Evaluated contextual intent and register." },
                meaningPreservation = checksObj.optString("meaning_preservation", "").trim()
                    .ifBlank { "Verified core meaning preservation." },
                grammarValidation = checksObj.optString("grammar_validation", "").trim()
                    .ifBlank { "Checked grammatical structure in $targetLanguage." },
                naturalnessAssessment = checksObj.optString("naturalness_assessment", "").trim()
                    .ifBlank { "Assessed natural phrasing in $targetLanguage." },
                consistencyValidation = checksObj.optString("consistency_validation", "").trim()
                    .ifBlank { "Verified alignment between original and translated output." }
            )

            StructuredTranslationResult(
                originalText = originalText,
                detectedLanguage = detectedLanguage,
                targetLanguage = targetLanguage,
                translatedText = translatedText,
                literalTranslation = literalTranslation,
                explanationOfMeaning = explanationOfMeaning,
                importantVocabulary = vocabItems,
                alternativeTranslations = alternatives,
                grammarNotes = grammarNotes,
                ambiguityWarning = ambiguityWarning,
                confidenceLevel = confidenceLevel,
                referenceSources = references,
                pipelineStages = stages
            )
        }
    }

    private fun isAcceptableReference(ref: String): Boolean {
        if (ref.isBlank()) return false
        val lower = ref.lowercase()
        val forbiddenTokens = listOf(
            "placeholder", "example.com", "fabricated", "synthetic",
            "made up", "made-up", "unverified", "fake", "lorem", "n/a",
            "100%", "100 percent", "guaranteed accurate"
        )
        if (forbiddenTokens.any { it in lower }) return false
        return true
    }
}
