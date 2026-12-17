package com.verticalmeter.app

import android.app.Service
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.FrameLayout
import android.widget.TextView
import android.view.View

class FloatingWidgetService : Service() {

    private lateinit var windowManager: WindowManager
    private var panel: LinearLayout? = null
    private lateinit var titleView: TextView
    private lateinit var numberView: TextView
    private lateinit var fillView: View

    private val prefs by lazy {
        getSharedPreferences("VerticalMeter", MODE_PRIVATE)
    }

    private fun key(name: String, field: String) = "${name}_$field"

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        createNotification()
        if (panel == null) showWidget()
        updateWidget()
        return START_STICKY
    }

    private fun createNotification() {
        val channelId = "vertical_meter_widget"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Vertical Meter",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }

        val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, channelId)
        } else {
            Notification.Builder(this)
        }
            .setContentTitle("Vertical Meter is running")
            .setContentText("Your floating meter is available")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()

        startForeground(1, notification)
    }

    private fun showWidget() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(18, 14, 18, 14)
            background = GradientDrawable().apply {
                setColor(Color.rgb(27, 27, 34))
                cornerRadius = 24f
                setStroke(1, Color.rgb(65, 65, 75))
            }
        }

        titleView = TextView(this).apply {
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            maxLines = 1
        }
        root.addView(titleView)

        val track = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.rgb(65, 65, 75))
                cornerRadius = 20f
            }
        }

        fillView = View(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.rgb(145, 90, 230))
                cornerRadius = 20f
            }
        }

        track.addView(
            fillView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                0,
                Gravity.BOTTOM
            )
        )

        root.addView(
            track,
            LinearLayout.LayoutParams(12, 150).apply {
                topMargin = 12
            }
        )

        numberView = TextView(this).apply {
            textSize = 27f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        root.addView(numberView)

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        fun control(label: String, change: Int): TextView {
            return TextView(this).apply {
                text = label
                textSize = 27f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(18, 4, 18, 4)
                setOnClickListener {
                    val name = currentName()
                    val max = prefs.getInt(key(name, "max"), 100).coerceAtLeast(1)
                    val value = prefs.getInt(key(name, "value"), 0)
                    val updated = (value + change).coerceIn(0, max)

                    prefs.edit()
                        .putInt(key(name, "value"), updated)
                        .apply()

                    updateWidget()
                    sendBroadcast(Intent("com.verticalmeter.app.REFRESH"))
                }
            }
        }

        controls.addView(control("−", -1))
        controls.addView(control("+", 1))
        root.addView(controls)

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 20
            y = 160
        }

        panel = root
        windowManager.addView(root, params)
    }

    private fun currentName(): String {
        val names = prefs.getStringSet("names", setOf("My Meter"))
        return names?.firstOrNull() ?: "My Meter"
    }

    private fun updateWidget() {
        if (panel == null) return

        val name = currentName()
        val max = prefs.getInt(key(name, "max"), 100).coerceAtLeast(1)
        val value = prefs.getInt(key(name, "value"), 0).coerceIn(0, max)
        val colour = prefs.getInt(
            key(name, "colour"),
            Color.rgb(145, 90, 230)
        )

        titleView.text = name
        numberView.text = value.toString()

        fillView.background = GradientDrawable().apply {
            setColor(colour)
            cornerRadius = 20f
        }

        val params = fillView.layoutParams as FrameLayout.LayoutParams
        params.height = (150f * value / max).toInt()
        fillView.layoutParams = params
    }

    override fun onDestroy() {
        panel?.let {
            windowManager.removeView(it)
        }
        panel = null
        super.onDestroy()
    }
}
