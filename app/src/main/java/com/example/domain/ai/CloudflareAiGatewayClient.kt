package com.example.domain.ai

import android.content.Context
import android.util.Log
import com.example.data.preferences.LanguageDirection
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
    val body: String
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

            val payloadBytes = bodyJson.toByteArray(Charsets.UTF_8)
            connection.setFixedLengthStreamingMode(payloadBytes.size)
            connection.outputStream.use { out ->
                out.write(payloadBytes)
                out.flush()
            }

            val statusCode = connection.responseCode
            // Only read response body on 2xx success; avoid surfacing raw server error details on failure.
            val body = if (statusCode in 200..299) {
                readBoundedBody(connection)
            } else {
                runCatching { connection.errorStream?.close() }
                ""
            }
            GatewayHttpResponse(statusCode = statusCode, body = body)
        } finally {
            cancelHandle?.dispose()
            runCatching { connection.disconnect() }
        }
    }

    private fun readBoundedBody(connection: HttpsURLConnection): String {
        val stream = connection.inputStream ?: return ""
        return stream.use { input ->
            val buffer = ByteArray(4096)
            val out = java.io.ByteArrayOutputStream()
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > MAX_RESPONSE_BYTES) {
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

sealed interface GatewayTranslationOutcome {
    data class Success(
        val result: StructuredTranslationResult,
        val modelUsed: String
    ) : GatewayTranslationOutcome

    data class Failure(
        val kind: GatewayFailureKind,
        val userMessage: String,
        val isOffline: Boolean = false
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
 * - Never logs request headers, tokens, or raw server error bodies.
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
    }

    fun isEnabled(): Boolean = config.isGatewayEnabled

    suspend fun translate(
        text: String,
        direction: LanguageDirection,
        register: TranslationRegister,
        contextHint: String = "",
        providerSelection: AiProviderSelection = AiProviderSelection.AUTOMATIC
    ): GatewayTranslationOutcome {
        if (providerSelection == AiProviderSelection.GEMINI) {
            return GatewayTranslationOutcome.Failure(
                kind = GatewayFailureKind.CLIENT_ERROR,
                userMessage = "Gemini requests run through Firebase AI Logic rather than Cloudflare AI Gateway."
            )
        }

        val endpointUrl = config.translateEndpointUrl
            ?: return GatewayTranslationOutcome.Failure(
                kind = GatewayFailureKind.NOT_CONFIGURED,
                userMessage = "Cloudflare AI Gateway is not configured with a valid HTTPS Worker URL."
            )

        val authResult = authTokenProvider.getIdToken(forceRefresh = false)
        val firebaseIdToken = when (authResult) {
            is FirebaseIdTokenResult.Success -> authResult.idToken
            is FirebaseIdTokenResult.NotSignedIn -> {
                return GatewayTranslationOutcome.Failure(
                    kind = GatewayFailureKind.AUTH_MISSING,
                    userMessage = authResult.message
                )
            }
            is FirebaseIdTokenResult.Failure -> {
                return GatewayTranslationOutcome.Failure(
                    kind = GatewayFailureKind.AUTH_TOKEN_FAILED,
                    userMessage = authResult.message
                )
            }
        }

        val appCheckResult = appCheckTokenProvider.getAppCheckToken(forceRefresh = false)
        val appCheckToken = when (appCheckResult) {
            is GatewayAppCheckTokenResult.Success -> appCheckResult.token
            is GatewayAppCheckTokenResult.Failure -> {
                return GatewayTranslationOutcome.Failure(
                    kind = GatewayFailureKind.APP_CHECK_FAILED,
                    userMessage = appCheckResult.message
                )
            }
        }

        val headers = mapOf(
            "Authorization" to "Bearer $firebaseIdToken",
            "X-Firebase-AppCheck" to appCheckToken,
            "Content-Type" to "application/json"
        )
        val requestBody = buildTranslateRequestJson(
            text = text,
            direction = direction,
            register = register,
            contextHint = contextHint,
            providerSelection = providerSelection
        )

        val totalTimeoutMs = (config.connectTimeoutMs.toLong() + config.readTimeoutMs.toLong())
            .coerceAtLeast(5_000L)

        return try {
            val response = withTimeout(totalTimeoutMs) {
                httpTransport.postJson(
                    url = endpointUrl,
                    headers = headers,
                    bodyJson = requestBody,
                    connectTimeoutMs = config.connectTimeoutMs,
                    readTimeoutMs = config.readTimeoutMs
                )
            }
            handleHttpResponse(response, expectedOriginalText = text)
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "Cloudflare Gateway translation request timed out.")
            GatewayTranslationOutcome.Failure(
                kind = GatewayFailureKind.TRANSIENT_FAILURE,
                userMessage = "AI translation gateway timed out. Please try again."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            Log.w(TAG, "Cloudflare Gateway socket timed out.")
            GatewayTranslationOutcome.Failure(
                kind = GatewayFailureKind.TRANSIENT_FAILURE,
                userMessage = "AI translation gateway timed out. Please try again."
            )
        } catch (e: UnknownHostException) {
            Log.w(TAG, "Cloudflare Gateway host could not be resolved.")
            GatewayTranslationOutcome.Failure(
                kind = GatewayFailureKind.TRANSIENT_FAILURE,
                userMessage = "Unable to reach the AI translation gateway. Check your internet connection."
            )
        } catch (e: IOException) {
            Log.w(TAG, "Cloudflare Gateway transport I/O error (${e.javaClass.simpleName}).")
            GatewayTranslationOutcome.Failure(
                kind = GatewayFailureKind.TRANSIENT_FAILURE,
                userMessage = "Unable to reach the AI translation gateway. Check your internet connection."
            )
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected Cloudflare Gateway error (${e.javaClass.simpleName}).")
            GatewayTranslationOutcome.Failure(
                kind = GatewayFailureKind.CLIENT_ERROR,
                userMessage = "AI translation gateway request failed. Please try again."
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

    private fun handleHttpResponse(
        response: GatewayHttpResponse,
        expectedOriginalText: String
    ): GatewayTranslationOutcome {
        return when (response.statusCode) {
            in 200..299 -> parseSuccessBody(response.body, expectedOriginalText)
            401 -> {
                Log.w(TAG, "Cloudflare Gateway returned HTTP 401.")
                GatewayTranslationOutcome.Failure(
                    kind = GatewayFailureKind.AUTH_TOKEN_FAILED,
                    userMessage = DefaultFirebaseAuthTokenProvider.AUTH_SESSION_EXPIRED_MESSAGE
                )
            }
            403 -> {
                Log.w(TAG, "Cloudflare Gateway returned HTTP 403.")
                GatewayTranslationOutcome.Failure(
                    kind = GatewayFailureKind.APP_CHECK_FAILED,
                    userMessage = DefaultAppCheckTokenProvider.APP_CHECK_FAILURE_MESSAGE
                )
            }
            400, 404, 422 -> {
                Log.w(TAG, "Cloudflare Gateway returned HTTP ${response.statusCode}.")
                GatewayTranslationOutcome.Failure(
                    kind = GatewayFailureKind.CLIENT_ERROR,
                    userMessage = "The translation request could not be processed. Please review your input and try again."
                )
            }
            429, 502, 503, 504 -> {
                Log.w(TAG, "Cloudflare Gateway returned transient HTTP ${response.statusCode}.")
                GatewayTranslationOutcome.Failure(
                    kind = GatewayFailureKind.TRANSIENT_FAILURE,
                    userMessage = "AI translation gateway is temporarily busy. Please try again shortly."
                )
            }
            in 500..599 -> {
                Log.w(TAG, "Cloudflare Gateway returned server HTTP ${response.statusCode}.")
                GatewayTranslationOutcome.Failure(
                    kind = GatewayFailureKind.TRANSIENT_FAILURE,
                    userMessage = "AI translation gateway is temporarily unavailable. Please try again shortly."
                )
            }
            else -> {
                Log.w(TAG, "Cloudflare Gateway returned HTTP ${response.statusCode}.")
                GatewayTranslationOutcome.Failure(
                    kind = GatewayFailureKind.CLIENT_ERROR,
                    userMessage = "AI translation gateway returned an unexpected response."
                )
            }
        }
    }

    private fun parseSuccessBody(
        rawBody: String,
        expectedOriginalText: String
    ): GatewayTranslationOutcome {
        val trimmed = rawBody.trim()
        if (trimmed.isEmpty()) {
            return GatewayTranslationOutcome.Failure(
                kind = GatewayFailureKind.CLIENT_ERROR,
                userMessage = "AI translation gateway returned an empty response."
            )
        }

        val rootObj = runCatching { JSONObject(trimmed) }.getOrNull()
            ?: return GatewayTranslationOutcome.Failure(
                kind = GatewayFailureKind.CLIENT_ERROR,
                userMessage = "AI translation gateway returned an invalid response format."
            )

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
                GatewayTranslationOutcome.Success(result = result, modelUsed = modelLabel)
            },
            onFailure = {
                Log.w(TAG, "Cloudflare Gateway translation payload failed schema validation.")
                GatewayTranslationOutcome.Failure(
                    kind = GatewayFailureKind.CLIENT_ERROR,
                    userMessage = "AI translation gateway returned an incomplete translation response."
                )
            }
        )
    }
}
