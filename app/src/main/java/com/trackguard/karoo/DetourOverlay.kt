package com.trackguard.karoo

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import kotlin.math.roundToInt

/**
 * A single touch target; no modal dialog, activity launch, navigation
 * commands, accessibility service or interception outside the button.
 * Everything is called on the app's main thread.
 */
class DetourOverlay(private val context: Context) {
    private val windows = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var button: TextView? = null
    private var failed = false

    val shown: Boolean get() = button != null
    val permissionGranted: Boolean get() =
        runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)

    fun show(onAcknowledge: () -> Unit): Boolean {
        if (!permissionGranted) {
            hide()
            failed = false
            return false
        }
        if (button != null) return true
        // Avoid retrying addView with every GPS update after a platform denial.
        if (failed) return false
        val view = TextView(context).apply {
            text = "MUTE DETOUR"
            textSize = 17f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            contentDescription = "Acknowledge intentional detour and mute Track Guard"
            background = GradientDrawable().apply {
                setColor(Color.rgb(159, 46, 28))
                setStroke(dp(2), Color.rgb(255, 195, 115))
                cornerRadius = dp(12).toFloat()
            }
            elevation = dp(5).toFloat()
            isClickable = true
            setOnClickListener { onAcknowledge() }
        }
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        val params = WindowManager.LayoutParams(
            dp(176), dp(56), type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(64)
            title = "Track Guard detour acknowledgement"
        }
        return try {
            windows.addView(view, params)
            button = view
            true
        } catch (e: Exception) {
            failed = true
            Log.w("TrackGuard", "Could not show acknowledgement button", e)
            false
        }
    }

    fun hide() {
        button?.let { view ->
            // Remove synchronously so touches on Karoo immediately resume.
            runCatching { windows.removeViewImmediate(view) }
                .onFailure { Log.w("TrackGuard", "Could not remove acknowledgement button", it) }
        }
        button = null
        failed = false
    }

    private fun dp(value: Int): Int =
        (value * context.resources.displayMetrics.density).roundToInt()
}
