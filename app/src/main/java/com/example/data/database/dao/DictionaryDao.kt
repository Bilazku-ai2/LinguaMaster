package com.example.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.data.database.entities.AntonymEntity
import com.example.data.database.entities.DictionaryEntryEntity
import com.example.data.database.entities.DictionaryEntryWithDetails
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
import kotlinx.coroutines.flow.Flow

@Dao
interface DictionaryDao {

    @Query("SELECT COUNT(*) FROM dictionary_entries")
    suspend fun getEntryCount(): Int

    @Query("SELECT id FROM dictionary_entries")
    suspend fun getAllEntryIds(): List<String>

    @Query("SELECT id FROM dictionary_entries WHERE packId != :excludedPackId")
    suspend fun getEntryIdsExcludingPack(excludedPackId: String): List<String>

    @Query("SELECT LOWER(normalizedHeadword) || '|' || LOWER(language) FROM dictionary_entries")
    suspend fun getAllHeadwordLanguageKeys(): List<String>

    @Query("SELECT LOWER(normalizedHeadword) || '|' || LOWER(language) FROM dictionary_entries WHERE packId != :excludedPackId")
    suspend fun getHeadwordLanguageKeysExcludingPack(excludedPackId: String): List<String>

    @Transaction
    @Query("SELECT * FROM dictionary_entries WHERE id = :entryId LIMIT 1")
    fun observeEntryDetails(entryId: String): Flow<DictionaryEntryWithDetails?>

    @Transaction
    @Query("SELECT * FROM dictionary_entries WHERE id = :entryId LIMIT 1")
    suspend fun getEntryDetailsOnce(entryId: String): DictionaryEntryWithDetails?

    @Transaction
    @Query(
        """
        SELECT DISTINCT d.* FROM dictionary_entries d
        LEFT JOIN translations t ON d.id = t.entryId
        LEFT JOIN synonyms s ON d.id = s.entryId
        WHERE d.language = :sourceLang
          AND (
            d.normalizedHeadword = :exactQuery
            OR (:stemQuery != '' AND d.normalizedHeadword = :stemQuery)
            OR d.normalizedHeadword LIKE :prefixQuery
            OR d.normalizedHeadword LIKE :containsQuery
            OR d.searchableForms LIKE :formQuery
            OR LOWER(t.translatedWord) LIKE :containsQuery
            OR LOWER(s.word) = :exactQuery
          )
        ORDER BY
          CASE
            WHEN d.normalizedHeadword = :exactQuery THEN 0
            WHEN d.searchableForms LIKE :formQuery THEN 1
            WHEN :stemQuery != '' AND d.normalizedHeadword = :stemQuery THEN 2
            WHEN d.normalizedHeadword LIKE :prefixQuery THEN 3
            WHEN LOWER(t.translatedWord) = :exactQuery THEN 4
            ELSE 5
          END,
          d.headword ASC
        LIMIT 50
        """
    )
    fun searchEntries(
        sourceLang: String,
        exactQuery: String,
        stemQuery: String,
        formQuery: String,
        prefixQuery: String,
        containsQuery: String
    ): Flow<List<DictionaryEntryWithDetails>>

    @Transaction
    @Query(
        """
        SELECT DISTINCT d.* FROM dictionary_entries d
        LEFT JOIN translations t ON d.id = t.entryId
        LEFT JOIN synonyms s ON d.id = s.entryId
        WHERE d.language = :sourceLang
          AND (
            d.normalizedHeadword = :exactQuery
            OR (:stemQuery != '' AND d.normalizedHeadword = :stemQuery)
            OR d.normalizedHeadword LIKE :prefixQuery
            OR d.normalizedHeadword LIKE :containsQuery
            OR d.searchableForms LIKE :formQuery
            OR LOWER(t.translatedWord) LIKE :containsQuery
            OR LOWER(s.word) = :exactQuery
          )
        ORDER BY
          CASE
            WHEN d.normalizedHeadword = :exactQuery THEN 0
            WHEN d.searchableForms LIKE :formQuery THEN 1
            WHEN :stemQuery != '' AND d.normalizedHeadword = :stemQuery THEN 2
            WHEN d.normalizedHeadword LIKE :prefixQuery THEN 3
            WHEN LOWER(t.translatedWord) = :exactQuery THEN 4
            ELSE 5
          END,
          d.headword ASC
        LIMIT 50
        """
    )
    suspend fun searchEntriesOnce(
        sourceLang: String,
        exactQuery: String,
        stemQuery: String,
        formQuery: String,
        prefixQuery: String,
        containsQuery: String
    ): List<DictionaryEntryWithDetails>

