package com.trackguard.karoo

import org.junit.Assert.*
import org.junit.Test

class AlertEngineTest {
    private val config = AlertConfig()
    @Test fun confirmsAndRepeatsThenReturns() {
        val e = AlertEngine()
        assertEquals(AlertAction.NONE, e.sample(31.0, 0, config))
        assertEquals(AlertAction.NONE, e.sample(42.0, 1000, config))
        assertEquals(AlertAction.FIRST, e.sample(45.0, 2000, config))
        assertTrue(e.offTrack)
        assertEquals(AlertAction.NONE, e.tick(6999, config))
        assertEquals(AlertAction.REPEAT, e.tick(7000, config))
        assertEquals(AlertAction.NONE, e.sample(25.0, 8000, config))
        assertTrue(e.offTrack)
        assertEquals(AlertAction.NONE, e.sample(15.0, 9000, config))
        assertEquals(AlertAction.RETURN, e.sample(12.0, 10000, config))
        assertFalse(e.offTrack)
        assertEquals(AlertAction.NONE, e.tick(15000, config))
    }
    @Test fun ignoresTransientGpsJump() {
        val e = AlertEngine()
        assertEquals(AlertAction.NONE, e.sample(80.0, 0, config))
        assertEquals(AlertAction.NONE, e.sample(2.0, 1000, config))
        assertFalse(e.offTrack)
    }
    @Test fun onceMode() {
        val e = AlertEngine()
        val once = config.copy(confirmSeconds = 0, repeatSeconds = 0)
        e.sample(40.0, 0, once)
        assertEquals(AlertAction.FIRST, e.sample(50.0, 1000, once))
        assertEquals(AlertAction.NONE, e.tick(6000, once))
        assertTrue(e.offTrack)
    }
    @Test fun staleFixSilencesAlarm() {
        val e = AlertEngine()
        e.sample(40.0, 0, config)
        assertEquals(AlertAction.FIRST, e.sample(40.0, 2000, config))
        assertEquals(AlertAction.NONE, e.tick(15000, config))
        assertFalse(e.offTrack)
    }
    @Test fun noRepeatWhileReturning() {
        val e = AlertEngine()
        e.sample(40.0, 0, config)
        e.sample(40.0, 2000, config)
        assertEquals(AlertAction.NONE, e.sample(10.0, 7000, config))
        assertEquals(AlertAction.NONE, e.tick(8000, config))
        assertEquals(AlertAction.RETURN, e.sample(10.0, 9000, config))
    }
    @Test fun disableResets() {
        val e = AlertEngine()
        e.sample(40.0, 0, config)
        e.sample(40.0, 2000, config)
        assertEquals(AlertAction.NONE, e.tick(8000, config.copy(enabled = false)))
        assertFalse(e.offTrack)
    }
    @Test fun duplicateCallbacksDoNotConfirm() {
        val e = AlertEngine()
        val quick = config.copy(confirmSeconds = 0)
        e.sample(50.0, 0, quick)
        assertEquals(AlertAction.NONE, e.sample(50.0, 20, quick))
        assertEquals(AlertAction.FIRST, e.sample(50.0, 1000, quick))
    }
}
