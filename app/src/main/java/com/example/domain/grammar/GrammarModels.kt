package com.example.domain.grammar

import org.json.JSONArray
import org.json.JSONObject

enum class GrammarLanguage(val label: String, val code: String) {
    ENGLISH("English Grammar", "en"),
    FILIPINO("Filipino / Tagalog Grammar", "tl")
}

enum class IssueSeverity(val label: String) {
    GRAMMAR_ERROR("Grammar Error"),
    STYLISTIC_IMPROVEMENT("Stylistic Improvement"),
    REGIONAL_OR_COLLOQUIAL("Valid Regional / Colloquial Usage")
}

data class GrammarFinding(
    val category: String,
    val severity: IssueSeverity,
    val problematicSegment: String,
    val explanation: String,
    val suggestion: String
)

data class GrammarCheckResult(
    val language: GrammarLanguage,
    val originalSentence: String,
    val correctedSentence: String,
    val isGrammaticallyCorrect: Boolean,
    val registerLabel: String,
    val findings: List<GrammarFinding>,
    val suggestedImprovement: String,
    val translationToOtherLanguage: String,
    val referenceSources: List<String>,
    val isOfflineHeuristicOnly: Boolean = false
)

object GrammarRuleEngine {

    fun parseAiGrammarJson(rawJson: String, language: GrammarLanguage, originalSentence: String): Result<GrammarCheckResult> {
        return runCatching {
            val trimmed = rawJson.trim()
            require(trimmed.isNotEmpty()) { "Grammar check response was empty." }
            val json = JSONObject(trimmed)

            val original = json.optString("original_sentence", "").trim().ifEmpty { originalSentence.trim() }
            val corrected = json.optString("corrected_sentence", "").trim()
            require(corrected.isNotBlank()) { "Missing corrected_sentence in grammar JSON." }

            val isCorrect = json.optBoolean("is_grammatically_correct", false)
            val registerLabel = json.optString("register_label", "Standard").trim()
            val suggestedImprovement = json.optString("suggested_improvement", "").trim()
            val translation = json.optString("other_language_translation", "").trim()
            require(translation.isNotBlank()) { "Missing other_language_translation in grammar JSON." }

            val findingsArr = json.optJSONArray("findings") ?: JSONArray()
            val findings = (0 until findingsArr.length()).mapNotNull { idx ->
                val obj = findingsArr.optJSONObject(idx) ?: return@mapNotNull null
                val category = obj.optString("category", "").trim()
                val severityRaw = obj.optString("severity", "grammar_error").trim().lowercase()
                val severity = when (severityRaw) {
                    "stylistic_improvement", "style" -> IssueSeverity.STYLISTIC_IMPROVEMENT
                    "regional_or_colloquial", "colloquial", "regional" -> IssueSeverity.REGIONAL_OR_COLLOQUIAL
                    else -> IssueSeverity.GRAMMAR_ERROR
                }
                val segment = obj.optString("problematic_segment", "").trim()
                val explanation = obj.optString("explanation", "").trim()
                val suggestion = obj.optString("suggestion", "").trim()
                if (category.isNotBlank() && explanation.isNotBlank()) {
                    GrammarFinding(
                        category = category,
                        severity = severity,
                        problematicSegment = segment,
                        explanation = explanation,
                        suggestion = suggestion
                    )
                } else null
            }

            val refsArr = json.optJSONArray("reference_sources") ?: JSONArray()
            val refs = (0 until refsArr.length())
                .mapNotNull { idx -> refsArr.optString(idx).trim().takeIf { it.isNotBlank() } }
                .distinct()

            GrammarCheckResult(
                language = language,
                originalSentence = original,
                correctedSentence = corrected,
                isGrammaticallyCorrect = isCorrect,
                registerLabel = registerLabel,
                findings = findings,
                suggestedImprovement = suggestedImprovement,
                translationToOtherLanguage = translation,
                referenceSources = refs,
                isOfflineHeuristicOnly = false
            )
        }
    }

