package com.trackguard.karoo

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.*
import io.hammerhead.karooext.KarooSystemService
import kotlin.math.roundToInt

/** Native, touch-friendly settings for the small Karoo display. */
class SettingsActivity : Activity() {
    private val service by lazy { KarooSystemService(this) }
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var status: TextView
    private lateinit var test: Button
    private lateinit var config: AlertConfig
    private lateinit var overlaySetting: Button
    private lateinit var detourAction: Button
    private val previewOverlay by lazy { DetourOverlay(this) }
    private var connected = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        config = Preferences.read(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(24))
            setBackgroundColor(Color.rgb(17, 24, 23))
        }
        val scroller = ScrollView(this).apply { isFillViewport = true; addView(root) }
        setContentView(scroller)
        root.addView(text("Track Guard", 26, true, Color.rgb(111, 235, 174)))
        root.addView(text("Saved-route sound alarm", 15))
        status = text("Waiting for Karoo…", 16, true)
        status.setPadding(dp(12), dp(12), dp(12), dp(12))
        status.setBackgroundColor(Color.rgb(35, 54, 49))
        root.addView(status, margin(top = 16, bottom = 10))
        overlaySetting = Button(this).apply {
            text = "ENABLE ON-SCREEN MUTE BUTTON"
            setOnClickListener {
                if (MonitorStatus.canAcknowledge && previewOverlay.permissionGranted) {
                    Toast.makeText(this@SettingsActivity, "Use the live MUTE DETOUR button", Toast.LENGTH_SHORT).show()
                } else if (previewOverlay.permissionGranted) {
                    val shown = previewOverlay.show {
                        previewOverlay.hide()
                        Toast.makeText(this@SettingsActivity, "Button test passed (no alarm changed)", Toast.LENGTH_SHORT).show()
                    }
                    if (shown) {
                        Toast.makeText(this@SettingsActivity, "Tap MUTE DETOUR to dismiss this preview", Toast.LENGTH_SHORT).show()
                        handler.postDelayed({ previewOverlay.hide() }, 10000L)
                    } else Toast.makeText(this@SettingsActivity, "Overlay unavailable on this Karoo", Toast.LENGTH_LONG).show()
                } else {
                    val opened = runCatching {
                        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")))
                    }.isSuccess || runCatching {
                        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
                    }.isSuccess
                    if (!opened) Toast.makeText(this@SettingsActivity,
                        "Overlay settings unavailable. Use the settings mute button instead.", Toast.LENGTH_LONG).show()
                }
            }
        }
        root.addView(overlaySetting)
        root.addView(text("Allows the temporary MUTE DETOUR button to appear over any ride page. Karoo rerouting stays unchanged.", 13), margin(bottom = 5))
        detourAction = Button(this).apply {
            text = "MUTE CURRENT DETOUR"
            isEnabled = false
            setOnClickListener {
                val ok = if (MonitorStatus.detourMuted) MonitorStatus.rearm?.invoke() == true
                    else MonitorStatus.acknowledge?.invoke() == true
                if (!ok) Toast.makeText(this@SettingsActivity, "No active detour to change", Toast.LENGTH_SHORT).show()
                updateControlLabels()
            }
        }
        root.addView(detourAction, margin(bottom = 5))
        addSwitch(root, "Enable off-track alarms", config.enabled) { save(config.copy(enabled = it)) }
        addChoice(root, "Distance from track", listOf(15, 20, 30, 40, 50, 75, 100, 150),
            config.thresholdMetres, { "$it m" }) { save(config.copy(thresholdMetres = it)) }
        addChoice(root, "Confirm deviation", listOf(0, 2, 4, 6, 10),
            config.confirmSeconds, { if (it == 0) "Two fixes" else "$it s" }) { save(config.copy(confirmSeconds = it)) }
        addChoice(root, "Repeat alarm", listOf(0, 3, 5, 10, 15, 30, 60),
            config.repeatSeconds, { if (it == 0) "Once per deviation" else "Every $it s" }) { save(config.copy(repeatSeconds = it)) }
        addSwitch(root, "Back-on-track chime", config.returnChime) { save(config.copy(returnChime = it)) }
        addSwitch(root, "Show first warning banner", config.showBanner) { save(config.copy(showBanner = it)) }
        addSwitch(root, "Only while recording a ride", config.recordingOnly) { save(config.copy(recordingOnly = it)) }
        test = Button(this).apply {
            text = "TEST WARNING SOUND"
            isEnabled = false
            setOnClickListener {
                val ok = runCatching { service.dispatch(Sounds.warning) }.getOrDefault(false)
                Toast.makeText(this@SettingsActivity,
                    if (ok) "Test sent to Karoo beeper" else "Karoo system unavailable",
                    Toast.LENGTH_SHORT).show()
            }
        }
        root.addView(test, margin(top = 12))
        root.addView(text("Settings save automatically. Load a saved route, then start a ride. Keep using Karoo navigation; this beta is an extra warning, not a navigation replacement.", 14), margin(top = 8))
        root.addView(text("Track Guard 0.2.0 • beta", 12), margin(top = 12))
    }

    private fun save(new: AlertConfig) {
        config = new
        Preferences.write(this, new)
    }

    private fun addSwitch(parent: LinearLayout, title: String, initial: Boolean, change: (Boolean) -> Unit) {
        parent.addView(Switch(this).apply {
            text = title
            textSize = 16f
            minHeight = dp(50)
            setTextColor(Color.WHITE)
            isChecked = initial
            setOnCheckedChangeListener { _, checked -> change(checked) }
        })
    }

    private fun addChoice(parent: LinearLayout, title: String, options: List<Int>,
                          initial: Int, label: (Int) -> String, change: (Int) -> Unit) {
        parent.addView(text(title, 15, true), margin(top = 11))
        val spinner = Spinner(this, Spinner.MODE_DROPDOWN).apply {
            val choices = options.map(label)
            adapter = ArrayAdapter(this@SettingsActivity, android.R.layout.simple_spinner_item, choices).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            minimumHeight = dp(46)
            setSelection(options.indexOf(initial).coerceAtLeast(0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    change(options[position])
                }
            }
        }
        parent.addView(spinner)
    }

    private fun text(value: String, size: Int, bold: Boolean = false, color: Int = Color.WHITE) =
        TextView(this).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(color)
            gravity = Gravity.START
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()
    private fun margin(top: Int = 0, bottom: Int = 0) =
        LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(top), 0, dp(bottom)) }

    private fun updateControlLabels() {
        overlaySetting.text = if (previewOverlay.permissionGranted) "TEST ON-SCREEN MUTE BUTTON"
            else "ENABLE ON-SCREEN MUTE BUTTON"
        detourAction.text = if (MonitorStatus.detourMuted) "RESUME OFF-TRACK ALERTS" else "MUTE CURRENT DETOUR"
        detourAction.isEnabled = MonitorStatus.canAcknowledge || MonitorStatus.detourMuted
        if (MonitorStatus.canAcknowledge) previewOverlay.hide()
    }

    private val ticker = object : Runnable {
        override fun run() {
            val details = listOfNotNull(MonitorStatus.routeName,
                MonitorStatus.distance?.let { "${it.roundToInt()} m from saved route" })
            status.text = (listOf(MonitorStatus.message) + details).joinToString("\n")
            updateControlLabels()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onStart() {
        super.onStart()
        runCatching {
            service.connect { ready -> runOnUiThread {
                connected = ready
                test.isEnabled = ready
            } }
        }
        handler.post(ticker)
    }

    override fun onStop() {
        handler.removeCallbacksAndMessages(null)
        previewOverlay.hide()
        runCatching { service.disconnect() }
        connected = false
        test.isEnabled = false
        super.onStop()
    }
}
