package com.example.domain.translation

import com.example.data.database.MorphologyNormalizer
import com.example.domain.grammar.GrammarLanguage
import com.example.domain.grammar.GrammarRuleEngine
import com.example.domain.grammar.IssueSeverity

data class TranslationEvaluationReport(
    val meaningPreserved: Boolean,
    val grammarPassed: Boolean,
    val orthographyPassed: Boolean,
    val idiomCalqueDetected: Boolean,
    val tokenF1Score: Double,
    val issues: List<String>
)

/**
 * Deterministic quality evaluator used to audit translations against ground-truth references,
 * detect idiom calques, and validate Filipino orthography / English grammar.
 */
object TranslationQualityEvaluator {

    private val knownIdiomCalques = mapOf(
        "break a leg" to listOf("mabalian ng binti", "baliin ang binti", "putulin ang binti"),
        "piece of cake" to listOf("piraso ng keyk", "isang pirasong keyk", "kapirasong keyk"),
        "under the weather" to listOf("sa ilalim ng panahon", "nasa ilalim ng panahon"),
        "once in a blue moon" to listOf("minsan sa asul na buwan", "sa asul na buwan"),
        "spill the beans" to listOf("itapon ang mga beans", "ibuhos ang mga buto"),
        "hit the sack" to listOf("hampasin ang sako", "paluin ang sako"),
        "cost an arm and a leg" to listOf("nagkakahalaga ng braso at binti"),
        "break the ice" to listOf("basagin ang yelo", "basagin natin ang yelo", "basagin mo ang yelo", "sirain ang yelo", "sirain natin ang yelo"),
        "raining cats and dogs" to listOf("umuulan ng mga pusa at aso", "umuulan ng pusa at aso"),
        "hit the nail on the head" to listOf("tamaan ang pako sa ulo", "pukpukin ang pako sa ulo"),
        "cold feet" to listOf("malamig na paa", "malamig na mga paa"),
        "bite the bullet" to listOf("kagatin ang bala"),
        "burn the midnight oil" to listOf("sunugin ang langis ng hatinggabi", "magsunog ng langis")
    )

    fun evaluateTranslation(
        sourceText: String,
        candidateTranslation: String,
        acceptedReferences: List<String>,
        targetLanguageCode: String,
        checkKwfOrthography: Boolean = true
    ): TranslationEvaluationReport {
        val issues = mutableListOf<String>()
        val sourceNorm = MorphologyNormalizer.normalizeTerm(sourceText)
        val candNorm = MorphologyNormalizer.normalizeTerm(candidateTranslation)

        if (candNorm.isBlank()) {
            return TranslationEvaluationReport(
                meaningPreserved = false,
                grammarPassed = false,
                orthographyPassed = false,
                idiomCalqueDetected = false,
                tokenF1Score = 0.0,
                issues = listOf("Translation output is blank.")
            )
        }

        var calqueDetected = false
        for ((idiom, badCalques) in knownIdiomCalques) {
            if (idiom in sourceNorm && badCalques.any { it in candNorm }) {
                calqueDetected = true
                issues.add("Literal idiom calque detected for '$idiom' inside '$candidateTranslation'.")
            }
        }

        val bestF1 = acceptedReferences
            .map { ref -> tokenF1(candidateTranslation, ref) }
            .maxOrNull() ?: 0.0

        val exactOrNormalizedMatch = acceptedReferences.any { ref ->
            normalizeForComparison(ref) == normalizeForComparison(candidateTranslation)
        }
        val meaningPreserved = (exactOrNormalizedMatch || bestF1 >= 0.55) && !calqueDetected
        if (!meaningPreserved && !calqueDetected) {
            issues.add("Candidate translation diverged from accepted reference meaning (best token F1=${"%.2f".format(bestF1)}).")
        }

        val targetLang = if (targetLanguageCode.equals("tl", ignoreCase = true) ||
            targetLanguageCode.contains("filipino", ignoreCase = true) ||
            targetLanguageCode.contains("tagalog", ignoreCase = true)
        ) {
            GrammarLanguage.FILIPINO
        } else {
            GrammarLanguage.ENGLISH
        }

        val grammarCheck = GrammarRuleEngine.runOfflineRulePrecheck(
            sentence = if (candidateTranslation.trim().lastOrNull() in setOf('.', '?', '!')) {
                candidateTranslation.trim()
            } else {
                "${candidateTranslation.trim()}."
            },
            language = targetLang
        )

        val grammarErrors = grammarCheck.findings.filter { it.severity == IssueSeverity.GRAMMAR_ERROR }
        val grammarPassed = grammarErrors.isEmpty()
        if (!grammarPassed) {
            grammarErrors.forEach { finding ->
                issues.add("${finding.category}: ${finding.explanation}")
            }
        }

        val orthographyPassed = if (checkKwfOrthography && targetLang == GrammarLanguage.FILIPINO) {
            grammarCheck.findings.none {
                it.severity == IssueSeverity.GRAMMAR_ERROR && (
                    it.category.contains("Ortograpiya", ignoreCase = true) ||
                        it.category.contains("Gitling", ignoreCase = true) ||
                        it.category.contains("ng vs. nang", ignoreCase = true) ||
                        it.category.contains("kong vs. kung", ignoreCase = true) ||
                        it.category.contains("may vs. mayroon", ignoreCase = true)
                    )
            }
        } else {
            true
        }

        return TranslationEvaluationReport(
            meaningPreserved = meaningPreserved,
            grammarPassed = grammarPassed,
            orthographyPassed = orthographyPassed,
            idiomCalqueDetected = calqueDetected,
            tokenF1Score = if (exactOrNormalizedMatch) 1.0 else bestF1,
            issues = issues
        )
    }

    fun normalizeForComparison(text: String): String {
        return MorphologyNormalizer.normalizeTerm(text)
            .replace(Regex("[^a-z0-9\\s-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun tokenF1(candidate: String, reference: String): Double {
        val candTokens = normalizeForComparison(candidate).split(" ").filter { it.isNotBlank() }
        val refTokens = normalizeForComparison(reference).split(" ").filter { it.isNotBlank() }
        if (candTokens.isEmpty() || refTokens.isEmpty()) return 0.0

        val refCounts = refTokens.groupingBy { it }.eachCount().toMutableMap()
        var overlap = 0
        for (tok in candTokens) {
            val avail = refCounts[tok] ?: 0
            if (avail > 0) {
                overlap++
                refCounts[tok] = avail - 1
            }
        }
        if (overlap == 0) return 0.0
        val precision = overlap.toDouble() / candTokens.size
        val recall = overlap.toDouble() / refTokens.size
        return (2.0 * precision * recall) / (precision + recall)
    }
}
