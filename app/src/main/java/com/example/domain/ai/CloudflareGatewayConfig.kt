package com.example.domain.ai

import com.example.BuildConfig
import java.net.URI

enum class AiProviderType(val label: String) {
    FIREBASE_GEMINI_AI("Firebase AI Logic (Gemini)"),
    CLOUDFLARE_GATEWAY("Cloudflare AI Gateway")
}

/**
 * User-selectable AI routing mode for translation.
 *
 * - AUTOMATIC: Gemini Firebase AI Logic is Primary; Cloudflare AI Gateway is Fallback
 *   (Cloudflare Worker tries Groq first, then OpenRouter using FREE models/routes only).
 * - GEMINI: Manual Gemini Firebase AI Logic only (no Cloudflare fallback).
 * - GROQ: Manual Groq via Cloudflare AI Gateway Worker only (FREE route, requires HTTPS Worker URL + Google Sign-In + App Check).
 * - OPENROUTER: Manual OpenRouter via Cloudflare AI Gateway Worker only (FREE route, requires HTTPS Worker URL + Google Sign-In + App Check).
 */
enum class AiProviderSelection(
    val id: String,
    val label: String,
    val shortDescription: String,
    val routingModePayload: String?,
    val preferredWorkerProvider: String?,
    val workerProviderChain: List<String>
) {
    AUTOMATIC(
        id = "automatic",
        label = "Automatic",
        shortDescription = "Gemini primary • Cloudflare fallback (Groq → OpenRouter free)",
        routingModePayload = "automatic",
        preferredWorkerProvider = "auto",
        workerProviderChain = listOf("groq", "openrouter")
    ),
    GEMINI(
        id = "gemini",
        label = "Gemini",
        shortDescription = "Gemini Firebase AI Logic only",
        routingModePayload = null,
        preferredWorkerProvider = null,
        workerProviderChain = emptyList()
    ),
    GROQ(
        id = "groq",
        label = "Groq",
        shortDescription = "Groq free route via Cloudflare Worker",
        routingModePayload = "manual",
        preferredWorkerProvider = "groq",
        workerProviderChain = listOf("groq")
    ),
    OPENROUTER(
        id = "openrouter",
        label = "OpenRouter",
        shortDescription = "OpenRouter free route via Cloudflare Worker",
        routingModePayload = "manual",
        preferredWorkerProvider = "openrouter",
        workerProviderChain = listOf("openrouter")
    );

    val requiresCloudflareGateway: Boolean
        get() = this == GROQ || this == OPENROUTER
}

/**
 * Configuration for the LinguaMaster Cloudflare AI Gateway client.
 *
 * Defaults to [DEFAULT_BASE_URL] when [BuildConfig.CLOUDFLARE_AI_GATEWAY_BASE_URL] is blank,
 * while still allowing explicit empty/invalid values passed to [CloudflareGatewayConfig] to
 * surface clear validation errors during validation or testing.
 */
data class CloudflareGatewayConfig(
    val baseUrl: String = defaultBaseUrl(),
    val connectTimeoutMs: Int = 10_000,
    val readTimeoutMs: Int = 40_000
) {
    companion object {
        const val DEFAULT_BASE_URL: String =
            "https://linguamaster-ai-gateway.jenerebvelasco2019.workers.dev"

        fun defaultBaseUrl(): String =
            BuildConfig.CLOUDFLARE_AI_GATEWAY_BASE_URL.trim().ifBlank { DEFAULT_BASE_URL }
    }

    val validationResult: GatewayUrlValidationResult
        get() = CloudflareGatewayUrlValidator.validate(baseUrl)

    val validationErrorMessage: String?
        get() = (validationResult as? GatewayUrlValidationResult.Invalid)?.reason

    val normalizedBaseUrl: String?
        get() = CloudflareGatewayUrlValidator.normalizeBaseUrl(baseUrl)

    val translateEndpointUrl: String?
        get() = CloudflareGatewayUrlValidator.resolveTranslateEndpointUrl(baseUrl)

    val grammarEndpointUrl: String?
        get() = normalizedBaseUrl?.let { "$it/v1/grammar" }

    val healthEndpointUrl: String?
        get() = CloudflareGatewayUrlValidator.resolveHealthEndpointUrl(baseUrl)

    val isGatewayEnabled: Boolean
        get() = translateEndpointUrl != null
}

