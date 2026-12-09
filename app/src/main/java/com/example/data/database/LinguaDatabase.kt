package com.example.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.database.dao.DictionaryDao
import com.example.data.database.entities.AntonymEntity
import com.example.data.database.entities.DictionaryEntryEntity
import com.example.data.database.entities.DownloadedDictionaryPackEntity
import com.example.data.database.entities.ExampleSentenceEntity
import com.example.data.database.entities.FavoriteWordEntity
import com.example.data.database.entities.NotebookFolderEntity
import com.example.data.database.entities.PronunciationEntity
import com.example.data.database.entities.SearchHistoryEntity
import com.example.data.database.entities.SynonymEntity
import com.example.data.database.entities.TranslationEntity
import com.example.data.database.entities.TranslationHistoryEntity
import com.example.data.database.entities.UsageNoteEntity
import com.example.data.database.entities.VocabularyProgressEntity
import com.example.data.database.entities.WordDefinitionEntity

@Database(
    entities = [
        DictionaryEntryEntity::class,
        WordDefinitionEntity::class,
        TranslationEntity::class,
        ExampleSentenceEntity::class,
        SynonymEntity::class,
        AntonymEntity::class,
        PronunciationEntity::class,
        UsageNoteEntity::class,
        FavoriteWordEntity::class,
        NotebookFolderEntity::class,
        SearchHistoryEntity::class,
        TranslationHistoryEntity::class,
        DownloadedDictionaryPackEntity::class,
        VocabularyProgressEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class LinguaDatabase : RoomDatabase() {
    abstract fun dictionaryDao(): DictionaryDao

    companion object {
        @Volatile
        private var INSTANCE: LinguaDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE dictionary_entries ADD COLUMN relatedWords TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE dictionary_entries ADD COLUMN searchableForms TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE word_definitions ADD COLUMN contextUsage TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE favorite_words ADD COLUMN personalNote TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE favorite_words ADD COLUMN learningStatus TEXT NOT NULL DEFAULT 'STILL_LEARNING'"
                )
                db.execSQL(
                    "ALTER TABLE vocabulary_progress ADD COLUMN nextReviewAt INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE vocabulary_progress ADD COLUMN intervalDays INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    "ALTER TABLE vocabulary_progress ADD COLUMN easeFactor REAL NOT NULL DEFAULT 2.5"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS notebook_folders (
                        name TEXT NOT NULL PRIMARY KEY,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS translation_history (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        sourceText TEXT NOT NULL,
                        translatedText TEXT NOT NULL,
                        literalTranslation TEXT NOT NULL,
                        direction TEXT NOT NULL,
                        registerLabel TEXT NOT NULL,
                        explanationSummary TEXT NOT NULL,
                        importantVocabularySummary TEXT NOT NULL,
                        dictionaryComparisonJson TEXT NOT NULL,
                        isSaved INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_translation_history_createdAt ON translation_history(createdAt)"
                )
                listOf("General", "Core Verbs", "Cultural", "Academic", "Travel").forEachIndexed { idx, folder ->
                    db.execSQL(
                        "INSERT OR IGNORE INTO notebook_folders (name, createdAt) VALUES (?, ?)",
                        arrayOf<Any>(folder, 1000L + idx)
                    )
                }
            }
        }

        fun getInstance(context: Context): LinguaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LinguaDatabase::class.java,
                    "linguamaster_dictionary.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
