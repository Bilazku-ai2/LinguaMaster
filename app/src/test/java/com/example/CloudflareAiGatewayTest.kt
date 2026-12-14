package com.example

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.LanguageDirection
import com.example.data.preferences.SettingsRepository
import com.example.data.preferences.UserSettings
import com.example.domain.ai.AiProviderSelection
import com.example.domain.ai.AiProviderType
import com.example.domain.ai.AiServiceResult
import com.example.domain.ai.AppCheckTokenProvider
import com.example.domain.ai.CloudflareAiGatewayClient
import com.example.domain.ai.CloudflareGatewayConfig
import com.example.domain.ai.CloudflareGatewayUrlValidator
import com.example.domain.ai.FirebaseAuthTokenProvider
import com.example.domain.ai.FirebaseIdTokenResult
import com.example.domain.ai.GatewayAppCheckTokenResult
import com.example.domain.ai.GatewayFailureKind
import com.example.domain.ai.GatewayHttpResponse
import com.example.domain.ai.GatewayHttpTransport
import com.example.domain.ai.GatewayTranslationOutcome
import com.example.domain.ai.GatewayUrlValidationResult
import com.example.domain.ai.LinguaAiService
import com.example.domain.grammar.GrammarLanguage
import com.example.domain.ai.GatewayGrammarOutcome
import com.example.domain.translation.TranslationRegister
import com.example.ui.AsyncUiState
import com.example.ui.screens.TranslatorScreen
import com.example.ui.theme.LinguaMasterTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities
import java.net.SocketTimeoutException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CloudflareAiGatewayTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    private val validWorkerBaseUrl = "https://linguamaster-gw.workers.dev"

    private val validStructuredTranslationJson = """
        {
          "original_text": "Good morning",
          "detected_language": "English",
          "target_language": "Filipino/Tagalog",
          "translated_text": "Magandang umaga",
          "literal_translation": "Beautiful morning",
          "explanation_of_meaning": "Standard polite morning greeting in Filipino.",
          "important_vocabulary": [
            { "term": "morning", "equivalent": "umaga", "note": "noun" }
          ],
          "alternative_translations": ["Magandang umaga po"],
          "grammar_notes": ["Uses the -ng linker between maganda and umaga."],
          "ambiguity_warning": "",
          "confidence_level": "High",
          "reference_sources": ["KWF Ortograpiyang Pambansa"],
          "verification_checks": {
            "language_identification": "English source",
            "context_analysis": "Standard greeting",
            "meaning_preservation": "Preserved",
            "grammar_validation": "Valid Filipino linker",
            "naturalness_assessment": "Natural",
            "consistency_validation": "Consistent"
          }
        }
    """.trimIndent()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val shadowCm = Shadows.shadowOf(cm)
        cm.activeNetwork?.let { net ->
            val caps = ShadowNetworkCapabilities.newInstance()
            Shadows.shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            shadowCm.setNetworkCapabilities(net, caps)
        }
    }

    private class RecordingTransport(
        private val responseBlock: (url: String, headers: Map<String, String>, bodyJson: String) -> GatewayHttpResponse
    ) : GatewayHttpTransport {
        var callCount: Int = 0
            private set
        var lastUrl: String? = null
            private set
        var lastHeaders: Map<String, String> = emptyMap()
            private set
        var lastBodyJson: String? = null
            private set

        override suspend fun postJson(
            url: String,
            headers: Map<String, String>,
            bodyJson: String,
            connectTimeoutMs: Int,
            readTimeoutMs: Int
        ): GatewayHttpResponse {
            callCount++
            lastUrl = url
            lastHeaders = headers
            lastBodyJson = bodyJson
            return responseBlock(url, headers, bodyJson)
        }
    }

    @Test
    fun `gateway stays disabled when blank or invalid and strips trailing slashes for translate and health endpoints`() {
        val blankConfig = CloudflareGatewayConfig(baseUrl = "")
        assertFalse(
            "Gateway must remain disabled while CLOUDFLARE_AI_GATEWAY_BASE_URL is blank",
            blankConfig.isGatewayEnabled
        )
        assertNull(blankConfig.normalizedBaseUrl)
        assertNull(blankConfig.translateEndpointUrl)
        assertNull(blankConfig.healthEndpointUrl)

        assertNull(CloudflareGatewayUrlValidator.resolveTranslateEndpointUrl(""))
        assertNull(CloudflareGatewayUrlValidator.resolveHealthEndpointUrl(""))
        assertNull(CloudflareGatewayUrlValidator.resolveTranslateEndpointUrl("http://insecure.workers.dev"))
        assertNull(CloudflareGatewayUrlValidator.resolveTranslateEndpointUrl("https://your-worker.your-subdomain.workers.dev"))
        assertNull(CloudflareGatewayUrlValidator.resolveTranslateEndpointUrl("https://user:pass@linguamaster.workers.dev"))
        assertNull(CloudflareGatewayUrlValidator.resolveTranslateEndpointUrl("https://linguamaster.workers.dev?debug=1"))

        assertEquals(
            "https://linguamaster-ai-gateway.jenerebvelasco2019.workers.dev",
            CloudflareGatewayUrlValidator.normalizeBaseUrl("https://linguamaster-ai-gateway.jenerebvelasco2019.workers.dev///")
        )
        assertEquals(
            "https://linguamaster-ai-gateway.jenerebvelasco2019.workers.dev/v1/translate",
            CloudflareGatewayUrlValidator.resolveTranslateEndpointUrl("https://linguamaster-ai-gateway.jenerebvelasco2019.workers.dev/")
        )
        assertEquals(
            "https://linguamaster-ai-gateway.jenerebvelasco2019.workers.dev/v1/health",
            CloudflareGatewayUrlValidator.resolveHealthEndpointUrl("https://linguamaster-ai-gateway.jenerebvelasco2019.workers.dev/")
        )
        assertEquals(
            "https://linguamaster-ai-gateway.jenerebvelasco2019.workers.dev/v1/translate",
            CloudflareGatewayUrlValidator.resolveTranslateEndpointUrl("https://linguamaster-ai-gateway.jenerebvelasco2019.workers.dev/v1/translate")
        )
        assertEquals(
            "https://linguamaster-ai-gateway.jenerebvelasco2019.workers.dev/v1/health",
            CloudflareGatewayUrlValidator.resolveHealthEndpointUrl("https://linguamaster-ai-gateway.jenerebvelasco2019.workers.dev/v1/health")
        )
    }

    @Test
    fun `automatic mode uses Gemini as primary and skips Cloudflare when Gemini succeeds`() = runBlocking {
        var geminiCalls = 0
        val transport = RecordingTransport { _, _, _ ->
            error("Cloudflare Gateway must not be called when primary Gemini succeeds")
        }
        val client = CloudflareAiGatewayClient(
            config = CloudflareGatewayConfig(baseUrl = validWorkerBaseUrl),
            authTokenProvider = object : FirebaseAuthTokenProvider {
                override suspend fun getIdToken(forceRefresh: Boolean): FirebaseIdTokenResult =
                    FirebaseIdTokenResult.Success("firebase-id-token")
            },
            appCheckTokenProvider = object : AppCheckTokenProvider {
                override suspend fun getAppCheckToken(forceRefresh: Boolean): GatewayAppCheckTokenResult =
                    GatewayAppCheckTokenResult.Success("appcheck-token")
            },
            httpTransport = transport
        )

        val service = LinguaAiService(
            context = context,
            gatewayClient = client,
            geminiTranslationRunner = {
                geminiCalls++
                validStructuredTranslationJson to "gemini-4-hydrogen"
            }
        )

        assertEquals(AiProviderType.FIREBASE_GEMINI_AI, service.activeTranslationProvider(AiProviderSelection.AUTOMATIC))
        val result = service.translateContextual(
            text = "Good morning",
            direction = LanguageDirection.EN_TO_TL,
            register = TranslationRegister.AUTO,
            providerSelection = AiProviderSelection.AUTOMATIC
        )
        assertTrue(result is AiServiceResult.Success)
        assertEquals("gemini-4-hydrogen", (result as AiServiceResult.Success).modelUsed)
        assertEquals(1, geminiCalls)
        assertEquals(0, transport.callCount)
    }

    @Test
    fun `automatic mode falls back to Cloudflare Worker (Groq then OpenRouter free) on Gemini quota or transient errors`() = runBlocking {
        var geminiCalls = 0
        val transport = RecordingTransport { _, _, _ ->
            GatewayHttpResponse(
                statusCode = 200,
                body = JSONObject().apply {
                    put("model_used", "groq-free-via-cloudflare")
                    put("data", JSONObject(validStructuredTranslationJson))
                }.toString()
            )
        }
        val client = CloudflareAiGatewayClient(
            config = CloudflareGatewayConfig(baseUrl = validWorkerBaseUrl),
            authTokenProvider = object : FirebaseAuthTokenProvider {
                override suspend fun getIdToken(forceRefresh: Boolean): FirebaseIdTokenResult =
                    FirebaseIdTokenResult.Success("firebase-id-token")
            },
            appCheckTokenProvider = object : AppCheckTokenProvider {
                override suspend fun getAppCheckToken(forceRefresh: Boolean): GatewayAppCheckTokenResult =
                    GatewayAppCheckTokenResult.Success("appcheck-token")
            },
            httpTransport = transport
        )

        val service = LinguaAiService(
            context = context,
            gatewayClient = client,
            geminiTranslationRunner = {
                geminiCalls++
                throw IllegalStateException("HTTP 429 RESOURCE_EXHAUSTED: Gemini quota exceeded")
            }
        )

        val result = service.translateContextual(
            text = "Good morning",
            direction = LanguageDirection.EN_TO_TL,
            register = TranslationRegister.AUTO,
            providerSelection = AiProviderSelection.AUTOMATIC
        )

        assertTrue(result is AiServiceResult.Success)
        assertEquals("groq-free-via-cloudflare", (result as AiServiceResult.Success).modelUsed)
        assertEquals(1, geminiCalls)
        assertEquals(1, transport.callCount)
        assertEquals("Bearer firebase-id-token", transport.lastHeaders["Authorization"])
        assertEquals("appcheck-token", transport.lastHeaders["X-Firebase-AppCheck"])

        val body = JSONObject(transport.lastBodyJson!!)
        assertEquals("automatic", body.getString("routing_mode"))
        assertEquals("auto", body.getString("preferred_provider"))
        assertEquals(listOf("groq", "openrouter"), List(body.getJSONArray("provider_chain").length()) { i ->
            body.getJSONArray("provider_chain").getString(i)
        })
        assertTrue(body.getBoolean("free_models_only"))
    }

    @Test
    fun `automatic mode never falls back on App Check, auth, invalid credentials, invalid input, or cancellation`() = runBlocking {
        var nextError: Throwable = IllegalStateException("HTTP 403 Forbidden: App Check attestation rejected")
        val transport = RecordingTransport { _, _, _ ->
            error("Cloudflare Gateway must NOT be called for non-retryable Gemini errors")
        }
        val client = CloudflareAiGatewayClient(
            config = CloudflareGatewayConfig(baseUrl = validWorkerBaseUrl),
            authTokenProvider = object : FirebaseAuthTokenProvider {
                override suspend fun getIdToken(forceRefresh: Boolean): FirebaseIdTokenResult =
                    FirebaseIdTokenResult.Success("firebase-id-token")
            },
            appCheckTokenProvider = object : AppCheckTokenProvider {
                override suspend fun getAppCheckToken(forceRefresh: Boolean): GatewayAppCheckTokenResult =
                    GatewayAppCheckTokenResult.Success("appcheck-token")
            },
            httpTransport = transport
        )
        val service = LinguaAiService(
            context = context,
            gatewayClient = client,
            geminiTranslationRunner = { throw nextError }
        )

        // App Check 403 -> no fallback
        assertTrue(
            service.translateContextual("Good morning", LanguageDirection.EN_TO_TL, TranslationRegister.AUTO)
                is AiServiceResult.Error
        )
        assertEquals(0, transport.callCount)

        // Invalid credentials / 401 -> no fallback
        nextError = IllegalStateException("HTTP 401 Unauthorized: invalid credential")
        assertTrue(
            service.translateContextual("Good morning", LanguageDirection.EN_TO_TL, TranslationRegister.AUTO)
                is AiServiceResult.Error
        )
        assertEquals(0, transport.callCount)

        // Invalid input / 400 -> no fallback
        nextError = IllegalArgumentException("HTTP 400 INVALID_ARGUMENT")
        assertTrue(
            service.translateContextual("Good morning", LanguageDirection.EN_TO_TL, TranslationRegister.AUTO)
                is AiServiceResult.Error
        )
        assertEquals(0, transport.callCount)

        // Cancellation -> rethrown, no fallback
        nextError = CancellationException("Cancelled")
        var cancelled = false
        try {
            service.translateContextual("Good morning", LanguageDirection.EN_TO_TL, TranslationRegister.AUTO)
        } catch (_: CancellationException) {
            cancelled = true
        }
        assertTrue(cancelled)
        assertEquals(0, transport.callCount)
    }

    @Test
    fun `manual mode respects Gemini, Groq, and OpenRouter selections without silent cross-provider fallback`() = runBlocking {
        var geminiCalls = 0
        val transport = RecordingTransport { _, _, _ ->
            GatewayHttpResponse(
                statusCode = 200,
                body = JSONObject().apply {
                    put("model_used", "manual-worker-free")
                    put("data", JSONObject(validStructuredTranslationJson))
                }.toString()
            )
        }
        val client = CloudflareAiGatewayClient(
            config = CloudflareGatewayConfig(baseUrl = validWorkerBaseUrl),
            authTokenProvider = object : FirebaseAuthTokenProvider {
                override suspend fun getIdToken(forceRefresh: Boolean): FirebaseIdTokenResult =
                    FirebaseIdTokenResult.Success("firebase-id-token")
            },
            appCheckTokenProvider = object : AppCheckTokenProvider {
                override suspend fun getAppCheckToken(forceRefresh: Boolean): GatewayAppCheckTokenResult =
                    GatewayAppCheckTokenResult.Success("appcheck-token")
            },
            httpTransport = transport
        )

        val service = LinguaAiService(
            context = context,
            gatewayClient = client,
            geminiTranslationRunner = {
                geminiCalls++
                throw SocketTimeoutException("Gemini timed out")
            }
        )

        // Manual GEMINI: does NOT fall back to Cloudflare on timeout
        val geminiManualErr = service.translateContextual(
            text = "Good morning",
            direction = LanguageDirection.EN_TO_TL,
            register = TranslationRegister.AUTO,
            providerSelection = AiProviderSelection.GEMINI
        )
        assertTrue(geminiManualErr is AiServiceResult.Error)
        assertEquals(1, geminiCalls)
        assertEquals(0, transport.callCount)

        // Manual GROQ: bypasses Gemini and sends manual groq free route via Cloudflare Worker
        val groqResult = service.translateContextual(
            text = "Good morning",
            direction = LanguageDirection.EN_TO_TL,
            register = TranslationRegister.AUTO,
            providerSelection = AiProviderSelection.GROQ
        )
        assertTrue(groqResult is AiServiceResult.Success)
        assertEquals(1, geminiCalls)
        assertEquals(1, transport.callCount)
        val groqBody = JSONObject(transport.lastBodyJson!!)
        assertEquals("manual", groqBody.getString("routing_mode"))
        assertEquals("groq", groqBody.getString("preferred_provider"))
        assertEquals("groq", groqBody.getJSONArray("provider_chain").getString(0))
        assertEquals(1, groqBody.getJSONArray("provider_chain").length())
        assertTrue(groqBody.getBoolean("free_models_only"))

        // Manual OPENROUTER: bypasses Gemini and sends manual openrouter free route via Cloudflare Worker
        val openRouterResult = service.translateContextual(
            text = "Good morning",
            direction = LanguageDirection.EN_TO_TL,
            register = TranslationRegister.AUTO,
            providerSelection = AiProviderSelection.OPENROUTER
        )
        assertTrue(openRouterResult is AiServiceResult.Success)
        assertEquals(1, geminiCalls)
        assertEquals(2, transport.callCount)
        val openRouterBody = JSONObject(transport.lastBodyJson!!)
        assertEquals("manual", openRouterBody.getString("routing_mode"))
        assertEquals("openrouter", openRouterBody.getString("preferred_provider"))
        assertEquals("openrouter", openRouterBody.getJSONArray("provider_chain").getString(0))
        assertEquals(1, openRouterBody.getJSONArray("provider_chain").length())
        assertTrue(openRouterBody.getBoolean("free_models_only"))
    }

    @Test
    fun `missing Firebase user blocks Cloudflare fallback or manual gateway call without skipping auth`() = runBlocking {
        var appCheckCalls = 0
        val transport = RecordingTransport { _, _, _ ->
            error("HTTP transport must not run without a signed-in Firebase user")
        }

        val client = CloudflareAiGatewayClient(
            config = CloudflareGatewayConfig(baseUrl = validWorkerBaseUrl),
            authTokenProvider = object : FirebaseAuthTokenProvider {
                override suspend fun getIdToken(forceRefresh: Boolean): FirebaseIdTokenResult =
                    FirebaseIdTokenResult.NotSignedIn("Please sign in with Google in Settings.")
            },
            appCheckTokenProvider = object : AppCheckTokenProvider {
                override suspend fun getAppCheckToken(forceRefresh: Boolean): GatewayAppCheckTokenResult {
                    appCheckCalls++
                    return GatewayAppCheckTokenResult.Success("unused")
                }
            },
            httpTransport = transport
        )

        val outcome = client.translate(
            text = "Good morning",
            direction = LanguageDirection.EN_TO_TL,
            register = TranslationRegister.AUTO,
            providerSelection = AiProviderSelection.GROQ
        )
        assertTrue(outcome is GatewayTranslationOutcome.Failure)
        val failure = outcome as GatewayTranslationOutcome.Failure
        assertEquals(GatewayFailureKind.AUTH_MISSING, failure.kind)
        assertTrue(failure.userMessage.contains("Google", ignoreCase = true))
        assertEquals(0, appCheckCalls)
        assertEquals(0, transport.callCount)

        // Even when Automatic fallback runs after Gemini quota error, missing Google sign-in must block Cloudflare
        val service = LinguaAiService(
            context = context,
            gatewayClient = client,
            geminiTranslationRunner = {
                throw IllegalStateException("HTTP 429 quota exceeded")
            }
        )
        val fallbackBlocked = service.translateContextual(
            text = "Good morning",
            direction = LanguageDirection.EN_TO_TL,
            register = TranslationRegister.AUTO,
            providerSelection = AiProviderSelection.AUTOMATIC
        )
        assertTrue(fallbackBlocked is AiServiceResult.Error)
        assertTrue((fallbackBlocked as AiServiceResult.Error).message.contains("Google", ignoreCase = true))
        assertEquals(0, transport.callCount)
    }

    @Test
    fun `Firebase ID token retrieval failure and App Check failure block Cloudflare requests cleanly`() = runBlocking {
        val transport = RecordingTransport { _, _, _ ->
            error("HTTP transport must not run on auth or App Check failure")
        }

        val authFailClient = CloudflareAiGatewayClient(
            config = CloudflareGatewayConfig(baseUrl = validWorkerBaseUrl),
            authTokenProvider = object : FirebaseAuthTokenProvider {
                override suspend fun getIdToken(forceRefresh: Boolean): FirebaseIdTokenResult =
                    FirebaseIdTokenResult.Failure("Your Google sign-in session has expired.")
            },
            appCheckTokenProvider = object : AppCheckTokenProvider {
                override suspend fun getAppCheckToken(forceRefresh: Boolean): GatewayAppCheckTokenResult =
                    GatewayAppCheckTokenResult.Success("appcheck-token")
            },
            httpTransport = transport
        )
        val authOutcome = authFailClient.translate("Good morning", LanguageDirection.EN_TO_TL, TranslationRegister.AUTO)
        assertEquals(GatewayFailureKind.AUTH_TOKEN_FAILED, (authOutcome as GatewayTranslationOutcome.Failure).kind)
        assertEquals(0, transport.callCount)

        val appCheckFailClient = CloudflareAiGatewayClient(
            config = CloudflareGatewayConfig(baseUrl = validWorkerBaseUrl),
            authTokenProvider = object : FirebaseAuthTokenProvider {
                override suspend fun getIdToken(forceRefresh: Boolean): FirebaseIdTokenResult =
                    FirebaseIdTokenResult.Success("firebase-id-token")
            },
            appCheckTokenProvider = object : AppCheckTokenProvider {
                override suspend fun getAppCheckToken(forceRefresh: Boolean): GatewayAppCheckTokenResult =
                    GatewayAppCheckTokenResult.Failure("Firebase App Check verification failed.")
            },
            httpTransport = transport
        )
        val appCheckOutcome = appCheckFailClient.translate("Good morning", LanguageDirection.EN_TO_TL, TranslationRegister.AUTO)
        assertEquals(GatewayFailureKind.APP_CHECK_FAILED, (appCheckOutcome as GatewayTranslationOutcome.Failure).kind)
        assertEquals(0, transport.callCount)
    }

    @Test
    fun `successful gateway request constructs exact HTTPS URL and required Firebase Auth and App Check headers`() = runBlocking {
        val fakeFirebaseIdToken = "eyJhbGciOiJSUzI1NiIsImtpZCI6InRlc3QifQ.payload.sig"
        val fakeAppCheckToken = "appcheck-jwt-test-token"
        var capturedForceRefreshId: Boolean? = null
        var capturedForceRefreshAppCheck: Boolean? = null

        val transport = RecordingTransport { _, _, _ ->
            GatewayHttpResponse(
                statusCode = 200,
                body = JSONObject().apply {
                    put("model_used", "cloudflare-worker-free")
                    put("data", JSONObject(validStructuredTranslationJson))
                }.toString()
            )
        }

        val client = CloudflareAiGatewayClient(
            config = CloudflareGatewayConfig(baseUrl = "$validWorkerBaseUrl/"),
            authTokenProvider = object : FirebaseAuthTokenProvider {
                override suspend fun getIdToken(forceRefresh: Boolean): FirebaseIdTokenResult {
                    capturedForceRefreshId = forceRefresh
                    return FirebaseIdTokenResult.Success(fakeFirebaseIdToken)
                }
            },
            appCheckTokenProvider = object : AppCheckTokenProvider {
                override suspend fun getAppCheckToken(forceRefresh: Boolean): GatewayAppCheckTokenResult {
                    capturedForceRefreshAppCheck = forceRefresh
                    return GatewayAppCheckTokenResult.Success(fakeAppCheckToken)
                }
            },
            httpTransport = transport
        )

        val outcome = client.translate(
            text = "Good morning",
            direction = LanguageDirection.EN_TO_TL,
            register = TranslationRegister.FORMAL,
            contextHint = "Greeting an elder",
            providerSelection = AiProviderSelection.GROQ
        )

        assertTrue(outcome is GatewayTranslationOutcome.Success)
        assertEquals(false, capturedForceRefreshId)
        assertEquals(false, capturedForceRefreshAppCheck)
        assertEquals("https://linguamaster-gw.workers.dev/v1/translate", transport.lastUrl)
        assertEquals("Bearer $fakeFirebaseIdToken", transport.lastHeaders["Authorization"])
        assertEquals(fakeAppCheckToken, transport.lastHeaders["X-Firebase-AppCheck"])
        assertEquals("application/json", transport.lastHeaders["Content-Type"])
        assertEquals(3, transport.lastHeaders.size)
    }

    @Test
    fun `HTTP 401 and 403 from Cloudflare Gateway sanitize sensitive error details`() = runBlocking {
        var nextStatusCode = 403
        val transport = RecordingTransport { _, _, _ ->
            GatewayHttpResponse(
                statusCode = nextStatusCode,
                body = """{"secret_internal_trace":"stacktrace-should-never-surface"}"""
            )
        }

        val client = CloudflareAiGatewayClient(
            config = CloudflareGatewayConfig(baseUrl = validWorkerBaseUrl),
            authTokenProvider = object : FirebaseAuthTokenProvider {
                override suspend fun getIdToken(forceRefresh: Boolean): FirebaseIdTokenResult =
                    FirebaseIdTokenResult.Success("firebase-id-token")
            },
            appCheckTokenProvider = object : AppCheckTokenProvider {
                override suspend fun getAppCheckToken(forceRefresh: Boolean): GatewayAppCheckTokenResult =
                    GatewayAppCheckTokenResult.Success("appcheck-token")
            },
            httpTransport = transport
        )

        nextStatusCode = 403
        val err403 = client.translate("Good morning", LanguageDirection.EN_TO_TL, TranslationRegister.AUTO)
        assertEquals(GatewayFailureKind.APP_CHECK_FAILED, (err403 as GatewayTranslationOutcome.Failure).kind)
        assertFalse(err403.userMessage.contains("secret_internal_trace"))

        nextStatusCode = 401
        val err401 = client.translate("Good morning", LanguageDirection.EN_TO_TL, TranslationRegister.AUTO)
        assertEquals(GatewayFailureKind.AUTH_TOKEN_FAILED, (err401 as GatewayTranslationOutcome.Failure).kind)
        assertFalse(err401.userMessage.contains("secret_internal_trace"))
    }

    @Test
    fun `BuildConfig detects configured Cloudflare Worker URL and exposes zero third-party LLM API keys or tokens`() {
        val expectedBaseUrl = "https://linguamaster-ai-gateway.jenerebvelasco2019.workers.dev"
        assertNotNull(BuildConfig.CLOUDFLARE_AI_GATEWAY_BASE_URL)
        assertEquals(expectedBaseUrl, BuildConfig.CLOUDFLARE_AI_GATEWAY_BASE_URL)

        val defaultConfig = CloudflareGatewayConfig()
        assertTrue(defaultConfig.isGatewayEnabled)
        assertEquals(expectedBaseUrl, defaultConfig.normalizedBaseUrl)
        assertEquals("$expectedBaseUrl/v1/translate", defaultConfig.translateEndpointUrl)
        assertEquals("$expectedBaseUrl/v1/health", defaultConfig.healthEndpointUrl)

        val defaultService = LinguaAiService(context)
        assertTrue(defaultService.isCloudflareGatewayEnabled())

        val buildConfigFieldNames = BuildConfig::class.java.declaredFields.map { it.name.uppercase() }
        assertFalse(buildConfigFieldNames.any { "GROQ" in it || "OPENROUTER" in it || "TOKEN" in it || "API_KEY" in it })
    }

    @Test
    fun `TranslatorScreen exposes Automatic, Gemini, Groq, and OpenRouter provider selection chips`() {
        var latestSelection = AiProviderSelection.AUTOMATIC
        composeRule.setContent {
            var selectedProvider by remember { mutableStateOf(AiProviderSelection.AUTOMATIC) }
            LinguaMasterTheme {
                TranslatorScreen(
                    inputText = "",
                    contextHint = "",
                    direction = LanguageDirection.EN_TO_TL,
                    register = TranslationRegister.AUTO,
                    translationState = AsyncUiState.Idle,
                    isOnline = true,
                    onInputChange = {},
                    onContextHintChange = {},
                    onFlipDirection = {},
                    onRegisterChange = {},
                    onTranslate = {},
                    onSpeak = { _, _ -> },
                    aiProvider = selectedProvider,
                    isGatewayConfigured = false,
                    onAiProviderChange = {
                        selectedProvider = it
                        latestSelection = it
                    }
                )
            }
        }

        AiProviderSelection.entries.forEach { option ->
            val tag = "ai_provider_chip_${option.id}"
            composeRule.onNodeWithTag("translator_lazy_column")
                .performScrollToNode(hasTestTag(tag))
            composeRule.onNodeWithTag(tag).assertIsDisplayed()
        }
        composeRule.onNodeWithTag("ai_provider_chip_groq").performClick()
        assertEquals(AiProviderSelection.GROQ, latestSelection)
        composeRule.onNodeWithTag("ai_provider_chip_openrouter").performClick()
        assertEquals(AiProviderSelection.OPENROUTER, latestSelection)
        composeRule.onNodeWithTag("ai_provider_chip_gemini").performClick()
        assertEquals(AiProviderSelection.GEMINI, latestSelection)
    }

    @Test
    fun `SettingsRepository persists deployed Cloudflare Worker URL by default and validates updates`() = runBlocking {
        val expectedBaseUrl = "https://linguamaster-ai-gateway.jenerebvelasco2019.workers.dev"
        val repo = SettingsRepository(context)

        assertEquals(expectedBaseUrl, UserSettings().cloudflareGatewayBaseUrl)

        repo.ensureDefaultGatewayBaseUrl()
        val persisted = repo.settingsFlow.first()
        assertEquals(expectedBaseUrl, persisted.cloudflareGatewayBaseUrl)

        val invalidHttp = repo.setCloudflareGatewayBaseUrl("http://insecure.workers.dev")
        assertTrue(invalidHttp is GatewayUrlValidationResult.Invalid)
        assertTrue((invalidHttp as GatewayUrlValidationResult.Invalid).reason.contains("HTTPS"))

        val invalidBlank = repo.setCloudflareGatewayBaseUrl("   ")
        assertTrue(invalidBlank is GatewayUrlValidationResult.Invalid)
        assertTrue((invalidBlank as GatewayUrlValidationResult.Invalid).reason.contains("missing", ignoreCase = true))

        val validTrailing = repo.setCloudflareGatewayBaseUrl("$expectedBaseUrl/")
        assertTrue(validTrailing is GatewayUrlValidationResult.Valid)
        assertEquals(expectedBaseUrl, (validTrailing as GatewayUrlValidationResult.Valid).normalizedBaseUrl)
        assertEquals(expectedBaseUrl, repo.settingsFlow.first().cloudflareGatewayBaseUrl)
    }

    @Test
    fun `LinguaAiService routes Groq and OpenRouter through configured Worker URL and errors only on invalid override`() = runBlocking {
        val deployedWorkerUrl = "https://linguamaster-ai-gateway.jenerebvelasco2019.workers.dev"
        val transport = RecordingTransport { _, _, _ ->
            GatewayHttpResponse(
                statusCode = 200,
                body = JSONObject().apply {
                    put("model_used", "groq-free-via-worker")
                    put("data", JSONObject(validStructuredTranslationJson))
                }.toString()
            )
        }
        val client = CloudflareAiGatewayClient(
            config = CloudflareGatewayConfig(baseUrl = deployedWorkerUrl),
            authTokenProvider = object : FirebaseAuthTokenProvider {
                override suspend fun getIdToken(forceRefresh: Boolean): FirebaseIdTokenResult =
                    FirebaseIdTokenResult.Success("firebase-id-token")
            },
            appCheckTokenProvider = object : AppCheckTokenProvider {
                override suspend fun getAppCheckToken(forceRefresh: Boolean): GatewayAppCheckTokenResult =
                    GatewayAppCheckTokenResult.Success("appcheck-token")
            },
            httpTransport = transport
        )
        val service = LinguaAiService(context = context, gatewayClient = client)

        val validGroq = service.translateContextual(
            text = "Good morning",
            direction = LanguageDirection.EN_TO_TL,
            register = TranslationRegister.AUTO,
            providerSelection = AiProviderSelection.GROQ,
            gatewayBaseUrlOverride = "$deployedWorkerUrl/"
        )
        assertTrue(validGroq is AiServiceResult.Success)
        assertEquals("$deployedWorkerUrl/v1/translate", transport.lastUrl)

        val invalidOverride = service.translateContextual(
            text = "Good morning",
            direction = LanguageDirection.EN_TO_TL,
            register = TranslationRegister.AUTO,
            providerSelection = AiProviderSelection.OPENROUTER,
            gatewayBaseUrlOverride = "http://invalid-worker.example.com"
        )
        assertTrue(invalidOverride is AiServiceResult.Error)
        assertEquals(1, transport.callCount)
    }

    @Test
    fun `TranslatorScreen hides gateway error when Worker URL is valid and shows it only when missing or invalid`() {
        composeRule.setContent {
            var provider by remember { mutableStateOf(AiProviderSelection.GROQ) }
            var gatewayValid by remember { mutableStateOf(true) }
            LinguaMasterTheme {
                TranslatorScreen(
                    inputText = "",
                    contextHint = "",
                    direction = LanguageDirection.EN_TO_TL,
                    register = TranslationRegister.AUTO,
                    translationState = AsyncUiState.Idle,
                    isOnline = true,
                    onInputChange = {},
                    onContextHintChange = {},
                    onFlipDirection = {},
                    onRegisterChange = {},
                    onTranslate = {},
                    onSpeak = { _, _ -> },
                    aiProvider = provider,
                    isGatewayConfigured = gatewayValid,
                    gatewayValidationError = if (gatewayValid) null else "Cloudflare AI Gateway URL is missing.",
                    onAiProviderChange = {
                        provider = it
                        gatewayValid = it != AiProviderSelection.OPENROUTER
                    }
                )
            }
        }

        composeRule.onNodeWithTag("translator_lazy_column")
            .performScrollToNode(hasTestTag("ai_provider_chip_groq"))
        composeRule.onNodeWithTag("translator_gateway_error").assertDoesNotExist()

        composeRule.onNodeWithTag("ai_provider_chip_openrouter").performClick()
        composeRule.onNodeWithTag("translator_lazy_column")
            .performScrollToNode(hasTestTag("translator_gateway_error"))
        composeRule.onNodeWithTag("translator_gateway_error").assertIsDisplayed()
    }

    @Test
    fun `HTTP 429, 502, 503, and 504 are classified distinctly using allowlisted safe error fields without leaking traces`() = runBlocking {
        var nextResponse = GatewayHttpResponse(statusCode = 429, body = "")
        val transport = RecordingTransport { _, _, _ -> nextResponse }
        val client = CloudflareAiGatewayClient(
            config = CloudflareGatewayConfig(baseUrl = validWorkerBaseUrl),
            authTokenProvider = object : FirebaseAuthTokenProvider {
                override suspend fun getIdToken(forceRefresh: Boolean): FirebaseIdTokenResult =
                    FirebaseIdTokenResult.Success("firebase-id-token")
            },
            appCheckTokenProvider = object : AppCheckTokenProvider {
                override suspend fun getAppCheckToken(forceRefresh: Boolean): GatewayAppCheckTokenResult =
                    GatewayAppCheckTokenResult.Success("appcheck-token")
            },
            httpTransport = transport
        )

        nextResponse = GatewayHttpResponse(
            statusCode = 429,
            body = """{"error":"UPSTREAM_RATE_LIMITED","provider":"groq","stage":"groq","retry_after":12,"secret_internal_trace":"leak"}"""
        )
        val err429 = client.translate("Good morning", LanguageDirection.EN_TO_TL, TranslationRegister.AUTO, providerSelection = AiProviderSelection.GROQ)
            as GatewayTranslationOutcome.Failure
        assertEquals(429, err429.httpStatus)
        assertEquals("UPSTREAM_RATE_LIMITED", err429.errorCategory)
        assertEquals("groq", err429.providerName)
        assertTrue(err429.userMessage.contains("429"))
        assertTrue(err429.userMessage.contains("12s"))
        assertFalse(err429.userMessage.contains("leak"))

        nextResponse = GatewayHttpResponse(
            statusCode = 502,
            body = """{"error":"ALL_PROVIDERS_FAILED","provider":"openrouter","upstream_status":502,"secret_internal_trace":"sk-secret"}"""
        )
        val err502 = client.translate("Good morning", LanguageDirection.EN_TO_TL, TranslationRegister.AUTO, providerSelection = AiProviderSelection.OPENROUTER)
            as GatewayTranslationOutcome.Failure
        assertEquals(502, err502.httpStatus)
        assertEquals("ALL_PROVIDERS_FAILED", err502.errorCategory)
        assertTrue(err502.userMessage.contains("502"))
        assertTrue(err502.userMessage.contains("ALL_PROVIDERS_FAILED"))
        assertFalse(err502.userMessage.contains("temporarily busy"))
        assertFalse(err502.userMessage.contains("sk-secret"))

        nextResponse = GatewayHttpResponse(
            statusCode = 503,
            body = """{"error":"PROVIDER_NOT_CONFIGURED","provider":"groq"}"""
        )
        val err503 = client.translate("Good morning", LanguageDirection.EN_TO_TL, TranslationRegister.AUTO, providerSelection = AiProviderSelection.GROQ)
            as GatewayTranslationOutcome.Failure
        assertEquals(503, err503.httpStatus)
        assertEquals("PROVIDER_NOT_CONFIGURED", err503.errorCategory)
        assertTrue(err503.userMessage.contains("not configured", ignoreCase = true))

        nextResponse = GatewayHttpResponse(
            statusCode = 504,
            body = """{"error":"UPSTREAM_TIMEOUT","provider":"openrouter"}"""
        )
        val err504 = client.translate("Good morning", LanguageDirection.EN_TO_TL, TranslationRegister.AUTO, providerSelection = AiProviderSelection.OPENROUTER)
            as GatewayTranslationOutcome.Failure
        assertEquals(504, err504.httpStatus)
        assertEquals("UPSTREAM_TIMEOUT", err504.errorCategory)
        assertTrue(err504.userMessage.contains("504"))
        assertTrue(err504.userMessage.contains("timed out", ignoreCase = true))
    }

    @Test
    fun `CloudflareAiGatewayClient retries once with forceRefresh on stale 401 ID token or 403 App Check token`() = runBlocking {
        val transport = RecordingTransport { _, headers, _ ->
            when {
                headers["Authorization"] == "Bearer stale-id-token" ->
                    GatewayHttpResponse(statusCode = 401, body = """{"error":"AUTH_INVALID"}""")
                headers["X-Firebase-AppCheck"] == "stale-ac-token" ->
                    GatewayHttpResponse(statusCode = 403, body = """{"error":"APP_CHECK_INVALID"}""")
                else -> GatewayHttpResponse(
                    statusCode = 200,
                    body = JSONObject().apply {
                        put("model_used", "groq-free-via-cloudflare")
                        put("data", JSONObject(validStructuredTranslationJson))
                    }.toString()
                )
            }
        }
        val client = CloudflareAiGatewayClient(
            config = CloudflareGatewayConfig(baseUrl = validWorkerBaseUrl),
            authTokenProvider = object : FirebaseAuthTokenProvider {
                override suspend fun getIdToken(forceRefresh: Boolean): FirebaseIdTokenResult =
                    FirebaseIdTokenResult.Success(if (forceRefresh) "fresh-id-token" else "stale-id-token")
            },
            appCheckTokenProvider = object : AppCheckTokenProvider {
                override suspend fun getAppCheckToken(forceRefresh: Boolean): GatewayAppCheckTokenResult =
                    GatewayAppCheckTokenResult.Success(if (forceRefresh) "fresh-ac-token" else "stale-ac-token")
            },
            httpTransport = transport
        )

        val outcome = client.translate(
            text = "Good morning",
            direction = LanguageDirection.EN_TO_TL,
            register = TranslationRegister.AUTO,
            providerSelection = AiProviderSelection.GROQ
        )
        assertTrue(outcome is GatewayTranslationOutcome.Success)
        assertEquals("Bearer fresh-id-token", transport.lastHeaders["Authorization"])

        val acRetryClient = CloudflareAiGatewayClient(
            config = CloudflareGatewayConfig(baseUrl = validWorkerBaseUrl),
            authTokenProvider = object : FirebaseAuthTokenProvider {
                override suspend fun getIdToken(forceRefresh: Boolean): FirebaseIdTokenResult =
                    FirebaseIdTokenResult.Success("fresh-id-token")
            },
            appCheckTokenProvider = object : AppCheckTokenProvider {
                override suspend fun getAppCheckToken(forceRefresh: Boolean): GatewayAppCheckTokenResult =
                    GatewayAppCheckTokenResult.Success(if (forceRefresh) "fresh-ac-token" else "stale-ac-token")
            },
            httpTransport = transport
        )
        val acOutcome = acRetryClient.translate(
            text = "Good morning",
            direction = LanguageDirection.EN_TO_TL,
            register = TranslationRegister.AUTO,
            providerSelection = AiProviderSelection.GROQ
        )
        assertTrue(acOutcome is GatewayTranslationOutcome.Success)
        assertEquals("fresh-ac-token", transport.lastHeaders["X-Firebase-AppCheck"])
    }

    @Test
    fun `Automatic mode fallback surfaces combined Gemini and Worker failure context cleanly`() = runBlocking {
        val transport = RecordingTransport { _, _, _ ->
            GatewayHttpResponse(
                statusCode = 502,
                body = """{"error":"ALL_PROVIDERS_FAILED","provider":"openrouter"}"""
            )
        }
        val client = CloudflareAiGatewayClient(
            config = CloudflareGatewayConfig(baseUrl = validWorkerBaseUrl),
            authTokenProvider = object : FirebaseAuthTokenProvider {
                override suspend fun getIdToken(forceRefresh: Boolean): FirebaseIdTokenResult =
                    FirebaseIdTokenResult.Success("firebase-id-token")
            },
            appCheckTokenProvider = object : AppCheckTokenProvider {
                override suspend fun getAppCheckToken(forceRefresh: Boolean): GatewayAppCheckTokenResult =
                    GatewayAppCheckTokenResult.Success("appcheck-token")
            },
            httpTransport = transport
        )
        val service = LinguaAiService(
            context = context,
            gatewayClient = client,
            geminiTranslationRunner = {
                throw IllegalStateException("HTTP 429 RESOURCE_EXHAUSTED")
            }
        )

        val result = service.translateContextual(
            text = "Good morning",
            direction = LanguageDirection.EN_TO_TL,
            register = TranslationRegister.AUTO,
            providerSelection = AiProviderSelection.AUTOMATIC
        )
        assertTrue(result is AiServiceResult.Error)
        val errMsg = (result as AiServiceResult.Error).message
        assertTrue(errMsg.contains("Gemini", ignoreCase = true))
        assertTrue(errMsg.contains("502"))
        assertTrue(errMsg.contains("ALL_PROVIDERS_FAILED"))
    }

    private val validGrammarGatewayBody = """
        {
          "model_used": "groq:free-model",
          "provider": "groq",
          "data": {
            "original_sentence": "She go to school.",
            "corrected_sentence": "She goes to school.",
            "is_grammatically_correct": false,
            "register_label": "Standard",
            "findings": [{
              "category": "Subject-verb agreement",
              "severity": "grammar_error",
              "problematic_segment": "She go",
              "explanation": "A third-person singular subject requires goes.",
              "suggestion": "She goes"
            }],
            "suggested_improvement": "She goes to school.",
            "other_language_translation": "Pumapasok siya sa paaralan.",
            "reference_sources": ["Standard English grammar"]
          }
        }
    """.trimIndent()

    private fun grammarGatewayClient(transport: RecordingTransport): CloudflareAiGatewayClient =
        CloudflareAiGatewayClient(
            config = CloudflareGatewayConfig(baseUrl = validWorkerBaseUrl),
            authTokenProvider = object : FirebaseAuthTokenProvider {
                override suspend fun getIdToken(forceRefresh: Boolean): FirebaseIdTokenResult =
                    FirebaseIdTokenResult.Success("firebase-id-token")
            },
            appCheckTokenProvider = object : AppCheckTokenProvider {
                override suspend fun getAppCheckToken(forceRefresh: Boolean): GatewayAppCheckTokenResult =
                    GatewayAppCheckTokenResult.Success("appcheck-token")
            },
            httpTransport = transport
        )

    @Test
    fun `Grammar Checker manual Groq and OpenRouter use grammar Worker route and never invoke Gemini`() = runBlocking {
        listOf(AiProviderSelection.GROQ, AiProviderSelection.OPENROUTER).forEach { selection ->
            var geminiCalls = 0
            val transport = RecordingTransport { _, _, body ->
                val request = JSONObject(body)
                val expectedProvider = if (selection == AiProviderSelection.GROQ) "groq" else "openrouter"
                assertEquals("manual", request.getString("routing_mode"))
                assertEquals(expectedProvider, request.getString("preferred_provider"))
                assertEquals(expectedProvider, request.getJSONArray("provider_chain").getString(0))
                assertEquals(1, request.getJSONArray("provider_chain").length())
                assertTrue(request.getBoolean("free_models_only"))
                GatewayHttpResponse(statusCode = 200, body = validGrammarGatewayBody.replace("\"groq:free-model\"", "\"$expectedProvider:free-model\"").replace("\"groq\"", "\"$expectedProvider\""))
            }
            val service = LinguaAiService(
                context = context,
                gatewayClient = grammarGatewayClient(transport),
                geminiGrammarRunner = { _ ->
                    geminiCalls++
                    error("Gemini must not run for manual Worker provider selection.")
                }
            )
            val result = service.checkGrammar(
                sentence = "She go to school.",
                language = GrammarLanguage.ENGLISH,
                providerSelection = selection
            )
            assertTrue("Expected successful grammar result for $selection, got $result", result is AiServiceResult.Success)
            assertEquals(0, geminiCalls)
            assertEquals("$validWorkerBaseUrl/v1/grammar", transport.lastUrl)
            assertEquals(1, transport.callCount)
        }
    }

    @Test
    fun `Grammar Checker Automatic falls back to Worker after eligible Gemini quota failure`() = runBlocking {
        val transport = RecordingTransport { _, _, body ->
            val request = JSONObject(body)
            assertEquals("automatic", request.getString("routing_mode"))
            assertEquals("auto", request.getString("preferred_provider"))
            assertEquals("groq", request.getJSONArray("provider_chain").getString(0))
            assertEquals("openrouter", request.getJSONArray("provider_chain").getString(1))
            GatewayHttpResponse(statusCode = 200, body = validGrammarGatewayBody)
        }
        var geminiCalls = 0
        val service = LinguaAiService(
            context = context,
            gatewayClient = grammarGatewayClient(transport),
            geminiGrammarRunner = {
                geminiCalls++
                throw IllegalStateException("HTTP 429 RESOURCE_EXHAUSTED")
            }
        )
        val result = service.checkGrammar(
            sentence = "She go to school.",
            language = GrammarLanguage.ENGLISH,
            providerSelection = AiProviderSelection.AUTOMATIC
        )
        assertTrue(result is AiServiceResult.Success)
        assertEquals(1, geminiCalls)
        assertEquals(1, transport.callCount)
        assertEquals("$validWorkerBaseUrl/v1/grammar", transport.lastUrl)
    }

    @Test
    fun `Grammar Checker Gemini mode stays on Gemini and never calls Worker`() = runBlocking {
        val transport = RecordingTransport { _, _, _ ->
            error("Worker must not be called in manual Gemini mode.")
        }
        var geminiCalls = 0
        val grammarJson = JSONObject(validGrammarGatewayBody).getJSONObject("data").toString()
        val service = LinguaAiService(
            context = context,
            gatewayClient = grammarGatewayClient(transport),
            geminiGrammarRunner = {
                geminiCalls++
                grammarJson to "gemini-test"
            }
        )
        val result = service.checkGrammar(
            sentence = "She go to school.",
            language = GrammarLanguage.ENGLISH,
            providerSelection = AiProviderSelection.GEMINI
        )
        assertTrue(result is AiServiceResult.Success)
        assertEquals(1, geminiCalls)
        assertEquals(0, transport.callCount)
    }


}
