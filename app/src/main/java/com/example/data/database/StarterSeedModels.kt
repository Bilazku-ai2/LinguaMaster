package com.example.data.database

internal data class SenseSeed(
    val senseNumber: Int,
    val partOfSpeech: String,
    val definition: String,
    val primaryTranslation: String,
    val alternatives: List<String> = emptyList(),
    val register: String = "Standard",
    val contextUsage: String = "",
    val examples: List<Pair<String, String>> = emptyList(),
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList()
)

internal data class EntrySeed(
    val id: String,
    val headword: String,
    val language: String,
    val targetLanguage: String,
    val partOfSpeech: String,
    val register: String = "Standard",
    val inflections: String = "",
    val commonPhrases: String = "",
    val relatedWords: String = "",
    val extraSearchForms: List<String> = emptyList(),
    val ipa: String? = null,
    val isIpaVerified: Boolean = false,
    val syllabication: String,
    val sourceAttribution: String,
    val isWordOfDay: Boolean = false,
    val isDailyVocab: Boolean = false,
    val senses: List<SenseSeed>,
    val usageNotes: List<Pair<String, String>> = emptyList()
)
