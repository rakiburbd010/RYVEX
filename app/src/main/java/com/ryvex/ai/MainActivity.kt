package com.ryvex.ai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ryvex.ai.ui.HologramScreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private lateinit var tts: TextToSpeech
    private var speaking by mutableStateOf(false)
    private var status by mutableStateOf("Say RYVEX or tap the core")
    private var bn = false
    private val caller = Caller(this, ::say)
    private val brain = Brain(this, ::say)
    private val voice = Voice(this, { speaking = it }, ::phoneSay)
    private val prefs by lazy { getSharedPreferences("ryvex", MODE_PRIVATE) }

    private val listener = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val words = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
        if (words != null) handle(words.lowercase())
        WakeService.current?.resume()
    }

    private val ask = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { startWake() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        tts = TextToSpeech(this) {}
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = runOnUiThread { speaking = true }
            override fun onDone(id: String?) = runOnUiThread { speaking = false }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) = runOnUiThread { speaking = false }
        })
        setContent { HologramScreen(speaking, status, onCoreTap = ::listen) }
        if (hasMic()) startWake()
        else ask.launch(arrayOf(Manifest.permission.RECORD_AUDIO,
            Manifest.permission.POST_NOTIFICATIONS))
        if (savedInstanceState == null) wake(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        wake(intent)
    }

    private fun wake(i: Intent) {
        if (i.getBooleanExtra("wake", false)) {
            i.removeExtra("wake")
            listen(prefs.getBoolean("bn", false))
        }
    }

    private fun hasMic() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED

    private fun startWake() {
        if (!hasMic()) return
        startForegroundService(Intent(this, WakeService::class.java))
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")))
        }
    }

    private fun listen(bangla: Boolean) {
        bn = bangla
        prefs.edit().putBoolean("bn", bn).apply()
        tts.stop()
        voice.stop()
        WakeService.current?.pause()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (bn) "bn-BD" else "en-US")
        try {
            listener.launch(intent)
        } catch (e: Exception) {
            status = "Google voice input not available"
            WakeService.current?.resume()
        }
    }

    private fun handle(cmd: String) {
        fun has(vararg keys: String) = keys.any { it in cmd }
        when {
            Memory.handle(this, cmd, bn, ::say) -> {}
            Reminders.handle(this, cmd, bn, ::say) -> {}
            has("torch", "flash", "টর্চ", "ফ্ল্যাশ", "লাইট") ->
                torch(!has("off", "বন্ধ", "অফ"))
            cmd.split(" ").any { it == "call" || it == "কল" } -> caller.handle(cmd, bn)
            has("open", "ওপেন", "খোলো", "খুলো", "খোল", "চালু") -> openApp(cmd)
            has("what time", "কয়টা বাজে", "কটা বাজে") -> {
                val time = SimpleDateFormat("h:mm a", Locale.US).format(Date())
                say(if (bn) "এখন সময় $time" else "The time is $time")
            }
            else -> brain.ask(Memory.wrap(this, cmd), bn)
        }
    }

    private fun torch(on: Boolean) {
        try {
            val camera = getSystemService(CameraManager::class.java)
            val id = camera.cameraIdList.first {
                camera.getCameraCharacteristics(it)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            camera.setTorchMode(id, on)
            say(if (bn) { if (on) "টর্চ জ্বালিয়েছি" else "টর্চ বন্ধ করেছি" }
                else { if (on) "Torch on" else "Torch off" })
        } catch (e: Exception) {
            say(if (bn) "টর্চ চালানো যাচ্ছে না" else "Cannot control the torch")
        }
    }

    private fun openApp(cmd: String) {
        val text = cmd.replace("ইউটিউব", "youtube")
            .replace("ফেসবুক", "facebook")
            .replace("হোয়াটসঅ্যাপ", "whatsapp")
            .replace("ক্রোম", "chrome")
            .replace("ক্যামেরা", "camera")
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val app = packageManager.queryIntentActivities(query, 0)
            .map { it.loadLabel(packageManager).toString() to it.activityInfo.packageName }
            .filter { it.first.isNotBlank() && it.first.lowercase() in text }
            .maxByOrNull { it.first.length }
        val launch = app?.let { packageManager.getLaunchIntentForPackage(it.second) }
        if (launch != null) {
            say(if (bn) "খুলছি" else "Opening ${app.first}")
            startActivity(launch)
        } else {
            say(if (bn) "অ্যাপটি পাইনি" else "App not found")
        }
    }

    private fun say(text: String) {
        status = text
        tts.stop()
        voice.speak(text)
    }

    private fun phoneSay(text: String) {
        tts.setLanguage(if (bn) Locale("bn", "BD") else Locale.US)
        tts.setPitch(1.15f)
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "reply")
    }

    override fun onDestroy() {
        voice.stop()
        tts.shutdown()
        super.onDestroy()
    }
}
