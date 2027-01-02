package com.ryvex.ai

import android.content.Context

object Memory {
    private fun prefs(context: Context) =
        context.getSharedPreferences("memory", Context.MODE_PRIVATE)

    fun handle(context: Context, cmd: String, bn: Boolean,
               say: (String) -> Unit): Boolean {
        if (Message.handle(context, cmd, bn, say)) return true
        if (Share.handle(context, cmd, bn, say)) return true
        if (Listen.handle(context, cmd, say)) return true
        val store = prefs(context)

        if ("সব ভুলে যাও" in cmd || "forget everything" in cmd) {
            store.edit().clear().apply()
            say(if (bn) "সব ভুলে গেছি" else "I have forgotten everything")
            return true
        }

        val words = cmd.split(" ", "?")
        if (listOf("কী", "কি", "বলো", "what").any { it in words }) return false

        val phrase = listOf("মনে রাখবেন", "মনে রাখবে", "মনে রাখুন",
            "মনে রাখো", "মনে রেখো", "মনে রাখ").firstOrNull { it in cmd }
            ?: listOf("remember that", "remember")
                .firstOrNull { cmd.startsWith(it) }
        val intro = cmd.startsWith("আমার নাম ") || cmd.startsWith("my name is ")
        if (phrase == null && !intro) return false

        val fact = (if (phrase == null) cmd else cmd.replace(phrase, "")).trim()
        if (fact.isEmpty()) {
            say(if (bn) "কী মনে রাখব?" else "What should I remember?")
        } else {
            val saved = store.getString("facts", "").orEmpty()
            store.edit().putString("facts", "$saved$fact\n").apply()
            say(if (bn) "মনে রাখলাম" else "I will remember that")
        }
        return true
    }

    fun wrap(context: Context, question: String): String {
        val saved = prefs(context).getString("facts", "").orEmpty()
        if (saved.isEmpty()) return question
        return "Facts the user told you about themselves " +
            "(use only if relevant):\n$saved\nQuestion: $question"
    }
}
