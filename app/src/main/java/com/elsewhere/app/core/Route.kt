package com.elsewhere.app.core

import kotlin.math.IEEErem
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Where the phone should say it is. Speed is in metres per second, bearing in degrees from north. */
data class Fix(val point: GeoPoint, val speed: Float = 0f, val bearing: Float = 0f)

fun metersBetween(a: GeoPoint, b: GeoPoint): Double {
    val north = Math.toRadians(b.latitude - a.latitude)
    val east = Math.toRadians(b.longitude - a.longitude)
    val h = sin(north / 2).pow(2) +
        cos(Math.toRadians(a.latitude)) * cos(Math.toRadians(b.latitude)) * sin(east / 2).pow(2)
    return 2 * 6_371_000.0 * asin(sqrt(h.coerceAtMost(1.0)))
}

fun bearing(from: GeoPoint, to: GeoPoint): Float {
    val lat1 = Math.toRadians(from.latitude)
    val lat2 = Math.toRadians(to.latitude)
    val east = Math.toRadians(to.longitude - from.longitude)
    val angle = atan2(sin(east) * cos(lat2), cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(east))
    return ((Math.toDegrees(angle) + 360) % 360).toFloat()
}

/**
 * Straight lines between dots, followed at one speed. A repeating route never jumps: it goes round
 * again if it ends where it began, and otherwise turns back.
 */
class Route(val points: List<GeoPoint>, val kmh: Double, val repeat: Boolean) {
    private val legs = points.zipWithNext(::metersBetween)
    private val closed = points.first().isSameSpot(points.last())
    val meters = legs.sum()

    fun hasArrived(travelled: Double) = !repeat && travelled >= meters

    private fun isGoingBack(travelled: Double) = repeat && !closed && meters > 0 && travelled % (2 * meters) > meters

    /** Metres along the line from the first dot. */
    fun progressAt(travelled: Double): Double = when {
        meters <= 0 -> 0.0
        !repeat -> travelled.coerceAtMost(meters)
        closed -> travelled % meters
        isGoingBack(travelled) -> 2 * meters - travelled % (2 * meters)
        else -> travelled % (2 * meters)
    }

    fun fixAt(travelled: Double): Fix {
        if (meters <= 0) return Fix(points.first())
        var left = progressAt(travelled)
        var leg = legs.indexOfLast { it > 0 }
        var share = 1.0
        for (i in legs.indices) {
            if (legs[i] > 0 && left <= legs[i]) {
                leg = i
                share = left / legs[i]
                break
            }
            left -= legs[i]
        }
        val from = points[leg]
        val to = points[leg + 1]
        val east = (to.longitude - from.longitude).IEEErem(360.0)
        val point = mapPoint(from.latitude + (to.latitude - from.latitude) * share, from.longitude + east * share)
        val ahead = bearing(from, to)
        return Fix(
            point,
            speed = if (hasArrived(travelled)) 0f else (kmh / 3.6).toFloat(),
            bearing = if (isGoingBack(travelled)) (ahead + 180) % 360 else ahead,
        )
    }
}

/** Follows a route by the clock, so a late update never slows it down. Times are in milliseconds. */
data class RouteRun(val route: Route, val movingSince: Long?, private val movedBefore: Long = 0) {
    private fun moved(now: Long) = movedBefore + (movingSince?.let { now - it } ?: 0)

    fun travelled(now: Long): Double = moved(now) / 1000.0 * route.kmh / 3.6

    fun pause(now: Long) = if (movingSince == null) this else copy(movingSince = null, movedBefore = moved(now))

    fun resume(now: Long) = if (movingSince != null) this else copy(movingSince = now)

    fun fix(now: Long): Fix = route.fixAt(travelled(now)).let { if (movingSince == null) it.copy(speed = 0f) else it }
}
