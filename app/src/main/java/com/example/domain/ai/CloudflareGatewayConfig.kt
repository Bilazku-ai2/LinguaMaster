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
 * Where to insert the deployed Cloudflare Worker URL later:
 * Set `CLOUDFLARE_AI_GATEWAY_BASE_URL=https://<your-worker>.<your-subdomain>.workers.dev`
 * in the project `.env` file (or the AI Studio Secrets panel / CI environment), using `.env.example`
 * as the template. Leave blank until a Worker is deployed; gateway requests stay disabled until
 * a valid HTTPS Worker base URL is configured.
 */
data class CloudflareGatewayConfig(
    val baseUrl: String = BuildConfig.CLOUDFLARE_AI_GATEWAY_BASE_URL,
    val connectTimeoutMs: Int = 10_000,
    val readTimeoutMs: Int = 25_000
) {
    val normalizedBaseUrl: String?
        get() = CloudflareGatewayUrlValidator.normalizeBaseUrl(baseUrl)

    val translateEndpointUrl: String?
        get() = CloudflareGatewayUrlValidator.resolveTranslateEndpointUrl(baseUrl)

    val healthEndpointUrl: String?
        get() = CloudflareGatewayUrlValidator.resolveHealthEndpointUrl(baseUrl)

    val isGatewayEnabled: Boolean
        get() = translateEndpointUrl != null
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

    /**
     * Validates that [rawBaseUrl] is a configured, non-placeholder HTTPS URL, strips any
     * trailing slashes or endpoint suffixes, and returns the normalized base URL or `null`.
     */
    fun normalizeBaseUrl(rawBaseUrl: String): String? {
        val trimmed = rawBaseUrl.trim()
        if (trimmed.isEmpty()) return null

        val lower = trimmed.lowercase()
        if (PLACEHOLDER_MARKERS.any { it in lower }) {
            return null
        }

        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        if (!"https".equals(uri.scheme, ignoreCase = true)) {
            return null
        }
        val host = uri.host?.trim().orEmpty()
        if (host.isEmpty()) return null
        if (uri.userInfo != null) return null
        if (uri.query != null || uri.fragment != null) return null

        val rawPath = uri.rawPath.orEmpty().trimEnd('/')
        val normalizedBasePath = when {
            rawPath.endsWith(TRANSLATE_PATH, ignoreCase = true) ->
                rawPath.dropLast(TRANSLATE_PATH.length).trimEnd('/')
            rawPath.endsWith(HEALTH_PATH, ignoreCase = true) ->
                rawPath.dropLast(HEALTH_PATH.length).trimEnd('/')
            else -> rawPath
        }

        val portSegment = if (uri.port != -1 && uri.port != 443) ":${uri.port}" else ""
        return "https://$host$portSegment$normalizedBasePath"
    }

    /**
     * Returns the normalized `POST /v1/translate` endpoint URL, or `null` if unconfigured or invalid.
     */
    fun resolveTranslateEndpointUrl(rawBaseUrl: String): String? =
        normalizeBaseUrl(rawBaseUrl)?.let { "$it$TRANSLATE_PATH" }

    /**
     * Returns the normalized `GET /v1/health` endpoint URL, or `null` if unconfigured or invalid.
     */
    fun resolveHealthEndpointUrl(rawBaseUrl: String): String? =
        normalizeBaseUrl(rawBaseUrl)?.let { "$it$HEALTH_PATH" }
}
