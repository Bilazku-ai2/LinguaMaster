package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.ai.AiProviderSelection
import com.example.domain.ai.CloudflareGatewayConfig
import com.example.domain.ai.CloudflareGatewayUrlValidator
import com.example.domain.ai.GatewayUrlValidationResult
import com.example.ui.theme.FontSizeOption
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.linguaDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "linguamaster_settings"
)

enum class LanguageDirection(val code: String, val label: String, val sourceLang: String, val targetLang: String) {
    EN_TO_TL("EN_TL", "English → Tagalog", "en", "tl"),
    TL_TO_EN("TL_EN", "Tagalog → English", "tl", "en");

    fun flipped(): LanguageDirection = if (this == EN_TO_TL) TL_TO_EN else EN_TO_TL
}

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val fontSizeOption: FontSizeOption = FontSizeOption.STANDARD,
    val defaultDirection: LanguageDirection = LanguageDirection.EN_TO_TL,
    val ttsSpeechRate: Float = 1.0f,
    val lastCloudSyncAt: Long = 0L,
    val aiProvider: AiProviderSelection = AiProviderSelection.AUTOMATIC,
    val cloudflareGatewayBaseUrl: String = CloudflareGatewayConfig.defaultBaseUrl()
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FONT_SIZE = stringPreferencesKey("font_size")
        val DEFAULT_DIRECTION = stringPreferencesKey("default_direction")
        val TTS_SPEECH_RATE = floatPreferencesKey("tts_speech_rate")
        val LAST_CLOUD_SYNC = longPreferencesKey("last_cloud_sync")
        val AI_PROVIDER = stringPreferencesKey("ai_provider")
        val CLOUDFLARE_GATEWAY_BASE_URL = stringPreferencesKey("cloudflare_gateway_base_url")
    }

    val settingsFlow: Flow<UserSettings> = context.linguaDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let { raw ->
            ThemeMode.entries.firstOrNull { it.name == raw }
        } ?: ThemeMode.SYSTEM

        val fontSize = prefs[Keys.FONT_SIZE]?.let { raw ->
            FontSizeOption.entries.firstOrNull { it.name == raw }
        } ?: FontSizeOption.STANDARD

        val direction = prefs[Keys.DEFAULT_DIRECTION]?.let { raw ->
            LanguageDirection.entries.firstOrNull { it.name == raw }
        } ?: LanguageDirection.EN_TO_TL

        val rate = (prefs[Keys.TTS_SPEECH_RATE] ?: 1.0f).coerceIn(0.6f, 1.5f)
        val syncAt = prefs[Keys.LAST_CLOUD_SYNC] ?: 0L
        val aiProvider = prefs[Keys.AI_PROVIDER]?.let { raw ->
            AiProviderSelection.entries.firstOrNull { it.name == raw || it.id == raw }
        } ?: AiProviderSelection.AUTOMATIC

        val storedGatewayUrl = prefs[Keys.CLOUDFLARE_GATEWAY_BASE_URL]?.trim()
        val resolvedGatewayUrl = storedGatewayUrl
            ?.takeIf { it.isNotEmpty() }
            ?: CloudflareGatewayConfig.defaultBaseUrl()

        UserSettings(
            themeMode = theme,
            fontSizeOption = fontSize,
            defaultDirection = direction,
            ttsSpeechRate = rate,
            lastCloudSyncAt = syncAt,
            aiProvider = aiProvider,
            cloudflareGatewayBaseUrl = resolvedGatewayUrl
        )
    }

    suspend fun ensureDefaultGatewayBaseUrl() {
        val fallbackUrl = CloudflareGatewayUrlValidator.normalizeBaseUrl(CloudflareGatewayConfig.defaultBaseUrl())
            ?: CloudflareGatewayConfig.DEFAULT_BASE_URL
        context.linguaDataStore.edit { prefs ->
            val current = prefs[Keys.CLOUDFLARE_GATEWAY_BASE_URL]?.trim().orEmpty()
            if (current.isEmpty() || CloudflareGatewayUrlValidator.normalizeBaseUrl(current) == null) {
                prefs[Keys.CLOUDFLARE_GATEWAY_BASE_URL] = fallbackUrl
            }
        }
    }

    suspend fun setCloudflareGatewayBaseUrl(rawUrl: String): GatewayUrlValidationResult {
        val result = CloudflareGatewayUrlValidator.validate(rawUrl)
        if (result is GatewayUrlValidationResult.Valid) {
            context.linguaDataStore.edit { prefs ->
                prefs[Keys.CLOUDFLARE_GATEWAY_BASE_URL] = result.normalizedBaseUrl
            }
        }
        return result
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.linguaDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setFontSizeOption(option: FontSizeOption) {
        context.linguaDataStore.edit { it[Keys.FONT_SIZE] = option.name }
    }

    suspend fun setDefaultDirection(direction: LanguageDirection) {
        context.linguaDataStore.edit { it[Keys.DEFAULT_DIRECTION] = direction.name }
    }

    suspend fun setTtsSpeechRate(rate: Float) {
        context.linguaDataStore.edit { it[Keys.TTS_SPEECH_RATE] = rate.coerceIn(0.6f, 1.5f) }
    }

    suspend fun setLastCloudSyncAt(timestampMs: Long) {
        context.linguaDataStore.edit { it[Keys.LAST_CLOUD_SYNC] = timestampMs }
    }

    suspend fun setAiProvider(provider: AiProviderSelection) {
        context.linguaDataStore.edit { it[Keys.AI_PROVIDER] = provider.name }
    }
}
