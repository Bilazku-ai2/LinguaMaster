package com.example.data.database

internal fun buildTagalogStarterSeeds(): List<EntrySeed> = listOf(
    EntrySeed(
        id = "tl_malasakit",
        headword = "malasakit",
        language = "tl",
        targetLanguage = "en",
        partOfSpeech = "Pangngalan (Noun)",
        register = "Standard / Cultural",
        inflections = "Verb forms: magmalasakit, nagmamalasakit, magmamalasakit • Adj: mapagmalasakit",
        commonPhrases = "taos-pusong malasakit (sincere, selfless concern)",
        relatedWords = "magmalasakit, mapagmalasakit, pakikipagkapuwa",
        extraSearchForms = listOf("magmalasakit", "nagmamalasakit", "magmamalasakit", "mapagmalasakit"),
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
        inflections = "Root: bayan (community/town) • Verb: magbayanihan, nagbabayanihan",
        commonPhrases = "diwa ng bayanihan (spirit of communal unity)",
        relatedWords = "bayan, pagkakaisa, pakikisama",
        extraSearchForms = listOf("magbayanihan", "nagbabayanihan"),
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
        inflections = "Plural: mga bata • Comparative: mas bata (younger) • Verbal: mabata (to bear)",
        commonPhrases = "batang-bata (very young); kabataan (youth)",
        relatedWords = "kabataan, musmos, anak, batain",
        extraSearchForms = listOf("mga bata", "kabataan", "mabata", "batang-bata"),
        ipa = null,
        isIpaVerified = false,
        syllabication = "ba·ta (stress shifts by meaning: BÀ·ta vs. ba·TÁ)",
        sourceAttribution = "KWF Diksyonaryong Filipino",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Pangngalan (Noun)",
                definition = "Musmos o tao na nasa murang edad; anak (BÀ-ta: penultimate stress with glottal stop).",
                primaryTranslation = "Child",
                alternatives = listOf("Kid", "Youngster"),
                contextUsage = "Pronounced /ˈba.taʔ/ with final glottal stop.",
                examples = listOf(
                    "Masayang naglalaro ang mga bata sa parke." to "The children are playing happily in the park."
                ),
                synonyms = listOf("musmos", "paslit"),
                antonyms = listOf("matanda")
            ),
            SenseSeed(
                senseNumber = 2,
                partOfSpeech = "Pang-uri (Adjective)",
                definition = "May mababang bilang ng taon; hindi pa matanda (BÀ-ta).",
                primaryTranslation = "Young",
                examples = listOf(
                    "Bata pa ang guro namin." to "Our teacher is still young."
                ),
                antonyms = listOf("matanda")
            ),
            SenseSeed(
                senseNumber = 3,
                partOfSpeech = "Pangngalan (Noun)",
                definition = "Pagtitiis o pagpapasan ng hirap (ba-TÁ: final stress, no glottal stop).",
                primaryTranslation = "Endurance / suffering",
                register = "Literary",
                contextUsage = "Pronounced /baˈta/; commonly appears in 'hindi mabata' (cannot bear).",
                examples = listOf(
                    "Hindi niya mabata ang matinding lamig." to "She could not endure the intense cold."
                )
            )
        ),
        usageNotes = listOf(
            "Stress & Glottal Stop" to "Pronounced 'BÀ-ta' /ˈba.taʔ/ (penultimate stress + final glottal stop) for 'child/young', and 'ba-TÁ' /baˈta/ (final stress, no glottal stop) for 'to endure'."
        )
    ),
    EntrySeed(
        id = "tl_araw",
        headword = "araw",
        language = "tl",
        targetLanguage = "en",
        partOfSpeech = "Pangngalan (Noun)",
        inflections = "araw-araw (daily / every day); kaarawan (birthday)",
        relatedWords = "liwanag, umaga, gabi, buwan",
        extraSearchForms = listOf("araw-araw", "kaarawan", "mga araw"),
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
        relatedWords = "wasto, tumpak, itama, mali",
        extraSearchForms = listOf("tumama", "tumatama", "tatama", "itama"),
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
        ),
        usageNotes = listOf(
            "Pronunciation Distinction" to "'TÀ-ma' (/ˈta.maʔ/, final glottal stop) means 'correct', whereas 'TA-ma' (/ˈta.ma/, smooth final vowel) means 'hit' or 'impact'."
        )
    ),
    EntrySeed(
        id = "tl_mahal",
        headword = "mahal",
        language = "tl",
        targetLanguage = "en",
        partOfSpeech = "Pang-uri / Pangngalan (Adjective / Noun)",
        inflections = "Verb: mahalin, minamahal, mamahalin • Adj: napakamahal • pagmamahal (love)",
        commonPhrases = "Mahal kita (I love you); mahal ang bilihin (goods are expensive)",
        relatedWords = "pag-ibig, pagmamahal, minamahal, mura",
        extraSearchForms = listOf("mahalin", "minamahal", "mamahalin", "napakamahal", "pagmamahal"),
        ipa = "/maˈhal/",
        isIpaVerified = true,
        syllabication = "ma·hal",
        sourceAttribution = "KWF Diksyonaryo",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Pang-uri (Adjective / Stative)",
                definition = "Itinatangi nang may pag-ibig o malalim na pagpapahalaga; iniibig.",
                primaryTranslation = "Dear / loved",
                alternatives = listOf("Beloved", "Cherished"),
                contextUsage = "Used as predicate in 'Mahal ko...' ('I love...') or 'Mahal kita' ('I love you').",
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
            ),
            SenseSeed(
                senseNumber = 3,
                partOfSpeech = "Pangngalan (Noun)",
                definition = "Minamahal na tao o kasintahan.",
                primaryTranslation = "Beloved / love (term of endearment)",
                register = "Informal / Affectionate",
                examples = listOf(
                    "Salamat sa pagdating, mahal." to "Thank you for coming, my love."
                )
            )
        )
    ),
    EntrySeed(
        id = "tl_buhay",
        headword = "buhay",
        language = "tl",
        targetLanguage = "en",
        partOfSpeech = "Pangngalan / Pang-uri (Noun / Adjective)",
        inflections = "mabuhay (to live); kabuhayan (livelihood); nabubuhay (living)",
        relatedWords = "mabuhay, kabuhayan, hininga",
        extraSearchForms = listOf("mabuhay", "kabuhayan", "nabubuhay"),
        ipa = null,
        isIpaVerified = false,
        syllabication = "bu·hay (BÚ·hay = life; bu·HÁY = alive)",
        sourceAttribution = "KWF Diksyonaryo",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Pangngalan (Noun)",
                definition = "Kalagayan ng pag-iral ng isang nilalang na humihinga, lumalaki, at kumikilos (BÚ-hay).",
                primaryTranslation = "Life",
                examples = listOf(
                    "Mahalaga ang bawat sandali ng buhay." to "Every moment of life is precious."
                ),
                antonyms = listOf("kamatayan")
            ),
            SenseSeed(
                senseNumber = 2,
                partOfSpeech = "Pang-uri (Adjective)",
                definition = "May hininga pa; hindi patay (bu-HÁY).",
                primaryTranslation = "Alive",
                alternatives = listOf("Living"),
                examples = listOf(
                    "Buhay pa ang mga sinaunang tradisyon." to "The ancient traditions are still alive."
                ),
                antonyms = listOf("patay")
            )
        ),
        usageNotes = listOf(
            "Stress Pair" to "'BÚ-hay' (/ˈbu.haɪ/) = life (noun); 'bu-HÁY' (/buˈhaɪ/) = alive (adjective)."
        )
    ),
    EntrySeed(
        id = "tl_salamat",
        headword = "salamat",
        language = "tl",
        targetLanguage = "en",
        partOfSpeech = "Pandamdam / Pangngalan (Interjection / Noun)",
        inflections = "magpasalamat (to thank); pasasalamat (thanksgiving/gratitude)",
        commonPhrases = "Maraming salamat (Thank you very much); Salamat po (Thank you, polite)",
        relatedWords = "pasasalamat, magpasalamat, walang anuman",
        extraSearchForms = listOf("magpasalamat", "pasasalamat", "nagpapasalamat"),
        ipa = "/saˈla.mat/",
        isIpaVerified = true,
        syllabication = "sa·la·mat",
        sourceAttribution = "KWF Diksyonaryo",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Pandamdam (Interjection)",
                definition = "Pagpapahayag ng pagpapahalaga sa kabutihan o tulong na tinanggap.",
                primaryTranslation = "Thank you",
                alternatives = listOf("Thanks", "Many thanks"),
                examples = listOf(
                    "Maraming salamat po sa inyong tulong." to "Thank you very much for your help."
                )
            ),
            SenseSeed(
                senseNumber = 2,
                partOfSpeech = "Pangngalan (Noun)",
                definition = "Pasasalamat o utang na loob sa kabutihang natamo.",
                primaryTranslation = "Thanks / gratitude",
                register = "Formal",
                examples = listOf(
                    "Walang hanggang salamat ang aming ipinaaabot." to "We extend our endless gratitude."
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
        inflections = "kumustahin (to ask about someone's well-being); kinumusta",
        commonPhrases = "Kumusta ka? (How are you?); Kumusta po kayo? (How are you?, formal)",
        relatedWords = "pagbati, kamustahin",
        extraSearchForms = listOf("kumustahin", "kinumusta", "kamusta"),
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
        relatedWords = "pagkain, kainan, kumain, pakain",
        extraSearchForms = listOf("kumain", "kumakain", "kakain", "kainin", "kinain", "kinakain", "kakainin", "pagkain"),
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
                synonyms = listOf("salo-salo")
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
        inflections = "sumulat (wrote), sumusulat (writing), susulat (will write) • isulat • manunulat (writer)",
        relatedWords = "liham, manunulat, kasulatan",
        extraSearchForms = listOf("sumulat", "sumusulat", "susulat", "isulat", "sinulat", "manunulat"),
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
        relatedWords = "tahanan, tirahan, kapitbahay",
        extraSearchForms = listOf("mga bahay", "kapitbahay"),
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
        relatedWords = "bahay, pamilya, tirahan",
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
        relatedWords = "mahal, pagmamahal, umibig",
        extraSearchForms = listOf("umibig", "umiibig", "iibig"),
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
        relatedWords = "maganda, kagandahan, rikit",
        extraSearchForms = listOf("maganda", "kagandahan", "pinakamaganda"),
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
        inflections = "mag-isip, nag-iisip, mag-iisip • isipin • kaisipan (thought/idea)",
        relatedWords = "diwa, kaisipan, isipan",
        extraSearchForms = listOf("mag-isip", "nag-iisip", "mag-iisip", "isipin", "naisip", "kaisipan"),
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
        inflections = "mga guro (teachers); pagtuturo (teaching); magturo (to teach)",
        relatedWords = "mag-aaral, paaralan, pagtuturo",
        extraSearchForms = listOf("mga guro", "magturo", "pagtuturo"),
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
                    "Matiyagang nagpapaliwanag ang aming guro." to "Our teacher explains patiently."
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
        relatedWords = "tuwa, saya, pag-ibig",
        extraSearchForms = listOf("kinikilig", "nakakakilig"),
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
        relatedWords = "tuwa, inis, damdamin",
        extraSearchForms = listOf("nanggigigil", "nakakagigil", "nakagigigil"),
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
        partOfSpeech = "Pangngalan / Salitang-ugat (Noun / Root)",
        inflections = "mag-aral, nag-aaral, mag-aaral (student) • paaralan (school)",
        relatedWords = "mag-aaral, paaralan, guro, kaalaman",
        extraSearchForms = listOf("mag-aral", "nag-aaral", "mag-aaral", "paaralan", "pag-aaral"),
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
        partOfSpeech = "Pangngalan / Pang-uri / Pandiwa",
        inflections = "matulog (to sleep), natutulog (sleeping), matutulog (will sleep)",
        relatedWords = "pahinga, gising, panaginip",
        extraSearchForms = listOf("matulog", "natutulog", "matutulog", "nakatulog"),
        ipa = null,
        isIpaVerified = false,
        syllabication = "tu·log (TÚ·log = sleep; tu·LÓG = asleep)",
        sourceAttribution = "KWF Diksyonaryo",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Pangngalan (Noun)",
                definition = "Likas na pahinga ng katawan at isipan kung saan nakapikit ang mga mata (TÚ-log).",
                primaryTranslation = "Sleep",
                examples = listOf(
                    "Kailangan mo ng sapat na tulog gabi-gabi." to "You need enough sleep every night."
                )
            ),
            SenseSeed(
                senseNumber = 2,
                partOfSpeech = "Pang-uri (Adjective)",
                definition = "Nasa kalagayan ng pagtulog; hindi gising (tu-LÓG).",
                primaryTranslation = "Asleep",
                examples = listOf(
                    "Tulog na ang mga bata." to "The children are already asleep."
                ),
                antonyms = listOf("gising")
            )
        ),
        usageNotes = listOf(
            "Stress Pair" to "'TÚ-log' (/ˈtu.lɔɡ/) means 'sleep' (noun); 'tu-LÓG' (/tuˈlɔɡ/) means 'asleep' (adjective)."
        )
    ),
    EntrySeed(
        id = "tl_tubig",
        headword = "tubig",
        language = "tl",
        targetLanguage = "en",
        partOfSpeech = "Pangngalan (Noun)",
        inflections = "katubigan (waters/bodies of water)",
        relatedWords = "ilog, dagat, ulan, inom",
        extraSearchForms = listOf("katubigan"),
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
    ),
    // --- Expanded Core Filipino High-Frequency Vocabulary ---
    EntrySeed(
        id = "tl_bago",
        headword = "bago",
        language = "tl",
        targetLanguage = "en",
        partOfSpeech = "Pang-uri / Pangatnig / Salitang-ugat",
        inflections = "magbago (to change); pagbabago (change); bagong (new + linker)",
        relatedWords = "pagbabago, luma, kasalukuyan",
        extraSearchForms = listOf("bagong", "magbago", "nagbago", "pagbabago"),
        ipa = null,
        isIpaVerified = false,
        syllabication = "ba·go (BÁ·go = new / before; ba·GÓ = alter)",
        sourceAttribution = "KWF Diksyonaryo",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Pang-uri (Adjective)",
                definition = "Kamakailan lamang ginawa, binili, o natuklasan; hindi pa luma.",
                primaryTranslation = "New",
                alternatives = listOf("Fresh", "Recent"),
                examples = listOf(
                    "Bago ang diksyonaryong ginagamit namin." to "The dictionary we are using is new."
                ),
                antonyms = listOf("luma")
            ),
            SenseSeed(
                senseNumber = 2,
                partOfSpeech = "Pang-abay / Pangatnig (Adverb / Conjunction)",
                definition = "Una sa panahon o pagkakasunod-sunod kaysa iba.",
                primaryTranslation = "Before",
                examples = listOf(
                    "Maghugas ng kamay bago kumain." to "Wash your hands before eating."
                ),
                antonyms = listOf("pagkatapos")
            )
        )
    ),
    EntrySeed(
        id = "tl_bukas",
        headword = "bukas",
        language = "tl",
        targetLanguage = "en",
        partOfSpeech = "Pang-abay / Pang-uri (Adverb / Adjective)",
        inflections = "buksan (to open); kinabukasan (future/tomorrow)",
        relatedWords = "kahapon, ngayon, sarado, kinabukasan",
        extraSearchForms = listOf("buksan", "binuksan", "bubuksan", "kinabukasan"),
        ipa = null,
        isIpaVerified = false,
        syllabication = "bu·kas (BÚ·kas = tomorrow; bu·KÁS = open)",
        sourceAttribution = "KWF Diksyonaryo",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Pang-abay (Adverb)",
                definition = "Ang araw pagkatapos ng ngayon (stress: BÚ-kas).",
                primaryTranslation = "Tomorrow",
                examples = listOf(
                    "Aalis kami papuntang Iloilo bukas ng umaga." to "We are leaving for Iloilo tomorrow morning."
                ),
                antonyms = listOf("kahapon")
            ),
            SenseSeed(
                senseNumber = 2,
                partOfSpeech = "Pang-uri (Adjective)",
                definition = "Hindi nakapinid o nakasara; maluwag ang pagtanggap (stress: bu-KÁS).",
                primaryTranslation = "Open",
                examples = listOf(
                    "Bukas ang silid-aklatan hanggang alas-singko." to "The library is open until five o'clock."
                ),
                antonyms = listOf("sarado")
            )
        ),
        usageNotes = listOf(
            "Stress Pair" to "'BÚ-kas' (/ˈbu.kas/) means 'tomorrow'; 'bu-KÁS' (/buˈkas/) means 'open'."
        )
    ),
    EntrySeed(
        id = "tl_mahirap",
        headword = "mahirap",
        language = "tl",
        targetLanguage = "en",
        partOfSpeech = "Pang-uri (Adjective)",
        inflections = "hirap (difficulty); kahirapan (poverty/hardship); pinakamahirap",
        relatedWords = "kahirapan, madali, mayaman",
        extraSearchForms = listOf("hirap", "kahirapan", "nahirapan", "mas mahirap"),
        ipa = "/maˈhi.ɾap/",
        isIpaVerified = true,
        syllabication = "ma·hi·rap",
        sourceAttribution = "KWF Diksyonaryo",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Pang-uri (Adjective)",
                definition = "Nangangailangan ng matinding pagsisikap; hindi madali.",
                primaryTranslation = "Difficult / hard",
                alternatives = listOf("Challenging"),
                examples = listOf(
                    "Hindi mahirap matuto kung may pagtitiyaga." to "Learning is not difficult when you have patience."
                ),
                antonyms = listOf("madali")
            ),
            SenseSeed(
                senseNumber = 2,
                partOfSpeech = "Pang-uri / Pangngalan (Adjective / Noun)",
                definition = "Kulang sa salapi o pangunahing pangangailangan sa buhay.",
                primaryTranslation = "Poor / impoverished",
                examples = listOf(
                    "Tinutulungan ng programa ang mga mahihirap na pamilya." to "The program assists low-income families."
                ),
                antonyms = listOf("mayaman")
            )
        )
    ),
    EntrySeed(
        id = "tl_gabi",
        headword = "gabi",
        language = "tl",
        targetLanguage = "en",
        partOfSpeech = "Pangngalan (Noun)",
        inflections = "kagabi (last night); gabing-gabi (late at night); hatinggabi (midnight)",
        relatedWords = "umaga, araw, buwan, bituin",
        extraSearchForms = listOf("kagabi", "hatinggabi"),
        ipa = null,
        isIpaVerified = false,
        syllabication = "ga·bi (ga·BÍ = night; GÁ·bi = taro)",
        sourceAttribution = "KWF Diksyonaryo",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Pangngalan (Noun)",
                definition = "Bahagi ng maghapon mula paglubog hanggang muling pagsikat ng araw (ga-BÍ).",
                primaryTranslation = "Night / evening",
                examples = listOf(
                    "Tahimik ang nayon pagsapit ng gabi." to "The village is quiet when night falls."
                ),
                antonyms = listOf("umaga", "araw")
            ),
            SenseSeed(
                senseNumber = 2,
                partOfSpeech = "Pangngalan (Noun)",
                definition = "Halamang-ugat na may malalapad na dahon na ginagamit sa pagluluto tulad ng sinigang (GÁ-bi).",
                primaryTranslation = "Taro root",
                examples = listOf(
                    "Nilagyan niya ng gabi ang sabaw ng sinigang." to "She added taro root to the sinigang broth."
                )
            )
        )
    ),
    EntrySeed(
        id = "tl_oras",
        headword = "oras",
        language = "tl",
        targetLanguage = "en",
        partOfSpeech = "Pangngalan (Noun)",
        inflections = "orasan (clock); araw-oras",
        relatedWords = "panahon, minuto, orasan",
        extraSearchForms = listOf("orasan", "mga oras"),
        ipa = "/ˈʔo.ɾas/",
        isIpaVerified = true,
        syllabication = "o·ras",
        sourceAttribution = "KWF Diksyonaryo",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Pangngalan (Noun)",
                definition = "Partikular na punto sa relo o panahong itinakda.",
                primaryTranslation = "Time",
                examples = listOf(
                    "Dumating siya sa tamang oras." to "He arrived on time."
                )
            ),
            SenseSeed(
                senseNumber = 2,
                partOfSpeech = "Pangngalan (Noun)",
                definition = "Yunit ng panahon na binubuo ng animnapung minuto.",
                primaryTranslation = "Hour",
                examples = listOf(
                    "Nag-aral kami sa loob ng dalawang oras." to "We studied for two hours."
                )
            )
        )
    ),
    EntrySeed(
        id = "tl_trabaho",
        headword = "trabaho",
        language = "tl",
        targetLanguage = "en",
        partOfSpeech = "Pangngalan (Noun)",
        inflections = "magtrabaho (to work), nagtatrabaho (working), katrabaho (coworker)",
        relatedWords = "hanapbuhay, opisina, manggagawa",
        extraSearchForms = listOf("magtrabaho", "nagtatrabaho", "magtatrabaho", "katrabaho"),
        ipa = "/tɾaˈba.ho/",
        isIpaVerified = true,
        syllabication = "tra·ba·ho",
        sourceAttribution = "KWF Diksyonaryo",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Pangngalan (Noun)",
                definition = "Gawain o hanapbuhay na pinagkakakitaan.",
                primaryTranslation = "Work / job",
                alternatives = listOf("Occupation", "Task"),
                examples = listOf(
                    "Maayos ang kaniyang trabaho sa ospital." to "Her work at the hospital is going well."
                ),
                synonyms = listOf("hanapbuhay", "gawain")
            )
        )
    ),
    EntrySeed(
        id = "tl_masaya",
        headword = "masaya",
        language = "tl",
        targetLanguage = "en",
        partOfSpeech = "Pang-uri (Adjective)",
        inflections = "saya (joy); kasiyahan (happiness); pinakamasaya",
        relatedWords = "maligaya, kasiyahan, tuwa",
        extraSearchForms = listOf("saya", "kasiyahan", "pinakamasaya"),
        ipa = "/maˈsa.ja/",
        isIpaVerified = true,
        syllabication = "ma·sa·ya",
        sourceAttribution = "KWF Diksyonaryo",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Pang-uri (Adjective)",
                definition = "Nakadarama o nagpapahayag ng galak at kasiyahan.",
                primaryTranslation = "Happy / joyful",
                alternatives = listOf("Cheerful", "Glad"),
                examples = listOf(
                    "Masaya silang nagkuwentuhan pagkatapos ng klase." to "They chatted happily after class."
                ),
                synonyms = listOf("maligaya", "galak"),
                antonyms = listOf("malungkot")
            )
        )
    ),
    EntrySeed(
        id = "tl_malungkot",
        headword = "malungkot",
        language = "tl",
        targetLanguage = "en",
        partOfSpeech = "Pang-uri (Adjective)",
        inflections = "lungkot (sadness); kalungkutan (sorrow); nalungkot",
        relatedWords = "kalungkutan, masaya, pighati",
        extraSearchForms = listOf("lungkot", "kalungkutan", "nalungkot"),
        ipa = "/ma.lʊŋˈkot/",
        isIpaVerified = true,
        syllabication = "ma·lung·kot",
        sourceAttribution = "KWF Diksyonaryo",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Pang-uri (Adjective)",
                definition = "May damdamin ng lungkot o pangungulila.",
                primaryTranslation = "Sad / sorrowful",
                examples = listOf(
                    "Malungkot siya nang umalis ang kaniyang kaibigan." to "He was sad when his friend left."
                ),
                antonyms = listOf("masaya", "maligaya")
            )
        )
    ),
    EntrySeed(
        id = "tl_pagkain",
        headword = "pagkain",
        language = "tl",
        targetLanguage = "en",
        partOfSpeech = "Pangngalan (Noun)",
        inflections = "mga pagkain (foods) • Root: kain (eat)",
        relatedWords = "kain, hapunan, almusal, ulam",
        extraSearchForms = listOf("mga pagkain"),
        ipa = "/paɡˈka.ʔɪn/",
        isIpaVerified = true,
        syllabication = "pag·ka·in",
        sourceAttribution = "KWF Diksyonaryo",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Pangngalan (Noun)",
                definition = "Anumang bagay na kinakain upang magbigay ng lakas at sustansiya sa katawan.",
                primaryTranslation = "Food / meal",
                examples = listOf(
                    "Masustansiya ang lutong-bahay na pagkain." to "Home-cooked food is nutritious."
                )
            )
        )
    ),
    EntrySeed(
        id = "tl_paaralan",
        headword = "paaralan",
        language = "tl",
        targetLanguage = "en",
        partOfSpeech = "Pangngalan (Noun)",
        inflections = "mga paaralan (schools) • Root: aral (study)",
        relatedWords = "aral, guro, mag-aaral, silid-aralan",
        extraSearchForms = listOf("mga paaralan"),
        ipa = "/pa.ʔa.ɾaˈlan/",
        isIpaVerified = true,
        syllabication = "pa·a·ra·lan",
        sourceAttribution = "KWF Diksyonaryo",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Pangngalan (Noun)",
                definition = "Institusyong pangedukasyon kung saan nag-aaral ang mga estudyante.",
                primaryTranslation = "School",
                alternatives = listOf("Academy"),
                examples = listOf(
                    "Malapit sa aming bahay ang pampublikong paaralan." to "The public school is near our house."
                ),
                synonyms = listOf("eskuwelahan")
            )
        )
    ),
    EntrySeed(
        id = "tl_wika",
        headword = "wika",
        language = "tl",
        targetLanguage = "en",
        partOfSpeech = "Pangngalan (Noun)",
        inflections = "mga wika (languages); wikang pambansa (national language)",
        relatedWords = "salita, balarila, lingguwistika",
        extraSearchForms = listOf("mga wika", "wikang"),
        ipa = "/ˈwi.kaʔ/",
        isIpaVerified = true,
        syllabication = "wi·ka",
        sourceAttribution = "KWF Diksyonaryo",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Pangngalan (Noun)",
                definition = "Sistema ng mga tunog, salita, at tuntunin na ginagamit sa pakikipagtalastasan.",
                primaryTranslation = "Language",
                examples = listOf(
                    "Mahalagang pagyamanin ang sariling wika." to "It is important to enrich our own language."
                ),
                synonyms = listOf("lengguwahe")
            ),
            SenseSeed(
                senseNumber = 2,
                partOfSpeech = "Pangngalan (Noun)",
                definition = "Sinabi o pahayag ng isang tao.",
                primaryTranslation = "Statement / words said",
                register = "Formal / Literary",
                examples = listOf(
                    "\"Mag-ingat kayo,\" wika ng matanda." to "\"Be careful,\" the elder said."
                )
            )
        )
    ),
    EntrySeed(
        id = "tl_kaibigan",
        headword = "kaibigan",
        language = "tl",
        targetLanguage = "en",
        partOfSpeech = "Pangngalan (Noun)",
        inflections = "magkaibigan (friends with each other); pagkakaibigan (friendship)",
        relatedWords = "kapuwa, pakikisama, kaaway",
        extraSearchForms = listOf("magkaibigan", "pagkakaibigan", "mga kaibigan"),
        ipa = null,
        isIpaVerified = false,
        syllabication = "ka·i·bi·gan (ka·i·BÍ·gan = friend; ka·I·bi·gan = beloved/desire)",
        sourceAttribution = "KWF Diksyonaryo",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Pangngalan (Noun)",
                definition = "Taong malapit sa kalooban, pinagtitiwalaan, at kasama sa kasiyahan o pagsubok.",
                primaryTranslation = "Friend",
                alternatives = listOf("Companion"),
                examples = listOf(
                    "Tapat ang tunay na kaibigan sa lahat ng panahon." to "A true friend is faithful at all times."
                ),
                synonyms = listOf("katoto"),
                antonyms = listOf("kaaway")
            )
        )
    ),
    EntrySeed(
        id = "tl_pamilya",
        headword = "pamilya",
        language = "tl",
        targetLanguage = "en",
        partOfSpeech = "Pangngalan (Noun)",
        inflections = "mga pamilya (families); kapamilya (family member)",
        relatedWords = "magulang, anak, tahanan, mag-anak",
        extraSearchForms = listOf("kapamilya", "mga pamilya"),
        ipa = "/paˈmil.ja/",
        isIpaVerified = true,
        syllabication = "pa·mil·ya",
        sourceAttribution = "KWF Diksyonaryo",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Pangngalan (Noun)",
                definition = "Pangunahing yunit ng lipunan na binubuo ng mga magulang, anak, o kamag-anak.",
                primaryTranslation = "Family",
                alternatives = listOf("Household"),
                examples = listOf(
                    "Sama-samang kumakain ang aming pamilya." to "Our family eats together."
                ),
                synonyms = listOf("mag-anak")
            )
        )
    ),
    EntrySeed(
        id = "tl_umaga",
        headword = "umaga",
        language = "tl",
        targetLanguage = "en",
        partOfSpeech = "Pangngalan (Noun)",
        inflections = "kinaumagahan (the following morning); almusal (breakfast)",
        relatedWords = "araw, tanghali, hapon, gabi",
        extraSearchForms = listOf("kinaumagahan"),
        ipa = "/ʔuˈma.ɡa/",
        isIpaVerified = true,
        syllabication = "u·ma·ga",
        sourceAttribution = "KWF Diksyonaryo",
        senses = listOf(
            SenseSeed(
                senseNumber = 1,
                partOfSpeech = "Pangngalan (Noun)",
                definition = "Unang bahagi ng araw mula bukang-liwayway hanggang bago magtanghali.",
                primaryTranslation = "Morning",
                examples = listOf(
                    "Presko ang hangin tuwing umaga." to "The air is fresh every morning."
                ),
                antonyms = listOf("gabi", "hapon")
            )
        )
    )
)
