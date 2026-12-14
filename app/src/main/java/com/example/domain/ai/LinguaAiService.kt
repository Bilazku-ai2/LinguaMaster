package com.example.domain.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import com.example.BuildConfig
import com.example.data.preferences.LanguageDirection
import com.example.domain.grammar.GrammarCheckResult
import com.example.domain.grammar.GrammarLanguage
import com.example.domain.grammar.GrammarRuleEngine
import com.example.domain.translation.StructuredTranslationResult
import com.example.domain.translation.TranslationAccuracyEngine
import com.example.domain.translation.TranslationRegister
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.atomic.AtomicInteger

sealed interface AiServiceResult<out T> {
    data class Success<T>(val data: T, val modelUsed: String) : AiServiceResult<T>
    data class Error(val message: String, val isOffline: Boolean = false) : AiServiceResult<Nothing>
}

class LinguaAiService(
    private val context: Context,
    private val gatewayClient: CloudflareAiGatewayClient = CloudflareAiGatewayClient(context),
    private val geminiTranslationRunner: (suspend (String) -> Pair<String, String>)? = null,
    private val geminiGrammarRunner: (suspend (String) -> Pair<String, String>)? = null
) {

    companion object {
        private const val TAG = "LinguaAiService"
        private const val PRIMARY_MODEL = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private const val SESSION_USAGE_LIMIT = 40
        private const val MAX_INPUT_CHARS = 2500

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val APP_CHECK_HTTP_403_REGEX = Regex("\\b403\\b")
        private val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand",
            "resource exhausted", "resource_exhausted",
            "quota", "rate limit", "too many requests", "deadline exceeded"
        )
    }

    private val sessionRequestCount = AtomicInteger(0)

    fun remainingSessionQuota(): Int = (SESSION_USAGE_LIMIT - sessionRequestCount.get()).coerceAtLeast(0)

    fun isCloudflareGatewayEnabled(): Boolean = gatewayClient.isEnabled()

    fun isCloudflareGatewayEnabled(baseUrlOverride: String?): Boolean =
        gatewayClient.isEnabled(baseUrlOverride)

    fun cloudflareGatewayValidationError(baseUrlOverride: String? = null): String? =
        gatewayClient.validationError(baseUrlOverride)

    fun activeTranslationProvider(
        selection: AiProviderSelection = AiProviderSelection.AUTOMATIC
    ): AiProviderType = when (selection) {
        AiProviderSelection.AUTOMATIC,
        AiProviderSelection.GEMINI -> AiProviderType.FIREBASE_GEMINI_AI
        AiProviderSelection.GROQ,
        AiProviderSelection.OPENROUTER -> AiProviderType.CLOUDFLARE_GATEWAY
    }

    fun isOnline(): Boolean {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun observeOnlineStatus(): Flow<Boolean> = callbackFlow {
        trySend(isOnline())
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            awaitClose { }
            return@callbackFlow
        }
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(isOnline())
            }

            override fun onLost(network: Network) {
                trySend(isOnline())
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                trySend(isOnline())
            }

            override fun onUnavailable() {
                trySend(false)
            }
        }
        val registered = runCatching {
            cm.registerDefaultNetworkCallback(callback)
            true
        }.getOrElse { false }

        awaitClose {
            if (registered) {
                runCatching { cm.unregisterNetworkCallback(callback) }
            }
        }
    }.distinctUntilChanged()

    private val translationSchema = Schema.obj(
        properties = mapOf(
            "original_text" to Schema.string(description = "Exact original text supplied by the user"),
            "detected_language" to Schema.string(description = "Detected source language (English, Filipino/Tagalog, or Mixed)"),
            "target_language" to Schema.string(description = "Target translation language"),
            "translated_text" to Schema.string(description = "Natural, grammatically accurate translation preserving intent"),
            "literal_translation" to Schema.string(description = "Literal word-by-word rendering when helpful for learning"),
            "explanation_of_meaning" to Schema.string(description = "Clear explanation of meaning, register, and idiom nuances"),
            "important_vocabulary" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "term" to Schema.string(),
                        "equivalent" to Schema.string(),
                        "note" to Schema.string()
                    )
                ),
                description = "Key words or expressions in the sentence"
            ),
            "alternative_translations" to Schema.array(
                items = Schema.string(),
                description = "Alternative valid translations across registers or contexts"
            ),
            "grammar_notes" to Schema.array(
                items = Schema.string(),
                description = "Grammar and syntax notes explaining verb aspect, focus, or sentence order"
            ),
            "ambiguity_warning" to Schema.string(
                description = "Explanation if multiple interpretations exist, or empty string if unambiguous",
                nullable = true
            ),
            "confidence_level" to Schema.enumeration(
                values = listOf("High", "Medium", "Low"),
                description = "Qualitative confidence assessment"
            ),
            "reference_sources" to Schema.array(
                items = Schema.string(),
                description = "Reputable linguistic references applied (e.g., KWF Ortograpiyang Pambansa, standard English grammar)"
            ),
            "verification_checks" to Schema.obj(
                properties = mapOf(
                    "language_identification" to Schema.string(),
                    "context_analysis" to Schema.string(),
                    "meaning_preservation" to Schema.string(),
                    "grammar_validation" to Schema.string(),
                    "naturalness_assessment" to Schema.string(),
                    "consistency_validation" to Schema.string()
                )
            )
        ),
        optionalProperties = listOf("ambiguity_warning", "literal_translation")
    )

    private val grammarSchema = Schema.obj(
        properties = mapOf(
            "original_sentence" to Schema.string(),
            "corrected_sentence" to Schema.string(),
            "is_grammatically_correct" to Schema.boolean(),
            "register_label" to Schema.string(description = "Formal, Standard, Conversational, Regional, or Colloquial"),
            "findings" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "category" to Schema.string(),
                        "severity" to Schema.enumeration(
                            values = listOf("grammar_error", "stylistic_improvement", "regional_or_colloquial")
                        ),
                        "problematic_segment" to Schema.string(),
                        "explanation" to Schema.string(),
                        "suggestion" to Schema.string()
                    )
                )
            ),
            "suggested_improvement" to Schema.string(),
            "other_language_translation" to Schema.string(),
            "reference_sources" to Schema.array(items = Schema.string())
        )
    )

    private val dictionaryAssistSchema = Schema.obj(
        properties = mapOf(
            "headword" to Schema.string(),
            "language" to Schema.string(),
            "part_of_speech" to Schema.string(),
            "primary_translation" to Schema.string(),
            "senses" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "sense_number" to Schema.integer(),
                        "meaning" to Schema.string(),
                        "translation" to Schema.string(),
                        "example_source" to Schema.string(),
                        "example_translated" to Schema.string(),
                        "register" to Schema.string()
                    )
                )
            ),
            "inflections" to Schema.string(),
            "usage_note" to Schema.string(),
            "needs_context" to Schema.boolean(
                description = "True when the word or query is polysemous, underspecified, or requires sentence context to disambiguate"
            ),
            "ambiguity_note" to Schema.string(
                description = "Explanation of alternative meanings or missing context, or empty string if clear",
                nullable = true
            ),
            "confidence_level" to Schema.enumeration(
                values = listOf("High", "Medium", "Low"),
                description = "Qualitative confidence assessment; never claim 100% certainty"
            )
        ),
        optionalProperties = listOf("ambiguity_note", "needs_context", "confidence_level")
    )

    private val primaryTranslationModel by lazy {
        createJsonModel(
            modelName = PRIMARY_MODEL,
            level = ThinkingLevel.LOW,
            schema = translationSchema,
            systemPrompt = """
                You are LinguaMaster's Translation Accuracy Engine for English and Filipino/Tagalog.
                Accuracy is your highest priority. Never invent translations, dictionary entries, IPA, or fake references.
                Execute all 6 internal verification stages:
                A. Language identification (English, Filipino/Tagalog, or Taglish/mixed).
                B. Context analysis (register, social hierarchy, po/opo politeness, idiomatic vs literal intent).
                C. Meaning preservation (translate idioms by natural communicative meaning rather than word-for-word calques; put literal gloss only in literal_translation when instructive).
                D. Grammar & structure validation:
                   - English: SVO order, subject-verb agreement, tense/aspect, articles, singular/plural.
                   - Filipino/Tagalog: natural predicate-initial word order (VSO/VOS) or 'ay'-inversion where stylistically fitting; correct actor/object focus (mag-/um- vs -in/-an/i-); completed/progressive/contemplated aspect; proper enclitic pronoun/particle order (po/opo, na, pa, din/rin, daw/raw); plural 'mga'; na/-ng linkers; and KWF ng/nang distinction.
                E. Naturalness assessment (read like fluent, natural Filipino or English).
                F. Final consistency validation.
                If multiple valid interpretations exist or source context is missing/ambiguous (e.g., unclear pronoun number/gender, honorific register, or polysemous word), explicitly state that the translation needs context in ambiguity_warning, list alternative_translations, and set confidence_level to Medium or Low.
                Never claim 100% certainty or fabricate references. Output strictly conforming JSON.
            """.trimIndent()
        )
    }

    private val fallbackTranslationModel by lazy {
        createJsonModel(
            modelName = FALLBACK_MODEL,
            level = ThinkingLevel.MINIMAL,
            schema = translationSchema,
            systemPrompt = """
                You are LinguaMaster's Translation Accuracy Engine for English and Filipino/Tagalog.
                Respect natural Filipino predicate-initial syntax, verb aspect/focus, pronouns/enclitics, plural markers (mga), and idiomatic meaning rather than word-for-word translation.
                When uncertain or when context is missing, state clearly that the translation needs context in ambiguity_warning, list alternative_translations, and set confidence_level to Medium or Low. Never claim 100% certainty or invent citations. Output strictly conforming JSON.
            """.trimIndent()
        )
    }

    private val primaryGrammarModel by lazy {
        createJsonModel(
            modelName = PRIMARY_MODEL,
            level = ThinkingLevel.LOW,
            schema = grammarSchema,
            systemPrompt = """
                You are LinguaMaster's Bilingual Grammar Inspector.
                Strictly separate true grammar errors ('grammar_error') from optional style suggestions ('stylistic_improvement').
                NEVER mark valid regional or colloquial Filipino/Tagalog as grammatically wrong; classify those as 'regional_or_colloquial' and label the register clearly.
                For English check: subject-verb agreement, verb tenses, articles, pronouns, prepositions, sentence construction, singular/plural, punctuation, spelling.
                For Filipino/Tagalog check: pangngalan, panghalip, pandiwa at aspekto, panlapi, pang-uri, pang-abay, pang-ukol, pangatnig, wastong ayos ng pangungusap, wastong gamit ng salita (ng/nang, may/mayroon, kong/kung, din/rin), bantas per KWF Ortograpiyang Pambansa.
            """.trimIndent()
        )
    }

    private val fallbackGrammarModel by lazy {
        createJsonModel(
            modelName = FALLBACK_MODEL,
            level = ThinkingLevel.MINIMAL,
            schema = grammarSchema,
            systemPrompt = """
                You are LinguaMaster's Bilingual Grammar Inspector for English and Filipino/Tagalog.
                Distinguish grammar errors from stylistic improvements and preserve valid regional/colloquial Filipino.
            """.trimIndent()
        )
    }

    private val primaryDictAssistModel by lazy {
        createJsonModel(
            modelName = PRIMARY_MODEL,
            level = ThinkingLevel.LOW,
            schema = dictionaryAssistSchema,
            systemPrompt = """
                You are an English–Tagalog lexicographer assistant.
                Provide accurate, separate numbered senses (never merging unrelated meanings) for words not present in the user's downloaded offline dictionary pack.
                When the word has multiple unrelated meanings or depends on sentence context, set needs_context=true, explain the ambiguity in ambiguity_note, and set confidence_level to Medium or Low.
                If a query is nonsensical or has no verifiable translation, state that clearly rather than inventing a word. Never claim 100% certainty or invent IPA or fake citations.
            """.trimIndent()
        )
    }

    private val fallbackDictAssistModel by lazy {
        createJsonModel(
            modelName = FALLBACK_MODEL,
            level = ThinkingLevel.MINIMAL,
            schema = dictionaryAssistSchema,
            systemPrompt = """
                Provide accurate, separate numbered English-Tagalog word senses with natural example sentences. If ambiguous or needing context, set needs_context=true and explain in ambiguity_note. Never claim 100% certainty, invent words, or cite fake references.
            """.trimIndent()
        )
    }

    private fun createJsonModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        systemPrompt: String
    ): GenerativeModel {
        // Defense-in-depth: guarantee App Check provider is installed before Firebase AI initialization.
        ensureAppCheckConfigured(context)
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(systemPrompt) }
        )
    }

    private fun fullErrorText(e: Throwable): String =
        generateSequence(e) { it.cause }
            .joinToString(" ") { it.message.orEmpty() }
            .lowercase()

    private fun isAppCheckRejection(fullMsg: String): Boolean =
        "app check" in fullMsg ||
            "appcheck" in fullMsg ||
            "attestation" in fullMsg ||
            "app-check" in fullMsg ||
            APP_CHECK_HTTP_403_REGEX.containsMatchIn(fullMsg)

    internal fun isTransientAiFailure(e: Exception): Boolean {
        val fullMsg = fullErrorText(e)
        if (isAppCheckRejection(fullMsg) || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(fullMsg)) {
            return false
        }
        if (e is RequestTimeoutException || e is QuotaExceededException || e is SocketTimeoutException) return true
        if (e is ServerException) {
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(fullMsg) ||
                TRANSIENT_PHRASES.any { it in fullMsg }
        }
        return false
    }

    internal fun isEligibleForCloudflareFallback(e: Throwable): Boolean {
        if (e is CancellationException && e !is TimeoutCancellationException) return false
        val fullMsg = fullErrorText(e)
        if (isAppCheckRejection(fullMsg) || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(fullMsg)) {
            return false
        }
        if ("invalid_argument" in fullMsg ||
            "invalid argument" in fullMsg ||
            "bad request" in fullMsg ||
            "invalid credential" in fullMsg ||
            "invalid_credential" in fullMsg ||
            "unauthenticated" in fullMsg ||
            "unauthorized" in fullMsg ||
            "permission_denied" in fullMsg ||
            "permission denied" in fullMsg ||
            "firebaseauth" in fullMsg ||
            "firebase auth" in fullMsg ||
            "api key" in fullMsg ||
            "api_key" in fullMsg
        ) {
            return false
        }
        if (!isOnline()) return false
        if (e is TimeoutCancellationException ||
            e is RequestTimeoutException ||
            e is SocketTimeoutException ||
            e is QuotaExceededException
        ) {
            return true
        }
        return Regex("\\b(?:429|500|502|503|504)\\b").containsMatchIn(fullMsg) ||
            TRANSIENT_PHRASES.any { it in fullMsg } ||
            "rate_limit" in fullMsg ||
            "timed out" in fullMsg
    }

    internal fun classifyAiErrorMessage(e: Exception, fallbackMessage: String): Pair<String, Boolean> {
        val msg = fullErrorText(e)
        val rootCause = generateSequence<Throwable>(e) { it.cause }.lastOrNull()
        return when {
            e is UnknownHostException || rootCause is UnknownHostException ||
                (e is IOException && !isOnline()) ->
                "Network connection lost. Offline dictionary features remain available; reconnect to use AI features." to true
            e is QuotaExceededException || "429" in msg || "quota" in msg || "resource_exhausted" in msg ->
                "AI service rate limit reached. Please wait a moment and try again." to false
            isAppCheckRejection(msg) ->
                if (BuildConfig.DEBUG) {
                    "Firebase App Check verification rejected this request (HTTP 403). For personal debug APKs, open Android Logcat, filter for 'DebugAppCheckProvider', copy the debug token UUID, and register it in Firebase Console → App Check → Apps → Manage debug tokens."
                } else {
                    "AI service verification failed (App Check / HTTP 403). Ensure your Firebase App Check provider is configured and active."
                } to false
            !isOnline() ->
                "Network connection lost. Offline dictionary features remain available; reconnect to use AI features." to true
            e is RequestTimeoutException || e is SocketTimeoutException ->
                "AI service timed out waiting for a response. Please try again." to false
            else -> (e.localizedMessage?.takeIf { it.isNotBlank() } ?: fallbackMessage) to false
        }
    }

    private suspend fun runJsonWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String
    ): Pair<String, String> {
        try {
            val text = withTimeout(PRIMARY_TIMEOUT_MS) {
                val buf = StringBuilder()
                primary.generateContentStream(prompt).collect { chunk ->
                    buf.append(chunk.text.orEmpty())
                }
                buf.toString()
            }
            if (text.isNotBlank()) return text to PRIMARY_MODEL
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over to $FALLBACK_MODEL", e)
        }

        val fallbackText = withTimeout(FALLBACK_TIMEOUT_MS) {
            val buf = StringBuilder()
            fallback.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }
        return fallbackText to FALLBACK_MODEL
    }

    suspend fun translateContextual(
        text: String,
        direction: LanguageDirection,
        register: TranslationRegister,
        contextHint: String = "",
        providerSelection: AiProviderSelection = AiProviderSelection.AUTOMATIC,
        gatewayBaseUrlOverride: String? = null
    ): AiServiceResult<StructuredTranslationResult> {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) {
            return AiServiceResult.Error("Please enter a sentence or paragraph to translate.")
        }
        if (cleaned.length > MAX_INPUT_CHARS) {
            return AiServiceResult.Error("Input exceeds $MAX_INPUT_CHARS characters. Please shorten the passage.")
        }
        if (!isOnline()) {
            return AiServiceResult.Error(
                "No internet connection detected. Offline dictionary lookup remains available, while AI translation requires connectivity.",
                isOffline = true
            )
        }
        if (sessionRequestCount.get() >= SESSION_USAGE_LIMIT) {
            return AiServiceResult.Error("Session AI usage limit reached ($SESSION_USAGE_LIMIT requests). Please restart or try again later.")
        }

        val gatewayEnabled = gatewayClient.isEnabled(gatewayBaseUrlOverride)
        runCatching {
            Log.i(
                TAG,
                "stage=route_select mode=${providerSelection.id} primaryProvider=${activeTranslationProvider(providerSelection).name} gatewayEnabled=$gatewayEnabled"
            )
        }

        // Manual Groq / OpenRouter routes strictly through Cloudflare AI Gateway (never Gemini or paid models).
        if (providerSelection.requiresCloudflareGateway) {
            val validationError = gatewayClient.validationError(gatewayBaseUrlOverride)
            if (validationError != null) {
                runCatching {
                    Log.w(TAG, "stage=cloudflare_manual status=rejected category=NOT_CONFIGURED mode=${providerSelection.id}")
                }
                return AiServiceResult.Error(
                    "$validationError Switch to Automatic or Gemini, or configure a valid HTTPS Worker URL."
                )
            }
            return executeCloudflareGatewayTranslation(
                cleanedText = cleaned,
                direction = direction,
                register = register,
                contextHint = contextHint,
                providerSelection = providerSelection,
                gatewayBaseUrlOverride = gatewayBaseUrlOverride
            )
        }

        val sourceName = if (direction == LanguageDirection.EN_TO_TL) "English" else "Filipino/Tagalog"
        val targetName = if (direction == LanguageDirection.EN_TO_TL) "Filipino/Tagalog" else "English"
        val prompt = buildString {
            appendLine("Translate the following text from $sourceName to $targetName.")
            appendLine("Desired register: ${register.label}")
            if (contextHint.isNotBlank()) {
                appendLine("Additional context from user: ${contextHint.trim()}")
            }
            appendLine("Text:")
            appendLine(cleaned)
        }

        sessionRequestCount.incrementAndGet()
        return try {
            val (jsonStr, modelUsed) = geminiTranslationRunner?.invoke(prompt)
                ?: runJsonWithFallback(primaryTranslationModel, fallbackTranslationModel, prompt)
            val parsed = TranslationAccuracyEngine.parseAndValidate(jsonStr, cleaned)
            parsed.fold(
                onSuccess = {
                    runCatching {
                        Log.i(TAG, "stage=gemini_primary status=ok model=$modelUsed mode=${providerSelection.id}")
                    }
                    AiServiceResult.Success(it, modelUsed)
                },
                onFailure = { err ->
                    runCatching {
                        Log.e(TAG, "stage=gemini_primary status=schema_failed exception=${err.javaClass.simpleName}")
                    }
                    AiServiceResult.Error("AI returned malformed translation JSON: ${err.localizedMessage}")
                }
            )
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            val canFallback = providerSelection == AiProviderSelection.AUTOMATIC && gatewayEnabled
            runCatching {
                Log.w(TAG, "stage=gemini_primary status=timeout eligibleForCloudflareFallback=$canFallback")
            }
            if (canFallback) {
                executeCloudflareFallbackAfterGeminiError(
                    cleanedText = cleaned,
                    direction = direction,
                    register = register,
                    contextHint = contextHint,
                    fallbackReasonMessage = "Translation request timed out. Please try again.",
                    gatewayBaseUrlOverride = gatewayBaseUrlOverride
                )
            } else {
                AiServiceResult.Error("Translation request timed out. Please try again.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val (msg, offline) = classifyAiErrorMessage(e, "AI translation failed.")
            val eligible = providerSelection == AiProviderSelection.AUTOMATIC &&
                gatewayEnabled &&
                isEligibleForCloudflareFallback(e)
            runCatching {
                Log.w(
                    TAG,
                    "stage=gemini_primary status=failed exception=${e.javaClass.simpleName} offline=$offline eligibleForCloudflareFallback=$eligible"
                )
            }
            if (eligible) {
                executeCloudflareFallbackAfterGeminiError(
                    cleanedText = cleaned,
                    direction = direction,
                    register = register,
                    contextHint = contextHint,
                    fallbackReasonMessage = msg,
                    gatewayBaseUrlOverride = gatewayBaseUrlOverride
                )
            } else {
                AiServiceResult.Error(msg, isOffline = offline)
            }
        }
    }

    private suspend fun executeCloudflareFallbackAfterGeminiError(
        cleanedText: String,
        direction: LanguageDirection,
        register: TranslationRegister,
        contextHint: String,
        fallbackReasonMessage: String,
        gatewayBaseUrlOverride: String? = null
    ): AiServiceResult<StructuredTranslationResult> {
        if (!isOnline()) {
            return AiServiceResult.Error(fallbackReasonMessage, isOffline = true)
        }
        runCatching {
            Log.w(
                TAG,
                "stage=cloudflare_fallback status=dispatching chain=groq,openrouter"
            )
        }
        val outcome = executeCloudflareGatewayTranslation(
            cleanedText = cleanedText,
            direction = direction,
            register = register,
            contextHint = contextHint,
            providerSelection = AiProviderSelection.AUTOMATIC,
            gatewayBaseUrlOverride = gatewayBaseUrlOverride
        )
        return when (outcome) {
            is AiServiceResult.Success -> outcome
            is AiServiceResult.Error -> {
                if (outcome.isOffline) {
                    outcome
                } else {
                    AiServiceResult.Error(
                        message = "Gemini primary hit a temporary issue, and Cloudflare fallback could not complete: ${outcome.message}",
                        isOffline = false
                    )
                }
            }
        }
    }

    private suspend fun executeCloudflareGatewayTranslation(
        cleanedText: String,
        direction: LanguageDirection,
        register: TranslationRegister,
        contextHint: String,
        providerSelection: AiProviderSelection,
        gatewayBaseUrlOverride: String? = null
    ): AiServiceResult<StructuredTranslationResult> {
        return when (val gatewayOutcome = gatewayClient.translate(
            text = cleanedText,
            direction = direction,
            register = register,
            contextHint = contextHint,
            providerSelection = providerSelection,
            baseUrlOverride = gatewayBaseUrlOverride
        )) {
            is GatewayTranslationOutcome.Success -> {
                if (providerSelection.requiresCloudflareGateway) {
                    sessionRequestCount.incrementAndGet()
                }
                runCatching {
                    Log.i(
                        TAG,
                        "stage=gateway_result status=ok mode=${providerSelection.id} model=${gatewayOutcome.modelUsed}"
                    )
                }
                AiServiceResult.Success(gatewayOutcome.result, gatewayOutcome.modelUsed)
            }
            is GatewayTranslationOutcome.Failure -> {
                if (providerSelection.requiresCloudflareGateway &&
                    gatewayOutcome.kind != GatewayFailureKind.AUTH_MISSING &&
                    gatewayOutcome.kind != GatewayFailureKind.NOT_CONFIGURED
                ) {
                    sessionRequestCount.incrementAndGet()
                }
                runCatching {
                    Log.w(
                        TAG,
                        "stage=gateway_result status=failed mode=${providerSelection.id} httpStatus=${gatewayOutcome.httpStatus ?: -1} category=${gatewayOutcome.errorCategory} code=${gatewayOutcome.safeErrorCode ?: "NONE"} provider=${gatewayOutcome.providerName ?: "none"}"
                    )
                }
                AiServiceResult.Error(
                    message = gatewayOutcome.userMessage,
                    isOffline = gatewayOutcome.isOffline
                )
            }
        }
    }

    suspend fun checkGrammar(
        sentence: String,
        language: GrammarLanguage,
        providerSelection: AiProviderSelection = AiProviderSelection.AUTOMATIC,
        gatewayBaseUrlOverride: String? = null
    ): AiServiceResult<GrammarCheckResult> {
        val cleaned = sentence.trim()
        if (cleaned.isEmpty()) return AiServiceResult.Error("Please enter a sentence to inspect.")
        if (cleaned.length > MAX_INPUT_CHARS) return AiServiceResult.Error("Input exceeds $MAX_INPUT_CHARS characters.")
        if (!isOnline()) return AiServiceResult.Error(
            "Offline: full AI grammar check requires internet access. Run Offline Rule Pre-Check below instead.",
            isOffline = true
        )
        if (sessionRequestCount.get() >= SESSION_USAGE_LIMIT) return AiServiceResult.Error("Session AI usage limit reached.")

        val gatewayEnabled = gatewayClient.isEnabled(gatewayBaseUrlOverride)
        if (providerSelection.requiresCloudflareGateway) {
            if (!gatewayEnabled) return AiServiceResult.Error(
                gatewayClient.validationError(gatewayBaseUrlOverride) ?: "Cloudflare Worker is not configured."
            )
            return executeCloudflareGrammar(cleaned, language, providerSelection, gatewayBaseUrlOverride)
        }

        val targetOther = if (language == GrammarLanguage.ENGLISH) "Filipino/Tagalog" else "English"
        val prompt = """
            Inspect the following ${language.label} sentence thoroughly.
            Check all core grammar rules for ${language.label}.
            Provide the corrected sentence, itemized findings (distinguishing grammar_error vs stylistic_improvement vs regional_or_colloquial), a natural suggested improvement, and a translation into $targetOther.
            Sentence:
            $cleaned
        """.trimIndent()

        sessionRequestCount.incrementAndGet()
        return try {
            val (jsonStr, modelUsed) = geminiGrammarRunner?.invoke(prompt)
                ?: runJsonWithFallback(primaryGrammarModel, fallbackGrammarModel, prompt)
            val parsed = GrammarRuleEngine.parseAiGrammarJson(jsonStr, language, cleaned)
            parsed.fold(
                onSuccess = { AiServiceResult.Success(it, modelUsed) },
                onFailure = {
                    Log.w(TAG, "stage=grammar_json status=failed category=SCHEMA_VALIDATION_FAILED")
                    AiServiceResult.Error("AI returned an invalid grammar response.")
                }
            )
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (providerSelection == AiProviderSelection.AUTOMATIC && gatewayEnabled) {
                executeCloudflareGrammar(cleaned, language, AiProviderSelection.AUTOMATIC, gatewayBaseUrlOverride)
            } else {
                Log.w(TAG, "stage=grammar_gemini status=timeout mode=${providerSelection.id}")
                AiServiceResult.Error("Grammar check timed out. Please try again.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (providerSelection == AiProviderSelection.AUTOMATIC &&
                gatewayEnabled && isEligibleForCloudflareFallback(e)
            ) {
                executeCloudflareGrammar(cleaned, language, AiProviderSelection.AUTOMATIC, gatewayBaseUrlOverride)
            } else {
                Log.w(TAG, "stage=grammar_gemini status=failed exception=${e.javaClass.simpleName} mode=${providerSelection.id}")
                val (msg, offline) = classifyAiErrorMessage(e, "Grammar check failed.")
                AiServiceResult.Error(msg, isOffline = offline)
            }
        }
    }

    private suspend fun executeCloudflareGrammar(
        sentence: String,
        language: GrammarLanguage,
        providerSelection: AiProviderSelection,
        gatewayBaseUrlOverride: String?
    ): AiServiceResult<GrammarCheckResult> {
        return when (val outcome = gatewayClient.checkGrammar(
            sentence = sentence,
            language = language,
            providerSelection = providerSelection,
            baseUrlOverride = gatewayBaseUrlOverride
        )) {
            is GatewayGrammarOutcome.Success -> AiServiceResult.Success(outcome.result, outcome.modelUsed)
            is GatewayGrammarOutcome.Failure -> {
                Log.w(TAG, "stage=grammar_gateway status=failed category=${outcome.errorCategory} httpStatus=${outcome.httpStatus ?: -1} provider=${outcome.providerName ?: "none"}")
                AiServiceResult.Error(outcome.userMessage, isOffline = outcome.isOffline)
            }
        }
    }

    suspend fun lookupOnlineWordAssist(
        word: String,
        direction: LanguageDirection
    ): AiServiceResult<OnlineDictionaryAssist> {
        val cleaned = word.trim()
        if (cleaned.isEmpty()) return AiServiceResult.Error("Enter a word first.")
        if (!isOnline()) {
            return AiServiceResult.Error("Internet connection is required for online AI word assistance.", isOffline = true)
        }
        if (sessionRequestCount.get() >= SESSION_USAGE_LIMIT) {
            return AiServiceResult.Error("Session AI usage limit reached.")
        }

        val dirText = if (direction == LanguageDirection.EN_TO_TL) "English to Filipino/Tagalog" else "Filipino/Tagalog to English"
        val prompt = "Provide structured dictionary senses for '$cleaned' ($dirText)."

        return try {
            sessionRequestCount.incrementAndGet()
            val (jsonStr, modelUsed) = runJsonWithFallback(primaryDictAssistModel, fallbackDictAssistModel, prompt)
            val obj = org.json.JSONObject(jsonStr.trim())
            val sensesArr = obj.optJSONArray("senses") ?: org.json.JSONArray()
            val senses = (0 until sensesArr.length()).mapNotNull { i ->
                val s = sensesArr.optJSONObject(i) ?: return@mapNotNull null
                OnlineDictionarySense(
                    senseNumber = s.optInt("sense_number", i + 1),
                    meaning = s.optString("meaning", "").trim(),
                    translation = s.optString("translation", "").trim(),
                    exampleSource = s.optString("example_source", "").trim(),
                    exampleTranslated = s.optString("example_translated", "").trim(),
                    register = s.optString("register", "Standard").trim()
                ).takeIf { it.meaning.isNotBlank() && it.translation.isNotBlank() }
            }
            require(senses.isNotEmpty()) { "No senses returned." }

            val rawConfidence = obj.optString("confidence_level", "").trim()
            val confidenceLevel = listOf("High", "Medium", "Low")
                .firstOrNull { it.equals(rawConfidence, ignoreCase = true) }
                ?: if (senses.size > 1) "Medium" else "High"
            val rawAmbiguity = obj.optString("ambiguity_note", "").trim()
                .takeIf { it.isNotBlank() && !it.equals("none", ignoreCase = true) && !it.equals("null", ignoreCase = true) }
            val needsContext = obj.optBoolean("needs_context", senses.size > 1 || confidenceLevel != "High") ||
                confidenceLevel != "High" ||
                !rawAmbiguity.isNullOrBlank()
            val ambiguityNote = rawAmbiguity ?: if (needsContext) {
                "Multiple meanings or contextual nuances apply; check the numbered senses and usage note carefully."
            } else {
                null
            }

            val rawLang = obj.optString("language", direction.sourceLang).trim().lowercase()
            val normalizedLang = when {
                rawLang == "tl" || rawLang == "fil" || rawLang.startsWith("fil-") ||
                    rawLang.startsWith("tl-") || "filipino" in rawLang || "tagalog" in rawLang -> "tl"
                rawLang == "en" || rawLang.startsWith("en-") || "english" in rawLang -> "en"
                else -> direction.sourceLang
            }

            AiServiceResult.Success(
                OnlineDictionaryAssist(
                    headword = obj.optString("headword", cleaned),
                    language = normalizedLang,
                    partOfSpeech = obj.optString("part_of_speech", ""),
                    primaryTranslation = obj.optString("primary_translation", senses.first().translation),
                    senses = senses,
                    inflections = obj.optString("inflections", ""),
                    usageNote = obj.optString("usage_note", ""),
                    needsContext = needsContext,
                    ambiguityNote = ambiguityNote,
                    confidenceLevel = confidenceLevel
                ),
                modelUsed
            )
        } catch (e: TimeoutCancellationException) {
            AiServiceResult.Error("AI dictionary assist timed out. Please try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Online dictionary assist failed", e)
            val (msg, offline) = classifyAiErrorMessage(e, "AI word assist failed.")
            AiServiceResult.Error(msg, isOffline = offline)
        }
    }
}

data class OnlineDictionarySense(
    val senseNumber: Int,
    val meaning: String,
    val translation: String,
    val exampleSource: String,
    val exampleTranslated: String,
    val register: String
)

data class OnlineDictionaryAssist(
    val headword: String,
    val language: String,
    val partOfSpeech: String,
    val primaryTranslation: String,
    val senses: List<OnlineDictionarySense>,
    val inflections: String,
    val usageNote: String,
    val needsContext: Boolean = false,
    val ambiguityNote: String? = null,
    val confidenceLevel: String = "Medium"
)
