package com.verticalmeter.app

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView

class FloatingWidgetService : Service() {

    private lateinit var windowManager: WindowManager
    private var panel: LinearLayout? = null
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
        if (panel == null) showWidget()
        return START_STICKY
    }

    private fun showWidget() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val names = prefs.getStringSet("names", setOf("My Meter"))!!
            .toList()
        val name = names.firstOrNull() ?: "My Meter"
        val max = prefs.getInt(key(name, "max"), 100).coerceAtLeast(1)
        val value = prefs.getInt(key(name, "value"), 0).coerceIn(0, max)
        val colour = prefs.getInt(
            key(name, "colour"),
            Color.rgb(145, 90, 230)
        )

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

        val title = TextView(this).apply {
            text = name
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            maxLines = 1
        }
        root.addView(title)

        val bar = ProgressBar(
            this,
            null,
            android.R.attr.progressBarStyleHorizontal
        ).apply {
            progress = value
            this.max = max
            progressDrawable.setColorFilter(
                colour,
                android.graphics.PorterDuff.Mode.SRC_IN
            )
        }

        val verticalBar = android.widget.FrameLayout(this).apply {
            val track = android.view.View(this@FloatingWidgetService).apply {
                background = GradientDrawable().apply {
                    setColor(Color.rgb(65, 65, 75))
                    cornerRadius = 20f
                }
            }
            addView(track, android.widget.FrameLayout.LayoutParams(12, 150))
            addView(bar, android.widget.FrameLayout.LayoutParams(12, 150))
        }
        root.addView(verticalBar)

        val number = TextView(this).apply {
            text = value.toString()
            textSize = 27f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        root.addView(number)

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
                    val updated = (prefs.getInt(key(name, "value"), 0) + change)
                        .coerceIn(0, max)
                    prefs.edit().putInt(key(name, "value"), updated).apply()
                    number.text = updated.toString()
                    bar.progress = updated
                    sendBroadcast(Intent("com.verticalmeter.app.REFRESH"))
                }
            }
        }

        controls.addView(control("−", -1))
        controls.addView(control("+", 1))
        root.addView(controls)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            android.graphics.PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 20
            y = 160
        }

        panel = root
        windowManager.addView(root, params)
    }

    override fun onDestroy() {
        panel?.let {
            windowManager.removeView(it)
        }
        panel = null
        super.onDestroy()
    }
}
