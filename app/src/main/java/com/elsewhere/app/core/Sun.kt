package com.elsewhere.app.core

import java.time.Instant
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

enum class SkyPhase { DAY, DUSK, NIGHT }

/** The sun's height above the horizon in degrees, using the low-precision almanac formula. */
fun sunElevation(point: GeoPoint, at: Instant): Double {
    val days = at.toEpochMilli() / 86_400_000.0 - 10_957.5 // since 2000-01-01 12:00 UTC
    val anomaly = Math.toRadians(357.529 + 0.98560028 * days)
    val longitude = Math.toRadians(280.459 + 0.98564736 * days + 1.915 * sin(anomaly) + 0.020 * sin(2 * anomaly))
    val tilt = Math.toRadians(23.439 - 0.00000036 * days)
    val rightAscension = atan2(cos(tilt) * sin(longitude), cos(longitude))
    val declination = asin(sin(tilt) * sin(longitude))
    val hourAngle = Math.toRadians(280.46061837 + 360.98564736629 * days + point.longitude) - rightAscension
    val latitude = Math.toRadians(point.latitude)
    return Math.toDegrees(
        asin(sin(latitude) * sin(declination) + cos(latitude) * cos(declination) * cos(hourAngle)),
    )
}

fun skyPhase(point: GeoPoint, at: Instant): SkyPhase {
    val elevation = sunElevation(point, at)
    return when {
        elevation >= 4 -> SkyPhase.DAY
        elevation >= -8 -> SkyPhase.DUSK
        else -> SkyPhase.NIGHT
    }
}

/** True from sunrise to sunset, allowing for the sun's size and refraction. */
fun isSunUp(point: GeoPoint, at: Instant): Boolean = sunElevation(point, at) > -0.833

/** The next or previous sunrise or sunset within 24 hours, or null during polar day or night. */
fun horizonCrossing(point: GeoPoint, from: Instant, forward: Boolean): Instant? {
    val up = isSunUp(point, from)
    val step = if (forward) 600_000L else -600_000L
    var near = from.toEpochMilli()
    repeat(24 * 6) {
        var far = near + step
        if (isSunUp(point, Instant.ofEpochMilli(far)) != up) {
            repeat(10) {
                val middle = (near + far) / 2
                if (isSunUp(point, Instant.ofEpochMilli(middle)) == up) near = middle else far = middle
            }
            return Instant.ofEpochMilli(far)
        }
        near = far
    }
    return null
}
