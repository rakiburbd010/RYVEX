package com.ryvex.ai

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import kotlin.math.abs

object Bubble {
    private var view: TextView? = null

    fun show(context: Context) {
        if (view != null || !Settings.canDrawOverlays(context)) return
        val windows = context.getSystemService(WindowManager::class.java)
        val size = (60 * context.resources.displayMetrics.density).toInt()
        val params = WindowManager.LayoutParams(size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT)
        params.gravity = Gravity.TOP or Gravity.START
        params.y = size * 4

        val bubble = TextView(context)
        bubble.text = "R"
        bubble.textSize = 26f
        bubble.gravity = Gravity.CENTER
        bubble.setTextColor(Color.CYAN)
        bubble.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.rgb(2, 11, 24))
            setStroke(6, Color.CYAN)
        }

        var startX = 0f
        var startY = 0f
        var boxX = 0
        var boxY = 0
        var moved = false
        bubble.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = e.rawX
                    startY = e.rawY
                    boxX = params.x
                    boxY = params.y
                    moved = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - startX
                    val dy = e.rawY - startY
                    if (abs(dx) > 15 || abs(dy) > 15) moved = true
                    params.x = boxX + dx.toInt()
                    params.y = boxY + dy.toInt()
                    windows.updateViewLayout(v, params)
                }
                MotionEvent.ACTION_UP -> if (!moved) {
                    context.startActivity(Intent(context, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        .putExtra("wake", true))
                }
            }
            true
        }
        windows.addView(bubble, params)
        view = bubble
    }

    fun hide(context: Context) {
        view?.let {
            context.getSystemService(WindowManager::class.java).removeView(it)
        }
        view = null
    }
}
