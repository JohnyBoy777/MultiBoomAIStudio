package com.multiboom.studio.media

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class SpeechManager(context: Context) : TextToSpeech.OnInitListener {
    private val tts = TextToSpeech(context.applicationContext, this)
    private var ready = false
    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
        if (ready) tts.language = Locale("ru", "RU")
    }
    fun speak(text: String, english: Boolean = false): Boolean {
        if (!ready || text.isBlank()) return false
        tts.language=if(english) Locale.US else Locale("ru", "RU")
        tts.setSpeechRate(.92f)
        return tts.speak(text,TextToSpeech.QUEUE_FLUSH,null,"multiboom-voice") == TextToSpeech.SUCCESS
    }
    fun stop() { tts.stop() }
    fun release() { tts.shutdown() }
}
