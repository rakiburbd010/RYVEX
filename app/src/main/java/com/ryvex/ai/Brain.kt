package com.ryvex.ai

import android.app.Activity
import android.app.AlertDialog
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.text.InputType
import android.util.Base64
import android.widget.EditText
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.concurrent.thread

class Brain(private val activity: Activity, private val say: (String) -> Unit) {
    private val model = "gemini-3.5-flash-lite"
    private val prefs by lazy { activity.getSharedPreferences("brain", 0) }

    fun ask(question: String, bn: Boolean) {
        val key = load()
        if (key == null) {
            askKey(bn)
            return
        }
        say(if (bn) "ভাবছি" else "Thinking")
        thread {
            val answer = try {
                request(key, question, bn)
            } catch (e: Exception) {
                if (bn) "ইন্টারনেট সংযোগে সমস্যা" else "Network problem"
            }
            activity.runOnUiThread {
                if (!activity.isDestroyed) say(answer)
            }
        }
    }

    private fun request(key: String, question: String, bn: Boolean): String {
        fun parts(text: String) = JSONObject()
            .put("parts", JSONArray().put(JSONObject().put("text", text)))
        val language = if (bn) "Bangla" else "English"
        val body = JSONObject()
            .put("system_instruction", parts(
                "You are RYVEX, a voice assistant. Answer in $language, " +
                "in under 40 words, plain text."))
            .put("contents", JSONArray().put(parts(question)))
        val link = URL("https://generativelanguage.googleapis.com/v1beta/" +
            "models/$model:generateContent")
        val c = link.openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 15000
        c.readTimeout = 30000
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json")
        c.setRequestProperty("x-goog-api-key", key)
        c.outputStream.use { it.write(body.toString().toByteArray()) }
        val code = c.responseCode
        if (code != 200) {
            val error = c.errorStream?.bufferedReader()?.readText().orEmpty()
            if (code == 401 || code == 403 || "API key" in error) {
                prefs.edit().clear().apply()
                return if (bn) "API key ঠিক নেই, আবার প্রশ্ন করুন"
                else "Bad API key, ask again"
            }
            return if (code == 429) {
                if (bn) "ফ্রি সীমা শেষ, পরে চেষ্টা করুন" else "Limit reached"
            } else "AI error $code"
        }
        val list = JSONObject(c.inputStream.bufferedReader().readText())
            .getJSONArray("candidates").getJSONObject(0)
            .getJSONObject("content").getJSONArray("parts")
        return (0 until list.length())
            .joinToString("") { list.getJSONObject(it).optString("text") }
    }

    private fun askKey(bn: Boolean) {
        val input = EditText(activity)
        input.inputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_VARIATION_PASSWORD
        AlertDialog.Builder(activity)
            .setTitle("Gemini API key")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val key = input.text.toString().trim()
                if (key.isNotEmpty()) {
                    save(key)
                    say(if (bn) "সেভ হয়েছে, আবার প্রশ্ন করুন"
                    else "Saved. Ask again")
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun secret(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey("ryvex_api", null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder("ryvex_api",
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build())
        return generator.generateKey()
    }

    private fun save(key: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secret())
        val data = cipher.doFinal(key.toByteArray())
        prefs.edit()
            .putString("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString("data", Base64.encodeToString(data, Base64.NO_WRAP))
            .apply()
    }

    private fun load(): String? = try {
        val iv = Base64.decode(prefs.getString("iv", null)!!, Base64.NO_WRAP)
        val data = Base64.decode(prefs.getString("data", null)!!, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(data))
    } catch (e: Exception) {
        null
    }
}
