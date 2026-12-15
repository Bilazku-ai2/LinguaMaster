package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.AvailableBundledPack
import com.example.data.database.entities.DictionaryEntryWithDetails
import com.example.data.database.entities.DownloadedDictionaryPackEntity
import com.example.data.database.entities.FavoriteWordEntity
import com.example.data.database.entities.NotebookFolderEntity
import com.example.data.database.entities.SearchHistoryEntity
import com.example.data.database.entities.TranslationHistoryEntity
import com.example.data.database.entities.VocabularyProgressEntity
import com.example.data.preferences.LanguageDirection
import com.example.data.preferences.SettingsRepository
import com.example.data.preferences.UserSettings
import com.example.data.repository.CloudSyncRepository
import com.example.data.repository.DictionaryRepository
import com.example.data.repository.GoogleSignInCoordinator
import com.example.data.repository.GoogleSignInHelper
import com.example.data.repository.GoogleSignInOutcome
import com.example.data.repository.findActivity
import com.example.domain.ai.AiProviderSelection
import com.example.domain.ai.AiServiceResult
import com.example.domain.ai.AppCheckDebugTokenManager
import com.example.domain.ai.AppCheckSetupSnapshot
import com.example.domain.ai.LinguaAiService
import com.example.domain.ai.OnlineDictionaryAssist
import com.example.domain.grammar.GrammarCheckResult
import com.example.domain.grammar.GrammarLanguage
import com.example.domain.grammar.GrammarRuleEngine
import com.example.domain.pronunciation.PronunciationManager
import com.example.domain.pronunciation.PronunciationState
import com.example.domain.search.DictionaryWordComparison
import com.example.domain.search.QueryClassification
import com.example.domain.search.SmartSearchAnalysis
import com.example.domain.translation.StructuredTranslationResult
import com.example.domain.translation.TranslationRegister
import com.example.ui.theme.FontSizeOption
import com.example.ui.theme.ThemeMode
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AsyncUiState<out T> {
    data object Idle : AsyncUiState<Nothing>
    data object Loading : AsyncUiState<Nothing>
    data class Success<T>(val data: T, val note: String? = null) : AsyncUiState<T>
    data class Error(val message: String, val isOffline: Boolean = false) : AsyncUiState<Nothing>
}

