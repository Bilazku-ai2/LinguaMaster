package com.example.data.database.entities

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(
    tableName = "dictionary_entries",
    indices = [
        Index(value = ["normalizedHeadword"]),
        Index(value = ["language", "targetLanguage"]),
        Index(value = ["packId"])
    ]
)
data class DictionaryEntryEntity(
    @PrimaryKey val id: String,
    val headword: String,
    val normalizedHeadword: String,
    val language: String,
    val targetLanguage: String,
    val partOfSpeech: String,
    val register: String = "Standard",
    val inflections: String = "",
    val commonPhrases: String = "",
    val sourceAttribution: String,
    val packId: String,
    val isWordOfDay: Boolean = false,
    val isDailyVocab: Boolean = false,
    @ColumnInfo(defaultValue = "") val relatedWords: String = "",
    @ColumnInfo(defaultValue = "") val searchableForms: String = ""
)

@Entity(
    tableName = "word_definitions",
    foreignKeys = [
        ForeignKey(
            entity = DictionaryEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["entryId"])]
)
data class WordDefinitionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entryId: String,
    val senseNumber: Int,
    val partOfSpeech: String,
    val definitionText: String,
    val primaryTranslation: String,
    val registerLabel: String = "Standard",
    @ColumnInfo(defaultValue = "") val contextUsage: String = ""
)

@Entity(
    tableName = "translations",
    foreignKeys = [
        ForeignKey(
            entity = DictionaryEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["entryId"]), Index(value = ["translatedWord"])]
)
data class TranslationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entryId: String,
    val senseNumber: Int,
    val translatedWord: String,
    val meaningNote: String = "",
    val isPrimary: Boolean = false,
    val registerLabel: String = "Standard"
)

@Entity(
    tableName = "example_sentences",
    foreignKeys = [
        ForeignKey(
            entity = DictionaryEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["entryId"])]
)
data class ExampleSentenceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entryId: String,
    val senseNumber: Int,
    val sourceSentence: String,
    val translatedSentence: String,
    val registerLabel: String = "Standard"
)

@Entity(
    tableName = "synonyms",
    foreignKeys = [
        ForeignKey(
            entity = DictionaryEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["entryId"])]
)
data class SynonymEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entryId: String,
    val senseNumber: Int = 1,
    val word: String
)

@Entity(
    tableName = "antonyms",
    foreignKeys = [
        ForeignKey(
            entity = DictionaryEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["entryId"])]
)
data class AntonymEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entryId: String,
    val senseNumber: Int = 1,
    val word: String
)

@Entity(
    tableName = "pronunciations",
    foreignKeys = [
        ForeignKey(
            entity = DictionaryEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["entryId"])]
)
data class PronunciationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entryId: String,
    val ipa: String? = null,
    val syllabication: String = "",
    val localeTag: String = "en-US",
    val isIpaVerified: Boolean = false
)

@Entity(
    tableName = "usage_notes",
    foreignKeys = [
        ForeignKey(
            entity = DictionaryEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["entryId"])]
)
data class UsageNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entryId: String,
    val category: String = "Usage",
    val noteText: String
)

@Entity(tableName = "favorite_words")
data class FavoriteWordEntity(
    @PrimaryKey val entryId: String,
    val headword: String,
    val primaryTranslation: String,
    val language: String,
    val folderTag: String = "General",
    val addedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "") val personalNote: String = "",
    @ColumnInfo(defaultValue = "STILL_LEARNING") val learningStatus: String = LEARNING_STATUS_STILL_LEARNING
) {
    companion object {
        const val LEARNING_STATUS_STILL_LEARNING = "STILL_LEARNING"
        const val LEARNING_STATUS_LEARNED = "LEARNED"
    }
}

@Entity(tableName = "notebook_folders")
data class NotebookFolderEntity(
    @PrimaryKey val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "search_history",
    indices = [Index(value = ["searchedAt"])]
)
data class SearchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val query: String,
    val entryId: String? = null,
    val direction: String,
    val searchedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "translation_history",
    indices = [Index(value = ["createdAt"])]
)
data class TranslationHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceText: String,
    val translatedText: String,
    val literalTranslation: String = "",
    val direction: String,
    val registerLabel: String = "Auto",
    val explanationSummary: String = "",
    val importantVocabularySummary: String = "",
    val dictionaryComparisonJson: String = "[]",
    val isSaved: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "downloaded_dictionary_packs")
data class DownloadedDictionaryPackEntity(
    @PrimaryKey val packId: String,
    val name: String,
    val version: String,
    val languageDirection: String,
    val sourceAttribution: String,
    val licenseInfo: String,
    val entryCount: Int,
    val checksumSha256: String,
    val installedAt: Long = System.currentTimeMillis(),
    val isBundled: Boolean = false
)

@Entity(tableName = "vocabulary_progress")
data class VocabularyProgressEntity(
    @PrimaryKey val entryId: String,
    val masteryLevel: Int = 0,
    val correctCount: Int = 0,
    val incorrectCount: Int = 0,
    val needsReview: Boolean = false,
    val lastReviewedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0") val nextReviewAt: Long = 0L,
    @ColumnInfo(defaultValue = "1") val intervalDays: Int = 1,
    @ColumnInfo(defaultValue = "2.5") val easeFactor: Double = 2.5
)

data class DictionaryEntryWithDetails(
    @Embedded val entry: DictionaryEntryEntity,
    @Relation(parentColumn = "id", entityColumn = "entryId")
    val definitions: List<WordDefinitionEntity>,
    @Relation(parentColumn = "id", entityColumn = "entryId")
    val translations: List<TranslationEntity>,
    @Relation(parentColumn = "id", entityColumn = "entryId")
    val examples: List<ExampleSentenceEntity>,
    @Relation(parentColumn = "id", entityColumn = "entryId")
    val synonyms: List<SynonymEntity>,
    @Relation(parentColumn = "id", entityColumn = "entryId")
    val antonyms: List<AntonymEntity>,
    @Relation(parentColumn = "id", entityColumn = "entryId")
    val pronunciations: List<PronunciationEntity>,
    @Relation(parentColumn = "id", entityColumn = "entryId")
    val usageNotes: List<UsageNoteEntity>
)
