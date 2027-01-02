package com.ryvex.ai

import android.Manifest
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

class Caller(
    private val activity: ComponentActivity,
    private val say: (String) -> Unit
) {
    private var name = ""
    private var bn = false
    private val needed = arrayOf(
        Manifest.permission.READ_CONTACTS,
        Manifest.permission.CALL_PHONE
    )

    private val permission = activity.registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.all { it }) find()
        else say(if (bn) "অনুমতি দেওয়া হয়নি" else "Permission denied")
    }

    fun handle(cmd: String, bangla: Boolean) {
        bn = bangla
        val skip = listOf("call", "to", "please", "কল", "ফোন", "করো", "কর",
            "করুন", "কোরো", "দাও", "দে", "কে")
        name = cmd.split(" ")
            .filter { it !in skip }
            .joinToString(" ") { it.removeSuffix("কে") }
            .trim()
        if (name.isEmpty()) {
            say(if (bn) "কাকে কল করব?" else "Who should I call?")
            return
        }
        val granted = needed.all {
            activity.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
        }
        if (granted) find() else permission.launch(needed)
    }

    private fun find() {
        val found = mutableListOf<Pair<String, String>>()
        activity.contentResolver.query(
            Phone.CONTENT_URI,
            arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER),
            null, null, null
        )?.use { c ->
            while (c.moveToNext()) {
                val person = c.getString(0) ?: continue
                val number = c.getString(1) ?: continue
                if (person.contains(name, ignoreCase = true)) {
                    found.add(person to number)
                }
            }
        }
        val list = found.distinctBy { it.second.filter(Char::isDigit).takeLast(10) }
        when {
            list.isEmpty() -> say(
                if (bn) "$name নামে কাউকে পাইনি" else "No contact named $name"
            )
            list.size == 1 -> confirm(list[0])
            else -> {
                say(if (bn) "কোনজনকে?" else "Which one?")
                val rows = list.map { "${it.first}\n${it.second}" }.toTypedArray()
                AlertDialog.Builder(activity)
                    .setItems(rows) { _, i -> confirm(list[i]) }
                    .show()
            }
        }
    }

    private fun confirm(contact: Pair<String, String>) {
        val (person, number) = contact
        say(if (bn) "$person কে কল করব?" else "Call $person?")
        AlertDialog.Builder(activity)
            .setTitle(person)
            .setMessage(number)
            .setPositiveButton(if (bn) "কল করুন" else "Call") { _, _ ->
                val uri = Uri.fromParts("tel", number, null)
                activity.startActivity(Intent(Intent.ACTION_CALL, uri))
            }
            .setNegativeButton(if (bn) "বাতিল" else "Cancel", null)
            .show()
    }
}
