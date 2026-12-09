package com.example.data.repository

import android.content.Context
import com.example.data.database.AvailableBundledPack
import com.example.data.database.DictionaryPackImporter
import com.example.data.database.LinguaDatabase
import com.example.data.database.PackImportResult
import com.example.data.database.StarterDictionarySeeder
import com.example.data.database.dao.DictionaryDao
import com.example.data.database.entities.DictionaryEntryWithDetails
import com.example.data.database.entities.DownloadedDictionaryPackEntity
import com.example.data.database.entities.FavoriteWordEntity
import com.example.data.database.entities.SearchHistoryEntity
import com.example.data.database.entities.VocabularyProgressEntity
import com.example.data.preferences.LanguageDirection
import kotlinx.coroutines.flow.Flow

class DictionaryRepository(
    private val dao: DictionaryDao,
    private val packImporter: DictionaryPackImporter = DictionaryPackImporter(dao)
) {
    constructor(context: Context) : this(
        LinguaDatabase.getInstance(context.applicationContext).dictionaryDao()
    )

    suspend fun ensureInitialized() {
        StarterDictionarySeeder.ensureSeeded(dao)
    }

    fun observeWordOfTheDay(): Flow<DictionaryEntryWithDetails?> = dao.observeWordOfTheDay()

    fun observeDailyVocabulary(): Flow<List<DictionaryEntryWithDetails>> = dao.observeDailyVocabulary()

    fun observeAllEntries(): Flow<List<DictionaryEntryWithDetails>> = dao.observeAllEntries()

    fun observeEntriesByLanguage(language: String): Flow<List<DictionaryEntryWithDetails>> =
        dao.observeAllEntriesByLanguage(language)

    fun observeEntryDetails(entryId: String): Flow<DictionaryEntryWithDetails?> =
        dao.observeEntryDetails(entryId)

    suspend fun getEntryDetailsOnce(entryId: String): DictionaryEntryWithDetails? =
        dao.getEntryDetailsOnce(entryId)

    fun searchOffline(query: String, direction: LanguageDirection): Flow<List<DictionaryEntryWithDetails>> {
        val normalized = DictionaryPackImporter.normalizeSearchTerm(query)
        if (normalized.isBlank()) {
            return dao.observeAllEntriesByLanguage(direction.sourceLang)
        }
        return dao.searchEntries(
            sourceLang = direction.sourceLang,
            exactQuery = normalized,
            prefixQuery = "$normalized%",
            containsQuery = "%$normalized%"
        )
    }

    suspend fun searchOfflineOnce(query: String, direction: LanguageDirection): List<DictionaryEntryWithDetails> {
        val normalized = DictionaryPackImporter.normalizeSearchTerm(query)
        if (normalized.isBlank()) return emptyList()
        return dao.searchEntriesOnce(
            sourceLang = direction.sourceLang,
            exactQuery = normalized,
            prefixQuery = "$normalized%",
            containsQuery = "%$normalized%"
        )
    }

    fun observeSuggestions(query: String, direction: LanguageDirection): Flow<List<String>> {
        val normalized = DictionaryPackImporter.normalizeSearchTerm(query)
        if (normalized.isBlank()) {
            return dao.observeSuggestions(direction.sourceLang, "%")
        }
        return kotlinx.coroutines.flow.combine(
            dao.observeSuggestions(direction.sourceLang, "$normalized%"),
            kotlinx.coroutines.flow.flow { emit(dao.getHeadwordsByLanguage(direction.sourceLang)) }
        ) { prefixMatches, allHeadwords ->
            if (prefixMatches.size >= 3 || normalized.length < 2) {
                prefixMatches
            } else {
                val maxDist = if (normalized.length <= 4) 1 else 2
                val fuzzyMatches = allHeadwords
                    .asSequence()
                    .filter { hw -> hw !in prefixMatches }
                    .map { hw ->
                        val normHw = DictionaryPackImporter.normalizeSearchTerm(hw)
                        val dist = levenshteinDistance(normalized, normHw)
                        val isSubstr = normHw.contains(normalized) || normalized.contains(normHw)
                        Triple(hw, dist, isSubstr)
                    }
                    .filter { (_, dist, isSubstr) -> dist <= maxDist || isSubstr }
                    .sortedWith(compareBy<Triple<String, Int, Boolean>> { it.second }.thenByDescending { it.third }.thenBy { it.first })
                    .map { it.first }
                    .take(6 - prefixMatches.size)
                    .toList()
                (prefixMatches + fuzzyMatches).distinct()
            }
        }
    }

    private fun levenshteinDistance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in a.indices) {
            curr[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                curr[j + 1] = minOf(curr[j] + 1, prev[j + 1] + 1, prev[j] + cost)
            }
            curr.copyInto(prev)
        }
        return prev[b.length]
    }

    // Favorites
    fun observeFavorites(): Flow<List<FavoriteWordEntity>> = dao.observeFavorites()

    fun observeIsFavorite(entryId: String): Flow<Boolean> = dao.observeIsFavorite(entryId)

    suspend fun getFavoritesOnce(): List<FavoriteWordEntity> = dao.getFavoritesOnce()

    suspend fun toggleFavorite(entry: DictionaryEntryWithDetails, folderTag: String = "General"): Boolean {
        val currentlyFav = dao.getFavoritesOnce().any { it.entryId == entry.entry.id }
        return if (currentlyFav) {
            dao.removeFavorite(entry.entry.id)
            false
        } else {
            val primary = entry.definitions.sortedBy { it.senseNumber }
                .firstOrNull()?.primaryTranslation
                ?: entry.translations.firstOrNull { it.isPrimary }?.translatedWord
                ?: ""
            dao.upsertFavorite(
                FavoriteWordEntity(
                    entryId = entry.entry.id,
                    headword = entry.entry.headword,
                    primaryTranslation = primary,
                    language = entry.entry.language,
                    folderTag = folderTag,
                    addedAt = System.currentTimeMillis()
                )
            )
            true
        }
    }

    suspend fun upsertFavoriteFromSync(favorite: FavoriteWordEntity) {
        dao.upsertFavorite(favorite)
    }

    suspend fun removeFavorite(entryId: String) {
        dao.removeFavorite(entryId)
    }

    suspend fun updateFavoriteFolder(entryId: String, folderTag: String) {
        dao.updateFavoriteFolder(entryId, folderTag)
    }

    // History
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>> = dao.observeSearchHistory()

    fun observeRecentSearches(): Flow<List<SearchHistoryEntity>> = dao.observeRecentSearches()

    suspend fun recordSearch(query: String, entryId: String?, direction: LanguageDirection) {
        val cleaned = query.trim()
        if (cleaned.isBlank()) return
        dao.deleteDuplicateHistory(cleaned, direction.code)
        dao.insertSearchHistory(
            SearchHistoryEntity(
                query = cleaned,
                entryId = entryId,
                direction = direction.code,
                searchedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun upsertHistoryFromSync(history: SearchHistoryEntity) {
        dao.deleteDuplicateHistory(history.query, history.direction)
        dao.insertSearchHistory(history)
    }

    suspend fun deleteHistoryItem(id: Long) = dao.deleteHistoryItem(id)

    suspend fun clearHistory() = dao.clearSearchHistory()

    // Packs
    fun observeDownloadedPacks(): Flow<List<DownloadedDictionaryPackEntity>> =
        dao.observeDownloadedPacks()

    fun listAvailableAssetPacks(context: Context): List<AvailableBundledPack> =
        packImporter.listAvailableAssetPacks(context)

    suspend fun importBundledPack(context: Context, assetFileName: String): Result<PackImportResult> =
        packImporter.importFromAsset(context, assetFileName)

    suspend fun importPackFromJson(rawJson: String): Result<PackImportResult> =
        packImporter.importFromJsonString(rawJson)

    suspend fun removePack(packId: String) {
        val pack = dao.getPackById(packId) ?: return
        if (!pack.isBundled) {
            dao.deleteEntriesByPack(packId)
            dao.deleteNonBundledPack(packId)
        }
    }

    // Vocabulary Learning
    fun observeVocabularyProgress(): Flow<List<VocabularyProgressEntity>> =
        dao.observeVocabularyProgress()

    suspend fun getAllVocabularyProgressOnce(): List<VocabularyProgressEntity> =
        dao.getAllVocabularyProgressOnce()

    suspend fun recordVocabularyAnswer(entryId: String, isCorrect: Boolean) {
        val existing = dao.getVocabularyProgressOnce(entryId)
        val newCorrect = (existing?.correctCount ?: 0) + if (isCorrect) 1 else 0
        val newIncorrect = (existing?.incorrectCount ?: 0) + if (isCorrect) 0 else 1
        val currentLevel = existing?.masteryLevel ?: 0
        val nextLevel = if (isCorrect) (currentLevel + 1).coerceAtMost(5) else (currentLevel - 1).coerceAtLeast(0)
        dao.upsertVocabularyProgress(
            VocabularyProgressEntity(
                entryId = entryId,
                masteryLevel = nextLevel,
                correctCount = newCorrect,
                incorrectCount = newIncorrect,
                needsReview = !isCorrect,
                lastReviewedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun upsertVocabularyProgressFromSync(progress: VocabularyProgressEntity) {
        val existing = dao.getVocabularyProgressOnce(progress.entryId)
        if (existing == null || progress.lastReviewedAt > existing.lastReviewedAt) {
            dao.upsertVocabularyProgress(progress)
        }
    }

    suspend fun clearLearningCacheAndHistory() {
        dao.clearSearchHistory()
    }
}
