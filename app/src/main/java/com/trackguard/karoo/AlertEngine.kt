package com.trackguard.karoo

data class AlertConfig(
    val enabled: Boolean = true,
    val thresholdMetres: Int = 30,
    val confirmSeconds: Int = 2,
    val repeatSeconds: Int = 5, // 0 = one warning per excursion
    val returnChime: Boolean = false,
    val showBanner: Boolean = true,
    val recordingOnly: Boolean = true
)

enum class AlertAction { NONE, FIRST, REPEAT, RETURN }

/** Pure state machine driven by monotonic milliseconds and fresh location samples. */
class AlertEngine {
    var offTrack = false
        private set
    var acknowledged = false
        private set
    val alarmActive: Boolean get() = offTrack && !acknowledged
    private var exceededAt: Long? = null
    private var samples = 0
    private var belowSamples = 0
    private var lastAlertAt: Long? = null
    private var lastSampleAt: Long? = null

    fun reset() {
        offTrack = false
        acknowledged = false
        exceededAt = null
        samples = 0
        belowSamples = 0
        lastAlertAt = null
        lastSampleAt = null
    }

    /** Mute only a confirmed deviation, never the entire ride. */
    fun acknowledge(): Boolean {
        if (!alarmActive) return false
        acknowledged = true
        lastAlertAt = null
        return true
    }

    /** Keep an accepted detour through a temporary loss of telemetry or pause. */
    fun suspendTracking() {
        if (!acknowledged) {
            reset()
            return
        }
        // Acknowledge stays latched until we have two fresh rejoin fixes
        // or the service explicitly resets for a new route/ride.
        exceededAt = null
        samples = 0
        belowSamples = 0
        lastAlertAt = null
        lastSampleAt = null
    }

    fun sample(distance: Double, now: Long, config: AlertConfig): AlertAction {
        if (!config.enabled) {
            reset()
            return AlertAction.NONE
        }
        if (!distance.isFinite() || distance < 0) {
            suspendTracking()
            return AlertAction.NONE
        }
        if (lastSampleAt?.let { now < it || now - it > 12_000 } == true) suspendTracking()
        // Ignore bursts of duplicate callbacks; separate location samples by >=250 ms.
        if (lastSampleAt?.let { now - it < 250 } == true) return AlertAction.NONE
        lastSampleAt = now
        if (!offTrack) {
            if (distance < config.thresholdMetres) {
                exceededAt = null
                samples = 0
            } else {
                if (exceededAt == null) exceededAt = now
                samples++
                if (samples >= 2 && now - exceededAt!! >= config.confirmSeconds * 1000L) {
                    offTrack = true
                    lastAlertAt = now
                    return AlertAction.FIRST
                }
            }
        } else {
            // Hysteresis avoids repeatedly starting/stopping near the boundary.
            val exitDistance = config.thresholdMetres * 0.65
            if (distance <= exitDistance) {
                belowSamples++
                if (belowSamples >= 2) {
                    reset()
                    return AlertAction.RETURN
                }
            } else {
                belowSamples = 0
            }
        }
        return tick(now, config)
    }

    fun tick(now: Long, config: AlertConfig): AlertAction {
        if (!config.enabled) {
            reset()
            return AlertAction.NONE
        }
        if (lastSampleAt?.let { now < it || now - it > 12_000 } != false) {
            suspendTracking()
            return AlertAction.NONE
        }
        if (acknowledged) return AlertAction.NONE
        val last = lastAlertAt ?: return AlertAction.NONE
        if (offTrack && belowSamples == 0 && config.repeatSeconds > 0 &&
            now - last >= config.repeatSeconds * 1000L) {
            lastAlertAt = now
            return AlertAction.REPEAT
        }
        return AlertAction.NONE
    }
}
