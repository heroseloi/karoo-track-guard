package com.trackguard.karoo

import io.hammerhead.karooext.models.OnNavigationState
import org.junit.Assert.*
import org.junit.Test

class DetourTest {
    private val config = AlertConfig()
    private fun confirmed() = AlertEngine().apply {
        assertEquals(AlertAction.NONE, sample(35.0, 0, config))
        assertEquals(AlertAction.FIRST, sample(40.0, 2000, config))
    }

    @Test fun acknowledgementSilencesAllRepeatsUntilRejoin() {
        val engine = confirmed()
        assertTrue(engine.alarmActive)
        assertTrue(engine.acknowledge())
        assertFalse(engine.alarmActive)
        assertTrue(engine.acknowledged)
        assertTrue(engine.offTrack)
        assertFalse(engine.acknowledge())
        assertEquals(AlertAction.NONE, engine.tick(7000, config))
        assertEquals(AlertAction.NONE, engine.sample(80.0, 8000, config))
        assertEquals(AlertAction.NONE, engine.sample(200.0, 9000, config))
        assertEquals(AlertAction.NONE, engine.tick(14000, config))
        assertEquals(AlertAction.NONE, engine.sample(18.0, 15000, config))
        assertEquals(AlertAction.RETURN, engine.sample(12.0, 16000, config))
        assertFalse(engine.acknowledged)
        assertFalse(engine.offTrack)
        assertEquals(AlertAction.NONE, engine.sample(40.0, 17000, config))
        assertEquals(AlertAction.FIRST, engine.sample(50.0, 19000, config))
        assertTrue(engine.alarmActive)
    }

    @Test fun cannotMuteBeforeConfirmedDeviation() {
        val engine = AlertEngine()
        assertFalse(engine.acknowledge())
        engine.sample(40.0, 0, config)
        assertFalse(engine.acknowledge())
        assertEquals(AlertAction.FIRST, engine.sample(42.0, 2000, config))
    }

    @Test fun acknowledgedDetourSurvivesGpsLossAndManualPause() {
        val engine = confirmed()
        engine.acknowledge()
        assertEquals(AlertAction.NONE, engine.tick(30000, config))
        assertTrue(engine.acknowledged)
        engine.suspendTracking()
        assertEquals(AlertAction.NONE, engine.sample(300.0, 40000, config))
        assertEquals(AlertAction.NONE, engine.sample(200.0, 42000, config))
        assertFalse(engine.alarmActive)
        assertEquals(AlertAction.NONE, engine.sample(18.0, 43000, config))
        // Two fresh near-track samples are required; stale one does not count.
        engine.suspendTracking()
        assertEquals(AlertAction.NONE, engine.sample(15.0, 50000, config))
        assertEquals(AlertAction.RETURN, engine.sample(12.0, 51000, config))
        assertFalse(engine.acknowledged)
    }

    @Test fun newRouteEndRideOrManualRearmClearsAcknowledgement() {
        val engine = confirmed()
        engine.acknowledge()
        engine.reset()
        assertFalse(engine.acknowledged)
        assertFalse(engine.offTrack)
        assertEquals(AlertAction.NONE, engine.sample(60.0, 20000, config))
        assertEquals(AlertAction.FIRST, engine.sample(60.0, 22000, config))
    }

    @Test fun nativeRejoinPathUpdatesDoNotChangeSelectedRouteIdentity() {
        val original = OnNavigationState.NavigationState.NavigatingRoute(
            routePolyline = "saved track",
            routeDistance = 25000.0,
            rejoinPolyline = null,
            rejoinDistance = null,
            name = "Morning ride",
            reversed = false,
            breadcrumb = false,
            pois = emptyList()
        )
        val recalculated = original.copy(rejoinPolyline = "new detour 1", rejoinDistance = 800.0)
        val recalculatedAgain = original.copy(rejoinPolyline = "new detour 2", rejoinDistance = 5000.0)
        val key = SavedRouteKey.from(original)
        assertEquals(key, SavedRouteKey.from(recalculated))
        assertEquals(key, SavedRouteKey.from(recalculatedAgain))
        // Toggling native rerouting / breadcrumb has no effect on Track Guard's
        // selected route identity or acknowledged detour.
        assertEquals(key, SavedRouteKey.from(original.copy(breadcrumb = true)))
        assertNotEquals(key, SavedRouteKey.from(original.copy(routePolyline = "another saved track")))
        assertNotEquals(key, SavedRouteKey.from(original.copy(name = "Another route")))
        assertNotEquals(key, SavedRouteKey.from(original.copy(reversed = true)))
    }

    @Test fun disablingAlarmClearsDetour() {
        val engine = confirmed()
        engine.acknowledge()
        assertEquals(AlertAction.NONE, engine.tick(3000, config.copy(enabled = false)))
        assertFalse(engine.acknowledged)
        assertFalse(engine.offTrack)
    }
}