@OptIn(ExperimentalCoroutinesApi::class)
class LinguaViewModel(
    private val dictionaryRepo: DictionaryRepository,
    private val settingsRepo: SettingsRepository,
    private val aiService: LinguaAiService,
    private val pronunciationManager: PronunciationManager,
    private val cloudSyncRepo: CloudSyncRepository,
    private val appCheckDebugManager: AppCheckDebugTokenManager? = null,
    private val signInCoordinatorFactory: ((Context, () -> Unit) -> GoogleSignInCoordinator)? = null
) : ViewModel() {

    val userSettings: StateFlow<UserSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserSettings())

    private val _activeDirection = MutableStateFlow(LanguageDirection.EN_TO_TL)
    val activeDirection: StateFlow<LanguageDirection> = _activeDirection.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedEntryId = MutableStateFlow<String?>(null)
    val selectedEntryId: StateFlow<String?> = _selectedEntryId.asStateFlow()

    val searchResults: StateFlow<List<DictionaryEntryWithDetails>> =
        combine(_searchQuery, _activeDirection) { q, dir -> q to dir }
            .flatMapLatest { (q, dir) -> dictionaryRepo.searchOffline(q, dir) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val smartSearchAnalysis: StateFlow<SmartSearchAnalysis> =
        combine(_searchQuery, _activeDirection) { q, dir -> q to dir }
            .flatMapLatest { (q, dir) -> dictionaryRepo.observeSmartSearch(q, dir) }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5000L),
                SmartSearchAnalysis(
                    query = "",
                    classification = QueryClassification.EMPTY,
                    exactMatches = emptyList(),
                    contextualMatches = emptyList(),
                    spellingSuggestions = emptyList(),
                    extractedKeywords = emptyList()
                )
            )

    val searchSuggestions: StateFlow<List<String>> =
        combine(_searchQuery, _activeDirection) { q, dir -> q to dir }
            .flatMapLatest { (q, dir) -> dictionaryRepo.observeSuggestions(q, dir) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val selectedEntryDetails: StateFlow<DictionaryEntryWithDetails?> =
        _selectedEntryId.flatMapLatest { id ->
            if (id == null) kotlinx.coroutines.flow.flowOf(null)
            else dictionaryRepo.observeEntryDetails(id)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val allEntries: StateFlow<List<DictionaryEntryWithDetails>> = dictionaryRepo.observeAllEntries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val wordOfTheDay: StateFlow<DictionaryEntryWithDetails?> = dictionaryRepo.observeWordOfTheDay()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val dailyVocabulary: StateFlow<List<DictionaryEntryWithDetails>> = dictionaryRepo.observeDailyVocabulary()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val favorites: StateFlow<List<FavoriteWordEntity>> = dictionaryRepo.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val notebookFolders: StateFlow<List<NotebookFolderEntity>> = dictionaryRepo.observeNotebookFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val recentSearches: StateFlow<List<SearchHistoryEntity>> = dictionaryRepo.observeRecentSearches()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val searchHistory: StateFlow<List<SearchHistoryEntity>> = dictionaryRepo.observeSearchHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val translationHistory: StateFlow<List<TranslationHistoryEntity>> =
        dictionaryRepo.observeTranslationHistory()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val downloadedPacks: StateFlow<List<DownloadedDictionaryPackEntity>> =
        dictionaryRepo.observeDownloadedPacks()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val vocabularyProgress: StateFlow<List<VocabularyProgressEntity>> =
        dictionaryRepo.observeVocabularyProgress()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val pronunciationState: StateFlow<PronunciationState> = pronunciationManager.state

    private val _isOnline = MutableStateFlow(aiService.isOnline())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    // Online AI Word Assist state
    private val _onlineWordAssistState =
        MutableStateFlow<AsyncUiState<OnlineDictionaryAssist>>(AsyncUiState.Idle)
    val onlineWordAssistState: StateFlow<AsyncUiState<OnlineDictionaryAssist>> =
        _onlineWordAssistState.asStateFlow()

    // AI Translator state
    private val _translatorInput = MutableStateFlow("")
    val translatorInput: StateFlow<String> = _translatorInput.asStateFlow()

    private val _translatorContextHint = MutableStateFlow("")
    val translatorContextHint: StateFlow<String> = _translatorContextHint.asStateFlow()

    private val _translatorDirection = MutableStateFlow(LanguageDirection.EN_TO_TL)
    val translatorDirection: StateFlow<LanguageDirection> = _translatorDirection.asStateFlow()

    private val _translatorRegister = MutableStateFlow(TranslationRegister.AUTO)
    val translatorRegister: StateFlow<TranslationRegister> = _translatorRegister.asStateFlow()

    private val _translationState =
        MutableStateFlow<AsyncUiState<StructuredTranslationResult>>(AsyncUiState.Idle)
    val translationState: StateFlow<AsyncUiState<StructuredTranslationResult>> =
        _translationState.asStateFlow()

    private val _activeTranslationComparisons =
        MutableStateFlow<List<DictionaryWordComparison>>(emptyList())
    val activeTranslationComparisons: StateFlow<List<DictionaryWordComparison>> =
        _activeTranslationComparisons.asStateFlow()

    private val _activeTranslationHistoryId = MutableStateFlow<Long?>(null)
    val activeTranslationHistoryId: StateFlow<Long?> = _activeTranslationHistoryId.asStateFlow()

    // Grammar Checker state
    private val _grammarLanguage = MutableStateFlow(GrammarLanguage.ENGLISH)
    val grammarLanguage: StateFlow<GrammarLanguage> = _grammarLanguage.asStateFlow()

    private val _grammarInput = MutableStateFlow("")
    val grammarInput: StateFlow<String> = _grammarInput.asStateFlow()

    private val _grammarState =
        MutableStateFlow<AsyncUiState<GrammarCheckResult>>(AsyncUiState.Idle)
    val grammarState: StateFlow<AsyncUiState<GrammarCheckResult>> = _grammarState.asStateFlow()

    // Pack / Settings Feedback
    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _availableBundledPacks = MutableStateFlow<List<AvailableBundledPack>>(emptyList())
    val availableBundledPacks: StateFlow<List<AvailableBundledPack>> =
        _availableBundledPacks.asStateFlow()

    private val _appContext = MutableStateFlow<Context?>(null)

    val matchingAvailablePacks: StateFlow<List<AvailableBundledPack>> =
        combine(
            _searchQuery,
            _activeDirection,
            downloadedPacks,
            _appContext
        ) { query, direction, installed, appCtx ->
            if (appCtx == null || query.isBlank()) {
                emptyList()
            } else {
                val installedIds = installed.map { it.packId }.toSet()
                dictionaryRepo.findMatchingUninstalledPacks(appCtx, query, direction, installedIds)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _syncInProgress = MutableStateFlow(false)
    val syncInProgress: StateFlow<Boolean> = _syncInProgress.asStateFlow()

    private val _currentUser = MutableStateFlow<FirebaseUser?>(null)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _signInInProgress = MutableStateFlow(false)
    val signInInProgress: StateFlow<Boolean> = _signInInProgress.asStateFlow()

    private val _signInError = MutableStateFlow<String?>(null)
    val signInError: StateFlow<String?> = _signInError.asStateFlow()

    private var registeredFirebaseAuth: FirebaseAuth? = null
    private val authStateListener = FirebaseAuth.AuthStateListener { auth ->
        _currentUser.value = auth.currentUser
    }

    private val _appCheckSetupState = MutableStateFlow(
        appCheckDebugManager?.initialSnapshot() ?: AppCheckSetupSnapshot()
    )
    val appCheckSetupState: StateFlow<AppCheckSetupSnapshot> = _appCheckSetupState.asStateFlow()

    init {
        attachAuthListenerIfAvailable()
        viewModelScope.launch {
            dictionaryRepo.ensureInitialized()
            settingsRepo.ensureDefaultGatewayBaseUrl()
            val initialSettings = settingsRepo.settingsFlow.first()
            _activeDirection.value = initialSettings.defaultDirection
            _translatorDirection.value = initialSettings.defaultDirection
            pronunciationManager.setSpeechRate(initialSettings.ttsSpeechRate)
            refreshConnectivity()
        }
        viewModelScope.launch {
            aiService.observeOnlineStatus().collect { online ->
                _isOnline.value = online
            }
        }
    }

    fun attachApplicationContext(context: Context) {
        val appCtx = context.applicationContext
        _appContext.value = appCtx
        attachAuthListenerIfAvailable()
        if (_availableBundledPacks.value.isEmpty()) {
            loadAvailableBundledPacks(appCtx)
        }
    }

    private fun attachAuthListenerIfAvailable() {
        if (registeredFirebaseAuth != null) {
            _currentUser.value = registeredFirebaseAuth?.currentUser
            return
        }
        val auth = runCatching { Firebase.auth }.getOrNull() ?: return
        auth.addAuthStateListener(authStateListener)
        registeredFirebaseAuth = auth
        _currentUser.value = auth.currentUser
    }

    fun refreshAuthState() {
        val auth = registeredFirebaseAuth ?: runCatching { Firebase.auth }.getOrNull()
        _currentUser.value = auth?.currentUser
    }

    fun loadAvailableBundledPacks(context: Context) {
        val appCtx = context.applicationContext
        _appContext.value = appCtx
        viewModelScope.launch {
            _availableBundledPacks.value = dictionaryRepo.listAvailableAssetPacks(appCtx)
        }
    }

    fun refreshConnectivity() {
        _isOnline.value = aiService.isOnline()
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun setDirection(direction: LanguageDirection) {
        _activeDirection.value = direction
        _onlineWordAssistState.value = AsyncUiState.Idle
    }

    fun flipDirection() {
        setDirection(_activeDirection.value.flipped())
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        _onlineWordAssistState.value = AsyncUiState.Idle
    }

    fun submitSearch(query: String = _searchQuery.value, onFoundEntry: ((String) -> Unit)? = null) {
        val cleaned = query.trim()
        _searchQuery.value = cleaned
        if (cleaned.isBlank()) return
        viewModelScope.launch {
            val analysis = dictionaryRepo.analyzeSmartSearchOnce(cleaned, _activeDirection.value)
            val exact = analysis.exactMatches.firstOrNull()
                ?: if (analysis.classification == QueryClassification.SINGLE_WORD) {
                    dictionaryRepo.searchOfflineOnce(cleaned, _activeDirection.value).firstOrNull()
                } else {
                    null
                }

            dictionaryRepo.recordSearch(cleaned, exact?.entry?.id, _activeDirection.value)
            if (exact != null && analysis.classification == QueryClassification.SINGLE_WORD) {
                _selectedEntryId.value = exact.entry.id
                onFoundEntry?.invoke(exact.entry.id)
            } else if (exact != null && analysis.exactMatches.isNotEmpty() && analysis.contextualMatches.isEmpty()) {
                _selectedEntryId.value = exact.entry.id
                onFoundEntry?.invoke(exact.entry.id)
            } else {
                _selectedEntryId.value = null
            }
        }
    }

    fun selectEntry(entryId: String, recordInHistory: Boolean = true) {
        _selectedEntryId.value = entryId
        if (recordInHistory) {
            viewModelScope.launch {
                val details = dictionaryRepo.getEntryDetailsOnce(entryId) ?: return@launch
                val dir = if (details.entry.language == "en") LanguageDirection.EN_TO_TL else LanguageDirection.TL_TO_EN
                dictionaryRepo.recordSearch(details.entry.headword, entryId, dir)
            }
        }
    }

    fun clearSelectedEntry() {
        _selectedEntryId.value = null
    }

    fun requestOnlineWordAssist(word: String = _searchQuery.value) {
        refreshConnectivity()
        viewModelScope.launch {
            _onlineWordAssistState.value = AsyncUiState.Loading
            when (val result = aiService.lookupOnlineWordAssist(word, _activeDirection.value)) {
                is AiServiceResult.Success -> {
                    _onlineWordAssistState.value = AsyncUiState.Success(
                        result.data,
                        note = "AI-assisted lookup via ${result.modelUsed}"
                    )
                }
                is AiServiceResult.Error -> {
                    _onlineWordAssistState.value = AsyncUiState.Error(result.message, result.isOffline)
                }
            }
        }
    }

    // Favorites & Personal Vocabulary Notebook
    fun toggleFavorite(entry: DictionaryEntryWithDetails, folderTag: String = "General") {
        viewModelScope.launch {
            val added = dictionaryRepo.toggleFavorite(entry, folderTag)
            _statusBanner.value = if (added) {
                "Saved '${entry.entry.headword}' to Notebook ($folderTag)."
            } else {
                "Removed '${entry.entry.headword}' from Notebook."
            }
        }
    }

    fun removeFavorite(entryId: String) {
        viewModelScope.launch { dictionaryRepo.removeFavorite(entryId) }
    }

    fun updateFavoriteFolder(entryId: String, folderTag: String) {
        viewModelScope.launch { dictionaryRepo.updateFavoriteFolder(entryId, folderTag) }
    }

    fun createNotebookFolder(folderName: String) {
        viewModelScope.launch {
            val created = dictionaryRepo.createNotebookFolder(folderName)
            if (created != null) {
                _statusBanner.value = "Created folder '$created'."
            }
        }
    }

    fun updateFavoriteNote(entryId: String, note: String) {
        viewModelScope.launch {
            dictionaryRepo.updateFavoriteNote(entryId, note)
            _statusBanner.value = "Personal note updated."
        }
    }

    fun updateFavoriteLearningStatus(entryId: String, status: String) {
        viewModelScope.launch {
            dictionaryRepo.updateFavoriteLearningStatus(entryId, status)
        }
    }

    // History
    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { dictionaryRepo.deleteHistoryItem(id) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            dictionaryRepo.clearHistory()
            _statusBanner.value = "Search history cleared."
        }
    }

    fun toggleTranslationSaved(id: Long, isSaved: Boolean) {
        viewModelScope.launch {
            dictionaryRepo.updateTranslationSaved(id, isSaved)
            _statusBanner.value = if (isSaved) "Translation bookmarked." else "Removed bookmark."
        }
    }

    fun deleteTranslationHistoryItem(id: Long) {
        viewModelScope.launch {
            dictionaryRepo.deleteTranslationHistoryItem(id)
            if (_activeTranslationHistoryId.value == id) {
                _activeTranslationHistoryId.value = null
            }
        }
    }

    fun clearTranslationHistory() {
        viewModelScope.launch {
            dictionaryRepo.clearTranslationHistory()
            _activeTranslationHistoryId.value = null
            _statusBanner.value = "Translation history cleared."
        }
    }

    // Translator
    fun updateTranslatorInput(text: String) {
        _translatorInput.value = text
    }

    fun updateTranslatorContextHint(hint: String) {
        _translatorContextHint.value = hint
    }

    fun setTranslatorDirection(dir: LanguageDirection) {
        _translatorDirection.value = dir
    }

    fun flipTranslatorDirection() {
        _translatorDirection.value = _translatorDirection.value.flipped()
    }

    fun setTranslatorRegister(reg: TranslationRegister) {
        _translatorRegister.value = reg
    }

    fun gatewayValidationError(baseUrl: String = userSettings.value.cloudflareGatewayBaseUrl): String? =
        aiService.cloudflareGatewayValidationError(baseUrl)

    val isCloudflareGatewayConfigured: Boolean
        get() = gatewayValidationError() == null

    fun translateText() {
        refreshConnectivity()
        viewModelScope.launch {
            _translationState.value = AsyncUiState.Loading
            _activeTranslationComparisons.value = emptyList()
            _activeTranslationHistoryId.value = null
            val inputSnapshot = _translatorInput.value
            val dirSnapshot = _translatorDirection.value
            val registerSnapshot = _translatorRegister.value
            val settingsSnapshot = settingsRepo.settingsFlow.first()
            val providerSnapshot = settingsSnapshot.aiProvider
            val gatewayBaseUrlSnapshot = settingsSnapshot.cloudflareGatewayBaseUrl
            when (val res = aiService.translateContextual(
                text = inputSnapshot,
                direction = dirSnapshot,
                register = registerSnapshot,
                contextHint = _translatorContextHint.value,
                providerSelection = providerSnapshot,
                gatewayBaseUrlOverride = gatewayBaseUrlSnapshot
            )) {
                is AiServiceResult.Success -> {
                    val comparisons = dictionaryRepo.buildDictionaryComparison(inputSnapshot, dirSnapshot)
                    val historyId = dictionaryRepo.recordTranslationHistory(
                        result = res.data,
                        direction = dirSnapshot,
                        registerLabel = registerSnapshot.label,
                        comparisons = comparisons
                    )
                    _activeTranslationComparisons.value = comparisons
                    _activeTranslationHistoryId.value = historyId
                    _translationState.value = AsyncUiState.Success(
                        res.data,
                        note = "Verified via ${res.modelUsed} • Remaining session quota: ${aiService.remainingSessionQuota()}"
                    )
                }
                is AiServiceResult.Error -> {
                    _translationState.value = AsyncUiState.Error(res.message, res.isOffline)
                }
            }
        }
    }

    // Grammar
    fun setGrammarLanguage(lang: GrammarLanguage) {
        _grammarLanguage.value = lang
        _grammarState.value = AsyncUiState.Idle
    }

    fun updateGrammarInput(text: String) {
        _grammarInput.value = text
    }

    fun inspectGrammarWithAi() {
        refreshConnectivity()
        viewModelScope.launch {
            _grammarState.value = AsyncUiState.Loading
            when (val res = aiService.checkGrammar(_grammarInput.value, _grammarLanguage.value)) {
                is AiServiceResult.Success -> {
                    _grammarState.value = AsyncUiState.Success(
                        res.data,
                        note = "AI Grammar Analysis via ${res.modelUsed}"
                    )
                }
                is AiServiceResult.Error -> {
                    _grammarState.value = AsyncUiState.Error(res.message, res.isOffline)
                }
            }
        }
    }

    fun runOfflineGrammarCheck() {
        val text = _grammarInput.value.trim()
        if (text.isEmpty()) {
            _grammarState.value = AsyncUiState.Error("Please enter a sentence to inspect.")
            return
        }
        val result = GrammarRuleEngine.runOfflineRulePrecheck(text, _grammarLanguage.value)
        _grammarState.value = AsyncUiState.Success(result, note = "Offline deterministic rule check")
    }

    // Vocabulary Learning
    fun recordVocabularyPractice(entryId: String, isCorrect: Boolean) {
        viewModelScope.launch {
            dictionaryRepo.recordVocabularyAnswer(entryId, isCorrect)
        }
    }

    // Pronunciation
    fun speak(text: String, languageCode: String) {
        pronunciationManager.speak(text, languageCode)
    }

    fun repeatLastSpoken() {
        pronunciationManager.repeatLast()
    }

    fun stopSpeaking() {
        pronunciationManager.stop()
    }

    fun setSpeechRate(rate: Float) {
        pronunciationManager.setSpeechRate(rate)
        viewModelScope.launch { settingsRepo.setTtsSpeechRate(rate) }
    }

    fun clearTtsStatus() {
        pronunciationManager.clearStatusMessage()
    }

    // Packs & Settings
    fun installBundledPack(context: Context, assetFileName: String) {
        viewModelScope.launch {
            dictionaryRepo.importBundledPack(context, assetFileName).fold(
                onSuccess = { res ->
                    _statusBanner.value = "${res.packName} v${res.version} installed (${res.importedCount} entries, ${res.skippedDuplicates} duplicates skipped)."
                },
                onFailure = { err ->
                    _statusBanner.value = "Pack install failed: ${err.localizedMessage}"
                }
            )
        }
    }

    fun importPackFromJson(rawJson: String) {
        viewModelScope.launch {
            dictionaryRepo.importPackFromJson(rawJson).fold(
                onSuccess = { res ->
                    _statusBanner.value = "${if (res.wasUpdate) "Updated" else "Imported"} ${res.packName} v${res.version} (${res.importedCount} entries)."
                },
                onFailure = { err ->
                    _statusBanner.value = "Import failed: ${err.localizedMessage}"
                }
            )
        }
    }

    fun removePack(packId: String) {
        viewModelScope.launch {
            dictionaryRepo.removePack(packId)
            _statusBanner.value = "Dictionary pack removed."
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepo.setThemeMode(mode) }
    }

    fun setFontSizeOption(option: FontSizeOption) {
        viewModelScope.launch { settingsRepo.setFontSizeOption(option) }
    }

    fun setDefaultDirection(direction: LanguageDirection) {
        viewModelScope.launch {
            settingsRepo.setDefaultDirection(direction)
            _activeDirection.value = direction
        }
    }

    fun setAiProviderSelection(selection: AiProviderSelection) {
        viewModelScope.launch {
            settingsRepo.setAiProvider(selection)
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            dictionaryRepo.clearLearningCacheAndHistory()
            _onlineWordAssistState.value = AsyncUiState.Idle
            _translationState.value = AsyncUiState.Idle
            _grammarState.value = AsyncUiState.Idle
            _statusBanner.value = "Cache and temporary AI responses cleared."
        }
    }

    // Google Sign-In & Cloud Firestore Synchronization
    fun startGoogleSignIn(context: Context) {
        if (_signInInProgress.value) return
        attachAuthListenerIfAvailable()
        _signInInProgress.value = true
        _signInError.value = null

        val activity = context.findActivity()
        val coordinator = signInCoordinatorFactory?.invoke(context) { refreshAuthState() }
            ?: GoogleSignInHelper.createCoordinator(
                context = context,
                onStateRefreshRequested = { refreshAuthState() }
            )

        viewModelScope.launch {
            try {
                when (val outcome = coordinator.executeSignIn(activity)) {
                    is GoogleSignInOutcome.Success -> {
                        refreshAuthState()
                        _signInError.value = null
                        _signInInProgress.value = false
                        val postSignInWarning = outcome.postSignInWarning
                        if (postSignInWarning != null) {
                            _statusBanner.value = postSignInWarning
                            syncWithCloudInternal(preserveStatusBanner = true)
                        } else {
                            _statusBanner.value = "Signed in with Google."
                            syncWithCloudInternal(preserveStatusBanner = false)
                        }
                    }
                    is GoogleSignInOutcome.Cancelled -> {
                        refreshAuthState()
                        _signInInProgress.value = false
                        _signInError.value = outcome.message
                        _statusBanner.value = outcome.message
                    }
                    is GoogleSignInOutcome.Error -> {
                        refreshAuthState()
                        _signInInProgress.value = false
                        _signInError.value = outcome.message
                        _statusBanner.value = outcome.message
                    }
                }
            } catch (e: CancellationException) {
                _signInInProgress.value = false
                throw e
            } catch (e: Exception) {
                refreshAuthState()
                _signInInProgress.value = false
                val fallbackMsg = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Google Sign-In failed (${e.javaClass.simpleName})."
                _signInError.value = fallbackMsg
                _statusBanner.value = fallbackMsg
            }
        }
    }

    fun signOutGoogle(context: Context) {
        viewModelScope.launch {
            GoogleSignInHelper.signOutSuspend(context)
            refreshAuthState()
            _signInError.value = null
            _statusBanner.value = "Signed out of Google."
        }
    }

    fun clearSignInError() {
        _signInError.value = null
    }

    // Cloud Firestore Sync (strictly gated behind authenticated Firebase user)
    fun syncWithCloudIfSignedIn() {
        syncWithCloudInternal(preserveStatusBanner = false)
    }

    private fun syncWithCloudInternal(preserveStatusBanner: Boolean) {
        val activeUser = registeredFirebaseAuth?.currentUser ?: runCatching { Firebase.auth.currentUser }.getOrNull()
        _currentUser.value = activeUser
        if (activeUser == null || activeUser.uid.isBlank()) {
            _statusBanner.value = "Sign in with Google first to sync Favorites and Vocabulary Progress."
            return
        }
        viewModelScope.launch {
            _syncInProgress.value = true
            cloudSyncRepo.syncLocalDataBidirectionally(dictionaryRepo).fold(
                onSuccess = { count ->
                    settingsRepo.setLastCloudSyncAt(System.currentTimeMillis())
                    if (!preserveStatusBanner) {
                        _statusBanner.value = "Cloud sync complete ($count items synchronized)."
                    }
                },
                onFailure = { err ->
                    if (!preserveStatusBanner) {
                        _statusBanner.value = "Cloud sync failed: ${err.localizedMessage ?: "Check connectivity"}"
                    }
                }
            )
            _syncInProgress.value = false
        }
    }

    fun retrieveAppCheckDebugToken(context: Context) {
        val manager = appCheckDebugManager ?: AppCheckDebugTokenManager(context.applicationContext)
        _appCheckSetupState.value = _appCheckSetupState.value.copy(
            isLoading = true,
            isTestingConnection = false
        )
        viewModelScope.launch {
            _appCheckSetupState.value = manager.retrieveCurrentToken()
        }
    }

    fun testAppCheckConnection(context: Context) {
        val manager = appCheckDebugManager ?: AppCheckDebugTokenManager(context.applicationContext)
        _appCheckSetupState.value = _appCheckSetupState.value.copy(
            isLoading = true,
            isTestingConnection = true
        )
        viewModelScope.launch {
            _appCheckSetupState.value = manager.testAppCheckConnection()
        }
    }

    fun refreshAppCheckSetup(context: Context, forceRefresh: Boolean = true) {
        val manager = appCheckDebugManager ?: AppCheckDebugTokenManager(context.applicationContext)
        _appCheckSetupState.value = _appCheckSetupState.value.copy(
            isLoading = true,
            isTestingConnection = forceRefresh
        )
        viewModelScope.launch {
            _appCheckSetupState.value = manager.refreshDebugSetup(forceRefresh)
        }
    }

    fun postStatusBanner(message: String) {
        _statusBanner.value = message
    }

    override fun onCleared() {
        super.onCleared()
        registeredFirebaseAuth?.removeAuthStateListener(authStateListener)
        registeredFirebaseAuth = null
        pronunciationManager.shutdown()
    }
}
