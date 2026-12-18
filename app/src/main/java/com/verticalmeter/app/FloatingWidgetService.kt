package com.verticalmeter.app

import android.app.*
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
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

    private lateinit var wm: WindowManager
    private var panel: LinearLayout? = null
    private lateinit var title: TextView
    private lateinit var number: TextView
    private lateinit var fill: View

    private val prefs by lazy {
        getSharedPreferences("VerticalMeter", MODE_PRIVATE)
    }

    private fun key(name: String, field: String) = "${name}_$field"

    private fun currentName(): String =
        prefs.getString("activeMeter", null)
            ?: prefs.getStringSet("names", setOf("My Meter"))
                ?.firstOrNull() ?: "My Meter"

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
        val channel = "vertical_meter_widget"

        if (Build.VERSION.SDK_INT >= 26) {
            val notificationChannel = NotificationChannel(
                channel,
                "Vertical Meter",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(notificationChannel)
        }

        val notification = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, channel)
        } else {
            Notification.Builder(this)
        }
            .setContentTitle("Vertical Meter")
            .setContentText("Floating meter is running")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()

        startForeground(1, notification)
    }

    private fun showWidget() {
        wm = getSystemService(WINDOW_SERVICE) as WindowManager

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

        title = TextView(this).apply {
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            maxLines = 1
        }
        root.addView(title)

        val track = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.rgb(65, 65, 75))
                cornerRadius = 20f
            }
        }

        fill = View(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.rgb(145, 90, 230))
                cornerRadius = 20f
            }
        }

        track.addView(
            fill,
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

        number = TextView(this).apply {
            textSize = 27f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        root.addView(number)

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        fun makeButton(label: String, amount: Int) =
            TextView(this).apply {
                text = label
                textSize = 27f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(18, 4, 18, 4)

                setOnClickListener {
                    val name = currentName()
                    val max = prefs.getInt(key(name, "max"), 100)
                        .coerceAtLeast(1)
                    val old = prefs.getInt(key(name, "value"), 0)
                    val updated = (old + amount).coerceIn(0, max)

                    prefs.edit()
                        .putInt(key(name, "value"), updated)
                        .apply()

                    updateWidget()
                    sendBroadcast(Intent("com.verticalmeter.app.REFRESH"))
                }
            }

        controls.addView(makeButton("−", -1))
        controls.addView(makeButton("+", 1))
        root.addView(controls)

        val type = if (Build.VERSION.SDK_INT >= 26) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 20
            y = 160
        }

        panel = root
        wm.addView(root, params)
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

        title.text = name
        number.text = value.toString()

        fill.background = GradientDrawable().apply {
            setColor(colour)
            cornerRadius = 20f
        }

        val params = fill.layoutParams as FrameLayout.LayoutParams
        params.height = (150f * value / max).toInt()
        fill.layoutParams = params
    }

    override fun onDestroy() {
        panel?.let { wm.removeView(it) }
        panel = null
        super.onDestroy()
    }
}
