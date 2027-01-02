package com.ryvex.ai

import android.content.Context
import android.content.Intent

object Share {
    fun handle(context: Context, cmd: String, bn: Boolean,
               say: (String) -> Unit): Boolean {
        val word = listOf(" লিখো ", " লেখো ", " say ", " write ")
            .firstOrNull { it in cmd } ?: return false
        val head = cmd.substringBefore(word)
        val app = when {
            "messenger" in head || "মেসেঞ্জার" in head -> "com.facebook.orca"
            "imo" in head || "ইমো" in head -> "com.imo.android.imoim"
            else -> return false
        }
        val intent = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, cmd.substringAfter(word).trim())
            .setPackage(app)
        try {
            say(if (bn) "মানুষ বেছে Send চাপুন"
                else "Choose a person and tap send")
            context.startActivity(intent)
        } catch (e: Exception) {
            say(if (bn) "অ্যাপটি খুলতে পারিনি" else "Could not open the app")
        }
        return true
    }
}
