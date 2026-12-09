package com.example.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.database.dao.DictionaryDao
import com.example.data.database.entities.AntonymEntity
import com.example.data.database.entities.DictionaryEntryEntity
import com.example.data.database.entities.DownloadedDictionaryPackEntity
import com.example.data.database.entities.ExampleSentenceEntity
import com.example.data.database.entities.FavoriteWordEntity
import com.example.data.database.entities.PronunciationEntity
import com.example.data.database.entities.SearchHistoryEntity
import com.example.data.database.entities.SynonymEntity
import com.example.data.database.entities.TranslationEntity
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
        SearchHistoryEntity::class,
        DownloadedDictionaryPackEntity::class,
        VocabularyProgressEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class LinguaDatabase : RoomDatabase() {
    abstract fun dictionaryDao(): DictionaryDao

    companion object {
        @Volatile
        private var INSTANCE: LinguaDatabase? = null

        fun getInstance(context: Context): LinguaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LinguaDatabase::class.java,
                    "linguamaster_dictionary.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
