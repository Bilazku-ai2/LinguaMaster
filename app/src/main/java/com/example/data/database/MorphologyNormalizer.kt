package com.example.data.database

import com.example.data.preferences.LanguageDirection

data class SearchQueryProfile(
    val exact: String,
    val primaryStem: String,
    val formLikePattern: String,
    val prefixPattern: String,
    val containsPattern: String,
    val candidateStems: List<String>
)

object MorphologyNormalizer {

    private val irregularEnglish = mapOf(
        "better" to "good",
        "best" to "good",
        "worse" to "bad",
        "worst" to "bad",
        "lit" to "light",
        "spoke" to "speak",
        "spoken" to "speak",
        "wrote" to "write",
        "written" to "write",
        "gave" to "give",
        "given" to "give",
        "took" to "take",
        "taken" to "take",
        "ate" to "eat",
        "eaten" to "eat",
        "slept" to "sleep",
        "ran" to "run",
        "understood" to "understand",
        "learnt" to "learn",
        "analyses" to "analysis",
        "families" to "family",
        "went" to "go",
        "gone" to "go",
        "came" to "come",
        "saw" to "see",
        "seen" to "see",
        "made" to "make",
        "knew" to "know",
        "known" to "know",
        "thought" to "think",
        "said" to "say",
        "told" to "tell",
        "found" to "find",
        "kept" to "keep",
        "stood" to "stand",
        "heard" to "hear",
        "bought" to "buy",
        "brought" to "bring",
        "taught" to "teach",
        "felt" to "feel",
        "left" to "leave",
        "lost" to "lose",
        "met" to "meet",
        "paid" to "pay",
        "sent" to "send",
        "spent" to "spend",
        "built" to "build",
        "held" to "hold",
        "fell" to "fall",
        "fallen" to "fall",
        "drew" to "draw",
        "drawn" to "draw",
        "bore" to "bear",
        "borne" to "bear",
        "children" to "child",
        "people" to "person",
        "feet" to "foot",
        "teeth" to "tooth",
        "men" to "man",
        "women" to "woman",
        "leaves" to "leaf",
        "lives" to "life",
        "knives" to "knife",
        "wives" to "wife",
        "held" to "hold",
        "began" to "begin",
        "begun" to "begin",
        "broke" to "break",
        "broken" to "break",
        "chose" to "choose",
        "chosen" to "choose",
        "became" to "become",
        "drank" to "drink",
        "drunk" to "drink",
        "drove" to "drive",
        "driven" to "drive",
        "flew" to "fly",
        "flown" to "fly",
        "forgot" to "forget",
        "forgotten" to "forget",
        "grew" to "grow",
        "grown" to "grow",
        "hid" to "hide",
        "hidden" to "hide",
        "rode" to "ride",
        "ridden" to "ride",
        "rang" to "ring",
        "rung" to "ring",
        "rose" to "rise",
        "risen" to "rise",
        "sang" to "sing",
        "sung" to "sing",
        "sat" to "sit",
        "swam" to "swim",
        "swum" to "swim",
        "threw" to "throw",
        "thrown" to "throw",
        "wore" to "wear",
        "worn" to "wear",
        "won" to "win",
        "caught" to "catch",
        "fought" to "fight",
        "mice" to "mouse",
        "geese" to "goose"
    )

    private val tagalogPrefixes = listOf(
        "pinakama", "makikipag", "nakikipag", "pakikipag", "pagpapa", "ipagpa",
        "nakapag", "makapag", "pakiki", "nakiki", "makiki", "pinaka", "ipinag",
        "magpa", "nagpa", "nagka", "magka", "pagka", "pinag", "nagsi", "magsi",
        "naka", "maka", "maki", "paki", "ipag", "pina", "kaka", "ika", "ipa",
        "pag-", "mag-", "nag-", "pang-", "mang-", "nang-",
        "pang", "mang", "nang", "mag", "nag", "pag", "mam", "nam", "pam",
        "man", "nan", "pan", "ma", "na", "ka", "pa", "i"
    )

