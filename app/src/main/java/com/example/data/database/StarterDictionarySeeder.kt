package com.example.data.database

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

object StarterDictionarySeeder {

    const val STARTER_PACK_ID = "kwf_starter_core_v1"
    const val STARTER_PACK_VERSION = "1.1.0"

    suspend fun ensureSeeded(dao: DictionaryDao) {
        val existingPack = dao.getPackById(STARTER_PACK_ID)
        val hasAnyEntries = dao.getEntryCount() > 0
        if (hasAnyEntries && existingPack != null &&
            DictionaryPackImporter.compareSemanticVersions(existingPack.version, STARTER_PACK_VERSION) >= 0
        ) {
            return
        }

        val seeds = buildEnglishStarterSeeds() + buildTagalogStarterSeeds()
        val entries = mutableListOf<DictionaryEntryEntity>()
        val definitions = mutableListOf<WordDefinitionEntity>()
        val translations = mutableListOf<TranslationEntity>()
        val examples = mutableListOf<ExampleSentenceEntity>()
        val synonyms = mutableListOf<SynonymEntity>()
        val antonyms = mutableListOf<AntonymEntity>()
        val pronunciations = mutableListOf<PronunciationEntity>()
        val usageNotes = mutableListOf<UsageNoteEntity>()

        for (seed in seeds) {
            val searchable = DictionaryPackImporter.buildSearchableForms(
                headword = seed.headword,
                inflections = seed.inflections,
                commonPhrases = seed.commonPhrases,
                extraForms = seed.extraSearchForms
            )
            entries.add(
                DictionaryEntryEntity(
                    id = seed.id,
                    headword = seed.headword,
                    normalizedHeadword = DictionaryPackImporter.normalizeSearchTerm(seed.headword),
                    language = seed.language,
                    targetLanguage = seed.targetLanguage,
                    partOfSpeech = seed.partOfSpeech,
                    register = seed.register,
                    inflections = seed.inflections,
                    commonPhrases = seed.commonPhrases,
                    sourceAttribution = seed.sourceAttribution,
                    packId = STARTER_PACK_ID,
                    isWordOfDay = seed.isWordOfDay,
                    isDailyVocab = seed.isDailyVocab,
                    relatedWords = seed.relatedWords,
                    searchableForms = searchable
                )
            )

            pronunciations.add(
                PronunciationEntity(
                    entryId = seed.id,
                    ipa = if (seed.isIpaVerified) seed.ipa else null,
                    syllabication = seed.syllabication,
                    localeTag = if (seed.language == "en") "en-US" else "fil-PH",
                    isIpaVerified = seed.isIpaVerified
                )
            )

            for (sense in seed.senses) {
                definitions.add(
                    WordDefinitionEntity(
                        entryId = seed.id,
                        senseNumber = sense.senseNumber,
                        partOfSpeech = sense.partOfSpeech,
                        definitionText = sense.definition,
                        primaryTranslation = sense.primaryTranslation,
                        registerLabel = sense.register,
                        contextUsage = sense.contextUsage
                    )
                )
                translations.add(
                    TranslationEntity(
                        entryId = seed.id,
                        senseNumber = sense.senseNumber,
                        translatedWord = sense.primaryTranslation,
                        meaningNote = "Primary meaning (Sense ${sense.senseNumber})",
                        isPrimary = true,
                        registerLabel = sense.register
                    )
                )
                sense.alternatives.forEach { alt ->
                    translations.add(
                        TranslationEntity(
                            entryId = seed.id,
                            senseNumber = sense.senseNumber,
                            translatedWord = alt,
                            meaningNote = "Alternative equivalent",
                            isPrimary = false,
                            registerLabel = sense.register
                        )
                    )
                }
                sense.examples.forEach { (src, tr) ->
                    examples.add(
                        ExampleSentenceEntity(
                            entryId = seed.id,
                            senseNumber = sense.senseNumber,
                            sourceSentence = src,
                            translatedSentence = tr,
                            registerLabel = sense.register
                        )
                    )
                }
                sense.synonyms.forEach { syn ->
                    synonyms.add(SynonymEntity(entryId = seed.id, senseNumber = sense.senseNumber, word = syn))
                }
                sense.antonyms.forEach { ant ->
                    antonyms.add(AntonymEntity(entryId = seed.id, senseNumber = sense.senseNumber, word = ant))
                }
            }

            seed.usageNotes.forEach { (cat, note) ->
                usageNotes.add(UsageNoteEntity(entryId = seed.id, category = cat, noteText = note))
            }
        }

        dao.replacePackBundle(
            packId = STARTER_PACK_ID,
            deleteExistingForPack = hasAnyEntries,
            entries = entries,
            definitions = definitions,
            translations = translations,
            examples = examples,
            synonyms = synonyms,
            antonyms = antonyms,
            pronunciations = pronunciations,
            usageNotes = usageNotes,
            pack = DownloadedDictionaryPackEntity(
                packId = STARTER_PACK_ID,
                name = "LinguaMaster Core English–Tagalog Lexicon",
                version = STARTER_PACK_VERSION,
                languageDirection = "Bidirectional (EN ↔ TL)",
                sourceAttribution = "Komisyon sa Wikang Filipino (KWF) Orthography & Verified English Lexical Core",
                licenseInfo = "Bundled Educational Reference (Curated Core)",
                entryCount = entries.size,
                checksumSha256 = DictionaryPackImporter.sha256Hex(entries.joinToString("|") { it.id }),
                installedAt = System.currentTimeMillis(),
                isBundled = true
            )
        )
    }
}
