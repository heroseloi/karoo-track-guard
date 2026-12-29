package com.trackguard.karoo

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.extension.KarooExtension
import io.hammerhead.karooext.models.InRideAlert
import io.hammerhead.karooext.models.OnLocationChanged
import io.hammerhead.karooext.models.OnNavigationState
import io.hammerhead.karooext.models.RideState
import kotlin.math.roundToInt

class TrackGuardExtension : KarooExtension("trackguard", "0.2.0") {
    private val main = Handler(Looper.getMainLooper())
    private val system by lazy { KarooSystemService(this) }
    private val engine = AlertEngine()
    private val overlay by lazy { DetourOverlay(this) }
    private var config = AlertConfig()
    private var alive = false
    private var connected = false
    private var ride: RideState? = null
    private var routeId: SavedRouteKey? = null
    private var routeName: String? = null
    private var route: List<GeoPoint> = emptyList()
    private var lastRouteAt: Long? = null
    private var lastLocationAt: Long? = null
    private var distance: Double? = null
    private var routeConsumer: String? = null
    private var routeGeneration = 0
    private var lastSubscriptionAt = 0L

    private fun now(): Long = SystemClock.elapsedRealtime()

    override fun onCreate() {
        super.onCreate()
        alive = true
        config = Preferences.read(this)
        MonitorStatus.acknowledge = { acknowledgeDetour() }
        MonitorStatus.rearm = { rearmAlerts() }
        system.addConsumer<RideState>(
            onError = { post { ride = null; clearTracking() } }
        ) { event -> post {
            val wasRecording = ride is RideState.Recording || ride is RideState.Paused
            ride = event
            // Ending a ride clears a detour; manual pause only suspends it.
            if (event is RideState.Idle && wasRecording) clearTracking(resetDetour = true)
            else if (!eligible()) clearTracking()
            updateStatus(now())
        } }
        system.addConsumer<OnLocationChanged>(
            onError = { post { clearTracking() } }
        ) { event -> post { receiveLocation(event) } }
        subscribeRoute()
        try {
            system.connect { state -> post {
                connected = state
                if (!state) {
                    ride = null
                    // A connection error is not proof the rider selected another
                    // route. Keep the route identity and accepted detour until a
                    // new navigation snapshot arrives; suspend all alarms.
                    lastRouteAt = null
                    clearTracking()
                } else {
                    subscribeRoute()
                }
            } }
        } catch (e: Exception) {
            Log.w(TAG, "Cannot connect to Karoo", e)
        }
        main.post(ticker)
    }

    private fun post(action: () -> Unit) {
        main.post { if (alive) action() }
    }

    private fun subscribeRoute() {
        // Some OS versions provide the navigation snapshot on subscription but
        // fail to push a change when a ride starts. Refresh periodically, without
        // resetting the alarm unless the saved-route geometry actually changes.
        val generation = ++routeGeneration
        routeConsumer?.let { runCatching { system.removeConsumer(it) } }
        lastSubscriptionAt = now()
        routeConsumer = system.addConsumer<OnNavigationState>(
            onError = { post {
                if (generation == routeGeneration) {
                    lastRouteAt = null
                    clearTracking()
                }
            } }
        ) { event -> post {
            if (generation == routeGeneration) {
                lastRouteAt = now()
                setRoute(event.state as? OnNavigationState.NavigationState.NavigatingRoute)
                updateStatus(now())
            }
        } }
    }

    private fun setRoute(state: OnNavigationState.NavigationState.NavigatingRoute?) {
        val newId = state?.let { SavedRouteKey.from(it) }
        if (newId == routeId && (newId == null || route.isNotEmpty())) return
        // Only a genuinely different selected route (or explicit navigation
        // stop) clears the muted-detour latch. Reroute/rejoin updates do not.
        clearTracking(resetDetour = newId != routeId)
        routeId = newId
        routeName = state?.name
        route = if (newId == null) emptyList() else try {
            RouteMath.decode(newId.polyline)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Invalid saved route geometry", e)
            emptyList()
        }
        // Deliberately never use state.rejoinPolyline: it is the calculated detour.
    }

    private fun clearTracking(resetDetour: Boolean = false) {
        if (resetDetour) engine.reset() else engine.suspendTracking()
        lastLocationAt = null
        distance = null
        overlay.hide()
    }

    private fun acknowledgeDetour(): Boolean {
        if (!alive || !engine.acknowledge()) return false
        // No Karoo navigation effect, no reroute toggle, no route mutation.
        overlay.hide()
        updateStatus(now())
        return true
    }

    private fun rearmAlerts(): Boolean {
        if (!alive || !engine.acknowledged) return false
        clearTracking(resetDetour = true)
        updateStatus(now())
        return true
    }

