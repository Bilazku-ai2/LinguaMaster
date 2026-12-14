package com.example.domain.ai

import android.content.Context
import android.util.Log
import com.example.data.preferences.LanguageDirection
import com.example.domain.grammar.GrammarCheckResult
import com.example.domain.grammar.GrammarLanguage
import com.example.domain.grammar.GrammarRuleEngine
import com.example.domain.translation.StructuredTranslationResult
import com.example.domain.translation.TranslationAccuracyEngine
import com.example.domain.translation.TranslationRegister
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.HttpsURLConnection

data class GatewayHttpResponse(
    val statusCode: Int,
    val body: String,
    val retryAfterSeconds: Int? = null
)

interface GatewayHttpTransport {
    suspend fun postJson(
        url: String,
        headers: Map<String, String>,
        bodyJson: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int
    ): GatewayHttpResponse
}

class DefaultHttpsGatewayTransport : GatewayHttpTransport {

    companion object {
        private const val MAX_RESPONSE_BYTES = 1_048_576
        private const val MAX_ERROR_RESPONSE_BYTES = 16_384
    }

    override suspend fun postJson(
        url: String,
        headers: Map<String, String>,
        bodyJson: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int
    ): GatewayHttpResponse = withContext(Dispatchers.IO) {
        val parsedUri = URI(url)
        require("https".equals(parsedUri.scheme, ignoreCase = true)) {
            "Cloudflare Gateway requires HTTPS."
        }
        val connection = (URL(url).openConnection() as? HttpsURLConnection)
            ?: throw IOException("HTTPS transport is required for Cloudflare Gateway requests.")

        val cancelHandle = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
            if (cause is CancellationException) {
                runCatching { connection.disconnect() }
            }
        }

        try {
            connection.requestMethod = "POST"
            // Never automatically follow redirects with Authorization / App Check headers attached.
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.doInput = true
            connection.doOutput = true
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs

            headers.forEach { (name, value) ->
                connection.setRequestProperty(name, value)
            }
            if (headers.keys.none { it.equals("Accept", ignoreCase = true) }) {
                connection.setRequestProperty("Accept", "application/json")
            }

            val payloadBytes = bodyJson.toByteArray(Charsets.UTF_8)
            connection.setFixedLengthStreamingMode(payloadBytes.size)
            connection.outputStream.use { out ->
                out.write(payloadBytes)
                out.flush()
            }

            val statusCode = connection.responseCode
            val retryAfterSeconds = connection.getHeaderField("Retry-After")
                ?.trim()
                ?.toIntOrNull()
                ?.takeIf { it in 1..3600 }

            val body = if (statusCode in 200..299) {
                readBoundedBody(connection.inputStream, MAX_RESPONSE_BYTES)
            } else {
                // Read bounded JSON error payload for allowlisted error-code classification only;
                // never surface raw error strings, traces, or tokens.
                val errStream = connection.errorStream ?: runCatching { connection.inputStream }.getOrNull()
                if (errStream != null) {
                    runCatching { readBoundedBody(errStream, MAX_ERROR_RESPONSE_BYTES) }.getOrDefault("")
                } else {
                    ""
                }
            }
            GatewayHttpResponse(
                statusCode = statusCode,
                body = body,
                retryAfterSeconds = retryAfterSeconds
            )
        } finally {
            cancelHandle?.dispose()
            runCatching { connection.disconnect() }
        }
    }

    private fun readBoundedBody(stream: java.io.InputStream?, maxBytes: Int): String {
        if (stream == null) return ""
        return stream.use { input ->
            val buffer = ByteArray(4096)
            val out = java.io.ByteArrayOutputStream()
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > maxBytes) {
                    throw IOException("Gateway response exceeded maximum allowed size.")
                }
                out.write(buffer, 0, read)
            }
            out.toString(Charsets.UTF_8.name())
        }
    }
}

enum class GatewayFailureKind(val isRetryableViaFallback: Boolean) {
    NOT_CONFIGURED(false),
    AUTH_MISSING(false),
    AUTH_TOKEN_FAILED(false),
    APP_CHECK_FAILED(false),
    CLIENT_ERROR(false),
    OFFLINE(false),
    TRANSIENT_FAILURE(true)
}

internal data class SafeGatewayErrorInfo(
    val errorCode: String? = null,
    val provider: String? = null,
    val stage: String? = null,
    val retryAfterSeconds: Int? = null,
    val upstreamStatus: Int? = null
)

sealed interface GatewayGrammarOutcome {
    data class Success(val result: GrammarCheckResult, val modelUsed: String) : GatewayGrammarOutcome
    data class Failure(
        val kind: GatewayFailureKind,
        val userMessage: String,
        val isOffline: Boolean = false,
        val httpStatus: Int? = null,
        val errorCategory: String = kind.name,
        val safeErrorCode: String? = null,
        val providerName: String? = null
    ) : GatewayGrammarOutcome
}

