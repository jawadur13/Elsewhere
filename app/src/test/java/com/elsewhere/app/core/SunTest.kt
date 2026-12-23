package com.elsewhere.app.core

import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SunTest {
    private val paris = GeoPoint(48.8566, 2.3522)
    private val tokyo = GeoPoint(35.6762, 139.6503)
    private val tromso = GeoPoint(69.6492, 18.9553)

    private fun assertNear(expected: String, actual: Instant?) {
        val gap = Duration.between(Instant.parse(expected), actual!!).abs()
        assertTrue("expected about $expected but was $actual", gap <= Duration.ofMinutes(4))
    }

    @Test fun sunIsNearlyOverheadAtTheEquatorAtEquinoxNoon() =
        assertEquals(90.0, sunElevation(GeoPoint(0.0, 0.0), Instant.parse("2026-03-20T12:07:00Z")), 1.0)

    @Test fun findsNextSunset() =
        assertNear("2026-12-23T15:57:00Z", horizonCrossing(paris, Instant.parse("2026-12-23T10:04:00Z"), forward = true))

    @Test fun findsPreviousSunset() =
        assertNear("2026-12-23T07:32:00Z", horizonCrossing(tokyo, Instant.parse("2026-12-23T10:04:00Z"), forward = false))

    @Test fun findsNextSunrise() =
        assertNear("2026-12-23T21:47:00Z", horizonCrossing(tokyo, Instant.parse("2026-12-23T10:04:00Z"), forward = true))

    @Test fun polarNightHasNoCrossing() =
        assertNull(horizonCrossing(tromso, Instant.parse("2026-12-23T11:00:00Z"), forward = true))

    @Test fun phasesFollowTheSun() {
        assertEquals(SkyPhase.DAY, skyPhase(paris, Instant.parse("2026-12-23T11:30:00Z")))
        assertEquals(SkyPhase.DUSK, skyPhase(paris, Instant.parse("2026-12-23T16:00:00Z")))
        assertEquals(SkyPhase.NIGHT, skyPhase(tokyo, Instant.parse("2026-12-23T10:04:00Z")))
    }
}
