package com.example.data.repository

import android.content.Context
import com.example.data.database.AvailableBundledPack
import com.example.data.database.DictionaryPackImporter
import com.example.data.database.LinguaDatabase
import com.example.data.database.MorphologyNormalizer
import com.example.data.database.PackImportResult
import com.example.data.database.StarterDictionarySeeder
import com.example.data.database.dao.DictionaryDao
import com.example.data.database.entities.DictionaryEntryWithDetails
import com.example.data.database.entities.DownloadedDictionaryPackEntity
import com.example.data.database.entities.FavoriteWordEntity
import com.example.data.database.entities.NotebookFolderEntity
import com.example.data.database.entities.SearchHistoryEntity
import com.example.data.database.entities.TranslationHistoryEntity
import com.example.data.database.entities.VocabularyProgressEntity
import com.example.data.preferences.LanguageDirection
import com.example.domain.search.DictionaryWordComparison
import com.example.domain.search.SmartSearchAnalysis
import com.example.domain.search.SmartSearchEngine
import com.example.domain.translation.StructuredTranslationResult
import com.example.domain.vocabulary.VocabularyStudyEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class DictionaryRepository(
    private val dao: DictionaryDao,
    private val packImporter: DictionaryPackImporter = DictionaryPackImporter(dao)
) {
    constructor(context: Context) : this(
        LinguaDatabase.getInstance(context.applicationContext).dictionaryDao()
    )

    companion object {
        val DEFAULT_NOTEBOOK_FOLDERS = listOf("General", "Core Verbs", "Cultural", "Academic", "Travel")
        private const val DAY_MILLIS = 86_400_000L
    }

    suspend fun ensureInitialized() {
        StarterDictionarySeeder.ensureSeeded(dao)
        DEFAULT_NOTEBOOK_FOLDERS.forEachIndexed { idx, name ->
            dao.insertNotebookFolder(NotebookFolderEntity(name = name, createdAt = 1000L + idx))
        }
    }

    fun observeWordOfTheDay(epochDay: Long = System.currentTimeMillis() / DAY_MILLIS): Flow<DictionaryEntryWithDetails?> {
        return dao.observeAllEntriesByLanguage("en").map { entries ->
            selectWordOfTheDayForDay(entries, epochDay)
        }
    }

    fun selectWordOfTheDayForDay(
        englishEntries: List<DictionaryEntryWithDetails>,
        epochDay: Long = System.currentTimeMillis() / DAY_MILLIS
    ): DictionaryEntryWithDetails? {
        if (englishEntries.isEmpty()) return null
        val complete = englishEntries.filter { item ->
            item.entry.language == "en" &&
                item.definitions.isNotEmpty() &&
                item.examples.any { it.sourceSentence.isNotBlank() && it.translatedSentence.isNotBlank() }
        }
        val pool = when {
            complete.isNotEmpty() -> complete.sortedBy { it.entry.id }
            else -> englishEntries.sortedBy { it.entry.id }
        }
        val index = Math.floorMod(epochDay, pool.size.toLong()).toInt()
        return pool[index]
    }

    fun observeDailyVocabulary(): Flow<List<DictionaryEntryWithDetails>> = dao.observeDailyVocabulary()

    fun observeAllEntries(): Flow<List<DictionaryEntryWithDetails>> = dao.observeAllEntries()

    fun observeEntriesByLanguage(language: String): Flow<List<DictionaryEntryWithDetails>> =
        dao.observeAllEntriesByLanguage(language)

    fun observeEntryDetails(entryId: String): Flow<DictionaryEntryWithDetails?> =
        dao.observeEntryDetails(entryId)

    suspend fun getEntryDetailsOnce(entryId: String): DictionaryEntryWithDetails? =
        dao.getEntryDetailsOnce(entryId)

    fun searchOffline(query: String, direction: LanguageDirection): Flow<List<DictionaryEntryWithDetails>> {
        val profile = MorphologyNormalizer.buildQueryProfile(query, direction)
        if (profile.exact.isBlank()) {
            return dao.observeAllEntriesByLanguage(direction.sourceLang)
        }
        return dao.searchEntries(
            sourceLang = direction.sourceLang,
            exactQuery = profile.exact,
            stemQuery = profile.primaryStem,
            formQuery = profile.formLikePattern,
            prefixQuery = profile.prefixPattern,
            containsQuery = profile.containsPattern
        ).map { direct ->
            val hasDirectStrongHit = direct.any { item ->
                item.entry.normalizedHeadword == profile.exact ||
                    item.entry.normalizedHeadword == profile.primaryStem ||
                    (profile.formLikePattern.isNotEmpty() && item.entry.searchableForms.contains("|${profile.exact}|"))
            }
            if (hasDirectStrongHit) return@map direct

            val extraStems = profile.candidateStems.filter { it != profile.exact && it != profile.primaryStem }
            if (extraStems.isNotEmpty()) {
                val stemHits = dao.searchEntriesByStemsOnce(direction.sourceLang, extraStems)
                if (stemHits.isNotEmpty()) {
                    val seen = stemHits.map { it.entry.id }.toSet()
                    return@map stemHits + direct.filterNot { it.entry.id in seen }
                }
            }
            direct
        }
    }

    fun observeSmartSearch(query: String, direction: LanguageDirection): Flow<SmartSearchAnalysis> {
        return combine(
            searchOffline(query, direction),
            dao.observeAllEntries()
        ) { direct, all ->
            SmartSearchEngine.analyzeOfflineSearch(
                rawQuery = query,
                direction = direction,
                directResults = direct,
                corpusEntries = all
            )
        }
    }

    suspend fun analyzeSmartSearchOnce(query: String, direction: LanguageDirection): SmartSearchAnalysis {
        val direct = searchOfflineOnce(query, direction)
        val all = dao.getAllEntriesOnce()
        return SmartSearchEngine.analyzeOfflineSearch(
            rawQuery = query,
            direction = direction,
            directResults = direct,
            corpusEntries = all
        )
    }

    suspend fun searchOfflineOnce(query: String, direction: LanguageDirection): List<DictionaryEntryWithDetails> {
        val profile = MorphologyNormalizer.buildQueryProfile(query, direction)
        if (profile.exact.isBlank()) return emptyList()
        val direct = dao.searchEntriesOnce(
            sourceLang = direction.sourceLang,
            exactQuery = profile.exact,
            stemQuery = profile.primaryStem,
            formQuery = profile.formLikePattern,
            prefixQuery = profile.prefixPattern,
            containsQuery = profile.containsPattern
        )
        val hasDirectStrongHit = direct.any { item ->
            item.entry.normalizedHeadword == profile.exact ||
                item.entry.normalizedHeadword == profile.primaryStem ||
                (profile.formLikePattern.isNotEmpty() && item.entry.searchableForms.contains("|${profile.exact}|"))
        }
        if (hasDirectStrongHit) return direct

        val extraStems = profile.candidateStems.filter { it != profile.exact && it != profile.primaryStem }
        if (extraStems.isNotEmpty()) {
            val stemHits = dao.searchEntriesByStemsOnce(direction.sourceLang, extraStems)
            if (stemHits.isNotEmpty()) {
                val seen = stemHits.map { it.entry.id }.toSet()
                return stemHits + direct.filterNot { it.entry.id in seen }
            }
        }
        return direct
    }

    fun observeSuggestions(query: String, direction: LanguageDirection): Flow<List<String>> {
        val profile = MorphologyNormalizer.buildQueryProfile(query, direction)
        val normalized = profile.exact
        if (normalized.isBlank()) {
            return dao.observeSuggestions(direction.sourceLang, "%")
        }
        return combine(
            dao.observeSuggestions(direction.sourceLang, "$normalized%"),
            flow { emit(dao.getHeadwordsByLanguage(direction.sourceLang)) }
        ) { prefixMatches, allHeadwords ->
            if (prefixMatches.size >= 3 || normalized.length < 2) {
                prefixMatches
            } else {
                val stemMatches = allHeadwords.filter { hw ->
                    val normHw = DictionaryPackImporter.normalizeSearchTerm(hw)
                    profile.candidateStems.any { it == normHw }
                }
                val seedList = (prefixMatches + stemMatches).distinct()
                if (seedList.size >= 4) {
                    seedList
                } else {
                    val maxDist = if (normalized.length <= 4) 1 else 2
                    val fuzzyMatches = allHeadwords
                        .asSequence()
                        .filter { hw -> hw !in seedList }
                        .map { hw ->
                            val normHw = DictionaryPackImporter.normalizeSearchTerm(hw)
                            val dist = levenshteinDistance(normalized, normHw)
                            val isSubstr = normHw.contains(normalized) || normalized.contains(normHw)
                            Triple(hw, dist, isSubstr)
                        }
                        .filter { (_, dist, isSubstr) -> dist <= maxDist || isSubstr }
                        .sortedWith(
                            compareBy<Triple<String, Int, Boolean>> { it.second }
                                .thenByDescending { it.third }
                                .thenBy { it.first }
                        )
                        .map { it.first }
                        .take(6 - seedList.size)
                        .toList()
                    (seedList + fuzzyMatches).distinct()
                }
            }
        }
    }

    fun findMatchingUninstalledPacks(
        context: Context,
        query: String,
        direction: LanguageDirection,
        installedPackIds: Set<String>
    ): List<AvailableBundledPack> {
        return packImporter.findMatchingAssetPacksForTerm(context, query, direction, installedPackIds)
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

    // Favorites & Personal Vocabulary Notebook
    fun observeFavorites(): Flow<List<FavoriteWordEntity>> = dao.observeFavorites()

    fun observeIsFavorite(entryId: String): Flow<Boolean> = dao.observeIsFavorite(entryId)

    suspend fun getFavoritesOnce(): List<FavoriteWordEntity> = dao.getFavoritesOnce()

    fun observeNotebookFolders(): Flow<List<NotebookFolderEntity>> = dao.observeNotebookFolders()

    suspend fun getNotebookFoldersOnce(): List<NotebookFolderEntity> = dao.getNotebookFoldersOnce()

    suspend fun createNotebookFolder(rawName: String): String? {
        val cleaned = rawName.trim().take(40)
        if (cleaned.isBlank()) return null
        dao.insertNotebookFolder(NotebookFolderEntity(name = cleaned, createdAt = System.currentTimeMillis()))
        return cleaned
    }

    suspend fun toggleFavorite(entry: DictionaryEntryWithDetails, folderTag: String = "General"): Boolean {
        val currentlyFav = dao.getFavoritesOnce().any { it.entryId == entry.entry.id }
        return if (currentlyFav) {
            dao.removeFavorite(entry.entry.id)
            false
        } else {
            val targetFolder = folderTag.trim().ifBlank { "General" }
            dao.insertNotebookFolder(NotebookFolderEntity(name = targetFolder, createdAt = System.currentTimeMillis()))
            val primary = (entry.definitions.sortedBy { it.senseNumber }
                .firstOrNull()?.primaryTranslation
                ?: entry.translations.firstOrNull { it.isPrimary }?.translatedWord
                ?: entry.entry.headword)
                .trim()
                .ifBlank { entry.entry.headword.ifBlank { entry.entry.id } }
            dao.upsertFavorite(
                FavoriteWordEntity(
                    entryId = entry.entry.id,
                    headword = entry.entry.headword,
                    primaryTranslation = primary,
                    language = entry.entry.language,
                    folderTag = targetFolder,
                    addedAt = System.currentTimeMillis(),
                    personalNote = "",
                    learningStatus = FavoriteWordEntity.LEARNING_STATUS_STILL_LEARNING
                )
            )
            true
        }
    }

    suspend fun upsertFavoriteFromSync(favorite: FavoriteWordEntity) {
        val existing = dao.getFavoritesOnce().firstOrNull { it.entryId == favorite.entryId }
        dao.insertNotebookFolder(
            NotebookFolderEntity(name = favorite.folderTag.ifBlank { "General" }, createdAt = System.currentTimeMillis())
        )
        dao.upsertFavorite(
            favorite.copy(
                personalNote = favorite.personalNote.ifBlank { existing?.personalNote.orEmpty() },
                learningStatus = existing?.learningStatus ?: favorite.learningStatus
            )
        )
    }

    suspend fun removeFavorite(entryId: String) {
        dao.removeFavorite(entryId)
    }

    suspend fun updateFavoriteFolder(entryId: String, folderTag: String) {
        val targetFolder = folderTag.trim().ifBlank { "General" }
        dao.insertNotebookFolder(NotebookFolderEntity(name = targetFolder, createdAt = System.currentTimeMillis()))
        dao.updateFavoriteFolder(entryId, targetFolder)
    }

    suspend fun updateFavoriteNote(entryId: String, note: String) {
        dao.updateFavoriteNote(entryId, note.trim())
    }

    suspend fun updateFavoriteLearningStatus(entryId: String, status: String) {
        val normalizedStatus = if (status == FavoriteWordEntity.LEARNING_STATUS_LEARNED) {
            FavoriteWordEntity.LEARNING_STATUS_LEARNED
        } else {
            FavoriteWordEntity.LEARNING_STATUS_STILL_LEARNING
        }
        dao.updateFavoriteLearningStatus(entryId, normalizedStatus)
    }

    // Search History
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

    // Translation History & Verified Offline Comparison
    fun observeTranslationHistory(): Flow<List<TranslationHistoryEntity>> = dao.observeTranslationHistory()

    suspend fun getTranslationHistoryOnce(): List<TranslationHistoryEntity> = dao.getTranslationHistoryOnce()

    suspend fun buildDictionaryComparison(
        sourceText: String,
        direction: LanguageDirection
    ): List<DictionaryWordComparison> {
        val corpus = dao.getAllEntriesOnce()
        return SmartSearchEngine.extractDictionaryComparisons(
            sourceText = sourceText,
            direction = direction,
            corpusEntries = corpus
        )
    }

    suspend fun recordTranslationHistory(
        result: StructuredTranslationResult,
        direction: LanguageDirection,
        registerLabel: String,
        comparisons: List<DictionaryWordComparison>,
        isSaved: Boolean = false
    ): Long {
        val vocabSummary = result.importantVocabulary.joinToString(" • ") {
            "${it.term} → ${it.equivalent}"
        }
        return dao.insertTranslationHistory(
            TranslationHistoryEntity(
                sourceText = result.originalText,
                translatedText = result.translatedText,
                literalTranslation = result.literalTranslation,
                direction = direction.code,
                registerLabel = registerLabel,
                explanationSummary = result.explanationOfMeaning,
                importantVocabularySummary = vocabSummary,
                dictionaryComparisonJson = SmartSearchEngine.encodeComparisonsJson(comparisons),
                isSaved = isSaved,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateTranslationSaved(id: Long, isSaved: Boolean) {
        dao.updateTranslationSaved(id, isSaved)
    }

    suspend fun deleteTranslationHistoryItem(id: Long) {
        dao.deleteTranslationHistoryItem(id)
    }

    suspend fun clearTranslationHistory() {
        dao.clearTranslationHistory()
    }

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

    // Vocabulary Learning & SM-2 Spaced Repetition
    fun observeVocabularyProgress(): Flow<List<VocabularyProgressEntity>> =
        dao.observeVocabularyProgress()

    suspend fun getAllVocabularyProgressOnce(): List<VocabularyProgressEntity> =
        dao.getAllVocabularyProgressOnce()

    suspend fun recordVocabularyAnswer(entryId: String, isCorrect: Boolean) {
        val existing = dao.getVocabularyProgressOnce(entryId)
            ?: VocabularyProgressEntity(entryId = entryId)
        val updated = VocabularyStudyEngine.computeNextSchedule(
            existing = existing.copy(entryId = entryId),
            isCorrect = isCorrect
        ).copy(entryId = entryId)
        dao.upsertVocabularyProgress(updated)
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