sealed interface GatewayTranslationOutcome {
    data class Success(
        val result: StructuredTranslationResult,
        val modelUsed: String
    ) : GatewayTranslationOutcome

    data class Failure(
        val kind: GatewayFailureKind,
        val userMessage: String,
        val isOffline: Boolean = false,
        val httpStatus: Int? = null,
        val errorCategory: String = kind.name,
        val safeErrorCode: String? = null,
        val providerName: String? = null
    ) : GatewayTranslationOutcome
}

/**
 * Authenticated HTTPS client for the LinguaMaster Cloudflare AI Gateway (`POST /v1/translate`).
 *
 * Security guarantees:
 * - Requires a valid HTTPS Worker URL (disabled until configured).
 * - Requires a signed-in Firebase user and uses `currentUser.getIdToken(false)`.
 * - Requires a Firebase App Check token via `FirebaseAppCheck.getInstance().getAppCheckToken(false)`.
 * - Sends `Authorization: Bearer <idToken>`, `X-Firebase-AppCheck: <appCheckToken>`, and `Content-Type: application/json`.
 * - Never logs request headers, tokens, prompt content, or raw unvalidated server error details.
 */
class CloudflareAiGatewayClient(
    private val config: CloudflareGatewayConfig,
    private val authTokenProvider: FirebaseAuthTokenProvider,
    private val appCheckTokenProvider: AppCheckTokenProvider,
    private val httpTransport: GatewayHttpTransport = DefaultHttpsGatewayTransport()
) {
    constructor(
        context: Context,
        config: CloudflareGatewayConfig = CloudflareGatewayConfig()
    ) : this(
        config = config,
        authTokenProvider = DefaultFirebaseAuthTokenProvider(context.applicationContext),
        appCheckTokenProvider = DefaultAppCheckTokenProvider(context.applicationContext),
        httpTransport = DefaultHttpsGatewayTransport()
    )

    companion object {
        private const val TAG = "CloudflareGateway"
        internal const val DEFAULT_MODEL_LABEL = "Cloudflare AI Gateway"
        private val SAFE_CODE_REGEX = Regex("^[A-Z0-9_.-]{2,64}$")
        private val SAFE_STAGE_REGEX = Regex("^[a-z0-9_-]{2,32}$")
        private val ALLOWED_PROVIDERS = setOf(
            "groq", "openrouter", "auto", "cloudflare", "firebase", "gemini"
        )
    }

    private fun effectiveConfig(baseUrlOverride: String?): CloudflareGatewayConfig =
        if (baseUrlOverride != null) config.copy(baseUrl = baseUrlOverride) else config

    fun isEnabled(baseUrlOverride: String? = null): Boolean =
        effectiveConfig(baseUrlOverride).isGatewayEnabled

    fun validationError(baseUrlOverride: String? = null): String? =
        effectiveConfig(baseUrlOverride).validationErrorMessage

    private fun logInfo(message: String) {
        runCatching { Log.i(TAG, message) }
    }

    private fun logWarn(message: String) {
        runCatching { Log.w(TAG, message) }
    }

    private fun logError(message: String) {
        runCatching { Log.e(TAG, message) }
    }

    suspend fun translate(
        text: String,
        direction: LanguageDirection,
        register: TranslationRegister,
        contextHint: String = "",
        providerSelection: AiProviderSelection = AiProviderSelection.AUTOMATIC,
        baseUrlOverride: String? = null
    ): GatewayTranslationOutcome {
        if (providerSelection == AiProviderSelection.GEMINI) {
            logWarn("stage=config_validation status=rejected category=GEMINI_MANUAL_ROUTE")
            return GatewayTranslationOutcome.Failure(
                kind = GatewayFailureKind.CLIENT_ERROR,
                userMessage = "Gemini requests run through Firebase AI Logic rather than Cloudflare AI Gateway.",
                errorCategory = "INVALID_PROVIDER_ROUTE"
            )
        }

        val activeConfig = effectiveConfig(baseUrlOverride)
        val validation = activeConfig.validationResult
        val endpointUrl = when (validation) {
            is GatewayUrlValidationResult.Valid -> {
                val host = runCatching { URI(validation.normalizedBaseUrl).host }.getOrNull().orEmpty()
                logInfo(
                    "stage=config_validation status=ok host=$host mode=${providerSelection.id} preferred=${providerSelection.preferredWorkerProvider}"
                )
                validation.translateEndpointUrl
            }
            is GatewayUrlValidationResult.Invalid -> {
                logWarn("stage=config_validation status=invalid category=NOT_CONFIGURED")
                return GatewayTranslationOutcome.Failure(
                    kind = GatewayFailureKind.NOT_CONFIGURED,
                    userMessage = validation.reason,
                    errorCategory = "NOT_CONFIGURED"
                )
            }
        }

        val initialAuthResult = authTokenProvider.getIdToken(forceRefresh = false)
        var firebaseIdToken = when (initialAuthResult) {
            is FirebaseIdTokenResult.Success -> {
                logInfo("stage=auth_token status=ok forceRefresh=false")
                initialAuthResult.idToken
            }
            is FirebaseIdTokenResult.NotSignedIn -> {
                logWarn("stage=auth_token status=missing category=AUTH_MISSING")
                return GatewayTranslationOutcome.Failure(
                    kind = GatewayFailureKind.AUTH_MISSING,
                    userMessage = initialAuthResult.message,
                    errorCategory = "AUTH_MISSING"
                )
            }
            is FirebaseIdTokenResult.Failure -> {
                logWarn("stage=auth_token status=failed category=AUTH_TOKEN_FAILED forceRefresh=false")
                return GatewayTranslationOutcome.Failure(
                    kind = GatewayFailureKind.AUTH_TOKEN_FAILED,
                    userMessage = initialAuthResult.message,
                    errorCategory = "AUTH_TOKEN_FAILED"
                )
            }
        }

        val initialAppCheckResult = appCheckTokenProvider.getAppCheckToken(forceRefresh = false)
        var appCheckToken = when (initialAppCheckResult) {
            is GatewayAppCheckTokenResult.Success -> {
                logInfo("stage=app_check_token status=ok forceRefresh=false")
                initialAppCheckResult.token
            }
            is GatewayAppCheckTokenResult.Failure -> {
                logWarn("stage=app_check_token status=failed category=APP_CHECK_FAILED forceRefresh=false")
                return GatewayTranslationOutcome.Failure(
                    kind = GatewayFailureKind.APP_CHECK_FAILED,
                    userMessage = initialAppCheckResult.message,
                    errorCategory = "APP_CHECK_FAILED"
                )
            }
        }

        val requestBody = buildTranslateRequestJson(
            text = text,
            direction = direction,
            register = register,
            contextHint = contextHint,
            providerSelection = providerSelection
        )

        val totalTimeoutMs = (activeConfig.connectTimeoutMs.toLong() + activeConfig.readTimeoutMs.toLong())
            .coerceAtLeast(5_000L)
        val startedAtMs = System.currentTimeMillis()

        return try {
            var response = dispatchTranslatePost(
                endpointUrl = endpointUrl,
                firebaseIdToken = firebaseIdToken,
                appCheckToken = appCheckToken,
                requestBody = requestBody,
                activeConfig = activeConfig,
                totalTimeoutMs = totalTimeoutMs,
                providerSelection = providerSelection
            )

            // Retry once only if a cached Firebase ID token or App Check token was rejected (401/403)
            // and a forced refresh produces a different token.
            if (response.statusCode == 401) {
                val refreshedAuth = authTokenProvider.getIdToken(forceRefresh = true)
                val newToken = (refreshedAuth as? FirebaseIdTokenResult.Success)?.idToken
                val changed = !newToken.isNullOrBlank() && newToken != firebaseIdToken
                logWarn("stage=token_refresh_retry triggerStatus=401 tokenChanged=$changed")
                if (changed && newToken != null) {
                    firebaseIdToken = newToken
                    response = dispatchTranslatePost(
                        endpointUrl = endpointUrl,
                        firebaseIdToken = firebaseIdToken,
                        appCheckToken = appCheckToken,
                        requestBody = requestBody,
                        activeConfig = activeConfig,
                        totalTimeoutMs = totalTimeoutMs,
                        providerSelection = providerSelection
                    )
                }
            }
            if (response.statusCode == 403) {
                val refreshedAppCheck = appCheckTokenProvider.getAppCheckToken(forceRefresh = true)
                val newAppCheckToken = (refreshedAppCheck as? GatewayAppCheckTokenResult.Success)?.token
                val changed = !newAppCheckToken.isNullOrBlank() && newAppCheckToken != appCheckToken
                logWarn("stage=token_refresh_retry triggerStatus=403 tokenChanged=$changed")
                if (changed && newAppCheckToken != null) {
                    appCheckToken = newAppCheckToken
                    response = dispatchTranslatePost(
                        endpointUrl = endpointUrl,
                        firebaseIdToken = firebaseIdToken,
                        appCheckToken = appCheckToken,
                        requestBody = requestBody,
                        activeConfig = activeConfig,
                        totalTimeoutMs = totalTimeoutMs,
                        providerSelection = providerSelection
                    )
                }
            }

            val elapsedMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
            handleHttpResponse(
                response = response,
                expectedOriginalText = text,
                requestedProvider = providerSelection.preferredWorkerProvider,
                elapsedMs = elapsedMs
            )
        } catch (e: TimeoutCancellationException) {
            logWarn("stage=transport_error category=CLIENT_TIMEOUT exception=TimeoutCancellationException")
            GatewayTranslationOutcome.Failure(
                kind = GatewayFailureKind.TRANSIENT_FAILURE,
                userMessage = "AI translation gateway timed out waiting for a response. Please try again.",
                errorCategory = "CLIENT_TIMEOUT"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            logWarn("stage=transport_error category=SOCKET_TIMEOUT exception=SocketTimeoutException")
            GatewayTranslationOutcome.Failure(
                kind = GatewayFailureKind.TRANSIENT_FAILURE,
                userMessage = "AI translation gateway timed out waiting for a response. Please try again.",
                errorCategory = "SOCKET_TIMEOUT"
            )
        } catch (e: UnknownHostException) {
            logWarn("stage=transport_error category=DNS_FAILURE exception=UnknownHostException")
            GatewayTranslationOutcome.Failure(
                kind = GatewayFailureKind.TRANSIENT_FAILURE,
                userMessage = "Unable to reach the AI translation gateway. Check your internet connection.",
                errorCategory = "DNS_FAILURE"
            )
        } catch (e: IOException) {
            logWarn("stage=transport_error category=NETWORK_IO exception=${e.javaClass.simpleName}")
            GatewayTranslationOutcome.Failure(
                kind = GatewayFailureKind.TRANSIENT_FAILURE,
                userMessage = "Unable to reach the AI translation gateway. Check your internet connection.",
                errorCategory = "NETWORK_IO"
            )
        } catch (e: Exception) {
            logError("stage=transport_error category=UNEXPECTED_CLIENT_ERROR exception=${e.javaClass.simpleName}")
            GatewayTranslationOutcome.Failure(
                kind = GatewayFailureKind.CLIENT_ERROR,
                userMessage = "AI translation gateway request failed. Please try again.",
                errorCategory = "UNEXPECTED_CLIENT_ERROR"
            )
        }
    }


    suspend fun checkGrammar(
        sentence: String,
        language: GrammarLanguage,
        providerSelection: AiProviderSelection = AiProviderSelection.AUTOMATIC,
        baseUrlOverride: String? = null
    ): GatewayGrammarOutcome {
        if (!providerSelection.requiresCloudflareGateway && providerSelection != AiProviderSelection.AUTOMATIC) {
            return GatewayGrammarOutcome.Failure(
                GatewayFailureKind.CLIENT_ERROR,
                "Gemini requests run through Firebase AI Logic rather than Cloudflare AI Gateway.",
                errorCategory = "INVALID_PROVIDER_ROUTE"
            )
        }
        val activeConfig = effectiveConfig(baseUrlOverride)
        val validation = activeConfig.validationResult
        val endpointUrl = when (validation) {
            is GatewayUrlValidationResult.Valid -> "${validation.normalizedBaseUrl}/v1/grammar"
            is GatewayUrlValidationResult.Invalid -> return GatewayGrammarOutcome.Failure(
                GatewayFailureKind.NOT_CONFIGURED, validation.reason, errorCategory = "NOT_CONFIGURED"
            )
        }
        val authResult = authTokenProvider.getIdToken(forceRefresh = false)
        var idToken = when (authResult) {
            is FirebaseIdTokenResult.Success -> authResult.idToken
            is FirebaseIdTokenResult.NotSignedIn -> return GatewayGrammarOutcome.Failure(
                GatewayFailureKind.AUTH_MISSING, authResult.message, errorCategory = "AUTH_MISSING"
            )
            is FirebaseIdTokenResult.Failure -> return GatewayGrammarOutcome.Failure(
                GatewayFailureKind.AUTH_TOKEN_FAILED, authResult.message, errorCategory = "AUTH_TOKEN_FAILED"
            )
        }
        val appCheckResult = appCheckTokenProvider.getAppCheckToken(forceRefresh = false)
        var appCheckToken = when (appCheckResult) {
            is GatewayAppCheckTokenResult.Success -> appCheckResult.token
            is GatewayAppCheckTokenResult.Failure -> return GatewayGrammarOutcome.Failure(
                GatewayFailureKind.APP_CHECK_FAILED, appCheckResult.message, errorCategory = "APP_CHECK_FAILED"
            )
        }
        val requestBody = buildGrammarRequestJson(sentence, language, providerSelection)
        val timeoutMs = (activeConfig.connectTimeoutMs.toLong() + activeConfig.readTimeoutMs.toLong()).coerceAtLeast(5000L)
        val startedAt = System.currentTimeMillis()
        return try {
            suspend fun dispatch(token: String, appToken: String) = dispatchTranslatePost(
                endpointUrl = endpointUrl,
                firebaseIdToken = token,
                appCheckToken = appToken,
                requestBody = requestBody,
                activeConfig = activeConfig,
                totalTimeoutMs = timeoutMs,
                providerSelection = providerSelection,
                endpointPath = "/v1/grammar"
            )
            var response = dispatch(idToken, appCheckToken)
            if (response.statusCode == 401) {
                val refreshed = (authTokenProvider.getIdToken(forceRefresh = true) as? FirebaseIdTokenResult.Success)?.idToken
                if (!refreshed.isNullOrBlank() && refreshed != idToken) {
                    idToken = refreshed
                    response = dispatch(idToken, appCheckToken)
                }
            }
            if (response.statusCode == 403) {
                val refreshed = (appCheckTokenProvider.getAppCheckToken(forceRefresh = true) as? GatewayAppCheckTokenResult.Success)?.token
                if (!refreshed.isNullOrBlank() && refreshed != appCheckToken) {
                    appCheckToken = refreshed
                    response = dispatch(idToken, appCheckToken)
                }
            }
            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
            if (response.statusCode !in 200..299) {
                val failure = handleHttpResponse(response, sentence, providerSelection.preferredWorkerProvider, elapsed)
                when (failure) {
                    is GatewayTranslationOutcome.Failure -> GatewayGrammarOutcome.Failure(
                        kind = failure.kind, userMessage = failure.userMessage, isOffline = failure.isOffline,
                        httpStatus = failure.httpStatus, errorCategory = failure.errorCategory,
                        safeErrorCode = failure.safeErrorCode, providerName = failure.providerName
                    )
                    is GatewayTranslationOutcome.Success -> GatewayGrammarOutcome.Failure(
                        GatewayFailureKind.CLIENT_ERROR, "Unexpected response for grammar request.",
                        httpStatus = response.statusCode, errorCategory = "UNEXPECTED_RESPONSE"
                    )
                }
            } else {
                val root = runCatching { JSONObject(response.body) }.getOrNull()
                if (root == null) {
                    GatewayGrammarOutcome.Failure(
                        GatewayFailureKind.CLIENT_ERROR, "Grammar gateway returned invalid JSON.",
                        httpStatus = response.statusCode, errorCategory = "INVALID_JSON"
                    )
                } else {
                    val data = root.optJSONObject("data") ?: root.optJSONObject("result")
                    if (data == null) {
                        GatewayGrammarOutcome.Failure(
                            GatewayFailureKind.CLIENT_ERROR, "Grammar gateway returned an incomplete response.",
                            httpStatus = response.statusCode, errorCategory = "MISSING_DATA"
                        )
                    } else {
                        val model = listOf(root.optString("model_used", ""), root.optString("provider", ""))
                            .firstOrNull { it.isNotBlank() } ?: DEFAULT_MODEL_LABEL
                        GrammarRuleEngine.parseAiGrammarJson(data.toString(), language, sentence.trim()).fold(
                            onSuccess = { GatewayGrammarOutcome.Success(it, model) },
                            onFailure = {
                                logWarn("stage=grammar_response_parse status=failed category=SCHEMA_VALIDATION_FAILED exception=${it.javaClass.simpleName}")
                                GatewayGrammarOutcome.Failure(
                                    GatewayFailureKind.CLIENT_ERROR, "Grammar gateway returned an incomplete grammar response.",
                                    httpStatus = response.statusCode, errorCategory = "SCHEMA_VALIDATION_FAILED"
                                )
                            }
                        )
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            GatewayGrammarOutcome.Failure(GatewayFailureKind.TRANSIENT_FAILURE, "Grammar gateway timed out. Please try again.", errorCategory = "CLIENT_TIMEOUT")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logWarn("stage=grammar_transport status=failed exception=${e.javaClass.simpleName}")
            GatewayGrammarOutcome.Failure(GatewayFailureKind.TRANSIENT_FAILURE, "Unable to reach the grammar gateway. Check your connection and try again.", errorCategory = "NETWORK_OR_CLIENT_ERROR")
        }
    }

    internal fun buildGrammarRequestJson(
        sentence: String,
        language: GrammarLanguage,
        providerSelection: AiProviderSelection
    ): String = JSONObject().apply {
        put("text", sentence.trim())
        put("language", language.code)
        put("routing_mode", providerSelection.routingModePayload ?: "automatic")
        put("preferred_provider", providerSelection.preferredWorkerProvider ?: "auto")
        put("provider_chain", JSONArray(providerSelection.workerProviderChain))
        put("free_models_only", true)
    }.toString()

    private suspend fun dispatchTranslatePost(
        endpointUrl: String,
        firebaseIdToken: String,
        appCheckToken: String,
        requestBody: String,
        activeConfig: CloudflareGatewayConfig,
        totalTimeoutMs: Long,
        providerSelection: AiProviderSelection,
        endpointPath: String = "/v1/translate"
    ): GatewayHttpResponse {
        val headers = mapOf(
            "Authorization" to "Bearer $firebaseIdToken",
            "X-Firebase-AppCheck" to appCheckToken,
            "Content-Type" to "application/json"
        )
        val chainLabel = providerSelection.workerProviderChain.joinToString(",")
        logInfo(
            "stage=http_dispatch method=POST path=$endpointPath mode=${providerSelection.id} chain=$chainLabel timeoutMs=$totalTimeoutMs"
        )
        return withTimeout(totalTimeoutMs) {
            httpTransport.postJson(
                url = endpointUrl,
                headers = headers,
                bodyJson = requestBody,
                connectTimeoutMs = activeConfig.connectTimeoutMs,
                readTimeoutMs = activeConfig.readTimeoutMs
            )
        }
    }

    internal fun buildTranslateRequestJson(
        text: String,
        direction: LanguageDirection,
        register: TranslationRegister,
        contextHint: String,
        providerSelection: AiProviderSelection = AiProviderSelection.AUTOMATIC
    ): String {
        return JSONObject().apply {
            put("text", text.trim())
            put("direction", direction.name)
            put("source_language", direction.sourceLang)
            put("target_language", direction.targetLang)
            put("register", register.label)
            put("routing_mode", providerSelection.routingModePayload ?: "automatic")
            put("preferred_provider", providerSelection.preferredWorkerProvider ?: "auto")
            put("provider_chain", JSONArray(providerSelection.workerProviderChain))
            put("free_models_only", true)
            if (contextHint.isNotBlank()) {
                put("context_hint", contextHint.trim())
            }
        }.toString()
    }

    internal fun parseSafeErrorInfo(response: GatewayHttpResponse): SafeGatewayErrorInfo {
        val trimmed = response.body.trim()
        val obj = if (trimmed.startsWith("{")) runCatching { JSONObject(trimmed) }.getOrNull() else null
        val rawCode = listOf(
            obj?.optString("error", "") ?: "",
            obj?.optString("code", "") ?: ""
        ).firstOrNull { it.isNotBlank() }?.trim()?.uppercase()
        val safeCode = rawCode?.takeIf { SAFE_CODE_REGEX.matches(it) }

        val rawProvider = listOf(
            obj?.optString("provider", "") ?: "",
            obj?.optString("upstream_provider", "") ?: ""
        ).firstOrNull { it.isNotBlank() }?.trim()?.lowercase()
        val safeProvider = rawProvider?.takeIf { it in ALLOWED_PROVIDERS }

        val rawStage = listOf(
            obj?.optString("stage", "") ?: "",
            obj?.optString("step", "") ?: ""
        ).firstOrNull { it.isNotBlank() }?.trim()?.lowercase()
        val safeStage = rawStage?.takeIf { SAFE_STAGE_REGEX.matches(it) }

        val jsonRetryAfter = listOf("retry_after", "retry_after_seconds", "retryAfter")
            .asSequence()
            .mapNotNull { key ->
                obj?.optInt(key, -1)?.takeIf { it in 1..3600 }
            }
            .firstOrNull()
        val retryAfter = response.retryAfterSeconds ?: jsonRetryAfter

        val upstreamStatus = listOf("upstream_status", "upstreamStatus")
            .asSequence()
            .mapNotNull { key ->
                obj?.optInt(key, -1)?.takeIf { it in 100..599 }
            }
            .firstOrNull()

        return SafeGatewayErrorInfo(
            errorCode = safeCode,
            provider = safeProvider,
            stage = safeStage,
            retryAfterSeconds = retryAfter,
            upstreamStatus = upstreamStatus
        )
    }

    private fun handleHttpResponse(
        response: GatewayHttpResponse,
        expectedOriginalText: String,
        requestedProvider: String?,
        elapsedMs: Long
    ): GatewayTranslationOutcome {
        if (response.statusCode in 200..299) {
            return parseSuccessBody(response.body, expectedOriginalText, response.statusCode, elapsedMs)
        }

        val info = parseSafeErrorInfo(response)
        val effectiveProvider = info.provider ?: requestedProvider?.takeIf { it in ALLOWED_PROVIDERS && it != "auto" }
        val targetLabel = when (effectiveProvider) {
            "groq" -> "Groq"
            "openrouter" -> "OpenRouter"
            else -> "Cloudflare AI Gateway"
        }
        val detailParts = buildList {
            effectiveProvider?.let { add(it) }
            info.errorCode?.let { add(it) }
            info.upstreamStatus?.let { add("upstream $it") }
        }
        val detailSuffix = if (detailParts.isNotEmpty()) " • ${detailParts.joinToString(" / ")}" else ""
        val codeSuffix = info.errorCode?.let { " / $it" } ?: ""

        return when (response.statusCode) {
            401 -> {
                val category = info.errorCode ?: "AUTH_INVALID"
                logWarn(
                    "stage=http_response status=401 category=$category workerStage=${info.stage ?: "auth"} durationMs=$elapsedMs"
                )
                GatewayTranslationOutcome.Failure(
                    kind = GatewayFailureKind.AUTH_TOKEN_FAILED,
                    userMessage = DefaultFirebaseAuthTokenProvider.AUTH_SESSION_EXPIRED_MESSAGE,
                    httpStatus = 401,
                    errorCategory = category,
                    safeErrorCode = info.errorCode,
                    providerName = info.provider
                )
            }
            403 -> {
                val category = info.errorCode ?: "APP_CHECK_REJECTED"
                logWarn(
                    "stage=http_response status=403 category=$category workerStage=${info.stage ?: "app_check"} durationMs=$elapsedMs"
                )
                GatewayTranslationOutcome.Failure(
                    kind = GatewayFailureKind.APP_CHECK_FAILED,
                    userMessage = DefaultAppCheckTokenProvider.APP_CHECK_FAILURE_MESSAGE,
                    httpStatus = 403,
                    errorCategory = category,
                    safeErrorCode = info.errorCode,
                    providerName = info.provider
                )
            }
            400, 404, 422 -> {
                val category = info.errorCode ?: "CLIENT_ERROR"
                logWarn(
                    "stage=http_response status=${response.statusCode} category=$category workerStage=${info.stage ?: "validation"} durationMs=$elapsedMs"
                )
                GatewayTranslationOutcome.Failure(
                    kind = GatewayFailureKind.CLIENT_ERROR,
                    userMessage = "The translation request could not be processed (HTTP ${response.statusCode}$codeSuffix). Please review your input and try again.",
                    httpStatus = response.statusCode,
                    errorCategory = category,
                    safeErrorCode = info.errorCode,
                    providerName = effectiveProvider
                )
            }
            429 -> {
                val category = info.errorCode ?: "RATE_LIMITED"
                logWarn(
                    "stage=http_response status=429 category=$category provider=${effectiveProvider ?: "gateway"} retryAfter=${info.retryAfterSeconds ?: -1} upstreamStatus=${info.upstreamStatus ?: -1} durationMs=$elapsedMs"
                )
                val waitText = info.retryAfterSeconds?.let { " Please wait ${it}s and try again" }
                    ?: " Please try again shortly"
                GatewayTranslationOutcome.Failure(
                    kind = GatewayFailureKind.TRANSIENT_FAILURE,
                    userMessage = "$targetLabel rate limit reached (HTTP 429$codeSuffix).$waitText, or switch AI provider.",
                    httpStatus = 429,
                    errorCategory = category,
                    safeErrorCode = info.errorCode,
                    providerName = effectiveProvider
                )
            }
            502 -> {
                val category = info.errorCode ?: "UPSTREAM_BAD_GATEWAY"
                logWarn(
                    "stage=http_response status=502 category=$category provider=${effectiveProvider ?: "upstream"} workerStage=${info.stage ?: "upstream"} upstreamStatus=${info.upstreamStatus ?: -1} durationMs=$elapsedMs"
                )
                GatewayTranslationOutcome.Failure(
                    kind = GatewayFailureKind.TRANSIENT_FAILURE,
                    userMessage = "Upstream AI provider failed behind Cloudflare Gateway (HTTP 502$detailSuffix). Please try again or switch AI provider.",
                    httpStatus = 502,
                    errorCategory = category,
                    safeErrorCode = info.errorCode,
                    providerName = effectiveProvider
                )
            }
            503 -> {
                val category = info.errorCode ?: "SERVICE_UNAVAILABLE"
                logWarn(
                    "stage=http_response status=503 category=$category provider=${effectiveProvider ?: "gateway"} workerStage=${info.stage ?: "upstream"} upstreamStatus=${info.upstreamStatus ?: -1} durationMs=$elapsedMs"
                )
                val isConfigGap = info.errorCode?.let {
                    "NOT_CONFIGURED" in it || "UNCONFIGURED" in it || "MISSING" in it
                } == true
                val message = if (isConfigGap) {
                    "$targetLabel is not configured on the Cloudflare Worker (HTTP 503$detailSuffix). Check Worker provider keys or switch to Gemini."
                } else {
                    "$targetLabel service is temporarily unavailable (HTTP 503$detailSuffix). Please try again shortly or switch AI provider."
                }
                GatewayTranslationOutcome.Failure(
                    kind = GatewayFailureKind.TRANSIENT_FAILURE,
                    userMessage = message,
                    httpStatus = 503,
                    errorCategory = category,
                    safeErrorCode = info.errorCode,
                    providerName = effectiveProvider
                )
            }
            504 -> {
                val category = info.errorCode ?: "GATEWAY_TIMEOUT"
                logWarn(
                    "stage=http_response status=504 category=$category provider=${effectiveProvider ?: "upstream"} workerStage=${info.stage ?: "upstream"} durationMs=$elapsedMs"
                )
                GatewayTranslationOutcome.Failure(
                    kind = GatewayFailureKind.TRANSIENT_FAILURE,
                    userMessage = "Cloudflare AI Gateway timed out waiting for $targetLabel (HTTP 504$detailSuffix). Please try again or switch AI provider.",
                    httpStatus = 504,
                    errorCategory = category,
                    safeErrorCode = info.errorCode,
                    providerName = effectiveProvider
                )
            }
            in 500..599 -> {
                val category = info.errorCode ?: "SERVER_ERROR"
                logWarn(
                    "stage=http_response status=${response.statusCode} category=$category provider=${effectiveProvider ?: "gateway"} durationMs=$elapsedMs"
                )
                GatewayTranslationOutcome.Failure(
                    kind = GatewayFailureKind.TRANSIENT_FAILURE,
                    userMessage = "Cloudflare AI Gateway encountered a server error (HTTP ${response.statusCode}$detailSuffix). Please try again shortly or switch AI provider.",
                    httpStatus = response.statusCode,
                    errorCategory = category,
                    safeErrorCode = info.errorCode,
                    providerName = effectiveProvider
                )
            }
            else -> {
                val category = info.errorCode ?: "UNEXPECTED_HTTP_STATUS"
                logWarn(
                    "stage=http_response status=${response.statusCode} category=$category durationMs=$elapsedMs"
                )
                GatewayTranslationOutcome.Failure(
                    kind = GatewayFailureKind.CLIENT_ERROR,
                    userMessage = "AI translation gateway returned an unexpected response (HTTP ${response.statusCode}$codeSuffix).",
                    httpStatus = response.statusCode,
                    errorCategory = category,
                    safeErrorCode = info.errorCode,
                    providerName = effectiveProvider
                )
            }
        }
    }

    private fun parseSuccessBody(
        rawBody: String,
        expectedOriginalText: String,
        statusCode: Int,
        elapsedMs: Long
    ): GatewayTranslationOutcome {
        val trimmed = rawBody.trim()
        if (trimmed.isEmpty()) {
            logWarn("stage=response_parse status=failed category=EMPTY_BODY httpStatus=$statusCode durationMs=$elapsedMs")
            return GatewayTranslationOutcome.Failure(
                kind = GatewayFailureKind.CLIENT_ERROR,
                userMessage = "AI translation gateway returned an empty response.",
                httpStatus = statusCode,
                errorCategory = "EMPTY_BODY"
            )
        }

        val rootObj = runCatching { JSONObject(trimmed) }.getOrNull()
            ?: run {
                logWarn("stage=response_parse status=failed category=INVALID_JSON httpStatus=$statusCode durationMs=$elapsedMs")
                return GatewayTranslationOutcome.Failure(
                    kind = GatewayFailureKind.CLIENT_ERROR,
                    userMessage = "AI translation gateway returned an invalid response format.",
                    httpStatus = statusCode,
                    errorCategory = "INVALID_JSON"
                )
            }

        val payloadJson = when {
            rootObj.optJSONObject("data") != null -> rootObj.getJSONObject("data").toString()
            rootObj.optJSONObject("translation") != null -> rootObj.getJSONObject("translation").toString()
            rootObj.optJSONObject("result") != null -> rootObj.getJSONObject("result").toString()
            else -> trimmed
        }

        val modelLabel = listOf(
            rootObj.optString("model_used", ""),
            rootObj.optString("model", ""),
            rootObj.optString("provider", "")
        ).firstOrNull { it.isNotBlank() }?.trim() ?: DEFAULT_MODEL_LABEL

        return TranslationAccuracyEngine.parseAndValidate(payloadJson, expectedOriginalText).fold(
            onSuccess = { result ->
                logInfo("stage=response_parse status=ok httpStatus=$statusCode model=$modelLabel durationMs=$elapsedMs")
                GatewayTranslationOutcome.Success(result = result, modelUsed = modelLabel)
            },
            onFailure = { err ->
                logWarn(
                    "stage=response_parse status=failed category=SCHEMA_VALIDATION_FAILED exception=${err.javaClass.simpleName} httpStatus=$statusCode durationMs=$elapsedMs"
                )
                GatewayTranslationOutcome.Failure(
                    kind = GatewayFailureKind.CLIENT_ERROR,
                    userMessage = "AI translation gateway returned an incomplete translation response.",
                    httpStatus = statusCode,
                    errorCategory = "SCHEMA_VALIDATION_FAILED"
                )
            }
        )
    }
}
