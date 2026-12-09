package com.example.domain.search

import com.example.data.database.MorphologyNormalizer
import com.example.data.database.entities.DictionaryEntryWithDetails
import com.example.data.database.entities.WordDefinitionEntity
import com.example.data.preferences.LanguageDirection
import org.json.JSONArray
import org.json.JSONObject

enum class QueryClassification(val label: String) {
    EMPTY("Empty"),
    SINGLE_WORD("Single Word"),
    PHRASE_OR_EXPRESSION("Phrase / Expression"),
    COMPLETE_SENTENCE("Sentence")
}

data class ContextualWordMatch(
    val keyword: String,
    val entry: DictionaryEntryWithDetails,
    val bestSense: WordDefinitionEntity?,
    val matchReason: String,
    val score: Int
)

data class SmartSearchAnalysis(
    val query: String,
    val classification: QueryClassification,
    val exactMatches: List<DictionaryEntryWithDetails>,
    val contextualMatches: List<ContextualWordMatch>,
    val spellingSuggestions: List<String>,
    val extractedKeywords: List<String>
)

data class DictionaryWordComparison(
    val keyword: String,
    val headword: String,
    val language: String,
    val entryId: String,
    val verifiedMeaning: String,
    val partOfSpeech: String
)

object SmartSearchEngine {

    private val stopWordsEn = setOf(
        "the", "a", "an", "is", "are", "was", "were", "am", "be", "been", "being",
        "to", "of", "in", "on", "at", "for", "from", "with", "by", "as", "into",
        "and", "or", "but", "if", "then", "that", "this", "these", "those",
        "it", "its", "he", "she", "they", "we", "you", "i", "me", "my", "your",
        "our", "their", "his", "her", "do", "does", "did", "have", "has", "had",
        "will", "would", "can", "could", "should", "may", "might", "very", "so"
    )

    private val stopWordsTl = setOf(
        "ang", "ng", "nang", "sa", "mga", "ay", "si", "ni", "kay", "kina",
        "sina", "nina", "na", "at", "o", "pero", "kundi", "kung", "kapag",
        "ito", "iyan", "iyon", "dito", "diyan", "doon", "ko", "mo", "niya",
        "namin", "natin", "nila", "inyo", "kanila", "siya", "ako", "ikaw", "ka",
        "kami", "tayo", "kayo", "sila", "ba", "po", "ho", "pa", "rin", "din",
        "na", "nga", "yung", "ung"
    )

    fun classifyQuery(rawQuery: String): QueryClassification {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return QueryClassification.EMPTY
        val tokens = tokenize(trimmed)
        if (tokens.isEmpty()) return QueryClassification.EMPTY
        if (tokens.size == 1) return QueryClassification.SINGLE_WORD
        val hasSentencePunctuation = trimmed.endsWith(".") || trimmed.endsWith("?") || trimmed.endsWith("!")
        if (hasSentencePunctuation || tokens.size >= 5) {
            return QueryClassification.COMPLETE_SENTENCE
        }
        val sentenceMarkers = setOf("is", "are", "was", "were", "am", "will", "ay", "siya", "ako", "kami", "tayo")
        return if (tokens.size >= 3 && tokens.any { it in sentenceMarkers }) {
            QueryClassification.COMPLETE_SENTENCE
        } else {
            QueryClassification.PHRASE_OR_EXPRESSION
        }
    }

