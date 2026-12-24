package com.elsewhere.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteTest {
    private val a = GeoPoint(0.0, 0.0)
    private val b = GeoPoint(0.0, 0.01) // About 1112 m east of a.
    private val c = GeoPoint(0.01, 0.01) // About 1112 m north of b.

    @Test fun measuresDistanceAndDirection() {
        assertEquals(1112.0, metersBetween(a, b), 1.0)
        assertEquals(343_500.0, metersBetween(GeoPoint(48.8566, 2.3522), GeoPoint(51.5074, -0.1278)), 1_000.0) // Paris to London
        assertEquals(90f, bearing(a, b), 0.1f)
        assertEquals(0f, bearing(b, c), 0.1f)
        assertEquals(270f, bearing(b, a), 0.1f)
    }

    @Test fun movesAlongTheLegsInOrder() {
        val route = Route(listOf(a, b, c), kmh = 36.0, repeat = false)
        val leg = metersBetween(a, b)
        assertEquals(Fix(a, 10f, 90f), route.fixAt(0.0))
        assertEquals(0.005, route.fixAt(leg / 2).point.longitude, 1e-5)
        val north = route.fixAt(leg * 1.5)
        assertEquals(0.005, north.point.latitude, 1e-5)
        assertEquals(0f, north.bearing, 0.1f)
    }

    @Test fun stopsAtTheEnd() {
        val route = Route(listOf(a, b), 36.0, repeat = false)
        assertFalse(route.hasArrived(route.meters - 1))
        assertTrue(route.hasArrived(route.meters + 5_000))
        assertEquals(Fix(b, 0f, 90f), route.fixAt(route.meters + 5_000))
    }

    @Test fun repeatingTurnsBackInsteadOfJumping() {
        val route = Route(listOf(a, b), 36.0, repeat = true)
        val back = route.fixAt(route.meters * 1.25)
        assertEquals(0.0075, back.point.longitude, 1e-5)
        assertEquals(270f, back.bearing, 0.1f)
        assertEquals(a, route.fixAt(route.meters * 2).point)
        assertFalse(route.hasArrived(route.meters * 9))
    }

    @Test fun repeatingAClosedRouteGoesRoundAgain() {
        val route = Route(listOf(a, b, c, a), 36.0, repeat = true)
        assertEquals(route.fixAt(500.0).point, route.fixAt(route.meters + 500).point)
        assertEquals(90f, route.fixAt(route.meters + 500).bearing, 0.1f)
    }

    @Test fun crossesTheDateLineTheShortWay() {
        val route = Route(listOf(GeoPoint(0.0, 179.99), GeoPoint(0.0, -179.99)), 36.0, repeat = false)
        assertEquals(2224.0, route.meters, 2.0)
        assertEquals(-179.995, route.fixAt(route.meters * 0.75).point.longitude, 1e-5)
    }

    @Test fun survivesTwoDotsInTheSameSpot() {
        assertEquals(a, Route(listOf(a, a), 5.0, repeat = true).fixAt(10.0).point)
        assertEquals(b, Route(listOf(a, a, b, b), 5.0, repeat = false).fixAt(9_999.0).point)
    }

    @Test fun pausingHoldsTheSpot() {
        val moving = RouteRun(Route(listOf(a, b), 36.0, repeat = false), movingSince = 1_000)
        assertEquals(100.0, moving.travelled(11_000), 0.001) // 10 s at 10 m/s
        val paused = moving.pause(11_000)
        assertEquals(100.0, paused.travelled(500_000), 0.001)
        assertEquals(0f, paused.fix(500_000).speed)
        val resumed = paused.resume(500_000)
        assertEquals(150.0, resumed.travelled(505_000), 0.001)
        assertEquals(10f, resumed.fix(505_000).speed)
        assertEquals(paused, paused.pause(600_000))
        assertEquals(resumed, resumed.resume(600_000))
    }
}
