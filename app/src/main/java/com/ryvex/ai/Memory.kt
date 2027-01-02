package com.ryvex.ai

import android.app.AlertDialog
import android.content.Context
import android.widget.EditText

object Memory {
    private fun prefs(context: Context) =
        context.getSharedPreferences("memory", Context.MODE_PRIVATE)

    fun handle(context: Context, cmd: String, bn: Boolean,
               say: (String) -> Unit): Boolean {
        if (Message.handle(context, cmd, bn, say)) return true
        if (Share.handle(context, cmd, bn, say)) return true
        if (Listen.handle(context, cmd, say)) return true
        val store = prefs(context)
        val saved = store.getString("facts", "").orEmpty()

        if ("তথ্য যোগ" in cmd || "add info" in cmd) {
            val box = EditText(context)
            box.setText(saved)
            box.minLines = 6
            AlertDialog.Builder(context)
                .setTitle("আমার তথ্য")
                .setView(box)
                .setPositiveButton("Save") { _, _ ->
                    store.edit().putString("facts",
                        box.text.toString().trim() + "\n").apply()
                    say(if (bn) "ঠিক আছে boss, মনে রাখলাম" else "Saved, boss")
                }
                .setNegativeButton("Cancel", null)
                .show()
            return true
        }

        if ("সব ভুলে যাও" in cmd || "forget everything" in cmd) {
            store.edit().clear().apply()
            say(if (bn) "সব ভুলে গেছি boss" else "Forgotten, boss")
            return true
        }

        val words = cmd.split(" ", "?")
        if (listOf("কী", "কি", "বলো", "what").any { it in words }) return false

        val phrase = listOf("মনে রাখবেন", "মনে রাখবে", "মনে রাখুন",
            "মনে রাখো", "মনে রেখো", "মনে রাখ", "remember that", "remember")
            .firstOrNull { it in cmd }
        val intro = cmd.startsWith("আমার নাম ") || cmd.startsWith("my name is ")
        if (phrase == null && !intro) return false

        val fact = (if (phrase == null) cmd else cmd.replace(phrase, "")).trim()
        if (fact.isNotEmpty()) {
            store.edit().putString("facts", "$saved$fact\n").apply()
            say(if (bn) "মনে রাখলাম boss" else "I will remember, boss")
        }
        return true
    }

    fun wrap(context: Context, question: String): String {
        val saved = prefs(context).getString("facts", "").orEmpty()
        return "Address the user as boss. Facts about the user " +
            "(use only if relevant):\n$saved\nQuestion: $question"
    }
}
