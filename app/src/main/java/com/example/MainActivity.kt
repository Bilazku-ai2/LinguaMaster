package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.preferences.SettingsRepository
import com.example.data.repository.CloudSyncRepository
import com.example.data.repository.DictionaryRepository
import com.example.domain.ai.AppCheckDebugTokenManager
import com.example.domain.ai.CloudflareGatewayUrlValidator
import com.example.domain.ai.GatewayUrlValidationResult
import com.example.domain.ai.LinguaAiService
import com.example.domain.ai.configureAppCheck
import com.example.domain.pronunciation.PronunciationManager
import com.example.ui.LinguaViewModel
import com.example.ui.navigation.LinguaDestination
import com.example.ui.screens.DictionaryScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.FirebaseAppCheckSetupScreen
import com.example.ui.screens.GrammarScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TranslatorScreen
import com.example.ui.screens.VocabularyScreen
import com.example.ui.theme.LinguaMasterTheme
import com.example.ui.theme.LocalLinguaSemanticColors

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must configure App Check before creating Firebase AI / App Check consumers
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        val appContext = applicationContext
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return LinguaViewModel(
                    dictionaryRepo = DictionaryRepository(appContext),
                    settingsRepo = SettingsRepository(appContext),
                    aiService = LinguaAiService(appContext),
                    pronunciationManager = PronunciationManager(appContext),
                    cloudSyncRepo = CloudSyncRepository(appContext),
                    appCheckDebugManager = AppCheckDebugTokenManager(appContext)
                ) as T
            }
        }

        setContent {
            val linguaViewModel: LinguaViewModel = viewModel(factory = factory)
            val userSettings by linguaViewModel.userSettings.collectAsStateWithLifecycle()

            LinguaMasterTheme(
                themeMode = userSettings.themeMode,
                fontSizeOption = userSettings.fontSizeOption
            ) {
                LinguaMasterApp(viewModel = linguaViewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LinguaMasterApp(viewModel: LinguaViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = LinguaDestination.fromRoute(backStackEntry?.destination?.route)

    val userSettings by viewModel.userSettings.collectAsStateWithLifecycle()
    val activeDirection by viewModel.activeDirection.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val smartSearchAnalysis by viewModel.smartSearchAnalysis.collectAsStateWithLifecycle()
    val suggestions by viewModel.searchSuggestions.collectAsStateWithLifecycle()
    val selectedEntry by viewModel.selectedEntryDetails.collectAsStateWithLifecycle()
    val allEntries by viewModel.allEntries.collectAsStateWithLifecycle()
    val wordOfTheDay by viewModel.wordOfTheDay.collectAsStateWithLifecycle()
    val dailyVocabulary by viewModel.dailyVocabulary.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val notebookFolders by viewModel.notebookFolders.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()
    val translationHistory by viewModel.translationHistory.collectAsStateWithLifecycle()
    val downloadedPacks by viewModel.downloadedPacks.collectAsStateWithLifecycle()
    val availableBundledPacks by viewModel.availableBundledPacks.collectAsStateWithLifecycle()
    val matchingAvailablePacks by viewModel.matchingAvailablePacks.collectAsStateWithLifecycle()
    val vocabularyProgress by viewModel.vocabularyProgress.collectAsStateWithLifecycle()
    val pronunciationState by viewModel.pronunciationState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val onlineAssistState by viewModel.onlineWordAssistState.collectAsStateWithLifecycle()

    val translatorInput by viewModel.translatorInput.collectAsStateWithLifecycle()
    val translatorContextHint by viewModel.translatorContextHint.collectAsStateWithLifecycle()
    val translatorDirection by viewModel.translatorDirection.collectAsStateWithLifecycle()
    val translatorRegister by viewModel.translatorRegister.collectAsStateWithLifecycle()
    val translationState by viewModel.translationState.collectAsStateWithLifecycle()
    val activeTranslationComparisons by viewModel.activeTranslationComparisons.collectAsStateWithLifecycle()
    val activeTranslationHistoryId by viewModel.activeTranslationHistoryId.collectAsStateWithLifecycle()

    val grammarLanguage by viewModel.grammarLanguage.collectAsStateWithLifecycle()
    val grammarInput by viewModel.grammarInput.collectAsStateWithLifecycle()
    val grammarState by viewModel.grammarState.collectAsStateWithLifecycle()

    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val syncInProgress by viewModel.syncInProgress.collectAsStateWithLifecycle()
    val appCheckSetupState by viewModel.appCheckSetupState.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val signInInProgress by viewModel.signInInProgress.collectAsStateWithLifecycle()
    val signInError by viewModel.signInError.collectAsStateWithLifecycle()

    val gatewayValidation = remember(userSettings.cloudflareGatewayBaseUrl) {
        CloudflareGatewayUrlValidator.validate(userSettings.cloudflareGatewayBaseUrl)
    }
    val isGatewayConfigured = gatewayValidation is GatewayUrlValidationResult.Valid
    val gatewayValidationError = (gatewayValidation as? GatewayUrlValidationResult.Invalid)?.reason

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(context) {
        viewModel.attachApplicationContext(context)
    }

    LaunchedEffect(statusBanner) {
        val message = statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearStatusBanner()
    }

    LaunchedEffect(pronunciationState.statusMessage) {
        val ttsMsg = pronunciationState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(ttsMsg)
        viewModel.clearTtsStatus()
    }

    val semantic = LocalLinguaSemanticColors.current

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavigationRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                ) {
                    Spacer(Modifier.height(12.dp))
                    LinguaDestination.entries.filter { it.showInNavigationRail }.forEach { dest ->
                        val selected = currentDestination == dest
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navController.navigateToDestination(dest) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label
                                )
                            },
                            label = {
                                Text(
                                    text = dest.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("rail_tab_${dest.route}")
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }
                HorizontalDivider(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp),
                    color = semantic.divider
                )
            }

            Scaffold(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    if (!useNavigationRail) {
                        TopAppBar(
                            title = {
                                Text(
                                    text = if (currentDestination == LinguaDestination.HOME) "LinguaMaster" else currentDestination.label,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                titleContentColor = MaterialTheme.colorScheme.primary
                            ),
                            actions = {
                                listOf(
                                    LinguaDestination.FAVORITES,
                                    LinguaDestination.HISTORY,
                                    LinguaDestination.SETTINGS
                                ).forEach { dest ->
                                    val selected = currentDestination == dest
                                    IconButton(
                                        onClick = { navController.navigateToDestination(dest) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("top_nav_${dest.route}")
                                    ) {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                            tint = if (selected) semantic.accentGold else MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        )
                    }
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            LinguaDestination.entries.filter { it.isPrimaryBottomTab }.forEach { dest ->
                                val selected = currentDestination == dest
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navController.navigateToDestination(dest) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = dest.label,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontSize = 11.sp,
                                                letterSpacing = 0.sp
                                            ),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_tab_${dest.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = LinguaDestination.HOME.route,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    composable(LinguaDestination.HOME.route) {
                        HomeScreen(
                            searchQuery = searchQuery,
                            direction = activeDirection,
                            suggestions = suggestions,
                            wordOfTheDay = wordOfTheDay,
                            dailyVocabulary = dailyVocabulary,
                            recentSearches = recentSearches,
                            favorites = favorites,
                            isOnline = isOnline,
                            onQueryChange = viewModel::updateSearchQuery,
                            onFlipDirection = viewModel::flipDirection,
                            onSubmitSearch = { query ->
                                viewModel.submitSearch(query)
                                navController.navigateToDestination(LinguaDestination.DICTIONARY)
                            },
                            onOpenEntry = { entryId ->
                                viewModel.selectEntry(entryId)
                                navController.navigateToDestination(LinguaDestination.DICTIONARY)
                            },
                            onToggleFavorite = { entry -> viewModel.toggleFavorite(entry) },
                            onSpeak = viewModel::speak,
                            onQuickTranslate = { phrase ->
                                if (phrase.isNotBlank()) {
                                    viewModel.setTranslatorDirection(activeDirection)
                                    viewModel.updateTranslatorInput(phrase)
                                }
                                navController.navigateToDestination(LinguaDestination.TRANSLATOR)
                            },
                            onOpenGrammar = { lang ->
                                viewModel.setGrammarLanguage(lang)
                                navController.navigateToDestination(LinguaDestination.GRAMMAR)
                            },
                            onNavigate = { dest -> navController.navigateToDestination(dest) }
                        )
                    }

                    composable(LinguaDestination.DICTIONARY.route) {
                        DictionaryScreen(
                            searchQuery = searchQuery,
                            direction = activeDirection,
                            results = searchResults,
                            suggestions = suggestions,
                            selectedEntry = selectedEntry,
                            favorites = favorites,
                            isOnline = isOnline,
                            onlineAssistState = onlineAssistState,
                            pronunciationState = pronunciationState,
                            matchingAvailablePacks = matchingAvailablePacks,
                            smartAnalysis = smartSearchAnalysis,
                            notebookFolders = notebookFolders,
                            onQueryChange = viewModel::updateSearchQuery,
                            onFlipDirection = viewModel::flipDirection,
                            onSubmitSearch = { q -> viewModel.submitSearch(q) },
                            onSelectEntry = { entryId -> viewModel.selectEntry(entryId) },
                            onClearSelectedEntry = viewModel::clearSelectedEntry,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onUpdateFavoriteFolder = viewModel::updateFavoriteFolder,
                            onUpdateFavoriteNote = viewModel::updateFavoriteNote,
                            onUpdateFavoriteLearningStatus = viewModel::updateFavoriteLearningStatus,
                            onCreateNotebookFolder = viewModel::createNotebookFolder,
                            onOpenSentenceInTranslator = { sentence ->
                                viewModel.setTranslatorDirection(activeDirection)
                                viewModel.updateTranslatorInput(sentence)
                                navController.navigateToDestination(LinguaDestination.TRANSLATOR)
                            },
                            onInstallPack = { fileName -> viewModel.installBundledPack(context, fileName) },
                            onRequestOnlineAssist = { viewModel.requestOnlineWordAssist() },
                            onSpeak = viewModel::speak,
                            onStopSpeak = viewModel::stopSpeaking,
                            onRepeatSpeak = viewModel::repeatLastSpoken,
                            onSpeechRateChange = viewModel::setSpeechRate
                        )
                    }

                    composable(LinguaDestination.TRANSLATOR.route) {
                        val isActiveSaved = translationHistory.firstOrNull { it.id == activeTranslationHistoryId }?.isSaved == true
                        TranslatorScreen(
                            inputText = translatorInput,
                            contextHint = translatorContextHint,
                            direction = translatorDirection,
                            register = translatorRegister,
                            translationState = translationState,
                            isOnline = isOnline,
                            comparisons = activeTranslationComparisons,
                            activeHistoryId = activeTranslationHistoryId,
                            isActiveSaved = isActiveSaved,
                            onInputChange = viewModel::updateTranslatorInput,
                            onContextHintChange = viewModel::updateTranslatorContextHint,
                            onFlipDirection = viewModel::flipTranslatorDirection,
                            onRegisterChange = viewModel::setTranslatorRegister,
                            onTranslate = viewModel::translateText,
                            onSpeak = viewModel::speak,
                            onToggleSaved = viewModel::toggleTranslationSaved,
                            onOpenDictionaryEntry = { entryId ->
                                viewModel.selectEntry(entryId)
                                navController.navigateToDestination(LinguaDestination.DICTIONARY)
                            },
                            aiProvider = userSettings.aiProvider,
                            isGatewayConfigured = isGatewayConfigured,
                            gatewayValidationError = gatewayValidationError,
                            onAiProviderChange = viewModel::setAiProviderSelection
                        )
                    }

                    composable(LinguaDestination.GRAMMAR.route) {
                        GrammarScreen(
                            language = grammarLanguage,
                            inputSentence = grammarInput,
                            grammarState = grammarState,
                            isOnline = isOnline,
                            onLanguageChange = viewModel::setGrammarLanguage,
                            onInputChange = viewModel::updateGrammarInput,
                            onInspectWithAi = viewModel::inspectGrammarWithAi,
                            onRunOfflineCheck = viewModel::runOfflineGrammarCheck,
                            onSpeak = viewModel::speak,
                            aiProvider = userSettings.aiProvider,
                            isGatewayConfigured = isGatewayConfigured,
                            gatewayValidationError = gatewayValidationError,
                            onAiProviderChange = viewModel::setAiProviderSelection
                        )
                    }

                    composable(LinguaDestination.VOCABULARY.route) {
                        VocabularyScreen(
                            allEntries = allEntries,
                            dailyVocabulary = dailyVocabulary,
                            wordOfTheDay = wordOfTheDay,
                            favorites = favorites,
                            progressList = vocabularyProgress,
                            onRecordAnswer = viewModel::recordVocabularyPractice,
                            onOpenEntry = { entryId ->
                                viewModel.selectEntry(entryId)
                                navController.navigateToDestination(LinguaDestination.DICTIONARY)
                            },
                            onSpeak = viewModel::speak
                        )
                    }

                    composable(LinguaDestination.FAVORITES.route) {
                        FavoritesScreen(
                            favorites = favorites,
                            folders = notebookFolders,
                            isSignedIn = currentUser != null,
                            syncInProgress = syncInProgress,
                            onOpenEntry = { entryId ->
                                viewModel.selectEntry(entryId)
                                navController.navigateToDestination(LinguaDestination.DICTIONARY)
                            },
                            onRemoveFavorite = viewModel::removeFavorite,
                            onUpdateFolder = viewModel::updateFavoriteFolder,
                            onCreateFolder = viewModel::createNotebookFolder,
                            onUpdateNote = viewModel::updateFavoriteNote,
                            onUpdateLearningStatus = viewModel::updateFavoriteLearningStatus,
                            onSpeak = viewModel::speak,
                            onSyncNow = viewModel::syncWithCloudIfSignedIn,
                            onOpenSettings = { navController.navigateToDestination(LinguaDestination.SETTINGS) }
                        )
                    }

                    composable(LinguaDestination.HISTORY.route) {
                        HistoryScreen(
                            history = searchHistory,
                            translationHistory = translationHistory,
                            onSearchAgain = { query, entryId, dir ->
                                viewModel.setDirection(dir)
                                viewModel.updateSearchQuery(query)
                                if (entryId != null) {
                                    viewModel.selectEntry(entryId, recordInHistory = true)
                                } else {
                                    viewModel.submitSearch(query)
                                }
                                navController.navigateToDestination(LinguaDestination.DICTIONARY)
                            },
                            onDeleteItem = viewModel::deleteHistoryItem,
                            onClearAll = viewModel::clearHistory,
                            onToggleTranslationSaved = viewModel::toggleTranslationSaved,
                            onDeleteTranslationItem = viewModel::deleteTranslationHistoryItem,
                            onClearTranslationHistory = viewModel::clearTranslationHistory,
                            onOpenDictionaryEntry = { entryId ->
                                viewModel.selectEntry(entryId)
                                navController.navigateToDestination(LinguaDestination.DICTIONARY)
                            },
                            onSpeak = viewModel::speak
                        )
                    }

                    composable(LinguaDestination.SETTINGS.route) {
                        SettingsScreen(
                            settings = userSettings,
                            pronunciationState = pronunciationState,
                            installedPacks = downloadedPacks,
                            availableBundledPacks = availableBundledPacks,
                            currentUser = currentUser,
                            syncInProgress = syncInProgress,
                            onLoadBundledPacks = { viewModel.loadAvailableBundledPacks(context) },
                            onThemeModeChange = viewModel::setThemeMode,
                            onFontSizeChange = viewModel::setFontSizeOption,
                            onDefaultDirectionChange = viewModel::setDefaultDirection,
                            onSpeechRateChange = viewModel::setSpeechRate,
                            onInstallBundledPack = { fileName ->
                                viewModel.installBundledPack(context, fileName)
                            },
                            onImportPackJson = viewModel::importPackFromJson,
                            onRemovePack = viewModel::removePack,
                            onClearCache = viewModel::clearCache,
                            onSyncNow = viewModel::syncWithCloudIfSignedIn,
                            onOpenAppCheckSetup = {
                                navController.navigate(LinguaDestination.APP_CHECK_SETUP.route) {
                                    launchSingleTop = true
                                }
                            },
                            isGatewayConfigured = isGatewayConfigured,
                            gatewayValidationError = gatewayValidationError,
                            onAiProviderChange = viewModel::setAiProviderSelection,
                            signInInProgress = signInInProgress,
                            signInError = signInError,
                            onGoogleSignIn = { viewModel.startGoogleSignIn(context) },
                            onGoogleSignOut = { viewModel.signOutGoogle(context) }
                        )
                    }

                    composable(LinguaDestination.APP_CHECK_SETUP.route) {
                        FirebaseAppCheckSetupScreen(
                            snapshot = appCheckSetupState,
                            onRetrieveCurrentToken = {
                                viewModel.retrieveAppCheckDebugToken(context)
                            },
                            onTestConnection = {
                                viewModel.testAppCheckConnection(context)
                            },
                            onCopySuccessMessage = viewModel::postStatusBanner,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}

private fun NavHostController.navigateToDestination(destination: LinguaDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