    fun analyzeOfflineSearch(
        rawQuery: String,
        direction: LanguageDirection,
        directResults: List<DictionaryEntryWithDetails>,
        corpusEntries: List<DictionaryEntryWithDetails>
    ): SmartSearchAnalysis {
        val trimmed = rawQuery.trim()
        val classification = classifyQuery(trimmed)
        if (classification == QueryClassification.EMPTY) {
            return SmartSearchAnalysis(
                query = trimmed,
                classification = classification,
                exactMatches = emptyList(),
                contextualMatches = emptyList(),
                spellingSuggestions = emptyList(),
                extractedKeywords = emptyList()
            )
        }

        val normalizedQuery = MorphologyNormalizer.normalizeTerm(trimmed)
        val profile = MorphologyNormalizer.buildQueryProfile(trimmed, direction)

        // Exact dictionary matches (strictly exact headword, searchable inflected form, or full common phrase)
        val exactMatches = directResults.filter { item ->
            val hw = item.entry.normalizedHeadword
            hw == normalizedQuery ||
                (profile.primaryStem.isNotEmpty() && hw == profile.primaryStem) ||
                item.entry.searchableForms.contains("|$normalizedQuery|") ||
                profile.candidateStems.any { stem -> stem == hw } ||
                item.entry.commonPhrases.split(',', ';', '|')
                    .any { phrase -> MorphologyNormalizer.normalizeTerm(phrase) == normalizedQuery }
        }.ifEmpty {
            if (classification == QueryClassification.SINGLE_WORD && directResults.isNotEmpty()) {
                directResults.filter { item ->
                    item.translations.any {
                        MorphologyNormalizer.normalizeTerm(it.translatedWord) == normalizedQuery
                    }
                }
            } else {
                emptyList()
            }
        }

        val exactIds = exactMatches.map { it.entry.id }.toSet()
        val tokens = tokenize(trimmed)
        val keywords = extractKeywords(tokens, direction)

        val contextualMatches = mutableListOf<ContextualWordMatch>()
        if (classification == QueryClassification.PHRASE_OR_EXPRESSION ||
            classification == QueryClassification.COMPLETE_SENTENCE
        ) {
            val seenEntryIds = exactIds.toMutableSet()
            val primaryLangEntries = corpusEntries.filter { it.entry.language == direction.sourceLang }
            val secondaryLangEntries = corpusEntries.filter { it.entry.language == direction.targetLang }

            for (token in keywords) {
                val neighborTokens = tokens.filter { it != token }.toSet()
                // Check preferred direction first, then opposite language (supports mixed/Taglish or reversed expression)
                val match = findBestContextualMatch(token, neighborTokens, direction, primaryLangEntries, seenEntryIds)
                    ?: findBestContextualMatch(
                        token = token,
                        neighborTokens = neighborTokens,
                        direction = direction.flipped(),
                        entries = secondaryLangEntries,
                        seenEntryIds = seenEntryIds
                    )
                if (match != null) {
                    seenEntryIds.add(match.entry.entry.id)
                    contextualMatches.add(match)
                }
            }
        } else {
            // Single-word partial/reverse-translation/related hits that are NOT exact matches
            directResults
                .filter { it.entry.id !in exactIds }
                .take(8)
                .forEach { item ->
                    val bestSense = scoreBestSense(item, emptySet(), normalizedQuery)
                    contextualMatches.add(
                        ContextualWordMatch(
                            keyword = trimmed,
                            entry = item,
                            bestSense = bestSense,
                            matchReason = "Partial or cross-lingual dictionary match",
                            score = 40
                        )
                    )
                }
        }

        val spellingSuggestions = if (exactMatches.isEmpty() && contextualMatches.isEmpty()) {
            val candidatePool = if (classification == QueryClassification.SINGLE_WORD) {
                listOf(normalizedQuery)
            } else {
                keywords.take(3)
            }
            computeSpellingSuggestions(
                queries = candidatePool,
                headwords = corpusEntries
                    .filter { it.entry.language == direction.sourceLang }
                    .map { it.entry.headword }
            )
        } else {
            emptyList()
        }

        return SmartSearchAnalysis(
            query = trimmed,
            classification = classification,
            exactMatches = exactMatches,
            contextualMatches = contextualMatches.sortedByDescending { it.score },
            spellingSuggestions = spellingSuggestions,
            extractedKeywords = keywords
        )
    }

    fun extractDictionaryComparisons(
        sourceText: String,
        direction: LanguageDirection,
        corpusEntries: List<DictionaryEntryWithDetails>,
        limit: Int = 6
    ): List<DictionaryWordComparison> {
        val tokens = tokenize(sourceText)
        val keywords = extractKeywords(tokens, direction)
        val primaryEntries = corpusEntries.filter { it.entry.language == direction.sourceLang }
        val seenIds = mutableSetOf<String>()
        val results = mutableListOf<DictionaryWordComparison>()

        for (keyword in keywords) {
            if (results.size >= limit) break
            val match = findBestContextualMatch(
                token = keyword,
                neighborTokens = tokens.filter { it != keyword }.toSet(),
                direction = direction,
                entries = primaryEntries,
                seenEntryIds = seenIds
            ) ?: continue
            seenIds.add(match.entry.entry.id)
            val sense = match.bestSense ?: match.entry.definitions.sortedBy { it.senseNumber }.firstOrNull()
            val meaning = sense?.primaryTranslation
                ?: match.entry.translations.firstOrNull { it.isPrimary }?.translatedWord
                ?: continue
            results.add(
                DictionaryWordComparison(
                    keyword = keyword,
                    headword = match.entry.entry.headword,
                    language = match.entry.entry.language,
                    entryId = match.entry.entry.id,
                    verifiedMeaning = meaning,
                    partOfSpeech = sense?.partOfSpeech ?: match.entry.entry.partOfSpeech
                )
            )
        }
        return results
    }