    /**
     * Deterministic offline pre-check for high-confidence grammatical rules when the device is offline.
     * Never invents translations; clearly marks itself as offline rule-based check.
     */
    fun runOfflineRulePrecheck(sentence: String, language: GrammarLanguage): GrammarCheckResult {
        val trimmed = sentence.trim()
        val findings = mutableListOf<GrammarFinding>()
        var corrected = trimmed

        if (language == GrammarLanguage.ENGLISH) {
            // Common SVA patterns
            val svaRules = listOf(
                Regex("\\b(he|she|it)\\s+(go|have|do|are|were)\\b", RegexOption.IGNORE_CASE) to { m: MatchResult ->
                    val subj = m.groupValues[1]
                    val verb = m.groupValues[2].lowercase()
                    val fix = when (verb) {
                        "go" -> "goes"
                        "have" -> "has"
                        "do" -> "does"
                        "are" -> "is"
                        "were" -> "was"
                        else -> verb
                    }
                    findings.add(
                        GrammarFinding(
                            category = "Subject-Verb Agreement",
                            severity = IssueSeverity.GRAMMAR_ERROR,
                            problematicSegment = m.value,
                            explanation = "Third-person singular subjects ('$subj') require a singular verb form ('$fix').",
                            suggestion = "$subj $fix"
                        )
                    )
                    "$subj $fix"
                },
                Regex("\\b(they|we|you)\\s+(is|was|has|does)\\b", RegexOption.IGNORE_CASE) to { m: MatchResult ->
                    val subj = m.groupValues[1]
                    val verb = m.groupValues[2].lowercase()
                    val fix = when (verb) {
                        "is" -> "are"
                        "was" -> "were"
                        "has" -> "have"
                        "does" -> "do"
                        else -> verb
                    }
                    findings.add(
                        GrammarFinding(
                            category = "Subject-Verb Agreement",
                            severity = IssueSeverity.GRAMMAR_ERROR,
                            problematicSegment = m.value,
                            explanation = "Subject '$subj' pairs with plural/base verb '$fix'.",
                            suggestion = "$subj $fix"
                        )
                    )
                    "$subj $fix"
                }
            )
            for ((regex, replacer) in svaRules) {
                corrected = regex.replace(corrected, replacer)
            }

            // Indefinite article a/an before vowel/consonant sound (basic clear cases)
            val aBeforeVowel = Regex("\\ba\\s+([aeiouAEIOU][a-zA-Z]*)\\b")
            corrected = aBeforeVowel.replace(corrected) { m ->
                val word = m.groupValues[1]
                if (!word.lowercase().startsWith("uni") && !word.lowercase().startsWith("use")) {
                    findings.add(
                        GrammarFinding(
                            category = "Articles",
                            severity = IssueSeverity.GRAMMAR_ERROR,
                            problematicSegment = m.value,
                            explanation = "Use 'an' before words starting with a vowel sound.",
                            suggestion = "an $word"
                        )
                    )
                    "an $word"
                } else m.value
            }

            if (corrected.isNotEmpty() && !corrected.last().let { it == '.' || it == '?' || it == '!' }) {
                findings.add(
                    GrammarFinding(
                        category = "Punctuation",
                        severity = IssueSeverity.GRAMMAR_ERROR,
                        problematicSegment = corrected.takeLast(12),
                        explanation = "Complete English sentences should end with terminal punctuation (., ?, or !).",
                        suggestion = "$corrected."
                    )
                )
                corrected = "$corrected."
            }
        } else {
            // Filipino / Tagalog deterministic rules (KWF Ortograpiyang Pambansa)
            // 1. "ng" vs "nang" in adverbial manner/time/repetition (e.g., "tumakbo ng mabilis" -> "tumakbo nang mabilis")
            val nangManner = Regex("\\bng\\s+(mabilis|mabuti|maayos|dahan-dahan|mahigpit|malakas|tama|maaga|palagi)\\b", RegexOption.IGNORE_CASE)
            corrected = nangManner.replace(corrected) { m ->
                val adv = m.groupValues[1]
                findings.add(
                    GrammarFinding(
                        category = "Wastong Gamit ng Salita (ng vs. nang)",
                        severity = IssueSeverity.GRAMMAR_ERROR,
                        problematicSegment = m.value,
                        explanation = "Gamitin ang 'nang' (hindi 'ng') bilang pang-abay na pamaraan o pamanahon bago ang '$adv'.",
                        suggestion = "nang $adv"
                    )
                )
                "nang $adv"
            }

            // 2. "rin/raw" vs "din/raw" after vowel or w/y (KWF rule note — stylistic/standard orthography)
            val vowelBeforeDin = Regex("([aeiouwmyAEIOUWMY])\\s+(din|daw|dito|doon)\\b")
            corrected = vowelBeforeDin.replace(corrected) { m ->
                val prev = m.groupValues[1]
                val particle = m.groupValues[2].lowercase()
                val rForm = "r" + particle.drop(1)
                if (prev.lowercase() != "m") {
                    findings.add(
                        GrammarFinding(
                            category = "Pang-abay at Ortograpiya (din/rin, daw/raw)",
                            severity = IssueSeverity.STYLISTIC_IMPROVEMENT,
                            problematicSegment = m.value,
                            explanation = "Ayon sa KWF Ortograpiyang Pambansa, nagiging '$rForm' ang '$particle' kapag ang sinundang salita ay nagtatapos sa patinig o malapatinig (w, y), bagaman tinatanggap din ang '$particle' sa ilang konteksto.",
                            suggestion = "$prev $rForm"
                        )
                    )
                }
                m.value
            }

            // 3. "kamusta" -> "kumusta"
            val kamustaRegex = Regex("\\bkamusta\\b", RegexOption.IGNORE_CASE)
            corrected = kamustaRegex.replace(corrected) { m ->
                findings.add(
                    GrammarFinding(
                        category = "Wastong Baybay (KWF)",
                        severity = IssueSeverity.STYLISTIC_IMPROVEMENT,
                        problematicSegment = m.value,
                        explanation = "Sa pamantayang baybay ng KWF, 'kumusta' ang pormal na anyo; ang 'kamusta' ay karaniwan sa kolokyal na gamit.",
                        suggestion = "kumusta"
                    )
                )
                "kumusta"
            }

            if (corrected.isNotEmpty() && !corrected.last().let { it == '.' || it == '?' || it == '!' }) {
                findings.add(
                    GrammarFinding(
                        category = "Bantas",
                        severity = IssueSeverity.GRAMMAR_ERROR,
                        problematicSegment = corrected.takeLast(12),
                        explanation = "Ang buong pangungusap ay dapat magtapos sa wastong bantas (., ?, o !).",
                        suggestion = "$corrected."
                    )
                )
                corrected = "$corrected."
            }
        }

        val hasRealGrammarError = findings.any { it.severity == IssueSeverity.GRAMMAR_ERROR }
        return GrammarCheckResult(
            language = language,
            originalSentence = trimmed,
            correctedSentence = corrected,
            isGrammaticallyCorrect = !hasRealGrammarError,
            registerLabel = "Offline Rule Pre-Check",
            findings = findings,
            suggestedImprovement = if (findings.isEmpty()) "No deterministic offline rule issues detected. Connect online for full AI contextual grammar analysis." else "Connect online for full semantic, aspect, and idiomatic review.",
            translationToOtherLanguage = "Offline mode: Connect to the internet for AI bilingual translation.",
            referenceSources = listOf("LinguaMaster Offline Grammar Rules (KWF & Standard English Reference)"),
            isOfflineHeuristicOnly = true
        )
    }
}
