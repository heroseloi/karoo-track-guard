package com.trackguard.karoo

import android.content.Context
import android.content.SharedPreferences

object Preferences {
    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences("track_guard", Context.MODE_PRIVATE)

    fun read(context: Context): AlertConfig = prefs(context).let {
        AlertConfig(
            enabled = it.getBoolean("enabled", true),
            thresholdMetres = it.getInt("threshold", 30).coerceIn(15, 150),
            confirmSeconds = it.getInt("confirm", 2).coerceIn(0, 10),
            repeatSeconds = it.getInt("repeat", 5).let { n -> if (n == 0) 0 else n.coerceIn(3, 60) },
            returnChime = it.getBoolean("return", false),
            showBanner = it.getBoolean("banner", true),
            recordingOnly = it.getBoolean("recording", true)
        )
    }

    fun write(context: Context, c: AlertConfig) {
        prefs(context).edit().putBoolean("enabled", c.enabled)
            .putInt("threshold", c.thresholdMetres)
            .putInt("confirm", c.confirmSeconds)
            .putInt("repeat", c.repeatSeconds)
            .putBoolean("return", c.returnChime)
            .putBoolean("banner", c.showBanner)
            .putBoolean("recording", c.recordingOnly).apply()
    }
}

/** Same-process diagnostics; no ride locations or route contents are saved. */
object MonitorStatus {
    @Volatile var message: String = "Waiting for Karoo to start the extension"
    @Volatile var routeName: String? = null
    @Volatile var distance: Double? = null
    @Volatile var canAcknowledge: Boolean = false
    @Volatile var detourMuted: Boolean = false
    // Settings activity and the extension share a process and main thread.
    @Volatile var acknowledge: (() -> Boolean)? = null
    @Volatile var rearm: (() -> Boolean)? = null
}
