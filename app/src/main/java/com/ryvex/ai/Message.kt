package com.ryvex.ai

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone

object Message {
    fun handle(context: Context, cmd: String, bn: Boolean,
               say: (String) -> Unit): Boolean {
        if ("whatsapp" !in cmd && "হোয়াটসঅ্যাপ" !in cmd) return false
        val word = listOf(" লিখো ", " লেখো ", " say ", " write ")
            .firstOrNull { it in cmd } ?: return false

        if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED) {
            (context as Activity).requestPermissions(
                arrayOf(Manifest.permission.READ_CONTACTS), 1)
            say(if (bn) "অনুমতি দিয়ে আবার বলুন" else "Allow, then say it again")
            return true
        }

        val skip = listOf("whatsapp", "হোয়াটসঅ্যাপ", "হোয়াটসঅ্যাপে",
            "message", "মেসেজ", "send", "to", "on", "কে")
        val name = cmd.substringBefore(word).split(" ")
            .filter { it !in skip }
            .joinToString(" ") { it.removeSuffix("কে") }.trim()
        val text = cmd.substringAfter(word).trim()

        val found = mutableListOf<Pair<String, String>>()
        context.contentResolver.query(Phone.CONTENT_URI,
            arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER), null, null, null)?.use {
            while (it.moveToNext()) {
                val person = it.getString(0) ?: continue
                val number = it.getString(1)?.filter(Char::isDigit) ?: continue
                if (name.isNotEmpty() && person.contains(name, true)) {
                    found.add(person to
                        if (number.startsWith("01")) "88$number" else number)
                }
            }
        }
        val exact = found.filter { it.first.equals(name, true) }
        val list = exact.ifEmpty { found }.distinctBy { it.second }
        if (list.size != 1) {
            say(if (bn) "একজনকে পাইনি, contact-এর পুরো নাম বলুন"
                else "Say the full contact name")
            return true
        }
        val link = "https://wa.me/${list[0].second}?text=${Uri.encode(text)}"
        try {
            say(if (bn) "${list[0].first}-এর জন্য লিখেছি, Send চাপুন"
                else "Ready for ${list[0].first}. Tap send")
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))
                .setPackage("com.whatsapp"))
        } catch (e: Exception) {
            say(if (bn) "WhatsApp পাইনি" else "WhatsApp not found")
        }
        return true
    }
}
