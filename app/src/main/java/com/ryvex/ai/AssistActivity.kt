package com.ryvex.ai

import android.app.Activity
import android.content.Intent
import android.os.Bundle

class AssistActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra("wake", true))
        finish()
    }
}
