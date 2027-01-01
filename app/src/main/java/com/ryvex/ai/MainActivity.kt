package com.ryvex.ai

import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ryvex.ai.ui.HologramScreen
import java.util.Locale

class MainActivity : ComponentActivity() {
    private lateinit var tts: TextToSpeech
    private var ready = false
    private var speaking by mutableStateOf(false)
    private var status by mutableStateOf("Starting voice...")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        tts = TextToSpeech(this) { result ->
            ready = result == TextToSpeech.SUCCESS
            status = if (ready) "Tap the core" else "Voice engine unavailable"
        }
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = update(true)
            override fun onDone(id: String?) = update(false)
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) = update(false)
        })

        setContent {
            HologramScreen(speaking, status, onCoreTap = ::greet)
        }
    }

    private fun update(value: Boolean) = runOnUiThread {
        speaking = value
        status = if (value) "Speaking..." else "Tap the core"
    }

    private fun greet(bangla: Boolean) {
        if (!ready) return
        val locale = if (bangla) Locale("bn", "BD") else Locale.US
        if (tts.setLanguage(locale) < TextToSpeech.LANG_AVAILABLE) {
            status = "Install this voice in phone Text-to-speech settings"
            return
        }
        val text = if (bangla) "আমি রাইভেক্স। আমি প্রস্তুত।"
        else "Ryvex online. Ready to assist."
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "greeting")
    }

    override fun onDestroy() {
        tts.shutdown()
        super.onDestroy()
    }
}
