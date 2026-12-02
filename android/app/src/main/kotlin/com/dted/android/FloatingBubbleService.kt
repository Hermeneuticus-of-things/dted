package com.dted.android

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import kotlin.math.abs

/**
 * Bulă flotantă D&TED: rămâne deasupra oricărei aplicații.
 * Atinge bula pentru a dicta în română direct în aplicația deschisă.
 */
class FloatingBubbleService : Service() {

    private lateinit var windowManager: WindowManager
    private var bubbleView: View? = null
    private var engine: LocalWhisperEngine? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        startForeground(NOTIFICATION_ID, buildNotification())
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val prefs = getSharedPreferences("dted_prefs", Context.MODE_PRIVATE)
        engine = LocalWhisperEngine(
            context = this,
            onPartial = {},
            onFinal = { raw ->
                val terms = prefs.getString("terms", "").orEmpty()
                val cleaned = RomanianTextProcessor.processDictatedChunk(raw, terms)
                if (cleaned.isNotEmpty()) {
                    val typed = DtedAccessibilityService.instance?.commitText(cleaned) == true
                    if (!typed) {
                        val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("D&TED", cleaned))
                        Toast.makeText(this, "Copiat în clipboard (activează Accesibilitate D&TED)", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onStatus = {},
            onStateChanged = { active ->
                bubbleView?.findViewById<TextView>(R.id.bubbleLabel)?.text = if (active) "■" else "●"
            },
        )

        attachBubble()
    }

    private fun attachBubble() {
        val view = LayoutInflater.from(this).inflate(R.layout.view_floating_bubble, null)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 260
        }

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) moved = true
                    params.x = startX + dx
                    params.y = startY + dy
                    windowManager.updateViewLayout(view, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        val e = engine
                        if (e != null) {
                            if (e.isListening) e.stop() else e.start()
                        }
                    }
                    true
                }
                else -> false
            }
        }

        windowManager.addView(view, params)
        bubbleView = view
    }

    private fun buildNotification(): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.bubble_notification_title),
                NotificationManager.IMPORTANCE_LOW,
            )
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_dted_launcher)
            .setContentTitle(getString(R.string.bubble_notification_title))
            .setContentText(getString(R.string.bubble_notification_text))
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        isRunning = false
        engine?.stop()
        bubbleView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        bubbleView = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "dted_bubble_channel"
        private const val NOTIFICATION_ID = 1018
        @Volatile
        var isRunning: Boolean = false
            private set
    }
}
