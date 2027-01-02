package com.ryvex.ai

import android.app.Activity
import android.media.MediaPlayer
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.concurrent.thread

class Voice(
    private val activity: Activity,
    private val speaking: (Boolean) -> Unit,
    private val fallback: (String) -> Unit
) {
    private var player: MediaPlayer? = null
    private var ticket = 0

    fun stop() {
        ticket++
        player?.release()
        player = null
        speaking(false)
    }

    fun speak(text: String) {
        stop()
        val key = key()
        if (key == null || text == "ভাবছি" || text == "Thinking") {
            fallback(text)
            return
        }
        val mine = ticket
        thread {
            val file = try { download(key, text) } catch (e: Exception) { null }
            activity.runOnUiThread {
                if (mine == ticket && !activity.isDestroyed) {
                    if (file == null) fallback(text) else play(file)
                }
            }
        }
    }

    private fun play(file: File) {
        try {
            player = MediaPlayer().apply {
                setDataSource(file.path)
                setOnCompletionListener { speaking(false) }
                prepare()
                start()
            }
            speaking(true)
        } catch (e: Exception) {
            speaking(false)
        }
    }

    private fun download(key: String, text: String): File {
        val part = JSONObject().put("text", text)
            .put("speech_metadata",
                JSONObject().put("style", "sweet, warm and friendly"))
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject()
                .put("role", "user")
                .put("parts", JSONArray().put(part))))
            .put("generationConfig", JSONObject()
                .put("responseModalities", JSONArray().put("AUDIO"))
                .put("speechConfig", JSONObject()
                    .put("voiceConfig", JSONObject().put("voice", "Sulafat"))))
        val c = URL("https://generativelanguage.googleapis.com/v1beta/models/" +
            "gemini-3.8-flash-lite-tts:generateContent")
            .openConnection() as HttpURLConnection
        c.connectTimeout = 10000
        c.readTimeout = 30000
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json")
        c.setRequestProperty("x-goog-api-key", key)
        c.outputStream.use { it.write(body.toString().toByteArray()) }
        val reply = JSONObject(c.inputStream.bufferedReader().readText())
        val audio = reply.getJSONArray("candidates").getJSONObject(0)
            .getJSONObject("content").getJSONArray("parts")
            .getJSONObject(0).getJSONObject("inlineData").getString("data")
        return File(activity.cacheDir, "voice.wav").apply {
            writeBytes(Base64.decode(audio, Base64.DEFAULT))
        }
    }

    private fun key(): String? = try {
        val prefs = activity.getSharedPreferences("brain", 0)
        val iv = Base64.decode(prefs.getString("iv", null)!!, Base64.NO_WRAP)
        val data = Base64.decode(prefs.getString("data", null)!!, Base64.NO_WRAP)
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val cipher = Cipher.getInstance("${KeyProperties.KEY_ALGORITHM_AES}/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, store.getKey("ryvex_api", null) as SecretKey,
            GCMParameterSpec(128, iv))
        String(cipher.doFinal(data))
    } catch (e: Exception) {
        null
    }
}
