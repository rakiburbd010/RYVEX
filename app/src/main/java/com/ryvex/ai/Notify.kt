package com.ryvex.ai

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.speech.tts.TextToSpeech
import java.util.Locale

class NotifyService : NotificationListenerService() {
    companion object { var current: NotifyService? = null }
    override fun onListenerConnected() { current = this }
    override fun onListenerDisconnected() { current = null }
}

object Notify {
    private var tts: TextToSpeech? = null

    fun handle(context: Context, cmd: String, bn: Boolean,
               say: (String) -> Unit): Boolean {
        tts?.stop()
        if ("notification" !in cmd && "নোটিফিকেশন" !in cmd) return false

        val service = NotifyService.current
        if (service == null) {
            say(if (bn) "Notification অনুমতি চালু করুন"
                else "Please allow notification access")
            context.startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            return true
        }
        val list = service.activeNotifications.orEmpty()
            .filter {
                !it.isOngoing && it.packageName != context.packageName &&
                    it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0
            }
            .sortedByDescending { it.postTime }
            .mapNotNull {
                val extras = it.notification.extras
                val title = extras.getCharSequence(Notification.EXTRA_TITLE)
                val body = extras.getCharSequence(Notification.EXTRA_TEXT)
                if (title == null && body == null) null
                else "${title ?: ""}. ${body ?: ""}"
            }
            .take(5)
        if (list.isEmpty()) {
            say(if (bn) "নতুন কোনো notification নেই" else "No new notifications")
        } else {
            read(context.applicationContext, list.joinToString(". "), bn)
        }
        return true
    }

    // Phone voice only, so private messages are not sent to the AI voice
    private fun read(context: Context, text: String, bn: Boolean) {
        tts?.shutdown()
        tts = TextToSpeech(context) { result ->
            if (result == TextToSpeech.SUCCESS) {
                tts?.language = if (bn) Locale("bn", "BD") else Locale.US
                tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "notify")
            }
        }
    }
}