    fun buildQueryProfile(rawQuery: String, direction: LanguageDirection): SearchQueryProfile {
        val exact = normalizeTerm(rawQuery)
        val candidates = extractCandidateStems(exact, direction)
        val stem = candidates.firstOrNull { it != exact }.orEmpty()
        return SearchQueryProfile(
            exact = exact,
            primaryStem = stem,
            formLikePattern = if (exact.isBlank()) "" else "%|$exact|%",
            prefixPattern = "$exact%",
            containsPattern = "%$exact%",
            candidateStems = candidates
        )
    }

    fun normalizeTerm(input: String): String {
        return input.trim().lowercase()
            .replace("á", "a").replace("à", "a").replace("â", "a")
            .replace("é", "e").replace("è", "e").replace("ê", "e")
            .replace("í", "i").replace("ì", "i").replace("î", "i")
            .replace("ó", "o").replace("ò", "o").replace("ô", "o")
            .replace("ú", "u").replace("ù", "u").replace("û", "u").replace("ü", "u")
            .replace("ñ", "n")
            .replace(Regex("\\s+"), " ")
    }

    fun extractCandidateStems(normalizedQuery: String, direction: LanguageDirection): List<String> {
        if (normalizedQuery.isBlank()) return emptyList()
        val stems = linkedSetOf(normalizedQuery)
        if (direction == LanguageDirection.EN_TO_TL) {
            extractEnglishStems(normalizedQuery, stems)
        } else {
            extractTagalogStems(normalizedQuery, stems)
        }
        return stems.filter { it.length >= 2 }.toList()
    }

    private fun extractEnglishStems(word: String, out: MutableSet<String>) {
        irregularEnglish[word]?.let { out.add(it) }
        if (word.endsWith("ies") && word.length > 4) {
            out.add(word.dropLast(3) + "y")
        }
        if (word.endsWith("ied") && word.length > 4) {
            out.add(word.dropLast(3) + "y")
        }
        if (word.endsWith("ves") && word.length > 4) {
            out.add(word.dropLast(3) + "f")
            out.add(word.dropLast(3) + "fe")
        }
        if (word.endsWith("es") && word.length > 4) {
            out.add(word.dropLast(2))
        }
        if (word.endsWith("s") && !word.endsWith("ss") && word.length > 3) {
            out.add(word.dropLast(1))
        }
        if (word.endsWith("ing") && word.length > 5) {
            val base = word.dropLast(3)
            out.add(base)
            out.add(base + "e")
            if (base.length >= 2 && base.last() == base[base.length - 2]) {
                out.add(base.dropLast(1))
            }
        }
        if (word.endsWith("ed") && word.length > 4) {
            val base = word.dropLast(2)
            out.add(base)
            out.add(base + "e")
            if (base.length >= 2 && base.last() == base[base.length - 2]) {
                out.add(base.dropLast(1))
            }
        }
        if (word.endsWith("er") && word.length > 4) {
            val base = word.dropLast(2)
            out.add(base)
            out.add(base + "e")
            if (base.length >= 2 && base.last() == base[base.length - 2]) {
                out.add(base.dropLast(1))
            }
        }
        if (word.endsWith("est") && word.length > 5) {
            val base = word.dropLast(3)
            out.add(base)
            out.add(base + "e")
            if (base.length >= 2 && base.last() == base[base.length - 2]) {
                out.add(base.dropLast(1))
            }
        }
        if (word.endsWith("ly") && word.length > 4) {
            out.add(word.dropLast(2))
            if (word.endsWith("ily") && word.length > 5) {
                out.add(word.dropLast(3) + "y")
            }
        }
    }

