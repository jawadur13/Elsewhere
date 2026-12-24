package com.elsewhere.app.core

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LabelsTest {
    private val now = Instant.parse("2026-12-23T10:04:00Z")
    private val paris = QUICK_PLACES.first { it.name == "Paris" }
    private val tokyo = QUICK_PLACES.first { it.name == "Tokyo" }

    @Test fun recognisesPlacesInTheSameCity() {
        assertEquals(tokyo, placeAt(GeoPoint(35.6762, 139.6503)))
        assertEquals(tokyo, placeAt(GeoPoint(35.70, 139.75)))
        assertNull(placeAt(GeoPoint(34.6937, 135.5023)))
    }

    @Test fun findsPlacesAcrossTheDateLine() {
        val fiji = Place("Test", GeoPoint(-17.0, 179.99), ZoneId.of("Pacific/Fiji"))
        assertEquals(fiji, placeAt(GeoPoint(-17.0, -179.99), listOf(fiji)))
    }

    @Test fun titleFallsBackToCoordinates() {
        assertEquals("Paris", placeTitle(paris.point))
        assertEquals("33.8600° S\n151.2000° E", placeTitle(GeoPoint(-33.86, 151.2), emptyList()))
    }

    @Test fun daylightLineUsesTheTimeThere() {
        val line = skyLine(paris.point, paris.zone, now, use24Hour = false)
        assertTrue(line, line.startsWith("11:04 am there, sunset at 4:5"))
    }

    @Test fun darkLineLooksBackThenAhead() {
        val evening = skyLine(tokyo.point, tokyo.zone, now, use24Hour = true)
        assertTrue(evening, evening.startsWith("19:04 there, sun went down at 16:3"))
        val morning = skyLine(tokyo.point, tokyo.zone, Instant.parse("2026-12-23T19:00:00Z"), use24Hour = true)
        assertTrue(morning, morning.startsWith("04:00 there, sunrise at 06:4"))
    }

    @Test fun unknownTimeZoneIsNotGuessed() {
        assertEquals("It’s night there", skyLine(tokyo.point, null, now, use24Hour = false))
        assertEquals("It’s daytime there", skyLine(paris.point, null, now, use24Hour = false))
        assertEquals("The sun’s going down there", skyLine(paris.point, null, Instant.parse("2026-12-23T16:00:00Z"), false))
    }

    @Test fun saysHowExactTheFoundLocationIs() {
        assertEquals("Got it, give or take 12 m", accuracyNote(12.4f))
        assertEquals("Got it, give or take 100 m", accuracyNote(100f))
        assertEquals("This could be off by 850 m. Try again near a window to get closer.", accuracyNote(850f))
        assertEquals("This could be off by 2 km. Try again near a window to get closer.", accuracyNote(1_800f))
    }

    @Test fun runningTime() {
        assertEquals("On", runningLabel(59_000))
        assertEquals("On for 12 min", runningLabel(12 * 60_000L))
        assertEquals("On for 1 h 5 min", runningLabel(65 * 60_000L))
    }

    @Test fun routeSummary() {
        assertEquals("850 m, about 10 min", routeLine(850.0, 5.0))
        assertEquals("3.2 km, about 38 min", routeLine(3_200.0, 5.0))
        assertEquals("120 km, about 3 h", routeLine(120_000.0, 40.0))
        assertEquals("50 m, under a minute", routeLine(50.0, 5.0))
    }

    @Test fun timerText() {
        assertEquals("Stops in under a minute", stopsIn(20_000))
        assertEquals("Stops in 12 min", stopsIn(11 * 60_000L + 5_000))
        assertEquals("Stops in 1 h 5 min", stopsIn(65 * 60_000L))
        assertEquals("Stops in 2 h", stopsIn(120 * 60_000L))
    }

    @Test fun sourceSummary() {
        assertEquals("It’s working", sourcesTitle(emptySet()))
        assertEquals("Only partly working", sourcesTitle(setOf("google")))
        assertEquals("Couldn’t change Google’s location. Some apps may still see where you really are.", sourcesDetail(setOf("google")))
        assertEquals(
            "Couldn’t change GPS, network location and Google’s location. Some apps may still see where you really are.",
            sourcesDetail(setOf("google", "network", "gps")),
        )
    }
}