sealed interface GatewayUrlValidationResult {
    data class Valid(
        val normalizedBaseUrl: String,
        val translateEndpointUrl: String,
        val healthEndpointUrl: String
    ) : GatewayUrlValidationResult

    data class Invalid(val reason: String) : GatewayUrlValidationResult
}

object CloudflareGatewayUrlValidator {
    private const val TRANSLATE_PATH = "/v1/translate"
    private const val HEALTH_PATH = "/v1/health"

    private val PLACEHOLDER_MARKERS = listOf(
        "your-worker",
        "your-subdomain",
        "placeholder",
        "replace-me",
        "replace_me",
        "changeme",
        "example.com",
        "<",
        ">"
    )

    fun validate(rawBaseUrl: String): GatewayUrlValidationResult {
        val trimmed = rawBaseUrl.trim()
        if (trimmed.isEmpty()) {
            return GatewayUrlValidationResult.Invalid(
                "Cloudflare AI Gateway URL is missing."
            )
        }

        val lower = trimmed.lowercase()
        if (PLACEHOLDER_MARKERS.any { it in lower }) {
            return GatewayUrlValidationResult.Invalid(
                "Cloudflare AI Gateway URL uses an unconfigured placeholder value."
            )
        }

        val uri = runCatching { URI(trimmed) }.getOrNull()
            ?: return GatewayUrlValidationResult.Invalid(
                "Cloudflare AI Gateway URL is malformed. Use an HTTPS Worker base URL."
            )
        if (!"https".equals(uri.scheme, ignoreCase = true)) {
            return GatewayUrlValidationResult.Invalid(
                "Cloudflare AI Gateway URL must use HTTPS."
            )
        }
        val host = uri.host?.trim().orEmpty()
        if (host.isEmpty()) {
            return GatewayUrlValidationResult.Invalid(
                "Cloudflare AI Gateway URL must include a valid host name."
            )
        }
        if (uri.userInfo != null) {
            return GatewayUrlValidationResult.Invalid(
                "Cloudflare AI Gateway URL must not contain embedded user credentials."
            )
        }
        if (uri.query != null || uri.fragment != null) {
            return GatewayUrlValidationResult.Invalid(
                "Cloudflare AI Gateway URL must be a clean base URL without query parameters or fragments."
            )
        }

        val rawPath = uri.rawPath.orEmpty().trimEnd('/')
        val normalizedBasePath = when {
            rawPath.endsWith(TRANSLATE_PATH, ignoreCase = true) ->
                rawPath.dropLast(TRANSLATE_PATH.length).trimEnd('/')
            rawPath.endsWith(HEALTH_PATH, ignoreCase = true) ->
                rawPath.dropLast(HEALTH_PATH.length).trimEnd('/')
            else -> rawPath
        }

        val portSegment = if (uri.port != -1 && uri.port != 443) ":${uri.port}" else ""
        val normalizedBase = "https://$host$portSegment$normalizedBasePath"
        return GatewayUrlValidationResult.Valid(
            normalizedBaseUrl = normalizedBase,
            translateEndpointUrl = "$normalizedBase$TRANSLATE_PATH",
            healthEndpointUrl = "$normalizedBase$HEALTH_PATH"
        )
    }

    /**
     * Validates that [rawBaseUrl] is a configured, non-placeholder HTTPS URL, strips any
     * trailing slashes or endpoint suffixes, and returns the normalized base URL or `null`.
     */
    fun normalizeBaseUrl(rawBaseUrl: String): String? =
        (validate(rawBaseUrl) as? GatewayUrlValidationResult.Valid)?.normalizedBaseUrl

    /**
     * Returns the normalized `POST /v1/translate` endpoint URL, or `null` if unconfigured or invalid.
     */
    fun resolveTranslateEndpointUrl(rawBaseUrl: String): String? =
        (validate(rawBaseUrl) as? GatewayUrlValidationResult.Valid)?.translateEndpointUrl

    /**
     * Returns the normalized `GET /v1/health` endpoint URL, or `null` if unconfigured or invalid.
     */
    fun resolveHealthEndpointUrl(rawBaseUrl: String): String? =
        (validate(rawBaseUrl) as? GatewayUrlValidationResult.Valid)?.healthEndpointUrl
}
