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
        assertTrue(line, line.startsWith("11:04 am there, daylight until 4:5"))
    }

    @Test fun darkLineLooksBackThenAhead() {
        val evening = skyLine(tokyo.point, tokyo.zone, now, use24Hour = true)
        assertTrue(evening, evening.startsWith("19:04 there, dark since 16:3"))
        val morning = skyLine(tokyo.point, tokyo.zone, Instant.parse("2026-12-23T19:00:00Z"), use24Hour = true)
        assertTrue(morning, morning.startsWith("04:00 there, dark until 06:4"))
    }

    @Test fun unknownTimeZoneIsNotGuessed() {
        assertEquals("Night there now", skyLine(tokyo.point, null, now, use24Hour = false))
        assertEquals("Daytime there now", skyLine(paris.point, null, now, use24Hour = false))
        assertEquals("Around sunset there now", skyLine(paris.point, null, Instant.parse("2026-12-23T16:00:00Z"), false))
    }

    @Test fun saysHowExactTheFoundLocationIs() {
        assertEquals("Found, exact to about 12 m", accuracyNote(12.4f))
        assertEquals("Found, exact to about 100 m", accuracyNote(100f))
        assertEquals("Only exact to about 850 m. For a closer fix, try again near a window.", accuracyNote(850f))
        assertEquals("Only exact to about 2 km. For a closer fix, try again near a window.", accuracyNote(1_800f))
    }

    @Test fun runningTime() {
        assertEquals("On", runningLabel(59_000))
        assertEquals("On, 12 min", runningLabel(12 * 60_000L))
        assertEquals("On, 1 h 5 min", runningLabel(65 * 60_000L))
    }

    @Test fun sourceSummary() {
        assertEquals("All 4 location sources working", sourcesTitle(emptySet()))
        assertEquals("3 of 4 location sources working", sourcesTitle(setOf("google")))
        assertEquals("Not working: GPS, Google", sourcesDetail(setOf("google", "gps")))
    }
}
