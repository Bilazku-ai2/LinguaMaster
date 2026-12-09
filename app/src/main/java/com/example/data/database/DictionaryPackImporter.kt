package com.example.data.database

import android.content.Context
import com.example.data.database.dao.DictionaryDao
import com.example.data.database.entities.AntonymEntity
import com.example.data.database.entities.DictionaryEntryEntity
import com.example.data.database.entities.DownloadedDictionaryPackEntity
import com.example.data.database.entities.ExampleSentenceEntity
import com.example.data.database.entities.PronunciationEntity
import com.example.data.database.entities.SynonymEntity
import com.example.data.database.entities.TranslationEntity
import com.example.data.database.entities.UsageNoteEntity
import com.example.data.database.entities.WordDefinitionEntity
import com.example.data.preferences.LanguageDirection
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

data class PackImportResult(
    val packId: String,
    val packName: String,
    val version: String,
    val importedCount: Int,
    val skippedDuplicates: Int,
    val wasUpdate: Boolean
)

data class AvailableBundledPack(
    val assetFileName: String,
    val packId: String,
    val name: String,
    val version: String,
    val languageDirection: String,
    val sourceAttribution: String,
    val licenseInfo: String,
    val entryCount: Int
)

class DictionaryPackImporter(private val dao: DictionaryDao) {

    fun listAvailableAssetPacks(context: Context): List<AvailableBundledPack> {
        val assetFiles = runCatching { context.assets.list("packs")?.toList().orEmpty() }
            .getOrDefault(emptyList())
            .filter { it.endsWith(".json") }
            .sorted()

        return assetFiles.mapNotNull { fileName ->
            runCatching {
                val jsonText = context.assets.open("packs/$fileName").bufferedReader().use { it.readText() }
                val root = JSONObject(jsonText)
                val entries = root.getJSONArray("entries")
                AvailableBundledPack(
                    assetFileName = fileName,
                    packId = root.getString("pack_id"),
                    name = root.getString("name"),
                    version = root.getString("version"),
                    languageDirection = root.getString("language_direction"),
                    sourceAttribution = root.getString("source_attribution"),
                    licenseInfo = root.getString("license_info"),
                    entryCount = entries.length()
                )
            }.getOrNull()
        }
    }

    fun findMatchingAssetPacksForTerm(
        context: Context,
        query: String,
        direction: LanguageDirection,
        installedPackIds: Set<String>
    ): List<AvailableBundledPack> {
        val profile = MorphologyNormalizer.buildQueryProfile(query, direction)
        if (profile.exact.isBlank()) return emptyList()

        val assetFiles = runCatching { context.assets.list("packs")?.toList().orEmpty() }
            .getOrDefault(emptyList())
            .filter { it.endsWith(".json") }
            .sorted()

        return assetFiles.mapNotNull { fileName ->
            runCatching {
                val jsonText = context.assets.open("packs/$fileName").bufferedReader().use { it.readText() }
                val root = JSONObject(jsonText)
                val packId = root.getString("pack_id")
                if (packId in installedPackIds) return@runCatching null

                val entries = root.getJSONArray("entries")
                var matched = false
                for (i in 0 until entries.length()) {
                    val obj = entries.optJSONObject(i) ?: continue
                    val lang = obj.optString("language", "").trim().lowercase()
                    val headwordNorm = normalizeSearchTerm(obj.optString("headword", ""))
                    val searchableForms = buildSearchableForms(
                        headword = obj.optString("headword", ""),
                        inflections = obj.optString("inflections", ""),
                        commonPhrases = obj.optString("common_phrases", ""),
                        extraForms = obj.optString("searchable_forms", "")
                            .split(",")
                            .map { it.trim() }
                            .filter { it.isNotBlank() }
                    )

                    val candidateMatch = headwordNorm == profile.exact ||
                        profile.candidateStems.any { stem -> headwordNorm == stem } ||
                        searchableForms.contains("|${profile.exact}|") ||
                        (profile.exact.length >= 3 && headwordNorm.startsWith(profile.exact))

                    if (candidateMatch && (lang == direction.sourceLang || headwordNorm == profile.exact)) {
                        matched = true
                        break
                    }
                }

                if (!matched) return@runCatching null

                AvailableBundledPack(
                    assetFileName = fileName,
                    packId = packId,
                    name = root.getString("name"),
                    version = root.getString("version"),
                    languageDirection = root.getString("language_direction"),
                    sourceAttribution = root.getString("source_attribution"),
                    licenseInfo = root.getString("license_info"),
                    entryCount = entries.length()
                )
            }.getOrNull()
        }
    }

