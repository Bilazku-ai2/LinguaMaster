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
            // 1. Accidental repeated words (excluding legitimate "had had" and "that that")
            val repeatedWord = Regex("\\b([a-zA-Z]{2,})\\s+\\1\\b", RegexOption.IGNORE_CASE)
            corrected = repeatedWord.replace(corrected) { m ->
                val word = m.groupValues[1]
                if (word.equals("had", ignoreCase = true) || word.equals("that", ignoreCase = true)) {
                    m.value
                } else {
                    findings.add(
                        GrammarFinding(
                            category = "Sentence Structure",
                            severity = IssueSeverity.GRAMMAR_ERROR,
                            problematicSegment = m.value,
                            explanation = "Remove the duplicated word '$word'.",
                            suggestion = word
                        )
                    )
                    word
                }
            }

            // 2. Subject-Verb Agreement
            val svaRules = listOf(
                Regex("\\b(he|she|it)\\s+(go|have|do|are|were|don't)\\b", RegexOption.IGNORE_CASE) to { m: MatchResult ->
                    val subj = m.groupValues[1]
                    val verb = m.groupValues[2].lowercase()
                    val fix = when (verb) {
                        "go" -> "goes"
                        "have" -> "has"
                        "do" -> "does"
                        "are" -> "is"
                        "were" -> "was"
                        "don't" -> "doesn't"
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
                },
                Regex("\\bI\\s+(is|are|has|does)\\b") to { m: MatchResult ->
                    val verb = m.groupValues[1].lowercase()
                    val fix = when (verb) {
                        "is", "are" -> "am"
                        "has" -> "have"
                        "does" -> "do"
                        else -> verb
                    }
                    findings.add(
                        GrammarFinding(
                            category = "Subject-Verb Agreement",
                            severity = IssueSeverity.GRAMMAR_ERROR,
                            problematicSegment = m.value,
                            explanation = "First-person singular 'I' pairs with '$fix'.",
                            suggestion = "I $fix"
                        )
                    )
                    "I $fix"
                },
                Regex("\\b(everyone|everybody|someone|somebody|anyone|anybody|no one|nobody)\\s+(are|were|have|do)\\b", RegexOption.IGNORE_CASE) to { m: MatchResult ->
                    val subj = m.groupValues[1]
                    val verb = m.groupValues[2].lowercase()
                    val fix = when (verb) {
                        "are" -> "is"
                        "were" -> "was"
                        "have" -> "has"
                        "do" -> "does"
                        else -> verb
                    }
                    findings.add(
                        GrammarFinding(
                            category = "Subject-Verb Agreement",
                            severity = IssueSeverity.GRAMMAR_ERROR,
                            problematicSegment = m.value,
                            explanation = "Indefinite pronoun '$subj' takes a singular verb ('$fix').",
                            suggestion = "$subj $fix"
                        )
                    )
                    "$subj $fix"
                }
            )
            for ((regex, replacer) in svaRules) {
                corrected = regex.replace(corrected, replacer)
            }

            // 3. Auxiliary + base verb errors (e.g., "didn't went" -> "didn't go", "does not has" -> "does not have")
            val pastToBase = mapOf(
                "went" to "go", "saw" to "see", "came" to "come", "ate" to "eat",
                "drank" to "drink", "wrote" to "write", "spoke" to "speak", "took" to "take",
                "gave" to "give", "made" to "make", "bought" to "buy", "brought" to "bring",
                "thought" to "think", "knew" to "know", "told" to "tell", "found" to "find",
                "broke" to "break", "chose" to "choose", "fell" to "fall", "felt" to "feel",
                "kept" to "keep", "left" to "leave", "lost" to "lose", "met" to "meet",
                "paid" to "pay", "ran" to "run", "said" to "say", "sent" to "send",
                "slept" to "sleep", "spent" to "spend", "stood" to "stand", "taught" to "teach",
                "understood" to "understand", "had" to "have", "has" to "have",
                "was" to "be", "were" to "be", "did" to "do", "goes" to "go", "does" to "do"
            )
            val auxPastRegex = Regex(
                "\\b(didn't|did\\s+not|doesn't|does\\s+not|don't|do\\s+not)\\s+(${pastToBase.keys.joinToString("|")})\\b",
                RegexOption.IGNORE_CASE
            )
            corrected = auxPastRegex.replace(corrected) { m ->
                val aux = m.groupValues[1]
                val wrongVerb = m.groupValues[2]
                val base = pastToBase[wrongVerb.lowercase()] ?: wrongVerb
                findings.add(
                    GrammarFinding(
                        category = "Verb Tense",
                        severity = IssueSeverity.GRAMMAR_ERROR,
                        problematicSegment = m.value,
                        explanation = "After '$aux', use the base verb form '$base' instead of '$wrongVerb'.",
                        suggestion = "$aux $base"
                    )
                )
                "$aux $base"
            }

            // 4. Perfect tense requiring past participle instead of simple past (e.g., "has went" -> "has gone")
            val pastToParticiple = mapOf(
                "went" to "gone", "saw" to "seen", "ate" to "eaten", "drank" to "drunk",
                "wrote" to "written", "spoke" to "spoken", "took" to "taken", "gave" to "given",
                "knew" to "known", "broke" to "broken", "chose" to "chosen", "fell" to "fallen",
                "began" to "begun", "rang" to "rung", "sang" to "sung", "swam" to "swum",
                "flew" to "flown", "grew" to "grown", "threw" to "thrown", "stole" to "stolen",
                "forgot" to "forgotten", "drove" to "driven", "rode" to "ridden", "wore" to "worn",
                "tore" to "torn"
            )
            val perfRegex = Regex(
                "\\b(has|have|had)\\s+(${pastToParticiple.keys.joinToString("|")})\\b",
                RegexOption.IGNORE_CASE
            )
            corrected = perfRegex.replace(corrected) { m ->
                val aux = m.groupValues[1]
                val wrongPast = m.groupValues[2]
                val part = pastToParticiple[wrongPast.lowercase()] ?: wrongPast
                findings.add(
                    GrammarFinding(
                        category = "Verb Tense (Past Participle)",
                        severity = IssueSeverity.GRAMMAR_ERROR,
                        problematicSegment = m.value,
                        explanation = "After '$aux', use the past participle '$part' instead of '$wrongPast'.",
                        suggestion = "$aux $part"
                    )
                )
                "$aux $part"
            }

            // 5. Over-regularized irregular forms & uncountable plural errors
            val irregularAndUncountableFixes = mapOf(
                "goed" to "went", "buyed" to "bought", "thinked" to "thought",
                "catched" to "caught", "teached" to "taught", "writed" to "wrote",
                "taked" to "took", "eated" to "ate", "sleeped" to "slept",
                "runned" to "ran", "speaked" to "spoke", "bringed" to "brought",
                "finded" to "found", "breaked" to "broke", "gived" to "gave",
                "maked" to "made", "childrens" to "children", "womans" to "women",
                "mans" to "men", "tooths" to "teeth", "foots" to "feet",
                "informations" to "information", "advices" to "advice",
                "equipments" to "equipment", "furnitures" to "furniture",
                "luggages" to "luggage", "baggages" to "baggage",
                "knowledges" to "knowledge", "homeworks" to "homework"
            )
            val irregRegex = Regex("\\b(${irregularAndUncountableFixes.keys.joinToString("|")})\\b", RegexOption.IGNORE_CASE)
            corrected = irregRegex.replace(corrected) { m ->
                val raw = m.value
                val fixedLower = irregularAndUncountableFixes[raw.lowercase()] ?: raw
                val fixed = if (raw.first().isUpperCase()) fixedLower.replaceFirstChar { it.uppercase() } else fixedLower
                val isUncountable = raw.lowercase() in setOf(
                    "informations", "advices", "equipments", "furnitures",
                    "luggages", "baggages", "knowledges", "homeworks"
                )
                findings.add(
                    GrammarFinding(
                        category = if (isUncountable) "Uncountable Nouns" else "Irregular Forms",
                        severity = IssueSeverity.GRAMMAR_ERROR,
                        problematicSegment = raw,
                        explanation = if (isUncountable) {
                            "'$fixed' is uncountable in standard English and does not take a plural '-s'."
                        } else {
                            "'$raw' is non-standard; use the irregular form '$fixed'."
                        },
                        suggestion = fixed
                    )
                )
                fixed
            }

            // 6. Indefinite article a/an (both directions, including silent-h and consonant-sounding /ju:/ prefixes)
            val consonantSoundVowelPrefixes = listOf(
                "unit", "united", "unity", "universal", "universe", "university",
                "uniform", "unique", "unicorn", "union", "unison", "unilateral",
                "unify", "unified", "use", "used", "useful", "useless", "user",
                "usual", "usually", "usurp", "utensil", "utility", "utilize",
                "ukulele", "eu", "one", "once"
            )
            val silentHStems = listOf("hour", "honest", "honor", "honour", "heir")

            val aBeforeVowel = Regex("\\b(a)\\s+([aeiouhAEIOUH][a-zA-Z]*)\\b", RegexOption.IGNORE_CASE)
            corrected = aBeforeVowel.replace(corrected) { m ->
                val art = m.groupValues[1]
                val word = m.groupValues[2]
                val lower = word.lowercase()
                val needsAn = if (lower.startsWith("h")) {
                    silentHStems.any { lower.startsWith(it) }
                } else {
                    consonantSoundVowelPrefixes.none { lower.startsWith(it) }
                }
                if (needsAn) {
                    val fixedArt = if (art.first().isUpperCase()) "An" else "an"
                    findings.add(
                        GrammarFinding(
                            category = "Articles",
                            severity = IssueSeverity.GRAMMAR_ERROR,
                            problematicSegment = m.value,
                            explanation = "Use '$fixedArt' before words starting with a vowel sound ('$word').",
                            suggestion = "$fixedArt $word"
                        )
                    )
                    "$fixedArt $word"
                } else m.value
            }

            val anBeforeWord = Regex("\\b(an)\\s+([a-zA-Z][a-zA-Z-]*)\\b", RegexOption.IGNORE_CASE)
            corrected = anBeforeWord.replace(corrected) { m ->
                val art = m.groupValues[1]
                val word = m.groupValues[2]
                val lower = word.lowercase()
                // Leave all-uppercase initialisms untouched (e.g., "an MBA", "an FBI", "an MRI")
                val isUppercaseAcronym = word.length >= 2 && word.count { it.isUpperCase() } >= 2
                val startsWithConsonantSound = !isUppercaseAcronym && when {
                    lower.first() in "aeiou" -> consonantSoundVowelPrefixes.any { lower.startsWith(it) }
                    lower.startsWith("h") -> silentHStems.none { lower.startsWith(it) }
                    else -> word.length >= 2 && word[1].isLowerCase()
                }
                if (startsWithConsonantSound) {
                    val fixedArt = if (art.first().isUpperCase()) "A" else "a"
                    findings.add(
                        GrammarFinding(
                            category = "Articles",
                            severity = IssueSeverity.GRAMMAR_ERROR,
                            problematicSegment = m.value,
                            explanation = "Use '$fixedArt' before words starting with a consonant sound ('$word').",
                            suggestion = "$fixedArt $word"
                        )
                    )
                    "$fixedArt $word"
                } else m.value
            }

            // 7. Common preposition & transitivity errors
            val prepRules = listOf(
                Regex("\\b(discuss|discussed|discussing|discusses)\\s+about\\b", RegexOption.IGNORE_CASE) to { m: MatchResult ->
                    val v = m.groupValues[1]
                    findings.add(
                        GrammarFinding(
                            category = "Prepositions",
                            severity = IssueSeverity.GRAMMAR_ERROR,
                            problematicSegment = m.value,
                            explanation = "'$v' is transitive and takes a direct object without 'about'.",
                            suggestion = v
                        )
                    )
                    v
                },
                Regex("\\b(return|returned|returning|returns)\\s+back\\b", RegexOption.IGNORE_CASE) to { m: MatchResult ->
                    val v = m.groupValues[1]
                    findings.add(
                        GrammarFinding(
                            category = "Word Choice & Prepositions",
                            severity = IssueSeverity.GRAMMAR_ERROR,
                            problematicSegment = m.value,
                            explanation = "'$v' already means 'go or come back'; remove redundant 'back'.",
                            suggestion = v
                        )
                    )
                    v
                },
                Regex("\\b(explain|explained|explaining|explains)\\s+(me|him|her|them|us)\\b", RegexOption.IGNORE_CASE) to { m: MatchResult ->
                    val v = m.groupValues[1]
                    val pron = m.groupValues[2]
                    findings.add(
                        GrammarFinding(
                            category = "Prepositions",
                            severity = IssueSeverity.GRAMMAR_ERROR,
                            problematicSegment = m.value,
                            explanation = "'$v' requires 'to' before an indirect object ('$v to $pron').",
                            suggestion = "$v to $pron"
                        )
                    )
                    "$v to $pron"
                },
                Regex("\\b(listen|listened|listening|listens)\\s+(me|him|her|them|us|music|this)\\b", RegexOption.IGNORE_CASE) to { m: MatchResult ->
                    val v = m.groupValues[1]
                    val obj = m.groupValues[2]
                    findings.add(
                        GrammarFinding(
                            category = "Prepositions",
                            severity = IssueSeverity.GRAMMAR_ERROR,
                            problematicSegment = m.value,
                            explanation = "'$v' requires 'to' before its object ('$v to $obj').",
                            suggestion = "$v to $obj"
                        )
                    )
                    "$v to $obj"
                },
                Regex("\\bmarried\\s+with\\s+(my|his|her|your|our|their|[A-Z][a-z]+)\\b") to { m: MatchResult ->
                    val person = m.groupValues[1]
                    findings.add(
                        GrammarFinding(
                            category = "Prepositions",
                            severity = IssueSeverity.GRAMMAR_ERROR,
                            problematicSegment = m.value,
                            explanation = "Use 'married to' when naming a spouse or partner.",
                            suggestion = "married to $person"
                        )
                    )
                    "married to $person"
                }
            )
            for ((regex, replacer) in prepRules) {
                corrected = regex.replace(corrected, replacer)
            }

            // 8. High-confidence English spelling errors
            val spellingFixes = mapOf(
                "recieve" to "receive", "recieved" to "received",
                "seperate" to "separate", "seperated" to "separated",
                "definately" to "definitely", "occured" to "occurred",
                "untill" to "until", "tommorrow" to "tomorrow", "tommorow" to "tomorrow",
                "wich" to "which", "teh" to "the", "becuase" to "because",
                "beacuse" to "because", "goverment" to "government",
                "enviroment" to "environment", "grammer" to "grammar",
                "accomodate" to "accommodate", "neccessary" to "necessary",
                "langauge" to "language"
            )
            val spellingRegex = Regex("\\b(${spellingFixes.keys.joinToString("|")})\\b", RegexOption.IGNORE_CASE)
            corrected = spellingRegex.replace(corrected) { m ->
                val raw = m.value
                val fixedLower = spellingFixes[raw.lowercase()] ?: raw
                val fixed = if (raw.first().isUpperCase()) fixedLower.replaceFirstChar { it.uppercase() } else fixedLower
                findings.add(
                    GrammarFinding(
                        category = "Spelling",
                        severity = IssueSeverity.GRAMMAR_ERROR,
                        problematicSegment = raw,
                        explanation = "Misspelled word '$raw'; standard spelling is '$fixed'.",
                        suggestion = fixed
                    )
                )
                fixed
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

            // 0. KWF fused particles that must be written as two words ("parin" -> "pa rin", "nalang" -> "na lang", etc.)
            val fusedParticles = mapOf(
                "parin" to "pa rin",
                "narin" to "na rin",
                "padin" to "pa din",
                "nadin" to "na din",
                "nalang" to "na lang"
            )
            val fusedRegex = Regex("\\b(${fusedParticles.keys.joinToString("|")})\\b", RegexOption.IGNORE_CASE)
            corrected = fusedRegex.replace(corrected) { m ->
                val raw = m.value
                val fixedLower = fusedParticles[raw.lowercase()] ?: raw
                val fixed = if (raw.first().isUpperCase()) fixedLower.replaceFirstChar { it.uppercase() } else fixedLower
                findings.add(
                    GrammarFinding(
                        category = "Wastong Baybay (KWF)",
                        severity = IssueSeverity.GRAMMAR_ERROR,
                        problematicSegment = raw,
                        explanation = "Sa KWF Ortograpiyang Pambansa, hiwalay isinusulat ang mga kataga ('${fixedLower}' sa halip na '${raw}').",
                        suggestion = fixed
                    )
                )
                fixed
            }

            // 1a. "ng" vs "nang" in adverbial manner/time (excluding adjective + linker "na" + noun phrases like "ng malinaw na ulat")
            val nangManner = Regex(
                "\\b(ng)\\s+(mabilis|mabuti|maayos|dahan-dahan|mahigpit|malakas|tama|maaga|palagi|malinaw|tapat|mahina|husto|sobra|madalas|lubos)\\b(?!\\s+na\\b)",
                RegexOption.IGNORE_CASE
            )
            corrected = nangManner.replace(corrected) { m ->
                val ngToken = m.groupValues[1]
                val adv = m.groupValues[2]
                val nangToken = if (ngToken.first().isUpperCase()) "Nang" else "nang"
                findings.add(
                    GrammarFinding(
                        category = "Wastong Gamit ng Salita (ng vs. nang)",
                        severity = IssueSeverity.GRAMMAR_ERROR,
                        problematicSegment = m.value,
                        explanation = "Gamitin ang 'nang' (hindi 'ng') bilang pang-abay na pamaraan o pamanahon bago ang '$adv'.",
                        suggestion = "$nangToken $adv"
                    )
                )
                "$nangToken $adv"
            }

            // 1b. "ng" vs "nang" in repeated verb constructions (e.g., "takbo ng takbo" -> "takbo nang takbo")
            val repeatedVerb = Regex("\\b([a-zA-ZñÑ]{3,})\\s+ng\\s+(\\1)\\b", RegexOption.IGNORE_CASE)
            corrected = repeatedVerb.replace(corrected) { m ->
                val w1 = m.groupValues[1]
                val w2 = m.groupValues[2]
                findings.add(
                    GrammarFinding(
                        category = "Wastong Gamit ng Salita (ng vs. nang)",
                        severity = IssueSeverity.GRAMMAR_ERROR,
                        problematicSegment = m.value,
                        explanation = "Sa pag-uulit ng pandiwa (hal. '$w1 nang $w2'), laging 'nang' ang ginagamit.",
                        suggestion = "$w1 nang $w2"
                    )
                )
                "$w1 nang $w2"
            }

            // 1c. "ng" vs "nang" as temporal conjunction ("when ...") before past/completed actor verbs
            val nangWhen = Regex(
                "\\b(ng)\\s+(dumating|umalis|matapos|natapos|makita|nakita|malaman|nalaman|magsimula|nagsimula|umulan|gumabi|lumabas|pumasok|nagising|bumalik)\\b",
                RegexOption.IGNORE_CASE
            )
            corrected = nangWhen.replace(corrected) { m ->
                val ngToken = m.groupValues[1]
                val verb = m.groupValues[2]
                val nangToken = if (ngToken.first().isUpperCase()) "Nang" else "nang"
                findings.add(
                    GrammarFinding(
                        category = "Wastong Gamit ng Salita (ng vs. nang)",
                        severity = IssueSeverity.GRAMMAR_ERROR,
                        problematicSegment = m.value,
                        explanation = "Gamitin ang 'nang' bilang pangatnig na pamanahon (katumbas ng 'noong') bago ang '$verb'.",
                        suggestion = "$nangToken $verb"
                    )
                )
                "$nangToken $verb"
            }

            // 1d. "ng" vs "nang" for frequency ("nang dalawang beses") and purpose ("nang pumasa")
            val nangFrequency = Regex(
                "\\b(ng)\\s+((?:isa|dalawa|tatlo|apat|lima|anim|pito|walo|siyam|sampu|ilang|maraming)n?g?\\s+(?:beses|ulit))\\b",
                RegexOption.IGNORE_CASE
            )
            corrected = nangFrequency.replace(corrected) { m ->
                val ngToken = m.groupValues[1]
                val freq = m.groupValues[2]
                val nangToken = if (ngToken.first().isUpperCase()) "Nang" else "nang"
                findings.add(
                    GrammarFinding(
                        category = "Wastong Gamit ng Salita (ng vs. nang)",
                        severity = IssueSeverity.GRAMMAR_ERROR,
                        problematicSegment = m.value,
                        explanation = "Gamitin ang 'nang' sa pagpapahayag ng dalas o dami ng beses ('$nangToken $freq').",
                        suggestion = "$nangToken $freq"
                    )
                )
                "$nangToken $freq"
            }

            val nangPurpose = Regex(
                "\\b(mag-aral|magsikap|magtipid|uminom|kumain|magpahinga|gumising|tumakbo|lumakad|makinig|magbasa|magtanong|maghanda|magsanay|pumunta|umalis|magtrabaho|magdasal)((?:\\s+(?:ka|kayo|siya|sila|tayo|kami|ako|po|nang\\s+maaga|ng\\s+gamot|ng\\s+tubig|ng\\s+mabuti|nang\\s+mabuti|nang\\s+maayos)){0,2})\\s+ng\\s+(pumasa|makapasa|matuto|makatapos|gumaling|lumakas|yumaman|umunlad|marinig|makita|maabot|hindi\\s+(?:ka|kayo|tayo|kami|siya|sila|mahuli|mabigo|mahirapan))\\b",
                RegexOption.IGNORE_CASE
            )
            corrected = nangPurpose.replace(corrected) { m ->
                val head = m.groupValues[1]
                val mod = m.groupValues[2]
                val goal = m.groupValues[3]
                findings.add(
                    GrammarFinding(
                        category = "Wastong Gamit ng Salita (ng vs. nang)",
                        severity = IssueSeverity.GRAMMAR_ERROR,
                        problematicSegment = m.value,
                        explanation = "Gamitin ang 'nang' (katumbas ng 'upang' o 'para') bago ang layuning '$goal'.",
                        suggestion = "$head$mod nang $goal"
                    )
                )
                "$head$mod nang $goal"
            }

            // 1e. Misuse of "nang" before clear direct object nouns (including VSO actor between verb and object)
            val ngDirectObject = Regex(
                "\\b(kumain|uminom|bumili|nagbasa|sumulat|humingi|nagdala|gumawa|kumuha|magbasa|magsulat)((?:\\s+(?:ako|ka|siya|kami|tayo|kayo|sila|po|naman|ang\\s+[a-zA-ZñÑ]+|si\\s+[a-zA-ZñÑ]+)){0,2})\\s+nang\\s+(tubig|tinapay|kanin|ulam|kape|gatas|libro|aklat|liham|papel|gamot|tulong|pera|pagkain|prutas|gulay|payo)\\b",
                RegexOption.IGNORE_CASE
            )
            corrected = ngDirectObject.replace(corrected) { m ->
                val verb = m.groupValues[1]
                val actor = m.groupValues[2]
                val noun = m.groupValues[3]
                findings.add(
                    GrammarFinding(
                        category = "Wastong Gamit ng Salita (ng vs. nang)",
                        severity = IssueSeverity.GRAMMAR_ERROR,
                        problematicSegment = m.value,
                        explanation = "Gamitin ang panandang 'ng' bago ang tuwirang layon na '$noun'.",
                        suggestion = "$verb$actor ng $noun"
                    )
                )
                "$verb$actor ng $noun"
            }

            // 1f. Misuse of "nang" as possessive/genitive or passive agent marker
            val ngPossessive = Regex(
                "\\b(bahay|aklat|libro|kulay|pangalan|pinto|bintana|bubong|anak|kapatid|magulang|kaibigan|guro|tinig|boses|amoy|lasa|laki|ganda|tulin|bilis|init|lamig|bunga|ugat|dahon|sanga|halaga|presyo|simula|wakas|gitna|loob|labas|itaas|ilalim|tabi|harap|likod)\\s+nang\\s+((?:mga\\s+)?(?:bata|guro|tatay|nanay|mag-aaral|estudyante|bayan|bansa|pamilya|kaibigan|kapatid|lalaki|babae|aso|pusa|ibon|punongkahoy|puno|araw|buwan|langit|dagat|ilog|bundok|lungsod|paaralan|bahay|silid|opisina|ospital|palengke|simbahan|kumpanya|gobyerno|pilipinas))\\b",
                RegexOption.IGNORE_CASE
            )
            corrected = ngPossessive.replace(corrected) { m ->
                val head = m.groupValues[1]
                val owner = m.groupValues[2]
                findings.add(
                    GrammarFinding(
                        category = "Wastong Gamit ng Salita (ng vs. nang)",
                        severity = IssueSeverity.GRAMMAR_ERROR,
                        problematicSegment = m.value,
                        explanation = "Gamitin ang 'ng' (hindi 'nang') upang ipakita ang pagmamay-ari o ugnayan sa '$owner'.",
                        suggestion = "$head ng $owner"
                    )
                )
                "$head ng $owner"
            }

            val ngPassiveAgent = Regex(
                "\\b(binasa|sinulat|isinulat|kinain|ininom|binili|dinala|ginawa|kinuha|pinili|sinabi|nakita|tinulungan|tinawag|binuksan|isinara|niluto|hinanda|inihanda|pinag-aralan|ipinaliwanag)\\s+nang\\s+((?:mga\\s+)?(?:bata|guro|tatay|nanay|mag-aaral|estudyante|doktor|nars|pulis|kapitan|alkalde|kaibigan|kapatid|lola|lolo|magsasaka|manggagawa|kusinero|panadero))\\b",
                RegexOption.IGNORE_CASE
            )
            corrected = ngPassiveAgent.replace(corrected) { m ->
                val verb = m.groupValues[1]
                val agent = m.groupValues[2]
                findings.add(
                    GrammarFinding(
                        category = "Wastong Gamit ng Salita (ng vs. nang)",
                        severity = IssueSeverity.GRAMMAR_ERROR,
                        problematicSegment = m.value,
                        explanation = "Gamitin ang panandang 'ng' bago ang tagaganap ng pandiwang balintiyak ('$agent').",
                        suggestion = "$verb ng $agent"
                    )
                )
                "$verb ng $agent"
            }

            // 2a. "rin/raw/rito/roon" after consonant (excluding w, y) -> KWF rule favors "din/daw/dito/doon"
            val consonantBeforeRin = Regex("([a-zA-ZñÑ]*[bcdfghjklmnpqrstvxzBCDFGHJKLMNPQRSTVXZ])\\s+(rin|raw|rito|roon)\\b")
            corrected = consonantBeforeRin.replace(corrected) { m ->
                val prevWord = m.groupValues[1]
                val particle = m.groupValues[2].lowercase()
                val dForm = "d" + particle.drop(1)
                findings.add(
                    GrammarFinding(
                        category = "Pang-abay at Ortograpiya (din/rin, daw/raw)",
                        severity = IssueSeverity.GRAMMAR_ERROR,
                        problematicSegment = m.value,
                        explanation = "Ayon sa KWF Ortograpiyang Pambansa, gamitin ang '$dForm' kapag ang sinusundang salita ('$prevWord') ay nagtatapos sa katinig maliban sa w at y.",
                        suggestion = "$prevWord $dForm"
                    )
                )
                "$prevWord $dForm"
            }

            // 2b. "din/daw/dito/doon" after vowel or w/y (excluding KWF -ra/-ri/-ro/-ru/-raw/-ray exception)
            val vowelBeforeDin = Regex("([a-zA-ZñÑ]*[aeiouwyAEIOUWY])\\s+(din|daw|dito|doon)\\b")
            vowelBeforeDin.findAll(corrected).forEach { m ->
                val prevWord = m.groupValues[1]
                val lowerPrev = prevWord.lowercase()
                val isKwfRException = lowerPrev.endsWith("ra") || lowerPrev.endsWith("ri") ||
                    lowerPrev.endsWith("ro") || lowerPrev.endsWith("ru") ||
                    lowerPrev.endsWith("raw") || lowerPrev.endsWith("ray")
                if (!isKwfRException) {
                    val particle = m.groupValues[2].lowercase()
                    val rForm = "r" + particle.drop(1)
                    findings.add(
                        GrammarFinding(
                            category = "Pang-abay at Ortograpiya (din/rin, daw/raw)",
                            severity = IssueSeverity.STYLISTIC_IMPROVEMENT,
                            problematicSegment = m.value,
                            explanation = "Ayon sa KWF Ortograpiyang Pambansa, nagiging '$rForm' ang '$particle' kapag ang sinundang salita ay nagtatapos sa patinig o malapatinig (w, y), bagaman tinatanggap din ang '$particle' sa ilang konteksto.",
                            suggestion = "$prevWord $rForm"
                        )
                    )
                }
            }

            // 3. "kong" vs "kung"
            val kongAsKung = Regex(
                "\\b(kong)\\s+(hindi|gusto|nais|puwede|pwede|maaari|sakali|totoo|may|mayroon|wala|ikaw|siya|sila|tayo|kami|kayo|ako|pupunta|darating|ano|saan|kailan|bakit|paano|sino|gaano|magkano|alin)\\b",
                RegexOption.IGNORE_CASE
            )
            corrected = kongAsKung.replace(corrected) { m ->
                val tok = m.groupValues[1]
                val next = m.groupValues[2]
                val kungToken = if (tok.first().isUpperCase()) "Kung" else "kung"
                findings.add(
                    GrammarFinding(
                        category = "Wastong Gamit ng Salita (kong vs. kung)",
                        severity = IssueSeverity.GRAMMAR_ERROR,
                        problematicSegment = m.value,
                        explanation = "Gamitin ang pangatnig na 'kung' (hindi 'kong') bago ang '$next'.",
                        suggestion = "$kungToken $next"
                    )
                )
                "$kungToken $next"
            }

            val kungAsKong = Regex(
                "\\b(gusto|nais|ibig|sinabi|nakita|nabasa|ginawa|binili|dinala|pinili|mahal|kaibigan|kapatid|guro|bahay|aklat|libro|pamilya|trabaho|pangarap|pangalan|bayan|wika|nanay|tatay)\\s+kung\\b(?!\\s+(ano|saan|kailan|bakit|paano|sino|gaano|magkano|alin|hindi|wala|may|mayroon)\\b)",
                RegexOption.IGNORE_CASE
            )
            corrected = kungAsKong.replace(corrected) { m ->
                val head = m.groupValues[1]
                findings.add(
                    GrammarFinding(
                        category = "Wastong Gamit ng Salita (kong vs. kung)",
                        severity = IssueSeverity.GRAMMAR_ERROR,
                        problematicSegment = m.value,
                        explanation = "Gamitin ang panghalip + pang-angkop na 'kong' (ko + -ng) pagkatapos ng '$head'.",
                        suggestion = "$head kong"
                    )
                )
                "$head kong"
            }

            // 4. "may" vs "mayroon"
            val mayroonBeforeBareWord = Regex(
                "\\b(mayroon)\\s+(aklat|libro|trabaho|klase|pasok|problema|pagkain|tubig|pera|panahon|oras|aral|tanong|sagot|bisita|pamilya|bahay|kaibigan|sakit|lagnat|kasama|bago|magandang|malaking|mga)\\b",
                RegexOption.IGNORE_CASE
            )
            corrected = mayroonBeforeBareWord.replace(corrected) { m ->
                val tok = m.groupValues[1]
                val noun = m.groupValues[2]
                val mayToken = if (tok.first().isUpperCase()) "May" else "may"
                findings.add(
                    GrammarFinding(
                        category = "Wastong Gamit ng Salita (may vs. mayroon)",
                        severity = IssueSeverity.GRAMMAR_ERROR,
                        problematicSegment = m.value,
                        explanation = "Gamitin ang 'may' kapag sinusundan agad ng pangngalan, pandiwa, pang-uri, o 'mga'.",
                        suggestion = "$mayToken $noun"
                    )
                )
                "$mayToken $noun"
            }

            val mayBeforeEncliticOrEnd = Regex(
                "\\b(may)(?=\\s+(?:ba|bang|po|na|pa|din|rin|daw|raw|naman|yata|kaya|nga|ako|akong|ikaw|ka|siya|sila|kami|tayo|kayo|ito|iyan|iyon)\\b|[?.!,]|$)",
                RegexOption.IGNORE_CASE
            )
            corrected = mayBeforeEncliticOrEnd.replace(corrected) { m ->
                val tok = m.groupValues[1]
                val mayroonToken = if (tok.first().isUpperCase()) "Mayroon" else "mayroon"
                findings.add(
                    GrammarFinding(
                        category = "Wastong Gamit ng Salita (may vs. mayroon)",
                        severity = IssueSeverity.GRAMMAR_ERROR,
                        problematicSegment = m.value,
                        explanation = "Gamitin ang 'mayroon' kapag nasa dulo ng sugnay o sinusundan ng kataga o panghalip panao.",
                        suggestion = mayroonToken
                    )
                )
                mayroonToken
            }

            // 5. Pang-angkop errors (-ng on consonants / -nng instead of -ng / -g)
            val invalidConsonantNgFixes = mapOf(
                "masarapng" to "masarap na",
                "malinisng" to "malinis na",
                "mabilisng" to "mabilis na",
                "mahirapng" to "mahirap na",
                "malakasng" to "malakas na",
                "mataasng" to "mataas na",
                "mabaitng" to "mabait na",
                "maliitng" to "maliit na",
                "mainitng" to "mainit na",
                "malamigng" to "malamig na",
                "bayanng" to "bayang",
                "tahananng" to "tahanang",
                "pagkainng" to "pagkaing",
                "mayroonng" to "mayroong",
                "kaibiganng" to "kaibigang",
                "kailanganng" to "kailangang",
                "pangalanng" to "pangalang",
                "simbahanng" to "simbahang",
                "paaralanng" to "paaralang",
                "pamahalaanng" to "pamahalaang"
            )
            val linkerRegex = Regex("\\b(${invalidConsonantNgFixes.keys.joinToString("|")})\\b", RegexOption.IGNORE_CASE)
            corrected = linkerRegex.replace(corrected) { m ->
                val raw = m.value
                val fixedLower = invalidConsonantNgFixes[raw.lowercase()] ?: raw
                val fixed = if (raw.first().isUpperCase()) fixedLower.replaceFirstChar { it.uppercase() } else fixedLower
                findings.add(
                    GrammarFinding(
                        category = "Pang-angkop (na, -ng, -g)",
                        severity = IssueSeverity.GRAMMAR_ERROR,
                        problematicSegment = raw,
                        explanation = "Mali ang dugtong na pang-angkop sa '$raw'; ang wastong anyo ay '$fixed'.",
                        suggestion = fixed
                    )
                )
                fixed
            }

            // 6. Pronoun case after para sa / para kay / sa
            val pronounCaseRegex = Regex(
                "\\b(para\\s+(?:sa|kay)|sa)\\s+(ako|ikaw|siya|sila|kami|tayo|kayo)\\b",
                RegexOption.IGNORE_CASE
            )
            corrected = pronounCaseRegex.replace(corrected) { m ->
                val prep = m.groupValues[1]
                val pron = m.groupValues[2].lowercase()
                val fixedPrep = if (prep.contains("kay", ignoreCase = true)) {
                    if (prep.first().isUpperCase()) "Para sa" else "para sa"
                } else {
                    prep
                }
                val oblique = when (pron) {
                    "ako" -> "akin"
                    "ikaw" -> "iyo"
                    "siya" -> "kaniya"
                    "sila" -> "kanila"
                    "kami" -> "amin"
                    "tayo" -> "atin"
                    "kayo" -> "inyo"
                    else -> pron
                }
                findings.add(
                    GrammarFinding(
                        category = "Panghalip (Wastong Kaukulan)",
                        severity = IssueSeverity.GRAMMAR_ERROR,
                        problematicSegment = m.value,
                        explanation = "Pagkatapos ng '$prep', gamitin ang panghalip na paari/paukol na '$oblique' sa halip na '$pron'.",
                        suggestion = "$fixedPrep $oblique"
                    )
                )
                "$fixedPrep $oblique"
            }

            // 7. KWF hyphenation for clear prefix + vowel-initial root or full reduplication
            val kwfHyphenationMap = mapOf(
                "magaral" to "mag-aral",
                "nagaral" to "nag-aral",
                "magaaral" to "mag-aaral",
                "nagaaral" to "nag-aaral",
                "pagaral" to "pag-aral",
                "pagaaral" to "pag-aaral",
                "pagaalaga" to "pag-aalaga",
                "pagunlad" to "pag-unlad",
                "pagibig" to "pag-ibig",
                "magusap" to "mag-usap",
                "nagusap" to "nag-usap",
                "maguusap" to "mag-uusap",
                "naguusap" to "nag-uusap",
                "paguusap" to "pag-uusap",
                "magisip" to "mag-isip",
                "nagisip" to "nag-isip",
                "nagiisip" to "nag-iisip",
                "pagiisip" to "pag-iisip",
                "magayos" to "mag-ayos",
                "nagayos" to "nag-ayos",
                "magaayos" to "mag-aayos",
                "nagaayos" to "nag-aayos",
                "pagaayos" to "pag-aayos",
                "naguwi" to "nag-uwi",
                "maguwi" to "mag-uwi",
                "paguwi" to "pag-uwi",
                "naguuwi" to "nag-uuwi",
                "maguuwi" to "mag-uuwi",
                "nagumpisa" to "nag-umpisa",
                "magumpisa" to "mag-umpisa",
                "pagumpisa" to "pag-umpisa",
                "pagasa" to "pag-asa",
                "arawaraw" to "araw-araw",
                "gabigabi" to "gabi-gabi",
                "ibaiba" to "iba-iba",
                "samasama" to "sama-sama",
                "tulongtulong" to "tulong-tulong",
                "sunodsunod" to "sunod-sunod"
            )
            val hyphenRegex = Regex("\\b(${kwfHyphenationMap.keys.joinToString("|")})\\b", RegexOption.IGNORE_CASE)
            corrected = hyphenRegex.replace(corrected) { m ->
                val raw = m.value
                val fixedLower = kwfHyphenationMap[raw.lowercase()] ?: raw
                val fixed = if (raw.first().isUpperCase()) {
                    fixedLower.replaceFirstChar { it.uppercase() }
                } else fixedLower
                findings.add(
                    GrammarFinding(
                        category = "Wastong Gitling (KWF Ortograpiya)",
                        severity = IssueSeverity.GRAMMAR_ERROR,
                        problematicSegment = raw,
                        explanation = "Ayon sa KWF Ortograpiyang Pambansa, kinakailangan ng gitling sa pagitan ng panlaping nagtatapos sa katinig at salitang-ugat na nagsisimula sa patinig (o sa ganap na pag-uulit): '$fixed'.",
                        suggestion = fixed
                    )
                )
                fixed
            }

            // 8. "kamusta" -> "kumusta"
            val kamustaRegex = Regex("\\bkamusta\\b", RegexOption.IGNORE_CASE)
            corrected = kamustaRegex.replace(corrected) { m ->
                val fixed = if (m.value.first().isUpperCase()) "Kumusta" else "kumusta"
                findings.add(
                    GrammarFinding(
                        category = "Wastong Baybay (KWF)",
                        severity = IssueSeverity.STYLISTIC_IMPROVEMENT,
                        problematicSegment = m.value,
                        explanation = "Sa pamantayang baybay ng KWF, 'kumusta' ang pormal na anyo; ang 'kamusta' ay karaniwan sa kolokyal na gamit.",
                        suggestion = fixed
                    )
                )
                fixed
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
