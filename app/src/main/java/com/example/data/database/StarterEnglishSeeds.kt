package com.example.data.database

internal fun buildEnglishStarterSeeds(): List<EntrySeed> = listOf(
    EntrySeed(
        id = "en_right",
        headword = "right",
        language = "en",
        targetLanguage = "tl",
        partOfSpeech = "Adjective / Noun / Adverb",
        register = "Standard",
        inflections = "Plural: rights • Verb: rights, righted, righting",
        commonPhrases = "right away (kaagad); human rights (karapatang pantao); turn right (kumanan)",
        relatedWords = "rightful, rightly, righteousness",
        extraSearchForms = listOf("rights", "righted", "righting", "rightly"),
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
                contextUsage = "Used for correctness in answers, facts, decisions, or ethics.",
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
                contextUsage = "Used for spatial orientation, directions, and turning.",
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
                contextUsage = "Used in legal, civic, and ethical contexts.",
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
        relatedWords = "bright, enlighten, lightweight",
        extraSearchForms = listOf("lights", "lighter", "lightest", "lit", "lighted", "lighting"),
        ipa = "/laɪt/",
        isIpaVerified = true,
        syllabication = "light",
        sourceAttribution = "Standard English Lexicon & KWF",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Noun",
                definition = "The natural agent that stimulates sight and makes things visible; brightness or lamp.",
                primaryTranslation = "Liwanag",
                alternatives = listOf("Ilaw"),
                contextUsage = "Use 'liwanag' for illumination/radiance and 'ilaw' for a lamp or light fixture.",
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
                contextUsage = "Physical weight or an easy workload.",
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
                contextUsage = "Used when describing shades of color.",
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
        relatedWords = "batter, batting",
        extraSearchForms = listOf("bats", "batted", "batting"),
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
                contextUsage = "Refers to the animal.",
                examples = listOf(
                    "A bat flew out of the cave at dusk." to "Lumipad ang isang paniki mula sa kuweba nang takipsilim."
                )
            ),
            SenseSeed(
                senseNumber = 2,
                partOfSpeech = "Noun",
                definition = "A shaped wooden or metal club used to hit the ball in baseball or cricket.",
                primaryTranslation = "Pamalo",
                alternatives = listOf("Bat sa beysbol"),
                contextUsage = "Sports equipment.",
                examples = listOf(
                    "He swung the baseball bat." to "Iwinasiwas niya ang pamalo sa beysbol."
                )
            ),
            SenseSeed(
                senseNumber = 3,
                partOfSpeech = "Verb",
                definition = "To strike a ball with a bat in sports.",
                primaryTranslation = "Pumalo",
                alternatives = listOf("Hampasin"),
                contextUsage = "Used in baseball, softball, or cricket.",
                examples = listOf(
                    "She batted the ball across the field." to "Pinalo niya ang bola sa kabila ng palaruan."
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
        relatedWords = "banker, banking, riverbank",
        extraSearchForms = listOf("banks", "banker", "banking"),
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
                contextUsage = "Financial services.",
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
                contextUsage = "Geography and nature.",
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
        relatedWords = "student, studious, research",
        extraSearchForms = listOf("studies", "studied", "studying"),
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
                contextUsage = "Use 'mag-aral' when focusing on the learner, and 'pag-aralan' when focusing on the subject studied.",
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
                contextUsage = "Academic or scientific reports.",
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
        relatedWords = "speaker, speech, spoken",
        extraSearchForms = listOf("speaks", "spoke", "spoken", "speaking"),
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
        relatedWords = "writer, writing, written",
        extraSearchForms = listOf("writes", "wrote", "written", "writing"),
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
        relatedWords = "linguistic, bilingual, dialect",
        extraSearchForms = listOf("languages"),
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
        relatedWords = "respectful, respected, po",
        extraSearchForms = listOf("respects", "respected", "respecting", "respectful"),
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
        relatedWords = "courageous, brave, valor",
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
        relatedWords = "hopeful, hopeless",
        extraSearchForms = listOf("hopes", "hoped", "hoping"),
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
                    "We hope for better days ahead." to "Umaasa kaming magkakaroon ng mas mabubuting araw sa hinaharap."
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
        relatedWords = "wise, knowledge, proverb",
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
        relatedWords = "peaceful, calmly, harmony",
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
        relatedWords = "rain, river, drink",
        extraSearchForms = listOf("waters", "watered", "watering"),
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
        relatedWords = "friendly, friendship, kaibigan",
        extraSearchForms = listOf("friends", "friendship"),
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
        relatedWords = "home, parent, pamilya",
        extraSearchForms = listOf("families"),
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
        relatedWords = "library, read, reservation",
        extraSearchForms = listOf("books", "booked", "booking"),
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
        relatedWords = "true, truthful, honesty",
        extraSearchForms = listOf("truths"),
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
        relatedWords = "free, liberty, independence",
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
        relatedWords = "patient, perseverance",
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
        relatedWords = "grateful, thank you, pasasalamat",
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
        relatedWords = "heartfelt, puso, love",
        extraSearchForms = listOf("hearts"),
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
        relatedWords = "sunrise, umaga, dawn",
        extraSearchForms = listOf("mornings"),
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
        relatedWords = "midnight, gabi, darkness",
        extraSearchForms = listOf("nights"),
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
        relatedWords = "fair, law, right",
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
    // --- Expanded Everyday High-Frequency EN Core ---
    EntrySeed(
        id = "en_time",
        headword = "time",
        language = "en",
        targetLanguage = "tl",
        partOfSpeech = "Noun",
        inflections = "Plural: times",
        commonPhrases = "on time (nasa oras); one time (isang beses); in time (sa tamang panahon)",
        relatedWords = "hour, schedule, oras, panahon",
        extraSearchForms = listOf("times"),
        ipa = "/taɪm/",
        isIpaVerified = true,
        syllabication = "time",
        sourceAttribution = "Standard English Lexicon & KWF",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Noun",
                definition = "A measurable period or point as shown on a clock.",
                primaryTranslation = "Oras",
                contextUsage = "Clock time or duration for an appointment.",
                examples = listOf(
                    "What time is our meeting?" to "Anong oras ang ating pulong?"
                )
            ),
            SenseSeed(
                senseNumber = 2,
                partOfSpeech = "Noun",
                definition = "An era, season, or extended period in history or life.",
                primaryTranslation = "Panahon",
                contextUsage = "Period or season rather than hours/minutes.",
                examples = listOf(
                    "Things have changed over time." to "Nagbago ang mga bagay sa paglipas ng panahon."
                )
            ),
            SenseSeed(
                senseNumber = 3,
                partOfSpeech = "Noun",
                definition = "An instance or frequency of an occurrence.",
                primaryTranslation = "Beses",
                alternatives = listOf("Pagkakataon"),
                examples = listOf(
                    "I visited Manila three times." to "Tatlong beses akong bumisita sa Maynila."
                )
            )
        )
    ),
    EntrySeed(
        id = "en_work",
        headword = "work",
        language = "en",
        targetLanguage = "tl",
        partOfSpeech = "Noun / Verb",
        inflections = "Verb: works, worked, working • Noun plural: works",
        commonPhrases = "hard work (masipag na paggawa); go to work (pumasok sa trabaho)",
        relatedWords = "worker, workplace, trabaho",
        extraSearchForms = listOf("works", "worked", "working"),
        ipa = "/wɜːɹk/",
        isIpaVerified = true,
        syllabication = "work",
        sourceAttribution = "Standard English Lexicon & KWF",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Noun",
                definition = "Mental or physical activity done to achieve a purpose or earn a living.",
                primaryTranslation = "Trabaho",
                alternatives = listOf("Gawain"),
                examples = listOf(
                    "She leaves for work at seven." to "Umaalis siya papuntang trabaho nang alas-siyete."
                ),
                synonyms = listOf("job", "labor", "task"),
                antonyms = listOf("rest", "leisure")
            ),
            SenseSeed(
                senseNumber = 2,
                partOfSpeech = "Verb",
                definition = "To perform labor or operate effectively as intended.",
                primaryTranslation = "Magtrabaho",
                alternatives = listOf("Gumana"),
                contextUsage = "Use 'magtrabaho' for a person working, and 'gumana' for a machine or plan functioning.",
                examples = listOf(
                    "Does this microphone work?" to "Gumagana ba ang mikroponong ito?"
                )
            )
        )
    ),
    EntrySeed(
        id = "en_good",
        headword = "good",
        language = "en",
        targetLanguage = "tl",
        partOfSpeech = "Adjective",
        inflections = "Comparative: better • Superlative: best",
        commonPhrases = "good morning (magandang umaga); good news (magandang balita)",
        relatedWords = "kind, skilled, mabuti, masarap",
        extraSearchForms = listOf("better", "best"),
        ipa = "/ɡʊd/",
        isIpaVerified = true,
        syllabication = "good",
        sourceAttribution = "Standard English Lexicon & KWF",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Adjective",
                definition = "Morally admirable, beneficial, or of satisfactory quality.",
                primaryTranslation = "Mabuti",
                alternatives = listOf("Maganda"),
                examples = listOf(
                    "Drinking water is good for your health." to "Mabuti sa kalusugan ang pag-inom ng tubig."
                ),
                antonyms = listOf("bad")
            ),
            SenseSeed(
                senseNumber = 2,
                partOfSpeech = "Adjective",
                definition = "Skilled or proficient at doing something.",
                primaryTranslation = "Magaling",
                alternatives = listOf("Mahusay"),
                examples = listOf(
                    "He is a good teacher." to "Isa siyang mahusay na guro."
                )
            ),
            SenseSeed(
                senseNumber = 3,
                partOfSpeech = "Adjective",
                definition = "Pleasant to taste (for food or drink).",
                primaryTranslation = "Masarap",
                contextUsage = "Used specifically when praising flavor.",
                examples = listOf(
                    "The sinigang is really good." to "Napakasarap ng sinigang."
                )
            )
        )
    ),
    EntrySeed(
        id = "en_bad",
        headword = "bad",
        language = "en",
        targetLanguage = "tl",
        partOfSpeech = "Adjective",
        inflections = "Comparative: worse • Superlative: worst",
        relatedWords = "harmful, spoiled, masama",
        extraSearchForms = listOf("worse", "worst"),
        ipa = "/bæd/",
        isIpaVerified = true,
        syllabication = "bad",
        sourceAttribution = "Standard English Lexicon & KWF",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Adjective",
                definition = "Harmful, unpleasant, or morally wrong.",
                primaryTranslation = "Masama",
                examples = listOf(
                    "Too much sugar is bad for the teeth." to "Masama sa ngipin ang labis na asukal."
                ),
                antonyms = listOf("good")
            ),
            SenseSeed(
                senseNumber = 2,
                partOfSpeech = "Adjective",
                definition = "Spoiled or no longer fresh (food).",
                primaryTranslation = "Panis",
                alternatives = listOf("Sira"),
                contextUsage = "Food spoilage.",
                examples = listOf(
                    "The milk has gone bad." to "Panis na ang gatas."
                )
            )
        )
    ),
    EntrySeed(
        id = "en_old",
        headword = "old",
        language = "en",
        targetLanguage = "tl",
        partOfSpeech = "Adjective",
        inflections = "Comparative: older • Superlative: oldest",
        relatedWords = "elderly, ancient, luma, matanda",
        extraSearchForms = listOf("older", "oldest"),
        ipa = "/oʊld/",
        isIpaVerified = true,
        syllabication = "old",
        sourceAttribution = "Standard English Lexicon & KWF",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Adjective",
                definition = "Having lived for a long time (of people or animals).",
                primaryTranslation = "Matanda",
                contextUsage = "Used exclusively for living beings, not objects.",
                examples = listOf(
                    "My grandfather is eighty years old." to "Walumpung taong gulang na ang lolo ko."
                ),
                antonyms = listOf("young")
            ),
            SenseSeed(
                senseNumber = 2,
                partOfSpeech = "Adjective",
                definition = "Made or existing long ago; worn from use (of things).",
                primaryTranslation = "Luma",
                contextUsage = "Used for inanimate objects, buildings, or clothes—never 'matanda'.",
                examples = listOf(
                    "This is an old dictionary." to "Ito ay isang lumang diksyonaryo."
                ),
                antonyms = listOf("new")
            )
        ),
        usageNotes = listOf(
            "Lexical Distinction" to "Always use 'matanda' for people/animals and 'luma' for objects or clothing."
        )
    ),
    EntrySeed(
        id = "en_hot",
        headword = "hot",
        language = "en",
        targetLanguage = "tl",
        partOfSpeech = "Adjective",
        inflections = "Comparative: hotter • Superlative: hottest",
        relatedWords = "warm, spicy, mainit, maanghang",
        extraSearchForms = listOf("hotter", "hottest"),
        ipa = "/hɑt/",
        isIpaVerified = true,
        syllabication = "hot",
        sourceAttribution = "Standard English Lexicon & KWF",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Adjective",
                definition = "Having a high temperature or giving off heat.",
                primaryTranslation = "Mainit",
                examples = listOf(
                    "Be careful, the soup is hot." to "Mag-ingat ka, mainit ang sabaw."
                ),
                antonyms = listOf("cold")
            ),
            SenseSeed(
                senseNumber = 2,
                partOfSpeech = "Adjective",
                definition = "Containing chili or pungent spices that create a burning sensation in the mouth.",
                primaryTranslation = "Maanghang",
                contextUsage = "Flavor/spice rather than temperature.",
                examples = listOf(
                    "Bicol Express is famous for being hot and creamy." to "Kilala ang Bicol Express sa pagiging maanghang at malinamnam."
                )
            )
        )
    ),
    EntrySeed(
        id = "en_cold",
        headword = "cold",
        language = "en",
        targetLanguage = "tl",
        partOfSpeech = "Adjective / Noun",
        inflections = "Comparative: colder • Superlative: coldest",
        relatedWords = "cool, chilly, malamig, sipon",
        extraSearchForms = listOf("colder", "coldest", "colds"),
        ipa = "/koʊld/",
        isIpaVerified = true,
        syllabication = "cold",
        sourceAttribution = "Standard English Lexicon & KWF",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Adjective",
                definition = "Of or at a low or relatively low temperature.",
                primaryTranslation = "Malamig",
                examples = listOf(
                    "It gets cold in Baguio at night." to "Nagiging malamig sa Baguio kapag gabi."
                ),
                antonyms = listOf("hot", "warm")
            ),
            SenseSeed(
                senseNumber = 2,
                partOfSpeech = "Noun",
                definition = "A common viral infection causing nasal congestion and sneezing.",
                primaryTranslation = "Sipon",
                examples = listOf(
                    "Rest well if you have a cold." to "Magpahinga nang mabuti kung may sipon ka."
                )
            )
        )
    ),
    EntrySeed(
        id = "en_food",
        headword = "food",
        language = "en",
        targetLanguage = "tl",
        partOfSpeech = "Noun",
        inflections = "Plural: foods",
        relatedWords = "meal, eat, pagkain",
        extraSearchForms = listOf("foods"),
        ipa = "/fuːd/",
        isIpaVerified = true,
        syllabication = "food",
        sourceAttribution = "Standard English Lexicon & KWF",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Noun",
                definition = "Any nutritious substance that people or animals eat or drink to maintain life and growth.",
                primaryTranslation = "Pagkain",
                examples = listOf(
                    "Clean food keeps the family strong." to "Pinananatiling malakas ng malinis na pagkain ang pamilya."
                ),
                synonyms = listOf("nourishment", "meal")
            )
        )
    ),
    EntrySeed(
        id = "en_house",
        headword = "house",
        language = "en",
        targetLanguage = "tl",
        partOfSpeech = "Noun",
        inflections = "Plural: houses",
        relatedWords = "home, building, bahay",
        extraSearchForms = listOf("houses"),
        ipa = "/haʊs/",
        isIpaVerified = true,
        syllabication = "house",
        sourceAttribution = "Standard English Lexicon & KWF",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Noun",
                definition = "A building for human habitation.",
                primaryTranslation = "Bahay",
                alternatives = listOf("Tirahan"),
                examples = listOf(
                    "They built a bamboo house near the sea." to "Nagtayo sila ng bahay na kawayan malapit sa dagat."
                ),
                synonyms = listOf("home", "residence")
            )
        )
    ),
    EntrySeed(
        id = "en_school",
        headword = "school",
        language = "en",
        targetLanguage = "tl",
        partOfSpeech = "Noun",
        inflections = "Plural: schools",
        relatedWords = "student, teacher, study, paaralan",
        extraSearchForms = listOf("schools"),
        ipa = "/skuːl/",
        isIpaVerified = true,
        syllabication = "school",
        sourceAttribution = "Standard English Lexicon & KWF",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Noun",
                definition = "An institution for educating children or students.",
                primaryTranslation = "Paaralan",
                alternatives = listOf("Eskuwelahan"),
                examples = listOf(
                    "Classes start early at our school." to "Maagang nagsisimula ang klase sa aming paaralan."
                )
            )
        )
    ),
    EntrySeed(
        id = "en_money",
        headword = "money",
        language = "en",
        targetLanguage = "tl",
        partOfSpeech = "Noun",
        relatedWords = "bank, cash, budget, pera",
        ipa = "/ˈmʌni/",
        isIpaVerified = true,
        syllabication = "mon·ey",
        sourceAttribution = "Standard English Lexicon & KWF",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Noun",
                definition = "A current medium of exchange in the form of coins and banknotes.",
                primaryTranslation = "Pera",
                alternatives = listOf("Salapi"),
                examples = listOf(
                    "Save money for emergencies." to "Mag-ipon ng pera para sa mga kagipitan."
                ),
                synonyms = listOf("currency", "cash", "funds")
            )
        )
    ),
    EntrySeed(
        id = "en_learn",
        headword = "learn",
        language = "en",
        targetLanguage = "tl",
        partOfSpeech = "Verb",
        inflections = "learns, learned / learnt, learning",
        relatedWords = "study, knowledge, education, matuto",
        extraSearchForms = listOf("learns", "learned", "learnt", "learning"),
        ipa = "/lɜːɹn/",
        isIpaVerified = true,
        syllabication = "learn",
        sourceAttribution = "Standard English Lexicon & KWF",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Verb",
                definition = "To gain or acquire knowledge of or skill in something by study or experience.",
                primaryTranslation = "Matuto",
                alternatives = listOf("Matutuhan"),
                examples = listOf(
                    "Children learn quickly through stories." to "Mabilis matuto ang mga bata sa pamamagitan ng mga kuwento."
                ),
                synonyms = listOf("study", "master")
            )
        )
    ),
    EntrySeed(
        id = "en_understand",
        headword = "understand",
        language = "en",
        targetLanguage = "tl",
        partOfSpeech = "Verb",
        inflections = "understands, understood, understanding",
        relatedWords = "comprehend, clarity, maunawaan",
        extraSearchForms = listOf("understands", "understood", "understanding"),
        ipa = "/ˌʌndəɹˈstænd/",
        isIpaVerified = true,
        syllabication = "un·der·stand",
        sourceAttribution = "Standard English Lexicon & KWF",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Verb",
                definition = "To perceive the intended meaning of words, a language, or a situation.",
                primaryTranslation = "Maunawaan",
                alternatives = listOf("Maintindihan"),
                examples = listOf(
                    "Do you understand the instructions?" to "Nauunawaan mo ba ang mga panuto?"
                ),
                synonyms = listOf("comprehend", "grasp")
            )
        )
    ),
    EntrySeed(
        id = "en_happy",
        headword = "happy",
        language = "en",
        targetLanguage = "tl",
        partOfSpeech = "Adjective",
        inflections = "Comparative: happier • Superlative: happiest",
        relatedWords = "joyful, glad, masaya",
        extraSearchForms = listOf("happier", "happiest", "happiness"),
        ipa = "/ˈhæpi/",
        isIpaVerified = true,
        syllabication = "hap·py",
        sourceAttribution = "Standard English Lexicon & KWF",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Adjective",
                definition = "Feeling or showing pleasure, contentment, or joy.",
                primaryTranslation = "Masaya",
                alternatives = listOf("Maligaya"),
                examples = listOf(
                    "We are happy to see you again." to "Masaya kaming makita ka muli."
                ),
                synonyms = listOf("joyful", "glad"),
                antonyms = listOf("sad")
            )
        )
    ),
    EntrySeed(
        id = "en_sad",
        headword = "sad",
        language = "en",
        targetLanguage = "tl",
        partOfSpeech = "Adjective",
        inflections = "Comparative: sadder • Superlative: saddest",
        relatedWords = "sorrow, malungkot",
        extraSearchForms = listOf("sadder", "saddest", "sadness"),
        ipa = "/sæd/",
        isIpaVerified = true,
        syllabication = "sad",
        sourceAttribution = "Standard English Lexicon & KWF",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Adjective",
                definition = "Feeling or showing sorrow; unhappy.",
                primaryTranslation = "Malungkot",
                examples = listOf(
                    "The ending of the story felt sad." to "Malungkot ang wakas ng kuwento."
                ),
                synonyms = listOf("sorrowful", "unhappy"),
                antonyms = listOf("happy", "joyful")
            )
        )
    ),
    EntrySeed(
        id = "en_big",
        headword = "big",
        language = "en",
        targetLanguage = "tl",
        partOfSpeech = "Adjective",
        inflections = "Comparative: bigger • Superlative: biggest",
        relatedWords = "large, huge, malaki",
        extraSearchForms = listOf("bigger", "biggest"),
        ipa = "/bɪɡ/",
        isIpaVerified = true,
        syllabication = "big",
        sourceAttribution = "Standard English Lexicon & KWF",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Adjective",
                definition = "Of considerable size, extent, or importance.",
                primaryTranslation = "Malaki",
                examples = listOf(
                    "That is a big step toward your goal." to "Malaking hakbang iyan tungo sa iyong layunin."
                ),
                synonyms = listOf("large", "huge"),
                antonyms = listOf("small", "little")
            )
        )
    ),
    EntrySeed(
        id = "en_small",
        headword = "small",
        language = "en",
        targetLanguage = "tl",
        partOfSpeech = "Adjective",
        inflections = "Comparative: smaller • Superlative: smallest",
        relatedWords = "tiny, little, maliit",
        extraSearchForms = listOf("smaller", "smallest"),
        ipa = "/smɔːl/",
        isIpaVerified = true,
        syllabication = "small",
        sourceAttribution = "Standard English Lexicon & KWF",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Adjective",
                definition = "Of a size that is less than normal or usual.",
                primaryTranslation = "Maliit",
                alternatives = listOf("Munti"),
                examples = listOf(
                    "Every small act of kindness matters." to "Mahalaga ang bawat maliit na kabutihan."
                ),
                synonyms = listOf("little", "tiny"),
                antonyms = listOf("big", "large")
            )
        )
    ),
    EntrySeed(
        id = "en_new",
        headword = "new",
        language = "en",
        targetLanguage = "tl",
        partOfSpeech = "Adjective",
        inflections = "Comparative: newer • Superlative: newest",
        relatedWords = "fresh, modern, bago",
        extraSearchForms = listOf("newer", "newest"),
        ipa = "/nuː/",
        isIpaVerified = true,
        syllabication = "new",
        sourceAttribution = "Standard English Lexicon & KWF",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Adjective",
                definition = "Not existing before; recently made, introduced, or discovered.",
                primaryTranslation = "Bago",
                examples = listOf(
                    "We welcomed our new classmate today." to "Tinanggap namin ang aming bagong kaklase ngayon."
                ),
                synonyms = listOf("fresh", "recent"),
                antonyms = listOf("old")
            )
        )
    )
)
