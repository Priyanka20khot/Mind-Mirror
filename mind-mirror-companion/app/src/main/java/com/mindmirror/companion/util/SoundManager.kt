package com.mindmirror.companion.util

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import com.mindmirror.companion.data.EmgState
import java.util.Locale

/**
 * Manages Text-To-Speech output for auditory accessibility feedback.
 */
class SoundManager(context: Context) : TextToSpeech.OnInitListener {

    companion object {
        private const val TAG = "SoundManager"
    }

    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var isInitialized = false
    var isEnabled: Boolean = true

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale.US)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                Log.w(TAG, "US English language is not supported for TTS")
            } else {
                isInitialized = true
                Log.i(TAG, "TextToSpeech successfully initialized")
            }
        } else {
            Log.e(TAG, "TextToSpeech initialization failed with status $status")
        }
    }

    fun speakState(state: EmgState) {
        if (!isEnabled || !isInitialized) return
        
        // Optionally skip repeating IDLE spoken alerts continuously
        val textToSpeak = state.speechText
        tts?.speak(textToSpeak, TextToSpeech.QUEUE_FLUSH, null, "EMG_STATE_${state.name}")
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        isInitialized = false
    }
}
