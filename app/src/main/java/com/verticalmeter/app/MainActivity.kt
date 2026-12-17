package com.verticalmeter.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.*

class MainActivity : Activity() {

    private val prefs by lazy {
        getSharedPreferences("VerticalMeter", MODE_PRIVATE)
    }

    private lateinit var nameSpinner: Spinner
    private lateinit var valueText: TextView
    private lateinit var bar: ProgressBar
    private lateinit var maxInput: EditText
    private var names = mutableListOf<String>()

    private fun key(name: String, field: String) = "${name}_$field"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        names = prefs.getStringSet("names", setOf("My Meter"))!!
            .toMutableList()
        if (names.isEmpty()) names.add("My Meter")
        saveNames()
        buildScreen()
    }

    private fun saveNames() {
        prefs.edit().putStringSet("names", names.toSet()).apply()
    }

    private fun selectedName() =
        nameSpinner.selectedItem?.toString() ?: names.first()

    private fun getValue(name: String) =
        prefs.getInt(key(name, "value"), 0)

    private fun getMax(name: String) =
        prefs.getInt(key(name, "max"), 100).coerceAtLeast(1)

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(24, 24, 24, 24)
            setBackgroundColor(Color.rgb(24, 24, 30))
        }

        fun button(label: String, action: () -> Unit) =
            Button(this).apply {
                text = label
                setOnClickListener { action() }
            }

        root.addView(TextView(this).apply {
            text = "Vertical Meter"
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        })

        nameSpinner = Spinner(this)
        root.addView(nameSpinner)

        root.addView(button("Add meter") { addMeter() })

        maxInput = EditText(this).apply {
            hint = "Maximum (default 100)"
            inputType = 2
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
        }
        root.addView(maxInput)

        root.addView(button("Save maximum") {
            val max = maxInput.text.toString().toIntOrNull()
            if (max != null && max > 0) {
                val name = selectedName()
                prefs.edit().putInt(key(name, "max"), max)
                    .putInt(key(name, "value"), getValue(name).coerceAtMost(max))
                    .apply()
                refresh()
            } else {
                Toast.makeText(this, "Enter a maximum above 0", Toast.LENGTH_SHORT).show()
            }
        })

        bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        bar.max = 100
        bar.progressDrawable.setColorFilter(
            Color.rgb(145, 90, 230),
            android.graphics.PorterDuff.Mode.SRC_IN
        )
        root.addView(bar, LinearLayout.LayoutParams(
            220, 18
        ).apply { topMargin = 24 })

        valueText = TextView(this).apply {
            textSize = 34f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        root.addView(valueText)

        root.addView(button("−") { changeValue(-1) })
        root.addView(button("+") { changeValue(1) })

        root.addView(button("Purple") { setColour(Color.rgb(145, 90, 230)) })
        root.addView(button("White") { setColour(Color.WHITE) })
        root.addView(button("Light grey") { setColour(Color.LTGRAY) })
        root.addView(button("Dark grey") { setColour(Color.DKGRAY) })

        root.addView(button("Show floating meter") {
            if (Settings.canDrawOverlays(this)) {
                startService(Intent(this, FloatingWidgetService::class.java))
            } else {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
        })

        setContentView(ScrollView(this).apply { addView(root) })

        nameSpinner.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) {}
                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    refresh()
                }
            }

        refreshNames()
    }

    private fun refreshNames() {
        nameSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            names
        )
    }

    private fun addMeter() {
        val input = EditText(this)
        input.hint = "Meter name"
        AlertDialog.Builder(this)
            .setTitle("New meter")
            .setView(input)
            .setPositiveButton("Add") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty() && name !in names) {
                    names.add(name)
                    saveNames()
                    refreshNames()
                    nameSpinner.setSelection(names.lastIndex)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun changeValue(amount: Int) {
        val name = selectedName()
        val value = (getValue(name) + amount).coerceIn(0, getMax(name))
        prefs.edit().putInt(key(name, "value"), value).apply()
        refresh()
        sendBroadcast(Intent("com.verticalmeter.app.REFRESH"))
    }

    private fun setColour(colour: Int) {
        prefs.edit().putInt(
            key(selectedName(), "colour"), colour
        ).apply()
        refresh()
        sendBroadcast(Intent("com.verticalmeter.app.REFRESH"))
    }

    private fun refresh() {
        if (!::nameSpinner.isInitialized || !::valueText.isInitialized) return
        val name = selectedName()
        val value = getValue(name)
        val max = getMax(name)
        valueText.text = "$value / $max"
        bar.max = max
        bar.progress = value
        bar.progressDrawable.setColorFilter(
            prefs.getInt(key(name, "colour"), Color.rgb(145, 90, 230)),
            android.graphics.PorterDuff.Mode.SRC_IN
        )
        maxInput.setText(max.toString())
    }
}