    private fun extractTagalogStems(phrase: String, out: MutableSet<String>) {
        var current = phrase
        if (current.startsWith("mga ")) {
            current = current.removePrefix("mga ").trim()
            if (current.isNotEmpty()) out.add(current)
        }
        // Hyphenated full reduplication (e.g., araw-araw -> araw)
        if ('-' in current) {
            val parts = current.split("-")
            if (parts.size == 2 && parts[0] == parts[1] && parts[0].length >= 2) {
                out.add(parts[0])
            }
        }
        if (current.endsWith("ng") && current.length > 4 && !current.endsWith("ang") && !current.endsWith("ong")) {
            val withoutNg = current.dropLast(2)
            if (withoutNg.length >= 3) out.add(withoutNg)
        } else if (current.endsWith("ng") && current.length > 4) {
            out.add(current.dropLast(2))
        }

        val workList = out.toList()
        for (token in workList) {
            addInfixStrippedCandidates(token, out)
            for (prefix in tagalogPrefixes) {
                if (token.startsWith(prefix) && token.length - prefix.length >= 3) {
                    val remainder = token.removePrefix(prefix).trimStart('-')
                    out.add(remainder)
                    stripCvReduplication(remainder)?.let { out.add(it) }
                    addSuffixStrippedCandidates(remainder, out)
                    stripCvReduplication(remainder)?.let { red -> addSuffixStrippedCandidates(red, out) }
                    // Nasal assimilation reconstruction (mam/pam -> b/p; man/pan -> d/l/r/s/t; mang/pang -> k)
                    if (prefix in setOf("mam", "nam", "pam")) {
                        out.add("b$remainder")
                        out.add("p$remainder")
                        addSuffixStrippedCandidates("b$remainder", out)
                        addSuffixStrippedCandidates("p$remainder", out)
                    } else if (prefix in setOf("man", "nan", "pan")) {
                        listOf("d", "l", "s", "t").forEach { c ->
                            out.add("$c$remainder")
                            addSuffixStrippedCandidates("$c$remainder", out)
                        }
                    } else if (prefix in setOf("mang", "nang", "pang")) {
                        out.add("k$remainder")
                        addSuffixStrippedCandidates("k$remainder", out)
                    }
                }
            }
            stripCvReduplication(token)?.let { out.add(it) }
            addSuffixStrippedCandidates(token, out)
        }
    }

    private fun addInfixStrippedCandidates(token: String, out: MutableSet<String>) {
        val umIdx = token.indexOf("um")
        if (umIdx in 0..1 && token.length >= 5) {
            val noUm = token.removeRange(umIdx, umIdx + 2)
            out.add(noUm)
            stripCvReduplication(noUm)?.let { out.add(it) }
            addSuffixStrippedCandidates(noUm, out)
        }
        val inIdx = token.indexOf("in")
        if (inIdx in 0..1 && token.length >= 5) {
            val noIn = token.removeRange(inIdx, inIdx + 2)
            out.add(noIn)
            stripCvReduplication(noIn)?.let { out.add(it) }
            addSuffixStrippedCandidates(noIn, out)
        }
    }

    private fun addSuffixStrippedCandidates(token: String, out: MutableSet<String>) {
        listOf("han", "hin", "an", "in").forEach { suffix ->
            if (token.endsWith(suffix) && token.length - suffix.length >= 3) {
                val base = token.dropLast(suffix.length)
                out.add(base)
                // Tagalog morphophonemic alternation: 'o' in final syllable raises to 'u' before -an/-in (tulong -> tulungan, inom -> inumin)
                val lastVowelIdx = base.indexOfLast { it in "aeiou" }
                if (lastVowelIdx >= 0 && base[lastVowelIdx] == 'u') {
                    out.add(base.substring(0, lastVowelIdx) + "o" + base.substring(lastVowelIdx + 1))
                }
            }
        }
    }

    private fun stripCvReduplication(token: String): String? {
        if (token.length < 4) return null
        if (token[0] == token[1] && token[0] in "aeiou") {
            return token.substring(1)
        }
        if (token.length >= 5 && token[0] == token[2] && token[1] == token[3]) {
            return token.substring(2)
        }
        return null
    }
}