    suspend fun importFromAsset(context: Context, assetFileName: String): Result<PackImportResult> {
        return runCatching {
            val jsonText = context.assets.open("packs/$assetFileName").bufferedReader().use { it.readText() }
            importFromJsonString(jsonText).getOrThrow()
        }
    }

    suspend fun importFromJsonString(rawJson: String): Result<PackImportResult> {
        return runCatching {
            val root = JSONObject(rawJson.trim())

            val packId = root.optString("pack_id").trim()
            val name = root.optString("name").trim()
            val version = root.optString("version").trim()
            val languageDirection = root.optString("language_direction").trim()
            val sourceAttribution = root.optString("source_attribution").trim()
            val licenseInfo = root.optString("license_info").trim()
            val declaredChecksum = root.optString("checksum_sha256").trim()
            val entriesArray = root.optJSONArray("entries")
                ?: throw IllegalArgumentException("Invalid dictionary pack: missing 'entries' array.")

            require(packId.isNotBlank() && packId.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
                "Invalid pack_id format."
            }
            require(name.isNotBlank() && version.isNotBlank()) {
                "Dictionary pack must specify name and version."
            }
            require(sourceAttribution.isNotBlank() && licenseInfo.isNotBlank()) {
                "Dictionary pack must include source attribution and license information."
            }
            require(entriesArray.length() > 0) {
                "Dictionary pack contains no entries."
            }

            // Data integrity check via SHA-256 of canonical entries payload
            val computedChecksum = sha256Hex(entriesArray.toString())
            if (declaredChecksum.isNotBlank() && declaredChecksum != "verified-local") {
                require(declaredChecksum.equals(computedChecksum, ignoreCase = true)) {
                    "Data integrity verification failed: SHA-256 checksum mismatch."
                }
            }

            val existingPack = dao.getPackById(packId)
            val isUpdate = existingPack != null
            if (existingPack != null) {
                if (compareSemanticVersions(version, existingPack.version) < 0) {
                    throw IllegalStateException(
                        "Installed version (${existingPack.version}) is newer than pack version ($version)."
                    )
                }
            }

            val existingIds = if (isUpdate) {
                dao.getEntryIdsExcludingPack(packId).toMutableSet()
            } else {
                dao.getAllEntryIds().toMutableSet()
            }
            val existingHeadwordLangKeys = if (isUpdate) {
                dao.getHeadwordLanguageKeysExcludingPack(packId).toMutableSet()
            } else {
                dao.getAllHeadwordLanguageKeys().toMutableSet()
            }
            val entries = mutableListOf<DictionaryEntryEntity>()
            val definitions = mutableListOf<WordDefinitionEntity>()
            val translations = mutableListOf<TranslationEntity>()
            val examples = mutableListOf<ExampleSentenceEntity>()
            val synonyms = mutableListOf<SynonymEntity>()
            val antonyms = mutableListOf<AntonymEntity>()
            val pronunciations = mutableListOf<PronunciationEntity>()
            val usageNotes = mutableListOf<UsageNoteEntity>()
            var skippedDuplicates = 0

            for (i in 0 until entriesArray.length()) {
                val obj = entriesArray.getJSONObject(i)
                val id = obj.optString("id").trim()
                val headword = obj.optString("headword").trim()
                val language = obj.optString("language").trim().lowercase()
                val targetLanguage = obj.optString("target_language").trim().lowercase()
                val partOfSpeech = obj.optString("part_of_speech").trim()

                if (id.isBlank() || headword.isBlank() || language !in listOf("en", "tl") ||
                    targetLanguage !in listOf("en", "tl") || partOfSpeech.isBlank()
                ) {
                    throw IllegalArgumentException("Malformed entry at index $i.")
                }

                val sensesArr = obj.optJSONArray("senses")
                    ?: throw IllegalArgumentException("Entry '$id' at index $i is missing 'senses'.")
                if (sensesArr.length() == 0) {
                    throw IllegalArgumentException("Entry '$id' at index $i must contain at least one sense.")
                }

                val normalizedHw = normalizeSearchTerm(headword)
                val headwordLangKey = "$normalizedHw|$language"

                // Duplicate detection across other packs by BOTH entry ID and (normalizedHeadword, language)
                if (existingIds.contains(id) || existingHeadwordLangKeys.contains(headwordLangKey)) {
                    skippedDuplicates++
                    continue
                }
                existingIds.add(id)
                existingHeadwordLangKeys.add(headwordLangKey)

                val inflections = obj.optString("inflections", "")
                val commonPhrases = obj.optString("common_phrases", "")
                val relatedWords = obj.optString("related_words", "")
                val extraForms = obj.optString("searchable_forms", "")
                    .split(",")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }

                val searchableForms = buildSearchableForms(
                    headword = headword,
                    inflections = inflections,
                    commonPhrases = commonPhrases,
                    extraForms = extraForms
                )

                entries.add(
                    DictionaryEntryEntity(
                        id = id,
                        headword = headword,
                        normalizedHeadword = normalizedHw,
                        language = language,
                        targetLanguage = targetLanguage,
                        partOfSpeech = partOfSpeech,
                        register = obj.optString("register", "Standard"),
                        inflections = inflections,
                        commonPhrases = commonPhrases,
                        sourceAttribution = obj.optString("source_attribution", sourceAttribution),
                        packId = packId,
                        isWordOfDay = false,
                        isDailyVocab = obj.optBoolean("is_daily_vocab", false),
                        relatedWords = relatedWords,
                        searchableForms = searchableForms
                    )
                )

                for (s in 0 until sensesArr.length()) {
                    val senseObj = sensesArr.getJSONObject(s)
                    val senseNumber = senseObj.optInt("sense_number", s + 1)
                    val sensePos = senseObj.optString("part_of_speech", partOfSpeech).trim().ifBlank { partOfSpeech }
                    val definition = senseObj.getString("definition").trim()
                    val primaryTranslation = senseObj.getString("primary_translation").trim()
                    require(definition.isNotBlank() && primaryTranslation.isNotBlank()) {
                        "Entry '$id' sense $senseNumber has blank definition or primary_translation."
                    }
                    val registerLabel = senseObj.optString("register", "Standard")
                    val contextUsage = senseObj.optString("context_usage", "")

                    definitions.add(
                        WordDefinitionEntity(
                            entryId = id,
                            senseNumber = senseNumber,
                            partOfSpeech = sensePos,
                            definitionText = definition,
                            primaryTranslation = primaryTranslation,
                            registerLabel = registerLabel,
                            contextUsage = contextUsage
                        )
                    )
                    translations.add(
                        TranslationEntity(
                            entryId = id,
                            senseNumber = senseNumber,
                            translatedWord = primaryTranslation,
                            meaningNote = "Primary meaning (Sense $senseNumber)",
                            isPrimary = true,
                            registerLabel = registerLabel
                        )
                    )

                    val alts = senseObj.optJSONArray("alternative_translations")
                    if (alts != null) {
                        for (a in 0 until alts.length()) {
                            val altWord = alts.optString(a).trim()
                            if (altWord.isNotBlank()) {
                                translations.add(
                                    TranslationEntity(
                                        entryId = id,
                                        senseNumber = senseNumber,
                                        translatedWord = altWord,
                                        meaningNote = "Alternative equivalent",
                                        isPrimary = false,
                                        registerLabel = registerLabel
                                    )
                                )
                            }
                        }
                    }

                    val exArr = senseObj.optJSONArray("examples")
                    if (exArr != null) {
                        for (e in 0 until exArr.length()) {
                            val exObj = exArr.getJSONObject(e)
                            val exSource = exObj.getString("source").trim()
                            val exTranslated = exObj.getString("translated").trim()
                            require(exSource.isNotBlank() && exTranslated.isNotBlank()) {
                                "Entry '$id' sense $senseNumber has blank example sentence."
                            }
                            examples.add(
                                ExampleSentenceEntity(
                                    entryId = id,
                                    senseNumber = senseNumber,
                                    sourceSentence = exSource,
                                    translatedSentence = exTranslated,
                                    registerLabel = exObj.optString("register", registerLabel)
                                )
                            )
                        }
                    }

                    val synArr = senseObj.optJSONArray("synonyms")
                    if (synArr != null) {
                        for (k in 0 until synArr.length()) {
                            val syn = synArr.optString(k).trim()
                            if (syn.isNotBlank()) {
                                synonyms.add(SynonymEntity(entryId = id, senseNumber = senseNumber, word = syn))
                            }
                        }
                    }

                    val antArr = senseObj.optJSONArray("antonyms")
                    if (antArr != null) {
                        for (k in 0 until antArr.length()) {
                            val ant = antArr.optString(k).trim()
                            if (ant.isNotBlank()) {
                                antonyms.add(AntonymEntity(entryId = id, senseNumber = senseNumber, word = ant))
                            }
                        }
                    }
                }

                val pronObj = obj.optJSONObject("pronunciation")
                if (pronObj != null) {
                    val ipaValue = pronObj.optString("ipa", "").takeIf { it.isNotBlank() }
                    val isVerified = pronObj.optBoolean("is_ipa_verified", false) && ipaValue != null
                    pronunciations.add(
                        PronunciationEntity(
                            entryId = id,
                            ipa = if (isVerified) ipaValue else null,
                            syllabication = pronObj.optString("syllabication", ""),
                            localeTag = pronObj.optString("locale_tag", if (language == "en") "en-US" else "fil-PH"),
                            isIpaVerified = isVerified
                        )
                    )
                }

                val notesArr = obj.optJSONArray("usage_notes")
                if (notesArr != null) {
                    for (n in 0 until notesArr.length()) {
                        val noteObj = notesArr.getJSONObject(n)
                        val noteText = noteObj.getString("note").trim()
                        if (noteText.isNotBlank()) {
                            usageNotes.add(
                                UsageNoteEntity(
                                    entryId = id,
                                    category = noteObj.optString("category", "Usage"),
                                    noteText = noteText
                                )
                            )
                        }
                    }
                }
            }

            dao.replacePackBundle(
                packId = packId,
                deleteExistingForPack = isUpdate,
                entries = entries,
                definitions = definitions,
                translations = translations,
                examples = examples,
                synonyms = synonyms,
                antonyms = antonyms,
                pronunciations = pronunciations,
                usageNotes = usageNotes,
                pack = DownloadedDictionaryPackEntity(
                    packId = packId,
                    name = name,
                    version = version,
                    languageDirection = languageDirection,
                    sourceAttribution = sourceAttribution,
                    licenseInfo = licenseInfo,
                    entryCount = entries.size,
                    checksumSha256 = computedChecksum,
                    installedAt = System.currentTimeMillis(),
                    isBundled = false
                )
            )

            PackImportResult(
                packId = packId,
                packName = name,
                version = version,
                importedCount = entries.size,
                skippedDuplicates = skippedDuplicates,
                wasUpdate = isUpdate
            )
        }
    }

    companion object {
        private val SEARCHABLE_STOPWORDS = setOf(
            "the", "and", "for", "with", "verb", "noun", "adj", "adv",
            "plural", "singular", "comparative", "superlative", "root",
            "forms", "focus", "actor", "object", "completed", "progressive",
            "future", "past", "verbal", "kwf", "spelling", "variants", "common"
        )

        fun normalizeSearchTerm(input: String): String =
            MorphologyNormalizer.normalizeTerm(input)

        fun buildSearchableForms(
            headword: String,
            inflections: String = "",
            commonPhrases: String = "",
            extraForms: List<String> = emptyList()
        ): String {
            val tokens = linkedSetOf<String>()
            val normHeadword = normalizeSearchTerm(headword)
            if (normHeadword.isNotBlank()) tokens.add(normHeadword)

            extraForms.forEach { form ->
                val norm = normalizeSearchTerm(form)
                if (norm.length >= 2) tokens.add(norm)
            }

            inflections.split(Regex("[,;•()/\\\\:\\s]+"))
                .map { normalizeSearchTerm(it) }
                .filter { it.length >= 3 && it !in SEARCHABLE_STOPWORDS }
                .forEach { tokens.add(it) }

            commonPhrases.split(Regex("[;()]"))
                .map { normalizeSearchTerm(it) }
                .filter { it.length >= 3 }
                .forEach { tokens.add(it) }

            return if (tokens.isEmpty()) "" else "|${tokens.joinToString("|")}|"
        }

        fun sha256Hex(input: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }

        fun compareSemanticVersions(a: String, b: String): Int {
            val partsA = a.split(".").map { it.toIntOrNull() ?: 0 }
            val partsB = b.split(".").map { it.toIntOrNull() ?: 0 }
            val maxLen = maxOf(partsA.size, partsB.size)
            for (i in 0 until maxLen) {
                val va = partsA.getOrElse(i) { 0 }
                val vb = partsB.getOrElse(i) { 0 }
                if (va != vb) return va.compareTo(vb)
            }
            return 0
        }
    }
}
