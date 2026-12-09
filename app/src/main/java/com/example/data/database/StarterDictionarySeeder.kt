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

    private data class SenseSeed(
        val senseNumber: Int,
        val partOfSpeech: String,
        val definition: String,
        val primaryTranslation: String,
        val alternatives: List<String> = emptyList(),
        val register: String = "Standard",
        val examples: List<Pair<String, String>> = emptyList(),
        val synonyms: List<String> = emptyList(),
        val antonyms: List<String> = emptyList()
    )

    private data class EntrySeed(
        val id: String,
        val headword: String,
        val language: String,
        val targetLanguage: String,
        val partOfSpeech: String,
        val register: String = "Standard",
        val inflections: String = "",
        val commonPhrases: String = "",
        val ipa: String? = null,
        val isIpaVerified: Boolean = false,
        val syllabication: String,
        val sourceAttribution: String,
        val isWordOfDay: Boolean = false,
        val isDailyVocab: Boolean = false,
        val senses: List<SenseSeed>,
        val usageNotes: List<Pair<String, String>> = emptyList()
    )

    suspend fun ensureSeeded(dao: DictionaryDao) {
        if (dao.getEntryCount() > 0) return

        val seeds = buildStarterSeeds()
        val entries = mutableListOf<DictionaryEntryEntity>()
        val definitions = mutableListOf<WordDefinitionEntity>()
        val translations = mutableListOf<TranslationEntity>()
        val examples = mutableListOf<ExampleSentenceEntity>()
        val synonyms = mutableListOf<SynonymEntity>()
        val antonyms = mutableListOf<AntonymEntity>()
        val pronunciations = mutableListOf<PronunciationEntity>()
        val usageNotes = mutableListOf<UsageNoteEntity>()

        for (seed in seeds) {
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
                    isDailyVocab = seed.isDailyVocab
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
                        registerLabel = sense.register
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

        dao.insertFullEntryBundle(
            entries = entries,
            definitions = definitions,
            translations = translations,
            examples = examples,
            synonyms = synonyms,
            antonyms = antonyms,
            pronunciations = pronunciations,
            usageNotes = usageNotes
        )

        dao.upsertPack(
            DownloadedDictionaryPackEntity(
                packId = STARTER_PACK_ID,
                name = "LinguaMaster Core English–Tagalog Lexicon",
                version = "1.0.0",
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

    private fun buildStarterSeeds(): List<EntrySeed> = listOf(
        // ==================== ENGLISH -> TAGALOG ====================
        EntrySeed(
            id = "en_right",
            headword = "right",
            language = "en",
            targetLanguage = "tl",
            partOfSpeech = "Adjective / Noun / Adverb",
            register = "Standard",
            inflections = "Plural: rights • Verb: rights, righted, righting",
            commonPhrases = "right away (kaagad); human rights (karapatang pantao); turn right (kumanan)",
            ipa = "/ɹaɪt/",
            isIpaVerified = true,
            syllabication = "right",
            sourceAttribution = "Oxford/Merriam Standard EN & KWF Diksyonaryo",
            isDailyVocab = true,
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Adjective",
                    definition = "Morally good, justified, or factually true and free from error.",
                    primaryTranslation = "Tama",
                    alternatives = listOf("Wasto", "Tumpak"),
                    examples = listOf(
                        "Your answer to the question is right." to "Tama ang sagot mo sa tanong."
                    ),
                    synonyms = listOf("correct", "accurate", "true"),
                    antonyms = listOf("wrong", "incorrect")
                ),
                SenseSeed(
                    senseNumber = 2,
                    partOfSpeech = "Noun / Adjective",
                    definition = "Relating to the side of the body or direction opposite to the left.",
                    primaryTranslation = "Kanan",
                    alternatives = listOf("Gawing kanan"),
                    examples = listOf(
                        "Turn right at the corner." to "Kumanan ka sa kanto."
                    ),
                    antonyms = listOf("left")
                ),
                SenseSeed(
                    senseNumber = 3,
                    partOfSpeech = "Noun",
                    definition = "A moral or legal entitlement to have or do something.",
                    primaryTranslation = "Karapatan",
                    alternatives = listOf("Pribilehiyo"),
                    register = "Formal",
                    examples = listOf(
                        "Every citizen has the right to education." to "Bawat mamamayan ay may karapatan sa edukasyon."
                    ),
                    synonyms = listOf("entitlement", "privilege")
                )
            ),
            usageNotes = listOf(
                "Polysemy Warning" to "Never merge the three meanings of 'right' in Tagalog: 'tama' (correct), 'kanan' (direction), and 'karapatan' (entitlement) are completely distinct words."
            )
        ),
        EntrySeed(
            id = "en_light",
            headword = "light",
            language = "en",
            targetLanguage = "tl",
            partOfSpeech = "Noun / Adjective / Verb",
            inflections = "Comparative: lighter • Superlative: lightest • Verb: lit / lighted, lighting",
            commonPhrases = "light bulb (bumbilya); light rain (mahinang ulan)",
            ipa = "/laɪt/",
            isIpaVerified = true,
            syllabication = "light",
            sourceAttribution = "Standard English Lexicon & KWF",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Noun",
                    definition = "The natural agent that stimulates sight and makes things visible; brightness.",
                    primaryTranslation = "Liwanag",
                    alternatives = listOf("Ilaw"),
                    examples = listOf(
                        "Turn on the light in the room." to "Buksan mo ang ilaw sa kuwarto."
                    ),
                    synonyms = listOf("brightness", "illumination"),
                    antonyms = listOf("darkness")
                ),
                SenseSeed(
                    senseNumber = 2,
                    partOfSpeech = "Adjective",
                    definition = "Of little weight; easy to lift.",
                    primaryTranslation = "Magaan",
                    examples = listOf(
                        "This bag is very light." to "Napakagaan ng bag na ito."
                    ),
                    antonyms = listOf("heavy")
                ),
                SenseSeed(
                    senseNumber = 3,
                    partOfSpeech = "Adjective",
                    definition = "Pale in color; not dark.",
                    primaryTranslation = "Mapusyaw",
                    examples = listOf(
                        "She wore a light blue shirt." to "Nagsuot siya ng mapusyaw na asul na kamiseta."
                    ),
                    antonyms = listOf("dark")
                )
            ),
            usageNotes = listOf(
                "Word Distinction" to "Use 'ilaw' for a lamp or fixture, and 'liwanag' for brightness or radiance."
            )
        ),
        EntrySeed(
            id = "en_bat",
            headword = "bat",
            language = "en",
            targetLanguage = "tl",
            partOfSpeech = "Noun / Verb",
            inflections = "Plural: bats • Verb: bats, batted, batting",
            ipa = "/bæt/",
            isIpaVerified = true,
            syllabication = "bat",
            sourceAttribution = "Standard English Lexicon & KWF",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Noun",
                    definition = "A nocturnal flying mammal.",
                    primaryTranslation = "Paniki",
                    examples = listOf(
                        "A bat flew out of the cave at dusk." to "Lumipad ang isang paniki mula sa kuweba nang takipsilim."
                    )
                ),
                SenseSeed(
                    senseNumber = 2,
                    partOfSpeech = "Noun",
                    definition = "A shaped wooden or metal club used to hit the ball in baseball or cricket.",
                    primaryTranslation = "Pamalo",
                    alternatives = listOf("Bat"),
                    examples = listOf(
                        "He swung the baseball bat." to "Iwinasiwas niya ang pamalo ng beysbol."
                    )
                )
            )
        ),
        EntrySeed(
            id = "en_bank",
            headword = "bank",
            language = "en",
            targetLanguage = "tl",
            partOfSpeech = "Noun",
            inflections = "Plural: banks",
            ipa = "/bæŋk/",
            isIpaVerified = true,
            syllabication = "bank",
            sourceAttribution = "Standard English Lexicon & KWF",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Noun",
                    definition = "A financial institution licensed to receive deposits and make loans.",
                    primaryTranslation = "Bangko",
                    examples = listOf(
                        "I need to go to the bank this morning." to "Kailangan kong pumunta sa bangko ngayong umaga."
                    )
                ),
                SenseSeed(
                    senseNumber = 2,
                    partOfSpeech = "Noun",
                    definition = "The sloping land alongside a body of water such as a river.",
                    primaryTranslation = "Pampang",
                    alternatives = listOf("Tabing-ilog"),
                    examples = listOf(
                        "They rested on the river bank." to "Nagpahinga sila sa pampang ng ilog."
                    )
                )
            )
        ),
        EntrySeed(
            id = "en_study",
            headword = "study",
            language = "en",
            targetLanguage = "tl",
            partOfSpeech = "Verb / Noun",
            inflections = "Verb: studies, studied, studying • Plural noun: studies",
            commonPhrases = "study hard (mag-aral nang mabuti); field of study (larangan ng pag-aaral)",
            ipa = "/ˈstʌdi/",
            isIpaVerified = true,
            syllabication = "stud·y",
            sourceAttribution = "Standard English Lexicon & KWF",
            isDailyVocab = true,
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Verb",
                    definition = "To devote time and attention to acquiring knowledge on an academic subject.",
                    primaryTranslation = "Mag-aral",
                    alternatives = listOf("Pag-aralan"),
                    examples = listOf(
                        "I study Tagalog every evening." to "Nag-aaral ako ng Tagalog gabi-gabi."
                    ),
                    synonyms = listOf("learn", "review", "research")
                ),
                SenseSeed(
                    senseNumber = 2,
                    partOfSpeech = "Noun",
                    definition = "A detailed investigation and analysis of a subject or situation.",
                    primaryTranslation = "Pag-aaral",
                    alternatives = listOf("Pananaliksik"),
                    register = "Formal",
                    examples = listOf(
                        "The linguistic study was published this year." to "Nailathala ngayong taon ang pag-aaral sa lingguwistika."
                    )
                )
            ),
            usageNotes = listOf(
                "Grammar Tip" to "'Mag-aral' is actor-focus (to study), whereas 'pag-aralan' is object-focus (to study something specific)."
            )
        ),
        EntrySeed(
            id = "en_speak",
            headword = "speak",
            language = "en",
            targetLanguage = "tl",
            partOfSpeech = "Verb",
            inflections = "speaks, spoke, spoken, speaking",
            commonPhrases = "speak slowly (magsalita nang dahan-dahan); speak up (lakasan ang boses)",
            ipa = "/spiːk/",
            isIpaVerified = true,
            syllabication = "speak",
            sourceAttribution = "Standard English Lexicon & KWF",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Verb",
                    definition = "To utter words in order to communicate information or express feelings.",
                    primaryTranslation = "Magsalita",
                    alternatives = listOf("Kausapin"),
                    examples = listOf(
                        "Can you speak Filipino?" to "Marunong ka bang magsalita ng Filipino?"
                    ),
                    synonyms = listOf("talk", "converse"),
                    antonyms = listOf("be silent")
                )
            )
        ),
        EntrySeed(
            id = "en_write",
            headword = "write",
            language = "en",
            targetLanguage = "tl",
            partOfSpeech = "Verb",
            inflections = "writes, wrote, written, writing",
            ipa = "/ɹaɪt/",
            isIpaVerified = true,
            syllabication = "write",
            sourceAttribution = "Standard English Lexicon & KWF",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Verb",
                    definition = "To mark letters, words, or symbols on a surface, or compose text.",
                    primaryTranslation = "Sumulat",
                    alternatives = listOf("Isulat", "Magsulat"),
                    examples = listOf(
                        "Please write your name clearly." to "Pakisulat ang iyong pangalan nang malinaw."
                    ),
                    synonyms = listOf("compose", "inscribe")
                )
            )
        ),
        EntrySeed(
            id = "en_language",
            headword = "language",
            language = "en",
            targetLanguage = "tl",
            partOfSpeech = "Noun",
            inflections = "Plural: languages",
            ipa = "/ˈlæŋɡwɪdʒ/",
            isIpaVerified = true,
            syllabication = "lan·guage",
            sourceAttribution = "Standard English Lexicon & KWF",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Noun",
                    definition = "The principal method of human communication consisting of words used in a structured way.",
                    primaryTranslation = "Wika",
                    alternatives = listOf("Lengguwahe", "Salita"),
                    examples = listOf(
                        "Language connects diverse communities." to "Pinag-uugnay ng wika ang iba't ibang pamayanan."
                    ),
                    synonyms = listOf("tongue", "speech", "dialect")
                )
            )
        ),
        EntrySeed(
            id = "en_respect",
            headword = "respect",
            language = "en",
            targetLanguage = "tl",
            partOfSpeech = "Noun / Verb",
            inflections = "Verb: respects, respected, respecting",
            commonPhrases = "with respect (nang may paggalang)",
            ipa = "/ɹɪˈspɛkt/",
            isIpaVerified = true,
            syllabication = "re·spect",
            sourceAttribution = "Standard English Lexicon & KWF",
            isDailyVocab = true,
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Noun",
                    definition = "A feeling of deep admiration or due regard for someone's dignity, feelings, or rights.",
                    primaryTranslation = "Paggalang",
                    alternatives = listOf("Respeto"),
                    examples = listOf(
                        "Filipino culture places great value on respect for elders." to "Pinahahalagahan ng kulturang Pilipino ang paggalang sa nakatatanda."
                    ),
                    synonyms = listOf("esteem", "honor", "reverence"),
                    antonyms = listOf("disrespect")
                ),
                SenseSeed(
                    senseNumber = 2,
                    partOfSpeech = "Verb",
                    definition = "To show consideration or esteem toward someone or something.",
                    primaryTranslation = "Igalang",
                    alternatives = listOf("Rumespeto"),
                    examples = listOf(
                        "Respect other people's opinions." to "Igalang ang opinyon ng ibang tao."
                    )
                )
            ),
            usageNotes = listOf(
                "Cultural Note" to "Particles 'po' and 'opo' express respect (paggalang) when addressing elders or superiors in Tagalog."
            )
        ),
        EntrySeed(
            id = "en_courage",
            headword = "courage",
            language = "en",
            targetLanguage = "tl",
            partOfSpeech = "Noun",
            ipa = "/ˈkɜːɹɪdʒ/",
            isIpaVerified = true,
            syllabication = "cour·age",
            sourceAttribution = "Standard English Lexicon & KWF",
            isDailyVocab = true,
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Noun",
                    definition = "Strength in the face of pain, fear, or difficulty.",
                    primaryTranslation = "Katapangan",
                    alternatives = listOf("Lakas ng loob", "Tapang"),
                    examples = listOf(
                        "It takes courage to speak the truth." to "Kailangan ng lakas ng loob upang sabihin ang katotohanan."
                    ),
                    synonyms = listOf("bravery", "valor", "fortitude"),
                    antonyms = listOf("cowardice", "fear")
                )
            )
        ),
        EntrySeed(
            id = "en_hope",
            headword = "hope",
            language = "en",
            targetLanguage = "tl",
            partOfSpeech = "Noun / Verb",
            inflections = "Verb: hopes, hoped, hoping",
            ipa = "/hoʊp/",
            isIpaVerified = true,
            syllabication = "hope",
            sourceAttribution = "Standard English Lexicon & KWF",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Noun",
                    definition = "A feeling of expectation and desire for a certain thing to happen.",
                    primaryTranslation = "Pag-asa",
                    examples = listOf(
                        "Education brings hope to the community." to "Nagdadala ng pag-asa sa pamayanan ang edukasyon."
                    ),
                    antonyms = listOf("despair")
                ),
                SenseSeed(
                    senseNumber = 2,
                    partOfSpeech = "Verb",
                    definition = "To want something to happen or be the case.",
                    primaryTranslation = "Umasa",
                    examples = listOf(
                        "We hope for better days ahead." to "Umaasa kami ng mas mabubuting araw sa hinaharap."
                    )
                )
            )
        ),
        EntrySeed(
            id = "en_wisdom",
            headword = "wisdom",
            language = "en",
            targetLanguage = "tl",
            partOfSpeech = "Noun",
            ipa = "/ˈwɪzdəm/",
            isIpaVerified = true,
            syllabication = "wis·dom",
            sourceAttribution = "Standard English Lexicon & KWF",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Noun",
                    definition = "The quality of having experience, knowledge, and good judgment.",
                    primaryTranslation = "Karunungan",
                    alternatives = listOf("Katalinuhan"),
                    register = "Formal",
                    examples = listOf(
                        "Proverbs pass down the wisdom of ancestors." to "Ipinapasa ng mga salawikain ang karunungan ng mga ninuno."
                    ),
                    synonyms = listOf("sagacity", "insight"),
                    antonyms = listOf("folly")
                )
            )
        ),
        EntrySeed(
            id = "en_peace",
            headword = "peace",
            language = "en",
            targetLanguage = "tl",
            partOfSpeech = "Noun",
            ipa = "/piːs/",
            isIpaVerified = true,
            syllabication = "peace",
            sourceAttribution = "Standard English Lexicon & KWF",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Noun",
                    definition = "Freedom from disturbance; tranquility; absence of war or conflict.",
                    primaryTranslation = "Kapayapaan",
                    alternatives = listOf("Katahimikan"),
                    examples = listOf(
                        "Peace begins with understanding." to "Nagsisimula ang kapayapaan sa pag-unawa."
                    ),
                    synonyms = listOf("harmony", "calm"),
                    antonyms = listOf("war", "conflict")
                )
            )
        ),
        EntrySeed(
            id = "en_water",
            headword = "water",
            language = "en",
            targetLanguage = "tl",
            partOfSpeech = "Noun / Verb",
            inflections = "Verb: waters, watered, watering",
            ipa = "/ˈwɔːtəɹ/",
            isIpaVerified = true,
            syllabication = "wa·ter",
            sourceAttribution = "Standard English Lexicon & KWF",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Noun",
                    definition = "A colorless, transparent, odorless liquid essential for life.",
                    primaryTranslation = "Tubig",
                    examples = listOf(
                        "Drink plenty of clean water." to "Uminom ng maraming malinis na tubig."
                    )
                ),
                SenseSeed(
                    senseNumber = 2,
                    partOfSpeech = "Verb",
                    definition = "To pour or sprinkle water over a plant or soil.",
                    primaryTranslation = "Diligan",
                    alternatives = listOf("Magdilig"),
                    examples = listOf(
                        "Water the plants every morning." to "Diligan ang mga halaman tuwing umaga."
                    )
                )
            )
        ),
        EntrySeed(
            id = "en_friend",
            headword = "friend",
            language = "en",
            targetLanguage = "tl",
            partOfSpeech = "Noun",
            inflections = "Plural: friends",
            ipa = "/fɹɛnd/",
            isIpaVerified = true,
            syllabication = "friend",
            sourceAttribution = "Standard English Lexicon & KWF",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Noun",
                    definition = "A person whom one knows well and regards with affection and trust.",
                    primaryTranslation = "Kaibigan",
                    alternatives = listOf("Katoto"),
                    examples = listOf(
                        "A true friend stays during hard times." to "Nanatili ang tunay na kaibigan sa panahon ng pagsubok."
                    ),
                    synonyms = listOf("companion", "ally"),
                    antonyms = listOf("enemy")
                )
            )
        ),
        EntrySeed(
            id = "en_family",
            headword = "family",
            language = "en",
            targetLanguage = "tl",
            partOfSpeech = "Noun",
            inflections = "Plural: families",
            ipa = "/ˈfæməli/",
            isIpaVerified = true,
            syllabication = "fam·i·ly",
            sourceAttribution = "Standard English Lexicon & KWF",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Noun",
                    definition = "A group consisting of parents and children living together or related by blood or marriage.",
                    primaryTranslation = "Pamilya",
                    alternatives = listOf("Mag-anak"),
                    examples = listOf(
                        "Our family gathers every Sunday." to "Nagtitipon ang aming pamilya tuwing Linggo."
                    ),
                    synonyms = listOf("household", "kin")
                )
            )
        ),
        EntrySeed(
            id = "en_book",
            headword = "book",
            language = "en",
            targetLanguage = "tl",
            partOfSpeech = "Noun / Verb",
            inflections = "Plural: books • Verb: books, booked, booking",
            ipa = "/bʊk/",
            isIpaVerified = true,
            syllabication = "book",
            sourceAttribution = "Standard English Lexicon & KWF",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Noun",
                    definition = "A written or printed work consisting of pages bound together.",
                    primaryTranslation = "Aklat",
                    alternatives = listOf("Libro"),
                    examples = listOf(
                        "She borrowed a dictionary book from the library." to "Humiram siya ng aklat-diksyonaryo sa aklatan."
                    )
                ),
                SenseSeed(
                    senseNumber = 2,
                    partOfSpeech = "Verb",
                    definition = "To reserve accommodation, a ticket, or an appointment in advance.",
                    primaryTranslation = "Magpareserba",
                    examples = listOf(
                        "We need to book our flight early." to "Kailangan nating magpareserba ng flight nang maaga."
                    )
                )
            )
        ),
        EntrySeed(
            id = "en_truth",
            headword = "truth",
            language = "en",
            targetLanguage = "tl",
            partOfSpeech = "Noun",
            inflections = "Plural: truths",
            ipa = "/tɹuːθ/",
            isIpaVerified = true,
            syllabication = "truth",
            sourceAttribution = "Standard English Lexicon & KWF",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Noun",
                    definition = "The quality or state of being in accordance with fact or reality.",
                    primaryTranslation = "Katotohanan",
                    examples = listOf(
                        "Always tell the truth." to "Laging sabihin ang katotohanan."
                    ),
                    synonyms = listOf("fact", "veracity"),
                    antonyms = listOf("lie", "falsehood")
                )
            )
        ),
        EntrySeed(
            id = "en_freedom",
            headword = "freedom",
            language = "en",
            targetLanguage = "tl",
            partOfSpeech = "Noun",
            ipa = "/ˈfɹiːdəm/",
            isIpaVerified = true,
            syllabication = "free·dom",
            sourceAttribution = "Standard English Lexicon & KWF",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Noun",
                    definition = "The power or right to act, speak, or think as one wants without hindrance.",
                    primaryTranslation = "Kalayaan",
                    alternatives = listOf("Kasarinlan"),
                    examples = listOf(
                        "Freedom comes with responsibility." to "May kaakibat na pananagutan ang kalayaan."
                    ),
                    synonyms = listOf("liberty", "independence"),
                    antonyms = listOf("captivity")
                )
            )
        ),
        EntrySeed(
            id = "en_patience",
            headword = "patience",
            language = "en",
            targetLanguage = "tl",
            partOfSpeech = "Noun",
            ipa = "/ˈpeɪʃəns/",
            isIpaVerified = true,
            syllabication = "pa·tience",
            sourceAttribution = "Standard English Lexicon & KWF",
            isDailyVocab = true,
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Noun",
                    definition = "The capacity to accept or tolerate delay, trouble, or suffering without getting angry.",
                    primaryTranslation = "Pasensya",
                    alternatives = listOf("Pagtitiyaga", "Pagtitiis"),
                    examples = listOf(
                        "Learning a new language requires patience." to "Nangangailangan ng pagtitiyaga ang pagkatuto ng bagong wika."
                    ),
                    synonyms = listOf("forbearance", "perseverance"),
                    antonyms = listOf("impatience")
                )
            )
        ),
        EntrySeed(
            id = "en_gratitude",
            headword = "gratitude",
            language = "en",
            targetLanguage = "tl",
            partOfSpeech = "Noun",
            ipa = "/ˈɡɹætɪtjuːd/",
            isIpaVerified = true,
            syllabication = "grat·i·tude",
            sourceAttribution = "Standard English Lexicon & KWF",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Noun",
                    definition = "The quality of being thankful; readiness to show appreciation.",
                    primaryTranslation = "Pasasalamat",
                    alternatives = listOf("Utang na loob"),
                    examples = listOf(
                        "She expressed her deep gratitude to her teachers." to "Ipinaabot niya ang taos-pusong pasasalamat sa kaniyang mga guro."
                    ),
                    synonyms = listOf("thankfulness", "appreciation")
                )
            )
        ),
        EntrySeed(
            id = "en_heart",
            headword = "heart",
            language = "en",
            targetLanguage = "tl",
            partOfSpeech = "Noun",
            inflections = "Plural: hearts",
            commonPhrases = "by heart (saulo); take heart (lakasan ang loob)",
            ipa = "/hɑːɹt/",
            isIpaVerified = true,
            syllabication = "heart",
            sourceAttribution = "Standard English Lexicon & KWF",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Noun",
                    definition = "The muscular organ that pumps blood through the body.",
                    primaryTranslation = "Puso",
                    examples = listOf(
                        "Regular exercise keeps the heart healthy." to "Pinananatiling malusog ng regular na ehersisyo ang puso."
                    )
                ),
                SenseSeed(
                    senseNumber = 2,
                    partOfSpeech = "Noun",
                    definition = "The central or innermost part of something; emotional core.",
                    primaryTranslation = "Kalooban",
                    alternatives = listOf("Kaibuturan", "Pusod"),
                    examples = listOf(
                        "In the heart of the city stands an old library." to "Sa pusod ng lungsod nakatayo ang isang lumang aklatan."
                    )
                )
            )
        ),
        EntrySeed(
            id = "en_morning",
            headword = "morning",
            language = "en",
            targetLanguage = "tl",
            partOfSpeech = "Noun",
            inflections = "Plural: mornings",
            commonPhrases = "Good morning (Magandang umaga)",
            ipa = "/ˈmɔːɹnɪŋ/",
            isIpaVerified = true,
            syllabication = "morn·ing",
            sourceAttribution = "Standard English Lexicon & KWF",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Noun",
                    definition = "The period of time between sunrise and noon.",
                    primaryTranslation = "Umaga",
                    examples = listOf(
                        "Good morning, everyone!" to "Magandang umaga sa inyong lahat!"
                    ),
                    antonyms = listOf("evening", "night")
                )
            )
        ),
        EntrySeed(
            id = "en_night",
            headword = "night",
            language = "en",
            targetLanguage = "tl",
            partOfSpeech = "Noun",
            inflections = "Plural: nights",
            commonPhrases = "Good night (Magandang gabi); last night (kagabi)",
            ipa = "/naɪt/",
            isIpaVerified = true,
            syllabication = "night",
            sourceAttribution = "Standard English Lexicon & KWF",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Noun",
                    definition = "The period of ambient darkness from sunset to sunrise.",
                    primaryTranslation = "Gabi",
                    examples = listOf(
                        "The stars shine brightly at night." to "Maliwanag na kumikislap ang mga bituin sa gabi."
                    ),
                    antonyms = listOf("day", "morning")
                )
            )
        ),
        EntrySeed(
            id = "en_justice",
            headword = "justice",
            language = "en",
            targetLanguage = "tl",
            partOfSpeech = "Noun",
            ipa = "/ˈdʒʌstɪs/",
            isIpaVerified = true,
            syllabication = "jus·tice",
            sourceAttribution = "Standard English Lexicon & KWF",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Noun",
                    definition = "Just behavior or treatment; the quality of being fair and reasonable.",
                    primaryTranslation = "Katarungan",
                    alternatives = listOf("Hustisya"),
                    register = "Formal",
                    examples = listOf(
                        "Justice must be served fairly." to "Dapat ipatupad nang patas ang katarungan."
                    ),
                    synonyms = listOf("fairness", "equity"),
                    antonyms = listOf("injustice")
                )
            )
        ),

        // ==================== TAGALOG -> ENGLISH ====================
        EntrySeed(
            id = "tl_malasakit",
            headword = "malasakit",
            language = "tl",
            targetLanguage = "en",
            partOfSpeech = "Pangngalan (Noun)",
            register = "Standard / Cultural",
            inflections = "Verb forms: magmalasakit, nagmamalasakit, magmamalasakit • Adj: mapagmalasakit",
            commonPhrases = "taos-pusong malasakit (sincere, selfless concern)",
            ipa = "/ma.laˈsa.kɪt/",
            isIpaVerified = true,
            syllabication = "ma·la·sa·kit",
            sourceAttribution = "Komisyon sa Wikang Filipino (KWF) Diksyonaryo",
            isWordOfDay = true,
            isDailyVocab = true,
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Pangngalan (Noun)",
                    definition = "Matinding pag-aalala, pagkalinga, at pagkukusang tumulong sa kapuwa na may kasamang pakikiramay.",
                    primaryTranslation = "Deep empathy and selfless concern",
                    alternatives = listOf("Compassionate care", "Solicitude"),
                    examples = listOf(
                        "Ipinakita ng mga boluntaryo ang tunay na malasakit sa mga nasalanta." to "The volunteers showed genuine selfless concern for those affected by the calamity."
                    ),
                    synonyms = listOf("pagkalinga", "pagdamay", "habag"),
                    antonyms = listOf("pagwawalang-bahala")
                )
            ),
            usageNotes = listOf(
                "Cultural & Semantic Note" to "In Filipino, 'malasakit' goes beyond passive sympathy—it combines empathy, vigilance, and active willingness to protect and care for another person's well-being."
            )
        ),
        EntrySeed(
            id = "tl_bayanihan",
            headword = "bayanihan",
            language = "tl",
            targetLanguage = "en",
            partOfSpeech = "Pangngalan (Noun)",
            register = "Standard / Cultural",
            inflections = "Root: bayan (community/town) • Verb: magbayanihan",
            commonPhrases = "diwa ng bayanihan (spirit of communal unity)",
            ipa = "/ba.jaˈni.han/",
            isIpaVerified = true,
            syllabication = "ba·ya·ni·han",
            sourceAttribution = "Komisyon sa Wikang Filipino (KWF) Diksyonaryo",
            isDailyVocab = true,
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Pangngalan (Noun)",
                    definition = "Sama-samang pagtutulungan ng mga magkakapitbahay o pamayanan upang maisagawa ang isang mabigat na gawain.",
                    primaryTranslation = "Communal unity and cooperation",
                    alternatives = listOf("Mutual aid", "Civic solidarity"),
                    examples = listOf(
                        "Buhay pa rin ang bayanihan sa tuwing may kalamidad." to "The spirit of communal cooperation remains alive whenever calamity strikes."
                    ),
                    synonyms = listOf("pagtutulungan", "pagkakaisa")
                )
            )
        ),
        EntrySeed(
            id = "tl_bata",
            headword = "bata",
            language = "tl",
            targetLanguage = "en",
            partOfSpeech = "Pangngalan / Pang-uri (Noun / Adjective)",
            register = "Standard",
            inflections = "Plural: mga bata • Comparative: mas bata (younger)",
            commonPhrases = "batang-bata (very young); kabataan (youth)",
            ipa = null,
            isIpaVerified = false,
            syllabication = "ba·ta (stress shifts by meaning: BA·ta vs. ba·TA)",
            sourceAttribution = "KWF Diksyonaryong Filipino",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Pangngalan (Noun)",
                    definition = "Musmos o tao na nasa murang edad; anak (stress on first syllable with glottal stop: bàta).",
                    primaryTranslation = "Child",
                    alternatives = listOf("Kid", "Youngster"),
                    examples = listOf(
                        "Masayang naglalaro ang mga bata sa parke." to "The children are playing happily in the park."
                    ),
                    synonyms = listOf("musmos", "paslit"),
                    antonyms = listOf("matanda")
                ),
                SenseSeed(
                    senseNumber = 2,
                    partOfSpeech = "Pang-uri (Adjective)",
                    definition = "May mababang bilang ng taon; hindi pa matanda.",
                    primaryTranslation = "Young",
                    examples = listOf(
                        "Bata pa ang guro namin." to "Our teacher is still young."
                    ),
                    antonyms = listOf("matanda")
                ),
                SenseSeed(
                    senseNumber = 3,
                    partOfSpeech = "Pangngalan (Noun)",
                    definition = "Pagtitiis o pagpapasan ng hirap (stress on second syllable: batá).",
                    primaryTranslation = "Endurance / suffering",
                    register = "Literary",
                    examples = listOf(
                        "Hindi niya mabata ang matinding lamig." to "She could not endure the intense cold."
                    )
                )
            ),
            usageNotes = listOf(
                "Stress & Glottal Stop" to "Pronounced 'BÀ-ta' (penultimate stress + final glottal stop) for 'child/young', and 'ba-TÁ' (final stress, no glottal stop) for 'to endure'."
            )
        ),
        EntrySeed(
            id = "tl_araw",
            headword = "araw",
            language = "tl",
            targetLanguage = "en",
            partOfSpeech = "Pangngalan (Noun)",
            inflections = "araw-araw (daily / every day); kaarawan (birthday)",
            ipa = "/ˈa.ɾaʊ/",
            isIpaVerified = true,
            syllabication = "a·raw",
            sourceAttribution = "KWF Diksyonaryo",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Pangngalan (Noun)",
                    definition = "Ang bituing nagbibigay ng liwanag at init sa mundo.",
                    primaryTranslation = "Sun",
                    examples = listOf(
                        "Sumisikat na ang araw sa silangan." to "The sun is already rising in the east."
                    )
                ),
                SenseSeed(
                    senseNumber = 2,
                    partOfSpeech = "Pangngalan (Noun)",
                    definition = "Panahon mula pagsikat hanggang paglubog ng araw, o yugtong binubuo ng 24 na oras.",
                    primaryTranslation = "Day",
                    examples = listOf(
                        "Magandang araw sa iyo!" to "Good day to you!"
                    ),
                    antonyms = listOf("gabi")
                )
            )
        ),
        EntrySeed(
            id = "tl_tama",
            headword = "tama",
            language = "tl",
            targetLanguage = "en",
            partOfSpeech = "Pang-uri / Pangngalan (Adjective / Noun)",
            inflections = "Verb: tumama, tumatama, tatama (to hit / to be right) • Itama (to correct)",
            ipa = null,
            isIpaVerified = false,
            syllabication = "ta·ma (TÀ·ma = correct; TA·ma = hit/strike)",
            sourceAttribution = "KWF Diksyonaryo",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Pang-uri (Adjective)",
                    definition = "Wasto, tumpak, o naaayon sa katotohanan o tuntunin.",
                    primaryTranslation = "Correct",
                    alternatives = listOf("Right", "Accurate"),
                    examples = listOf(
                        "Tama ang iyong pagbigkas." to "Your pronunciation is correct."
                    ),
                    synonyms = listOf("wasto", "tumpak"),
                    antonyms = listOf("mali")
                ),
                SenseSeed(
                    senseNumber = 2,
                    partOfSpeech = "Pangngalan (Noun)",
                    definition = "Pagkadampi o pagkakasalubong nang may puwersa sa isang bagay.",
                    primaryTranslation = "Hit / impact",
                    examples = listOf(
                        "Malakas ang tama ng bola sa dingding." to "The ball's impact against the wall was strong."
                    )
                )
            )
        ),
        EntrySeed(
            id = "tl_mahal",
            headword = "mahal",
            language = "tl",
            targetLanguage = "en",
            partOfSpeech = "Pang-uri / Pandiwa / Pangngalan",
            inflections = "Verb: mahalin, minamahal, mamahalin • Adj: napakamahal (very expensive / very dear)",
            commonPhrases = "Mahal kita (I love you); mahal ang bilihin (goods are expensive)",
            ipa = "/maˈhal/",
            isIpaVerified = true,
            syllabication = "ma·hal",
            sourceAttribution = "KWF Diksyonaryo",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Pang-uri / Pandiwa",
                    definition = "May pag-ibig o malalim na pagmamahal; itinatangi.",
                    primaryTranslation = "Beloved / love",
                    alternatives = listOf("Dear", "Cherished"),
                    examples = listOf(
                        "Mahal ko ang aking pamilya." to "I love my family."
                    ),
                    synonyms = listOf("irog", "giliw", "sinta")
                ),
                SenseSeed(
                    senseNumber = 2,
                    partOfSpeech = "Pang-uri (Adjective)",
                    definition = "Mataas ang halaga o presyo.",
                    primaryTranslation = "Expensive",
                    alternatives = listOf("Costly"),
                    examples = listOf(
                        "Masyadong mahal ang relo sa tindahan." to "The watch in the store is too expensive."
                    ),
                    antonyms = listOf("mura")
                )
            )
        ),
        EntrySeed(
            id = "tl_buhay",
            headword = "buhay",
            language = "tl",
            targetLanguage = "en",
            partOfSpeech = "Pangngalan / Pang-uri (Noun / Adjective)",
            inflections = "mabuhay (to live); kabuhayan (livelihood)",
            ipa = null,
            isIpaVerified = false,
            syllabication = "bu·hay (BU·hay = life; bu·HAY = alive)",
            sourceAttribution = "KWF Diksyonaryo",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Pangngalan (Noun)",
                    definition = "Kalagayan ng pag-iral ng isang nilalang na humihinga, lumalaki, at kumikilos (stress: BU-hay).",
                    primaryTranslation = "Life",
                    examples = listOf(
                        "Mahalaga ang bawat sandali ng buhay." to "Every moment of life is precious."
                    ),
                    antonyms = listOf("kamatayan")
                ),
                SenseSeed(
                    senseNumber = 2,
                    partOfSpeech = "Pang-uri (Adjective)",
                    definition = "May hininga pa; hindi patay (stress: bu-HAY).",
                    primaryTranslation = "Alive",
                    alternatives = listOf("Living"),
                    examples = listOf(
                        "Buhay pa ang mga sinaunang tradisyon." to "The ancient traditions are still alive."
                    ),
                    antonyms = listOf("patay")
                )
            )
        ),
        EntrySeed(
            id = "tl_salamat",
            headword = "salamat",
            language = "tl",
            targetLanguage = "en",
            partOfSpeech = "Pangngalan / Pandamdam (Noun / Interjection)",
            inflections = "magpasalamat (to thank); pasasalamat (thanksgiving/gratitude)",
            commonPhrases = "Maraming salamat (Thank you very much); Salamat po (Thank you, polite)",
            ipa = "/saˈla.mat/",
            isIpaVerified = true,
            syllabication = "sa·la·mat",
            sourceAttribution = "KWF Diksyonaryo",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Pandamdam (Interjection)",
                    definition = "Pagpapahayag ng pagpapahalaga at utang na loob sa kabutihang tinanggap.",
                    primaryTranslation = "Thank you",
                    alternatives = listOf("Thanks", "Gratitude"),
                    examples = listOf(
                        "Maraming salamat po sa inyong tulong." to "Thank you very much for your help."
                    )
                )
            ),
            usageNotes = listOf(
                "Politeness Register" to "Add 'po' ('Salamat po') when speaking to elders, teachers, strangers, or in formal contexts."
            )
        ),
        EntrySeed(
            id = "tl_kumusta",
            headword = "kumusta",
            language = "tl",
            targetLanguage = "en",
            partOfSpeech = "Pang-abay / Pagbati (Adverb / Greeting)",
            register = "Standard / Conversational",
            inflections = "kumustahin (to ask about someone's well-being)",
            commonPhrases = "Kumusta ka? (How are you?); Kumusta po kayo? (How are you?, formal)",
            ipa = "/kuˈmus.ta/",
            isIpaVerified = true,
            syllabication = "ku·mus·ta",
            sourceAttribution = "KWF Diksyonaryo",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Pagbati (Greeting)",
                    definition = "Tanong o pagbati upang malaman ang kalagayan ng isang tao.",
                    primaryTranslation = "How are you?",
                    alternatives = listOf("Hello", "How is it going?"),
                    examples = listOf(
                        "Kumusta ka na mula nang lumipat ka sa Cebu?" to "How have you been since you moved to Cebu?"
                    )
                )
            ),
            usageNotes = listOf(
                "Spelling Note" to "Per KWF Ortograpiyang Pambansa, the standard spelling is 'kumusta' (not 'kamusta'), derived historically from Spanish '¿cómo está?'."
            )
        ),
        EntrySeed(
            id = "tl_kain",
            headword = "kain",
            language = "tl",
            targetLanguage = "en",
            partOfSpeech = "Salitang-ugat / Pandiwa (Root / Verb)",
            inflections = "Actor focus (-um-): kumain (ate), kumakain (eating), kakain (will eat) • Object focus (-in): kainin, kinain, kinakain, kakainin • pagkain (food)",
            commonPhrases = "Kain na tayo! (Let's eat!); Kain tayo (polite invitation to share food)",
            ipa = "/ˈka.ʔɪn/",
            isIpaVerified = true,
            syllabication = "ka·in",
            sourceAttribution = "KWF Diksyonaryo & Tagalog Reference Grammar",
            isDailyVocab = true,
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Pandiwa (Verb)",
                    definition = "Pagnguya at paglunok ng pagkain upang mabusog at makakuha ng sustansiya.",
                    primaryTranslation = "Eat",
                    alternatives = listOf("Dine", "Consume"),
                    examples = listOf(
                        "Kumakain kami ng almusal tuwing alas-siyete." to "We eat breakfast every seven o'clock."
                    ),
                    synonyms = listOf("lamon (colloquial/crude)", "salo-salo (dine together)")
                )
            ),
            usageNotes = listOf(
                "Verb Aspect" to "Completed (Perpektibo): kumain • Incompleted (Imperpektibo): kumakain • Contemplated (Kontemplatibo): kakain."
            )
        ),
        EntrySeed(
            id = "tl_sulat",
            headword = "sulat",
            language = "tl",
            targetLanguage = "en",
            partOfSpeech = "Pangngalan / Pandiwa (Noun / Verb)",
            inflections = "sumulat (wrote), sumusulat (writing), susulat (will write) • manunulat (writer)",
            ipa = "/ˈsu.lat/",
            isIpaVerified = true,
            syllabication = "su·lat",
            sourceAttribution = "KWF Diksyonaryo",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Pangngalan (Noun)",
                    definition = "Mensahe o liham na nakatala sa papel o digital na paraan.",
                    primaryTranslation = "Letter / written note",
                    alternatives = listOf("Writing", "Script"),
                    examples = listOf(
                        "Nakatanggap ako ng sulat mula sa aking kapatid." to "I received a letter from my sibling."
                    ),
                    synonyms = listOf("liham", "kalatas")
                ),
                SenseSeed(
                    senseNumber = 2,
                    partOfSpeech = "Pandiwa (Verb)",
                    definition = "Pagtatala ng mga titik o salita.",
                    primaryTranslation = "Write",
                    examples = listOf(
                        "Sumulat siya ng tula para sa paligsahan." to "She wrote a poem for the contest."
                    )
                )
            )
        ),
        EntrySeed(
            id = "tl_bahay",
            headword = "bahay",
            language = "tl",
            targetLanguage = "en",
            partOfSpeech = "Pangngalan (Noun)",
            inflections = "mga bahay (houses); kapitbahay (neighbor); bahay-aklatan (library)",
            ipa = "/ˈba.haɪ/",
            isIpaVerified = true,
            syllabication = "ba·hay",
            sourceAttribution = "KWF Diksyonaryo",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Pangngalan (Noun)",
                    definition = "Gusali o estrukturang tinitirhan ng tao o pamilya.",
                    primaryTranslation = "House",
                    alternatives = listOf("Home", "Residence"),
                    examples = listOf(
                        "Malinis at maaliwalas ang kanilang bahay." to "Their house is clean and airy."
                    ),
                    synonyms = listOf("tahanan", "tirahan")
                )
            ),
            usageNotes = listOf(
                "Nuance" to "'Bahay' emphasizes the physical structure (house), whereas 'tahanan' emphasizes warmth and belonging (home)."
            )
        ),
        EntrySeed(
            id = "tl_tahanan",
            headword = "tahanan",
            language = "tl",
            targetLanguage = "en",
            partOfSpeech = "Pangngalan (Noun)",
            inflections = "Root: tahan (to dwell/cease)",
            ipa = "/taˈha.nan/",
            isIpaVerified = true,
            syllabication = "ta·ha·nan",
            sourceAttribution = "KWF Diksyonaryo",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Pangngalan (Noun)",
                    definition = "Pook na tinitirhan ng pamilya na may pagmamahalan at kapanatagan.",
                    primaryTranslation = "Home",
                    alternatives = listOf("Dwelling", "Abode"),
                    examples = listOf(
                        "Ang pamilya ang nagpapabuo ng isang tahanan." to "Family is what makes a home whole."
                    ),
                    synonyms = listOf("bahay", "tirahan")
                )
            )
        ),
        EntrySeed(
            id = "tl_pag_ibig",
            headword = "pag-ibig",
            language = "tl",
            targetLanguage = "en",
            partOfSpeech = "Pangngalan (Noun)",
            register = "Standard / Literary",
            inflections = "Root: ibig • Verb: umibig, umiibig, iibig",
            ipa = "/paɡˈʔi.bɪɡ/",
            isIpaVerified = true,
            syllabication = "pag-i·big",
            sourceAttribution = "KWF Diksyonaryo",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Pangngalan (Noun)",
                    definition = "Malalim at tapat na damdamin ng pagmamahal, pagkalinga, o pagkahilig.",
                    primaryTranslation = "Love",
                    alternatives = listOf("Affection", "Devotion"),
                    examples = listOf(
                        "Ang pag-ibig sa bayan ay naipakikita sa katapatan." to "Love of country is shown through integrity."
                    ),
                    synonyms = listOf("pagmamahal", "pagsinta"),
                    antonyms = listOf("poot", "galit")
                )
            )
        ),
        EntrySeed(
            id = "tl_ganda",
            headword = "ganda",
            language = "tl",
            targetLanguage = "en",
            partOfSpeech = "Pangngalan / Salitang-ugat (Noun / Root)",
            inflections = "maganda (beautiful); kagandahan (beauty); pinakamaganda (most beautiful)",
            ipa = "/ɡanˈda/",
            isIpaVerified = true,
            syllabication = "gan·da",
            sourceAttribution = "KWF Diksyonaryo",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Pangngalan (Noun)",
                    definition = "Katangiang kaaya-aya sa paningin, pandinig, o damdamin.",
                    primaryTranslation = "Beauty",
                    alternatives = listOf("Loveliness", "Elegance"),
                    examples = listOf(
                        "Kahanga-hanga ang ganda ng kalikasan sa Palawan." to "The beauty of nature in Palawan is admirable."
                    ),
                    synonyms = listOf("rikit", "alindog"),
                    antonyms = listOf("pangit")
                )
            )
        ),
        EntrySeed(
            id = "tl_isip",
            headword = "isip",
            language = "tl",
            targetLanguage = "en",
            partOfSpeech = "Pangngalan / Pandiwa (Noun / Verb)",
            inflections = "mag-isip, nag-iisip, mag-iisip • kaisipan (thought/idea)",
            ipa = "/ˈʔi.sɪp/",
            isIpaVerified = true,
            syllabication = "i·sip",
            sourceAttribution = "KWF Diksyonaryo",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Pangngalan (Noun)",
                    definition = "Kakayahan ng tao na umunawa, magmuni-muni, at magpasya.",
                    primaryTranslation = "Mind / thought",
                    alternatives = listOf("Intellect", "Idea"),
                    examples = listOf(
                        "Gamitin ang isip bago magdesisyon." to "Use your mind before making a decision."
                    ),
                    synonyms = listOf("diwa", "kaisipan", "utak")
                ),
                SenseSeed(
                    senseNumber = 2,
                    partOfSpeech = "Pandiwa (Verb)",
                    definition = "Pagbubuo ng ideya o pagsusuri sa isipan.",
                    primaryTranslation = "Think",
                    examples = listOf(
                        "Nag-iisip siya ng malinaw na solusyon." to "She is thinking of a clear solution."
                    )
                )
            )
        ),
        EntrySeed(
            id = "tl_guro",
            headword = "guro",
            language = "tl",
            targetLanguage = "en",
            partOfSpeech = "Pangngalan (Noun)",
            inflections = "mga guro (teachers); pagtuturo (teaching)",
            ipa = "/ˈɡu.ɾoʔ/",
            isIpaVerified = true,
            syllabication = "gu·ro",
            sourceAttribution = "KWF Diksyonaryo",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Pangngalan (Noun)",
                    definition = "Taong nagtuturo at gumagabay sa mga mag-aaral sa paaralan.",
                    primaryTranslation = "Teacher",
                    alternatives = listOf("Educator", "Instructor"),
                    examples = listOf(
                        "Matyagang nagpapaliwanag ang aming guro." to "Our teacher explains patiently."
                    ),
                    synonyms = listOf("titser", "tagapagturo"),
                    antonyms = listOf("mag-aaral")
                )
            )
        ),
        EntrySeed(
            id = "tl_kilig",
            headword = "kilig",
            language = "tl",
            targetLanguage = "en",
            partOfSpeech = "Pangngalan (Noun)",
            register = "Informal / Cultural",
            inflections = "kinikilig (feeling thrilled/giddy); nakakakilig (thrilling/charming)",
            ipa = "/kɪˈlɪɡ/",
            isIpaVerified = true,
            syllabication = "ki·lig",
            sourceAttribution = "KWF Diksyonaryo & Oxford English Dictionary Loanword Entry",
            isDailyVocab = true,
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Pangngalan (Noun)",
                    definition = "Biglaang matinding tuwa o panginginig ng damdamin dahil sa nakatutuwa o romantikong pangyayari.",
                    primaryTranslation = "Exhilaration or romantic thrill",
                    alternatives = listOf("Butterflies in the stomach", "Giddy excitement"),
                    register = "Informal",
                    examples = listOf(
                        "Nakakakilig ang eksena sa pelikula." to "That scene in the movie gives a sweet, thrilling feeling."
                    )
                )
            ),
            usageNotes = listOf(
                "Cross-Linguistic Note" to "'Kilig' was officially added to the Oxford English Dictionary in 2016 because English lacked a concise single-word equivalent."
            )
        ),
        EntrySeed(
            id = "tl_gigil",
            headword = "gigil",
            language = "tl",
            targetLanguage = "en",
            partOfSpeech = "Pangngalan (Noun)",
            register = "Informal / Cultural",
            inflections = "nanggigigil (overwhelmed with urge to squeeze); nakakagigil",
            ipa = "/ˈɡi.ɡɪl/",
            isIpaVerified = true,
            syllabication = "gi·gil",
            sourceAttribution = "KWF Diksyonaryo",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Pangngalan (Noun)",
                    definition = "Matinding pagnanais na pisilin o kurutin ang isang bagay na sobrang kaibig-ibig, o panginginig dahil sa matinding emosyon.",
                    primaryTranslation = "Irresistible urge to squeeze something cute (or tense emotion)",
                    alternatives = listOf("Cute aggression", "Gritted tension"),
                    register = "Informal",
                    examples = listOf(
                        "Nakakagigil ang pisngi ng sanggol!" to "The baby's cheeks make you want to pinch them gently!"
                    )
                )
            )
        ),
        EntrySeed(
            id = "tl_aral",
            headword = "aral",
            language = "tl",
            targetLanguage = "en",
            partOfSpeech = "Pangngalan / Pandiwa (Noun / Verb)",
            inflections = "mag-aral, nag-aaral, mag-aaral • mag-aaral (student) • paaralan (school)",
            ipa = "/ˈʔa.ɾal/",
            isIpaVerified = true,
            syllabication = "a·ral",
            sourceAttribution = "KWF Diksyonaryo",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Pangngalan (Noun)",
                    definition = "Kaalaman o moral na prinsipyong natututuhan mula sa karanasan o pagbabasa.",
                    primaryTranslation = "Lesson / moral teaching",
                    alternatives = listOf("Study", "Counsel"),
                    examples = listOf(
                        "May magandang aral ang kuwentong ito." to "This story carries a good moral lesson."
                    ),
                    synonyms = listOf("leksyon", "turo")
                )
            )
        ),
        EntrySeed(
            id = "tl_tulog",
            headword = "tulog",
            language = "tl",
            targetLanguage = "en",
            partOfSpeech = "Pangngalan / Pandiwa (Noun / Verb)",
            inflections = "matulog, natutulog, matutulog • tulog (asleep)",
            ipa = null,
            isIpaVerified = false,
            syllabication = "tu·log (TU·log = sleep; tu·LOG = asleep)",
            sourceAttribution = "KWF Diksyonaryo",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Pangngalan (Noun)",
                    definition = "Likás na pahinga ng katawan at isipan kung saan nakapikit ang mga mata (TU-log).",
                    primaryTranslation = "Sleep",
                    examples = listOf(
                        "Kailangan mo ng sapat na tulog gabi-gabi." to "You need enough sleep every night."
                    )
                ),
                SenseSeed(
                    senseNumber = 2,
                    partOfSpeech = "Pang-uri (Adjective)",
                    definition = "Nasa kalagayan ng pagtulog; hindi gising (tu-LOG).",
                    primaryTranslation = "Asleep",
                    examples = listOf(
                        "Tulog na ang mga bata." to "The children are already asleep."
                    ),
                    antonyms = listOf("gising")
                )
            )
        ),
        EntrySeed(
            id = "tl_tubig",
            headword = "tubig",
            language = "tl",
            targetLanguage = "en",
            partOfSpeech = "Pangngalan (Noun)",
            inflections = "katubigan (waters/bodies of water)",
            ipa = "/ˈtu.bɪɡ/",
            isIpaVerified = true,
            syllabication = "tu·big",
            sourceAttribution = "KWF Diksyonaryo",
            senses = listOf(
                SenseSeed(
                    senseNumber = 1,
                    partOfSpeech = "Pangngalan (Noun)",
                    definition = "Malinaw na likidong mahalaga sa buhay ng lahat ng nilalang.",
                    primaryTranslation = "Water",
                    examples = listOf(
                        "Huwag mag-aksaya ng tubig." to "Do not waste water."
                    )
                )
            )
        )
    )
}