    @Transaction
    @Query(
        """
        SELECT * FROM dictionary_entries
        WHERE language = :sourceLang AND normalizedHeadword IN (:stems)
        ORDER BY headword ASC
        LIMIT 25
        """
    )
    suspend fun searchEntriesByStemsOnce(
        sourceLang: String,
        stems: List<String>
    ): List<DictionaryEntryWithDetails>

    @Query(
        """
        SELECT headword FROM dictionary_entries
        WHERE language = :sourceLang AND normalizedHeadword LIKE :prefixQuery
        ORDER BY headword ASC
        LIMIT 8
        """
    )
    fun observeSuggestions(sourceLang: String, prefixQuery: String): Flow<List<String>>

    @Query("SELECT headword FROM dictionary_entries WHERE language = :sourceLang ORDER BY headword ASC")
    suspend fun getHeadwordsByLanguage(sourceLang: String): List<String>

    @Transaction
    @Query("SELECT * FROM dictionary_entries WHERE language = :sourceLang ORDER BY headword ASC")
    fun observeAllEntriesByLanguage(sourceLang: String): Flow<List<DictionaryEntryWithDetails>>

    @Transaction
    @Query("SELECT * FROM dictionary_entries ORDER BY headword ASC")
    fun observeAllEntries(): Flow<List<DictionaryEntryWithDetails>>

    @Transaction
    @Query("SELECT * FROM dictionary_entries WHERE language = :language ORDER BY headword ASC")
    suspend fun getAllEntriesByLanguageOnce(language: String): List<DictionaryEntryWithDetails>

    @Transaction
    @Query("SELECT * FROM dictionary_entries ORDER BY headword ASC")
    suspend fun getAllEntriesOnce(): List<DictionaryEntryWithDetails>

    @Transaction
    @Query("SELECT * FROM dictionary_entries WHERE isWordOfDay = 1 LIMIT 1")
    fun observeWordOfTheDay(): Flow<DictionaryEntryWithDetails?>

