package com.example.util

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class PronunciationHelper(context: Context) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var isReady = false
    private var isInitializing = false
    private var pendingSpeech: Pair<String, String>? = null

    fun speak(text: String, languageName: String) {
        if (text.isBlank()) return

        if (tts == null && !isInitializing) {
            isInitializing = true
            pendingSpeech = text to languageName
            try {
                tts = TextToSpeech(appContext) { status ->
                    isInitializing = false
                    isReady = status == TextToSpeech.SUCCESS
                    val pending = pendingSpeech
                    pendingSpeech = null
                    if (isReady && pending != null) {
                        performSpeak(pending.first, pending.second)
                    }
                }
            } catch (_: Throwable) {
                isInitializing = false
                isReady = false
                pendingSpeech = null
            }
            return
        }

        if (!isReady) {
            pendingSpeech = text to languageName
            return
        }

        performSpeak(text, languageName)
    }

    private fun performSpeak(text: String, languageName: String) {
        val engine = tts ?: return
        val locale = when (languageName) {
            "Englisch" -> Locale.US
            "Spanisch" -> Locale("es", "ES")
            "Französisch" -> Locale.FRENCH
            "Japanisch" -> Locale.JAPANESE
            "Deutsch" -> Locale.GERMAN
            else -> Locale.US
        }
        try {
            engine.language = locale
            // Strip parenthetical reading hints for cleaner Japanese/phonetic speech
            val cleaned = text.substringBefore("(").trim().ifEmpty { text }
            engine.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, "vocab_${System.currentTimeMillis()}")
        } catch (_: Throwable) {
            // Ignore TTS engine failures on devices without speech synthesis voices
        }
    }

    fun shutdown() {
        pendingSpeech = null
        isInitializing = false
        isReady = false
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Throwable) {
            // Ignore shutdown errors if engine wasn't bound
        }
        tts = null
    }
}
