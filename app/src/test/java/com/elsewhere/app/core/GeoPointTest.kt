package com.elsewhere.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GeoPointTest {
    @Test fun parsesCommaSeparated() =
        assertEquals(GeoPoint(35.6762, 139.6503), parseCoordinates(" 35.6762, 139.6503 "))

    @Test fun parsesSpaceSeparatedNegatives() =
        assertEquals(GeoPoint(-33.86, -151.2), parseCoordinates("-33.86 -151.2"))

    @Test fun acceptsLimits() =
        assertEquals(GeoPoint(-90.0, 180.0), parseCoordinates("-90,180"))

    @Test fun textReadsBackAsTheSamePoint() =
        listOf(GeoPoint(35.6762, 139.6503), GeoPoint(-0.0001, 0.00002), GeoPoint(-90.0, 180.0))
            .forEach { assertEquals(it, parseCoordinates(it.asText())) }

    @Test fun rejectsOutOfRange() {
        assertNull(parseCoordinates("90.1, 0"))
        assertNull(parseCoordinates("0, 180.1"))
    }

    @Test fun rejectsMalformedText() {
        listOf("", "35.6", "abc, 12", "1,2,3", "NaN, 0").forEach { assertNull(it, parseCoordinates(it)) }
    }

    @Test fun mapPointsStayOnTheGlobe() {
        assertEquals(GeoPoint(35.6762, 139.6503), mapPoint(35.67620000001, 139.6503))
        assertEquals(GeoPoint(10.0, -170.0), mapPoint(10.0, 190.0))
        assertEquals(GeoPoint(10.0, 170.0), mapPoint(10.0, -550.0))
        assertEquals(GeoPoint(90.0, 0.0), mapPoint(95.0, 360.0))
    }
}
