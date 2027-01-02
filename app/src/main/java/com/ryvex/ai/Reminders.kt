package com.ryvex.ai

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract
import java.util.Calendar

object Reminders {
    fun handle(context: Context, cmd: String, bn: Boolean,
               say: (String) -> Unit): Boolean {
        val text = cmd.map { if (it in '০'..'৯') '0' + (it - '০') else it }
            .joinToString("")
        fun has(vararg keys: String) = keys.any { it in text }
        val alarm = has("alarm", "অ্যালার্ম", "এলার্ম")
        val timer = has("timer", "টাইমার")
        val remind = has("remind", "রিমাইন্ড", "মনে করিয়ে")
        if (!alarm && !timer && !remind) return false

        val numbers = Regex("\\d+").findAll(text)
            .mapNotNull { it.value.toIntOrNull() }.toList()
        var hour = numbers.getOrNull(0)
        val minute = numbers.getOrNull(1) ?: 0

        try {
            if (timer) {
                val amount = hour
                if (amount == null || amount !in 1..1440) {
                    say(if (bn) "কত মিনিট?" else "How many minutes?")
                    return true
                }
                val unit = when {
                    has("hour", "ঘণ্টা", "ঘন্টা") -> 3600
                    has("second", "সেকেন্ড") -> 1
                    else -> 60
                }
                context.startActivity(Intent(AlarmClock.ACTION_SET_TIMER)
                    .putExtra(AlarmClock.EXTRA_LENGTH, amount * unit)
                    .putExtra(AlarmClock.EXTRA_SKIP_UI, true))
                say(if (bn) "টাইমার দিয়েছি" else "Timer started")
                return true
            }

            val night = has("রাত")
            if (hour != null) {
                val h = hour
                hour = when {
                    h == 12 && (night || has("am", "a.m")) -> 0
                    h < 12 && (has("pm", "p.m", "বিকাল", "বিকেল", "সন্ধ্যা") ||
                        (night && h >= 6) || (has("দুপুর") && h <= 4)) -> h + 12
                    else -> h
                }
            }
            val valid = hour != null && hour in 0..23 && minute in 0..59

            if (alarm) {
                if (!valid) {
                    say(if (bn) "কয়টায়? যেমন: সকাল ৭টায় অ্যালার্ম"
                        else "What time? Say: alarm at 7 AM")
                    return true
                }
                context.startActivity(Intent(AlarmClock.ACTION_SET_ALARM)
                    .putExtra(AlarmClock.EXTRA_HOUR, hour!!)
                    .putExtra(AlarmClock.EXTRA_MINUTES, minute)
                    .putExtra(AlarmClock.EXTRA_MESSAGE, "RYVEX")
                    .putExtra(AlarmClock.EXTRA_SKIP_UI, true))
                val time = "%d:%02d".format(hour, minute)
                say(if (bn) "$time টায় অ্যালার্ম দিয়েছি" else "Alarm set for $time")
                return true
            }

            val event = Intent(Intent.ACTION_INSERT)
                .setData(CalendarContract.Events.CONTENT_URI)
                .putExtra(CalendarContract.Events.TITLE, cmd)
            if (valid) {
                val start = Calendar.getInstance()
                start.set(Calendar.HOUR_OF_DAY, hour!!)
                start.set(Calendar.MINUTE, minute)
                val tomorrow = text.split(" ")
                    .any { it == "tomorrow" || it == "কাল" || it == "আগামীকাল" }
                if (tomorrow || start.timeInMillis < System.currentTimeMillis()) {
                    start.add(Calendar.DAY_OF_MONTH, 1)
                }
                event.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME,
                    start.timeInMillis)
            }
            say(if (bn) "দেখে Save চাপুন" else "Check it and tap Save")
            context.startActivity(event)
        } catch (e: Exception) {
            say(if (bn) "ক্লক বা ক্যালেন্ডার অ্যাপ পাইনি"
                else "No clock or calendar app found")
        }
        return true
    }
}