    fun encodeComparisonsJson(comparisons: List<DictionaryWordComparison>): String {
        val arr = JSONArray()
        comparisons.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("keyword", item.keyword)
                    put("headword", item.headword)
                    put("language", item.language)
                    put("entryId", item.entryId)
                    put("verifiedMeaning", item.verifiedMeaning)
                    put("partOfSpeech", item.partOfSpeech)
                }
            )
        }
        return arr.toString()
    }

    fun decodeComparisonsJson(rawJson: String): List<DictionaryWordComparison> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val headword = obj.optString("headword").trim()
                    val meaning = obj.optString("verifiedMeaning").trim()
                    if (headword.isNotEmpty() && meaning.isNotEmpty()) {
                        add(
                            DictionaryWordComparison(
                                keyword = obj.optString("keyword", headword),
                                headword = headword,
                                language = obj.optString("language", "en"),
                                entryId = obj.optString("entryId", ""),
                                verifiedMeaning = meaning,
                                partOfSpeech = obj.optString("partOfSpeech", "")
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun findBestContextualMatch(
        token: String,
        neighborTokens: Set<String>,
        direction: LanguageDirection,
        entries: List<DictionaryEntryWithDetails>,
        seenEntryIds: Set<String>
    ): ContextualWordMatch? {
        val stems = MorphologyNormalizer.extractCandidateStems(token, direction)
        var bestEntry: DictionaryEntryWithDetails? = null
        var bestReason = ""
        var bestEntryScore = Int.MIN_VALUE

        for (entry in entries) {
            if (entry.entry.id in seenEntryIds) continue
            val normHw = entry.entry.normalizedHeadword
            val scoreAndReason: Pair<Int, String>? = when {
                normHw == token -> 100 to "Word match for '$token'"
                entry.entry.searchableForms.contains("|$token|") ->
                    92 to "Inflected form of '${entry.entry.headword}'"
                stems.any { it != token && it == normHw } -> {
                    val matchedStem = stems.first { it != token && it == normHw }
                    88 to "Root '$matchedStem' from '$token'"
                }
                entry.translations.any { MorphologyNormalizer.normalizeTerm(it.translatedWord) == token } ->
                    70 to "Equivalent match for '$token'"
                else -> null
            }
            if (scoreAndReason != null && scoreAndReason.first > bestEntryScore) {
                bestEntryScore = scoreAndReason.first
                bestEntry = entry
                bestReason = scoreAndReason.second
            }
        }

        val chosen = bestEntry ?: return null
        val bestSense = scoreBestSense(chosen, neighborTokens, token)
        val contextBoost = if (bestSense != null && neighborTokens.isNotEmpty()) {
            senseOverlapCount(chosen, bestSense, neighborTokens) * 5
        } else 0
        val finalReason = if (contextBoost > 0 && bestSense != null) {
            "$bestReason • Context points to '${bestSense.primaryTranslation}'"
        } else {
            bestReason
        }
        return ContextualWordMatch(
            keyword = token,
            entry = chosen,
            bestSense = bestSense,
            matchReason = finalReason,
            score = bestEntryScore + contextBoost
        )
    }

    fun scoreBestSense(
        entry: DictionaryEntryWithDetails,
        neighborTokens: Set<String>,
        queryToken: String = ""
    ): WordDefinitionEntity? {
        val defs = entry.definitions.sortedBy { it.senseNumber }
        if (defs.isEmpty()) return null
        if (defs.size == 1 || neighborTokens.isEmpty()) return defs.first()

        return defs.maxByOrNull { def ->
            var score = senseOverlapCount(entry, def, neighborTokens) * 10
            if (queryToken.isNotBlank() &&
                def.primaryTranslation.contains(queryToken, ignoreCase = true)
            ) {
                score += 6
            }
            // Domain heuristics for polysemous bilingual context words
            val ctxTokens = neighborTokens.map { it.lowercase() }.toSet()
            val defText = "${def.definitionText} ${def.contextUsage} ${def.primaryTranslation} ${def.partOfSpeech}".lowercase()
            score += contextDomainAffinityBonus(ctxTokens, defText)
            score
        } ?: defs.first()
    }

    private fun senseOverlapCount(
        entry: DictionaryEntryWithDetails,
        def: WordDefinitionEntity,
        neighborTokens: Set<String>
    ): Int {
        if (neighborTokens.isEmpty()) return 0
        val senseExamples = entry.examples.filter { it.senseNumber == def.senseNumber }
            .joinToString(" ") { "${it.sourceSentence} ${it.translatedSentence}" }
        val senseText = listOf(
            def.definitionText,
            def.contextUsage,
            def.primaryTranslation,
            senseExamples
        ).joinToString(" ").lowercase()
        val senseWords = tokenize(senseText).toSet()
        return neighborTokens.count { token ->
            token.length >= 3 && (token in senseWords || senseText.contains(token))
        }
    }

    private fun contextDomainAffinityBonus(ctxTokens: Set<String>, defText: String): Int {
        var bonus = 0
        val pairs = listOf(
            setOf("hand", "turn", "left", "side", "corner", "street") to setOf("direction", "kanan", "opposite of left"),
            setOf("answer", "correct", "true", "wrong", "fact") to setOf("correct", "tama", "accurate", "moral"),
            setOf("human", "legal", "law", "freedom", "vote", "citizen") to setOf("entitlement", "karapatan", "legal", "freedom"),
            setOf("spicy", "chili", "pepper", "sauce", "curry", "sisig", "sili") to setOf("spicy", "maanghang", "pungent"),
            setOf("weather", "sun", "fever", "water", "coffee", "soup", "day") to setOf("temperature", "mainit", "heat", "warm"),
            setOf("pinto", "door", "window", "bintana", "store", "tindahan") to setOf("open", "not closed", "buksan"),
            setOf("umaga", "gabi", "morning", "tomorrow", "meeting", "usap") to setOf("tomorrow", "next day"),
            setOf("money", "account", "deposit", "loan", "withdraw") to setOf("financial", "bangko"),
            setOf("river", "water", "shore", "stream") to setOf("edge", "pampang", "river")
        )
        for ((triggers, targetHints) in pairs) {
            if (ctxTokens.any { it in triggers } && targetHints.any { it in defText }) {
                bonus += 12
            }
        }
        return bonus
    }

    private fun extractKeywords(tokens: List<String>, direction: LanguageDirection): List<String> {
        val stops = if (direction == LanguageDirection.EN_TO_TL) {
            stopWordsEn + stopWordsTl
        } else {
            stopWordsTl + stopWordsEn
        }
        val contentTokens = tokens.filter { it.length >= 2 && it !in stops }.distinct()
        return if (contentTokens.isNotEmpty()) contentTokens else tokens.distinct()
    }

    private fun tokenize(input: String): List<String> {
        return MorphologyNormalizer.normalizeTerm(input)
            .replace(Regex("[^a-z0-9\\-\\s]"), " ")
            .split(Regex("\\s+"))
            .map { it.trim('-') }
            .filter { it.isNotEmpty() }
    }

    private fun computeSpellingSuggestions(
        queries: List<String>,
        headwords: List<String>
    ): List<String> {
        val candidates = mutableListOf<Pair<String, Int>>()
        val distinctHeadwords = headwords.distinct()
        for (q in queries) {
            val maxDist = if (q.length <= 4) 1 else 2
            for (hw in distinctHeadwords) {
                val normHw = MorphologyNormalizer.normalizeTerm(hw)
                if (normHw == q) continue
                val dist = damerauLevenshtein(q, normHw)
                if (dist <= maxDist) {
                    candidates.add(hw to dist)
                }
            }
        }
        return candidates
            .sortedWith(compareBy<Pair<String, Int>> { it.second }.thenBy { it.first })
            .map { it.first }
            .distinct()
            .take(6)
    }

    private fun damerauLevenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val d = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) d[i][0] = i
        for (j in 0..b.length) d[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var best = minOf(
                    d[i - 1][j] + 1,
                    d[i][j - 1] + 1,
                    d[i - 1][j - 1] + cost
                )
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    best = minOf(best, d[i - 2][j - 2] + 1)
                }
                d[i][j] = best
            }
        }
        return d[a.length][b.length]
    }
}
