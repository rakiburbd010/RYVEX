package com.ryvex.ai

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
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

object Listen {
    fun handle(context: Context, cmd: String, say: (String) -> Unit): Boolean {
        val keys = listOf("অন্য ভাষা", "any language", "other language")
        if (keys.none { it in cmd }) return false
        val activity = context as Activity
        // Runs after the voice box closes, so the wake word stays off
        Handler(Looper.getMainLooper()).post { record(activity, say) }
        return true
    }

    private fun record(activity: Activity, say: (String) -> Unit) {
        WakeService.current?.pause()
        val file = File(activity.cacheDir, "question.aac")
        val recorder = MediaRecorder()
        try {
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.AAC_ADTS)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setOutputFile(file.path)
            recorder.setMaxDuration(20000)
            recorder.prepare()
            recorder.start()
        } catch (e: Exception) {
            recorder.release()
            say("Microphone problem")
            WakeService.current?.resume()
            return
        }
        fun finish(send: Boolean) {
            runCatching { recorder.stop() }
            recorder.release()
            WakeService.current?.resume()
            if (send) ask(activity, file, say)
        }
        AlertDialog.Builder(activity)
            .setTitle("Speak in any language")
            .setCancelable(false)
            .setPositiveButton("Done") { _, _ -> finish(true) }
            .setNegativeButton("Cancel") { _, _ -> finish(false) }
            .show()
    }

    private fun ask(activity: Activity, file: File, say: (String) -> Unit) {
        thread {
            val answer = try {
                request(activity, file)
            } catch (e: Exception) {
                "Could not get an answer. Check internet and API key."
            }
            file.delete()
            activity.runOnUiThread {
                if (!activity.isDestroyed) say(answer)
            }
        }
    }

    private fun request(context: Context, file: File): String {
        val prefs = context.getSharedPreferences("brain", 0)
        fun saved(name: String) =
            Base64.decode(prefs.getString(name, null)!!, Base64.NO_WRAP)
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, store.getKey("ryvex_api", null) as SecretKey,
            GCMParameterSpec(128, saved("iv")))
        val key = String(cipher.doFinal(saved("data")))

        val audio = JSONObject()
            .put("mimeType", "audio/aac")
            .put("data", Base64.encodeToString(file.readBytes(), Base64.NO_WRAP))
        val parts = JSONArray()
            .put(JSONObject().put("inlineData", audio))
            .put(JSONObject().put("text",
                "Answer the spoken question in the same language, " +
                "in under 40 words, plain text."))
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", parts)))
        val c = URL("https://generativelanguage.googleapis.com/v1beta/models/" +
            "gemini-3.5-flash-lite:generateContent")
            .openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 30000
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json")
        c.setRequestProperty("x-goog-api-key", key)
        c.outputStream.use { it.write(body.toString().toByteArray()) }
        return JSONObject(c.inputStream.bufferedReader().readText())
            .getJSONArray("candidates").getJSONObject(0)
            .getJSONObject("content").getJSONArray("parts")
            .getJSONObject(0).getString("text")
    }
}