    @Transaction
    @Query("SELECT * FROM dictionary_entries WHERE isDailyVocab = 1 ORDER BY headword ASC")
    fun observeDailyVocabulary(): Flow<List<DictionaryEntryWithDetails>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntries(entries: List<DictionaryEntryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDefinitions(definitions: List<WordDefinitionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTranslations(translations: List<TranslationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExamples(examples: List<ExampleSentenceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSynonyms(synonyms: List<SynonymEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAntonyms(antonyms: List<AntonymEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPronunciations(pronunciations: List<PronunciationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUsageNotes(notes: List<UsageNoteEntity>)

    @Query("DELETE FROM dictionary_entries WHERE packId = :packId")
    suspend fun deleteEntriesByPack(packId: String)

    @Transaction
    suspend fun insertFullEntryBundle(
        entries: List<DictionaryEntryEntity>,
        definitions: List<WordDefinitionEntity>,
        translations: List<TranslationEntity>,
        examples: List<ExampleSentenceEntity>,
        synonyms: List<SynonymEntity>,
        antonyms: List<AntonymEntity>,
        pronunciations: List<PronunciationEntity>,
        usageNotes: List<UsageNoteEntity>
    ) {
        insertEntries(entries)
        insertDefinitions(definitions)
        insertTranslations(translations)
        insertExamples(examples)
        insertSynonyms(synonyms)
        insertAntonyms(antonyms)
        insertPronunciations(pronunciations)
        insertUsageNotes(usageNotes)
    }

    @Transaction
    suspend fun replacePackBundle(
        packId: String,
        deleteExistingForPack: Boolean,
        entries: List<DictionaryEntryEntity>,
        definitions: List<WordDefinitionEntity>,
        translations: List<TranslationEntity>,
        examples: List<ExampleSentenceEntity>,
        synonyms: List<SynonymEntity>,
        antonyms: List<AntonymEntity>,
        pronunciations: List<PronunciationEntity>,
        usageNotes: List<UsageNoteEntity>,
        pack: DownloadedDictionaryPackEntity
    ) {
        if (deleteExistingForPack) {
            deleteEntriesByPack(packId)
        }
        insertFullEntryBundle(
            entries = entries,
            definitions = definitions,
            translations = translations,
            examples = examples,
            synonyms = synonyms,
            antonyms = antonyms,
            pronunciations = pronunciations,
            usageNotes = usageNotes
        )
        upsertPack(pack)
    }

    // Favorites
    @Query("SELECT * FROM favorite_words ORDER BY addedAt DESC")
    fun observeFavorites(): Flow<List<FavoriteWordEntity>>

    @Query("SELECT * FROM favorite_words")
    suspend fun getFavoritesOnce(): List<FavoriteWordEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_words WHERE entryId = :entryId)")
    fun observeIsFavorite(entryId: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavorite(favorite: FavoriteWordEntity)

    @Query("DELETE FROM favorite_words WHERE entryId = :entryId")
    suspend fun removeFavorite(entryId: String)

    @Query("UPDATE favorite_words SET folderTag = :folderTag WHERE entryId = :entryId")
    suspend fun updateFavoriteFolder(entryId: String, folderTag: String)

    @Query("UPDATE favorite_words SET personalNote = :note WHERE entryId = :entryId")
    suspend fun updateFavoriteNote(entryId: String, note: String)

    @Query("UPDATE favorite_words SET learningStatus = :status WHERE entryId = :entryId")
    suspend fun updateFavoriteLearningStatus(entryId: String, status: String)

    // Notebook Folders
    @Query("SELECT * FROM notebook_folders ORDER BY createdAt ASC, name ASC")
    fun observeNotebookFolders(): Flow<List<NotebookFolderEntity>>

    @Query("SELECT * FROM notebook_folders ORDER BY createdAt ASC, name ASC")
    suspend fun getNotebookFoldersOnce(): List<NotebookFolderEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNotebookFolder(folder: NotebookFolderEntity)

    @Query("DELETE FROM notebook_folders WHERE name = :name")
    suspend fun deleteNotebookFolder(name: String)

    // Search History
    @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT 100")
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>>

    @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT 12")
    fun observeRecentSearches(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSearchHistory(history: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE query = :query AND direction = :direction")
    suspend fun deleteDuplicateHistory(query: String, direction: String)

    @Query("DELETE FROM search_history WHERE id = :id")
    suspend fun deleteHistoryItem(id: Long)

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()

    // Translation History
    @Query("SELECT * FROM translation_history ORDER BY createdAt DESC LIMIT 100")
    fun observeTranslationHistory(): Flow<List<TranslationHistoryEntity>>

    @Query("SELECT * FROM translation_history ORDER BY createdAt DESC")
    suspend fun getTranslationHistoryOnce(): List<TranslationHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTranslationHistory(entry: TranslationHistoryEntity): Long

    @Query("UPDATE translation_history SET isSaved = :isSaved WHERE id = :id")
    suspend fun updateTranslationSaved(id: Long, isSaved: Boolean)

    @Query("DELETE FROM translation_history WHERE id = :id")
    suspend fun deleteTranslationHistoryItem(id: Long)

    @Query("DELETE FROM translation_history")
    suspend fun clearTranslationHistory()

    // Dictionary Packs
    @Query("SELECT * FROM downloaded_dictionary_packs ORDER BY isBundled DESC, installedAt DESC")
    fun observeDownloadedPacks(): Flow<List<DownloadedDictionaryPackEntity>>

    @Query("SELECT * FROM downloaded_dictionary_packs WHERE packId = :packId LIMIT 1")
    suspend fun getPackById(packId: String): DownloadedDictionaryPackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPack(pack: DownloadedDictionaryPackEntity)

    @Query("DELETE FROM downloaded_dictionary_packs WHERE packId = :packId AND isBundled = 0")
    suspend fun deleteNonBundledPack(packId: String)

    // Vocabulary Progress
    @Query("SELECT * FROM vocabulary_progress")
    fun observeVocabularyProgress(): Flow<List<VocabularyProgressEntity>>

    @Query("SELECT * FROM vocabulary_progress WHERE entryId = :entryId LIMIT 1")
    suspend fun getVocabularyProgressOnce(entryId: String): VocabularyProgressEntity?

    @Query("SELECT * FROM vocabulary_progress")
    suspend fun getAllVocabularyProgressOnce(): List<VocabularyProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVocabularyProgress(progress: VocabularyProgressEntity)

    @Query("DELETE FROM vocabulary_progress")
    suspend fun clearVocabularyProgress()
}
