package com.example.domain.pronunciation

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

data class PronunciationState(
    val isReady: Boolean = false,
    val isSpeaking: Boolean = false,
    val activeText: String = "",
    val lastSpokenText: String = "",
    val lastLanguageCode: String = "en",
    val englishVoiceAvailable: Boolean = false,
    val filipinoVoiceAvailable: Boolean = false,
    val englishVoiceOfflineReady: Boolean = false,
    val filipinoVoiceOfflineReady: Boolean = false,
    val speechRate: Float = 1.0f,
    val statusMessage: String? = null
)

class PronunciationManager(context: Context) {

    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(PronunciationState())
    val state: StateFlow<PronunciationState> = _state.asStateFlow()

    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts
                val enStatus = engine?.isLanguageAvailable(Locale.US) ?: TextToSpeech.LANG_NOT_SUPPORTED
                val filLocale = Locale.forLanguageTag("fil-PH")
                val tlLocale = Locale.forLanguageTag("tl-PH")
                val filAvail = (engine?.isLanguageAvailable(filLocale) ?: TextToSpeech.LANG_NOT_SUPPORTED) >= TextToSpeech.LANG_AVAILABLE
                val tlAvail = (engine?.isLanguageAvailable(tlLocale) ?: TextToSpeech.LANG_NOT_SUPPORTED) >= TextToSpeech.LANG_AVAILABLE

                val installedVoices = runCatching { engine?.voices.orEmpty() }.getOrDefault(emptySet())
                val enOffline = (enStatus >= TextToSpeech.LANG_AVAILABLE) && (
                    installedVoices.isEmpty() || installedVoices.any {
                        it.locale.language.equals("en", ignoreCase = true) && !it.isNetworkConnectionRequired
                    }
                    )
                val filOffline = (filAvail || tlAvail) && (
                    installedVoices.isEmpty() || installedVoices.any {
                        val lang = it.locale.language.lowercase()
                        (lang == "fil" || lang == "tl") && !it.isNetworkConnectionRequired
                    }
                    )

                engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _state.value = _state.value.copy(isSpeaking = true)
                    }

                    override fun onDone(utteranceId: String?) {
                        _state.value = _state.value.copy(isSpeaking = false, activeText = "")
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _state.value = _state.value.copy(
                            isSpeaking = false,
                            activeText = "",
                            statusMessage = "Speech playback encountered an error on this device."
                        )
                    }
                })

                _state.value = _state.value.copy(
                    isReady = true,
                    englishVoiceAvailable = enStatus >= TextToSpeech.LANG_AVAILABLE,
                    filipinoVoiceAvailable = filAvail || tlAvail,
                    englishVoiceOfflineReady = enOffline,
                    filipinoVoiceOfflineReady = filOffline,
                    statusMessage = if (!(filAvail || tlAvail)) {
                        "Filipino/Tagalog TTS voice pack is not installed on this device; English pronunciation is ready."
                    } else null
                )
            } else {
                _state.value = _state.value.copy(
                    isReady = false,
                    statusMessage = "Text-to-Speech engine is unavailable on this device."
                )
            }
        }
    }

    fun setSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.6f, 1.5f)
        tts?.setSpeechRate(clamped)
        _state.value = _state.value.copy(speechRate = clamped)
    }

    fun speak(text: String, languageCode: String) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return
        val engine = tts
        if (engine == null || !_state.value.isReady) {
            _state.value = _state.value.copy(
                statusMessage = "Text-to-Speech is not ready on this device."
            )
            return
        }

        val normLang = languageCode.trim().lowercase()
        val isFilipino = normLang in listOf("tl", "fil", "fil-ph", "tl-ph") ||
            normLang.startsWith("fil-") ||
            normLang.startsWith("tl-") ||
            "filipino" in normLang ||
            "tagalog" in normLang
        if (isFilipino && !_state.value.filipinoVoiceAvailable) {
            _state.value = _state.value.copy(
                isSpeaking = false,
                statusMessage = "Filipino/Tagalog voice engine is unavailable on this device. Install Filipino speech data in Android System Settings."
            )
            return
        }
        if (!isFilipino && !_state.value.englishVoiceAvailable) {
            _state.value = _state.value.copy(
                isSpeaking = false,
                statusMessage = "English voice engine is unavailable on this device."
            )
            return
        }

        val locale = if (isFilipino) {
            val fil = Locale.forLanguageTag("fil-PH")
            if (engine.isLanguageAvailable(fil) >= TextToSpeech.LANG_AVAILABLE) fil
            else Locale.forLanguageTag("tl-PH")
        } else {
            Locale.US
        }

        engine.language = locale
        engine.setSpeechRate(_state.value.speechRate)
        val utteranceId = UUID.randomUUID().toString()
        _state.value = _state.value.copy(
            isSpeaking = true,
            activeText = cleaned,
            lastSpokenText = cleaned,
            lastLanguageCode = if (isFilipino) "tl" else "en",
            statusMessage = null
        )
        engine.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun repeatLast() {
        val last = _state.value.lastSpokenText
        if (last.isNotBlank()) {
            speak(last, _state.value.lastLanguageCode)
        }
    }

    fun stop() {
        tts?.stop()
        _state.value = _state.value.copy(isSpeaking = false, activeText = "")
    }

    fun clearStatusMessage() {
        _state.value = _state.value.copy(statusMessage = null)
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