    private fun eligible(): Boolean {
        if (!connected || !config.enabled || route.isEmpty()) return false
        if (!config.recordingOnly) return true
        // Automatic pauses don't silence a rider who stops at a wrong turn.
        return ride is RideState.Recording || (ride as? RideState.Paused)?.auto == true
    }

    private fun routeFresh(time: Long): Boolean =
        lastRouteAt?.let { time - it <= 25_000L } == true

    private fun receiveLocation(event: OnLocationChanged) {
        refreshConfig()
        val time = now()
        if (!eligible() || !routeFresh(time)) return
        val point = GeoPoint(event.lat, event.lng)
        if (!point.valid) {
            clearTracking()
            return
        }
        if (lastLocationAt?.let { time - it < 350 } == true) return
        lastLocationAt = time
        val metres = RouteMath.distanceMetres(point, route)
        distance = metres
        handle(engine.sample(metres, time, config))
        updateStatus(time)
    }

    private fun refreshConfig() {
        val new = Preferences.read(this)
        if (new != config) {
            config = new
            clearTracking(resetDetour = !new.enabled)
        }
    }

    private val ticker = object : Runnable {
        override fun run() {
            if (!alive) return
            refreshConfig()
            val time = now()
            if (connected && time - lastSubscriptionAt >= 8_000L) {
                runCatching { subscribeRoute() }.onFailure { Log.w(TAG, "Route refresh failed", it) }
            }
            if (!eligible() || !routeFresh(time) || lastLocationAt?.let { time - it > 12_000L } != false) {
                clearTracking()
            } else {
                handle(engine.tick(time, config))
            }
            updateStatus(time)
            main.postDelayed(this, 1000L)
        }
    }

    private fun handle(action: AlertAction) {
        if (action == AlertAction.NONE) return
        runCatching {
            when (action) {
                AlertAction.FIRST, AlertAction.REPEAT -> {
                    system.dispatch(Sounds.warning)
                    if (action == AlertAction.FIRST && config.showBanner) {
                        system.dispatch(
                            InRideAlert(
                                id = "trackguard-off-track",
                                icon = R.drawable.ic_trackguard,
                                title = "OFF TRACK",
                                detail = if (overlay.permissionGranted) "Tap MUTE DETOUR to accept"
                                    else "${distance?.roundToInt() ?: config.thresholdMetres} m from saved route",
                                autoDismissMs = 4000L,
                                backgroundColor = R.color.alert_background,
                                textColor = R.color.alert_text
                            )
                        )
                    }
                }
                AlertAction.RETURN -> if (config.returnChime) system.dispatch(Sounds.returned) else Unit
                AlertAction.NONE -> Unit
            }
        }.onFailure { Log.w(TAG, "Karoo alert failed", it) }
    }

    private fun updateStatus(time: Long) {
        val canAcknowledge = eligible() && routeFresh(time) &&
            lastLocationAt?.let { time - it <= 12_000L } == true && engine.alarmActive
        // The small touchable window has no focus and only appears for a
        // currently confirmed, unacknowledged deviation.
        val shown = if (canAcknowledge) overlay.show { acknowledgeDetour() } else {
            overlay.hide()
            false
        }
        MonitorStatus.routeName = routeName
        MonitorStatus.distance = distance
        MonitorStatus.canAcknowledge = canAcknowledge
        MonitorStatus.detourMuted = engine.acknowledged
        MonitorStatus.message = when {
            !config.enabled -> "Disabled"
            !connected -> "Waiting for Karoo system"
            route.isEmpty() -> "Select a saved route on Karoo"
            !routeFresh(time) -> "Waiting for current route data"
            engine.acknowledged -> "Detour accepted — sound muted"
            !eligible() -> "Waiting for ride recording"
            lastLocationAt?.let { time - it <= 12_000L } != true -> "Waiting for location"
            engine.alarmActive && !shown -> "OFF TRACK — mute using settings"
            engine.alarmActive -> "OFF TRACK — tap MUTE DETOUR"
            else -> "Monitoring saved route"
        }
    }

    override fun onDestroy() {
        alive = false
        main.removeCallbacksAndMessages(null)
        runCatching { system.disconnect() }
        clearTracking(resetDetour = true)
        MonitorStatus.acknowledge = null
        MonitorStatus.rearm = null
        MonitorStatus.canAcknowledge = false
        MonitorStatus.detourMuted = false
        MonitorStatus.message = "Extension is not running"
        MonitorStatus.routeName = null
        MonitorStatus.distance = null
        super.onDestroy()
    }

    private companion object { const val TAG = "TrackGuard" }
}

/** Identity of the selected saved route; never incorporates the recalc path. */
data class SavedRouteKey(val polyline: String, val name: String, val reversed: Boolean) {
    companion object {
        fun from(route: OnNavigationState.NavigationState.NavigatingRoute) =
            SavedRouteKey(route.routePolyline, route.name, route.reversed)
    }
}
