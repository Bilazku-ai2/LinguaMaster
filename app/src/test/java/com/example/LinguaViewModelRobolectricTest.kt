package com.example

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.LinguaDatabase
import com.example.data.preferences.LanguageDirection
import com.example.data.preferences.SettingsRepository
import com.example.data.repository.CloudSyncRepository
import com.example.data.repository.DictionaryRepository
import com.example.domain.ai.LinguaAiService
import com.example.domain.grammar.GrammarLanguage
import com.example.domain.pronunciation.PronunciationManager
import com.example.domain.translation.TranslationRegister
import com.example.ui.AsyncUiState
import com.example.ui.LinguaViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowNetworkCapabilities

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LinguaViewModelRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: LinguaDatabase
    private lateinit var repository: DictionaryRepository
    private lateinit var viewModelStore: ViewModelStore
    private lateinit var viewModel: LinguaViewModel

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        db = Room.inMemoryDatabaseBuilder(context, LinguaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = DictionaryRepository(db.dictionaryDao())
        runBlocking {
            repository.ensureInitialized()
        }

        val settingsRepo = SettingsRepository(context)
        val aiService = LinguaAiService(context)
        val tts = PronunciationManager(context)
        val firestore = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
        val cloudSync = CloudSyncRepository(firestore)

        viewModelStore = ViewModelStore()
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return LinguaViewModel(repository, settingsRepo, aiService, tts, cloudSync) as T
            }
        }
        viewModel = ViewModelProvider(viewModelStore, factory)[LinguaViewModel::class.java]
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        db.close()
    }

    private fun waitUntil(timeoutMs: Long = 5000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            ShadowLooper.idleMainLooper()
            if (predicate()) return
            Thread.sleep(20L)
        }
        ShadowLooper.idleMainLooper()
        assertTrue("Condition was not satisfied within ${timeoutMs}ms", predicate())
    }

    @Test
    fun `submitSearch selects verified entry, records history, and manages favorites`() {
        viewModel.submitSearch("right")
        waitUntil { viewModel.selectedEntryId.value == "en_right" }

        val entry = runBlocking { repository.getEntryDetailsOnce("en_right") }
        assertNotNull(entry)

        viewModel.toggleFavorite(entry!!, "General")
        waitUntil { runBlocking { repository.getFavoritesOnce().any { it.entryId == "en_right" } } }

        viewModel.updateFavoriteFolder("en_right", "Study")
        waitUntil {
            runBlocking {
                repository.getFavoritesOnce().firstOrNull { it.entryId == "en_right" }?.folderTag == "Study"
            }
        }

        viewModel.flipDirection()
        assertEquals(LanguageDirection.TL_TO_EN, viewModel.activeDirection.value)

        viewModel.removeFavorite("en_right")
        waitUntil { runBlocking { repository.getFavoritesOnce().none { it.entryId == "en_right" } } }
    }

    @Test
    fun `offline grammar check, offline AI blocking, cache clear, and unauthenticated cloud sync behave safely`() {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val shadowCm = Shadows.shadowOf(cm)
        shadowCm.setActiveNetworkInfo(null)
        cm.activeNetwork?.let { net ->
            val caps = ShadowNetworkCapabilities.newInstance()
            Shadows.shadowOf(caps).removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            shadowCm.setNetworkCapabilities(net, caps)
        }

        // Offline grammar check catches empty input cleanly
        viewModel.updateGrammarInput("   ")
        viewModel.runOfflineGrammarCheck()
        assertTrue(viewModel.grammarState.value is AsyncUiState.Error)

        // Valid Filipino offline rule check
        viewModel.setGrammarLanguage(GrammarLanguage.FILIPINO)
        viewModel.updateGrammarInput("Tumakbo siya ng mabilis")
        viewModel.runOfflineGrammarCheck()
        val grammarSuccess = viewModel.grammarState.value as AsyncUiState.Success
        assertFalse(grammarSuccess.data.isGrammaticallyCorrect)

        // Online translation blocked cleanly when offline
        viewModel.updateTranslatorInput("Good morning")
        viewModel.setTranslatorDirection(LanguageDirection.EN_TO_TL)
        viewModel.setTranslatorRegister(TranslationRegister.FORMAL)
        viewModel.translateText()
        waitUntil { viewModel.translationState.value is AsyncUiState.Error }
        val transError = viewModel.translationState.value as AsyncUiState.Error
        assertTrue(transError.isOffline)

        // AI word assist blocked cleanly when offline
        viewModel.requestOnlineWordAssist("serendipity")
        waitUntil { viewModel.onlineWordAssistState.value is AsyncUiState.Error }
        val assistError = viewModel.onlineWordAssistState.value as AsyncUiState.Error
        assertTrue(assistError.isOffline)

        // Clear cache resets AI UI states back to Idle
        viewModel.clearCache()
        waitUntil {
            viewModel.translationState.value is AsyncUiState.Idle &&
                viewModel.grammarState.value is AsyncUiState.Idle &&
                viewModel.onlineWordAssistState.value is AsyncUiState.Idle
        }

        // Unauthenticated sync warns cleanly
        viewModel.syncWithCloudIfSignedIn()
        assertTrue(viewModel.statusBanner.value.orEmpty().contains("Sign in with Google", ignoreCase = true))

        // History is empty after clearCache
        assertTrue(runBlocking { repository.observeSearchHistory().first().isEmpty() })
    }
}
