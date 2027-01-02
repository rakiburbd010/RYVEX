package com.ryvex.ai

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.*
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import org.vosk.android.StorageService

class WakeService : Service(), RecognitionListener {
    companion object { var current: WakeService? = null }

    private var model: Model? = null
    private var recognizer: Recognizer? = null
    private var speech: SpeechService? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        current = this
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("wake", "Wake word", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this, 0,
            Intent(this, WakeService::class.java).setAction("stop"),
            PendingIntent.FLAG_IMMUTABLE)
        val note = Notification.Builder(this, "wake")
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("RYVEX is listening")
            .addAction(Notification.Action.Builder(null, "Stop", stop).build())
            .build()
        if (Build.VERSION.SDK_INT >= 30) {
            startForeground(1, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else startForeground(1, note)
        StorageService.unpack(this, "model", "model",
            { model = it; listen() },
            { stopSelf() })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "stop") stopSelf()
        return START_NOT_STICKY
    }

    private fun listen() {
        val m = model ?: return
        if (speech != null || current != this) return
        try {
            val r = Recognizer(m, 16000f, """["rye vex", "rye vax", "ray vex", "[unk]"]""")
            recognizer = r
            speech = SpeechService(r, 16000f).also { it.startListening(this) }
        } catch (e: Exception) {
            stopSelf()
        }
    }

    fun pause() {
        handler.removeCallbacksAndMessages(null)
        speech?.stop()
        speech?.shutdown()
        speech = null
        recognizer?.close()
        recognizer = null
    }

    fun resume() {
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ listen() }, 2500)
    }

    private fun check(text: String?) {
        if (speech == null || text == null) return
        if (listOf("rye vex", "rye vax", "ray vex").none { it in text }) return
        pause()
        startActivity(Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra("wake", true))
        // If the phone blocks the app from opening, listen again later
        handler.postDelayed({ listen() }, 20000)
    }

    override fun onPartialResult(hypothesis: String?) = check(hypothesis)
    override fun onResult(hypothesis: String?) = check(hypothesis)
    override fun onFinalResult(hypothesis: String?) {}
    override fun onError(e: Exception?) { stopSelf() }
    override fun onTimeout() {}

    override fun onDestroy() {
        pause()
        current = null
        super.onDestroy()
    }
}
