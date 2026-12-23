package com.elsewhere.app.core

import java.time.ZoneId
import java.util.Locale
import kotlin.math.IEEErem
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot

data class Place(val name: String, val point: GeoPoint, val zone: ZoneId)

private fun place(name: String, latitude: Double, longitude: Double, zone: String) =
    Place(name, GeoPoint(latitude, longitude), ZoneId.of(zone))

val QUICK_PLACES = listOf(
    place("Tokyo", 35.6762, 139.6503, "Asia/Tokyo"),
    place("Paris", 48.8566, 2.3522, "Europe/Paris"),
    place("New York", 40.7128, -74.0060, "America/New_York"),
    place("London", 51.5074, -0.1278, "Europe/London"),
    place("Istanbul", 41.0082, 28.9784, "Europe/Istanbul"),
    place("Dubai", 25.2048, 55.2708, "Asia/Dubai"),
    place("Singapore", 1.3521, 103.8198, "Asia/Singapore"),
    place("Sydney", -33.8688, 151.2093, "Australia/Sydney"),
    place("Cairo", 30.0444, 31.2357, "Africa/Cairo"),
    place("São Paulo", -23.5505, -46.6333, "America/Sao_Paulo"),
)

/** The known place whose centre is within about 20 km of the point. */
fun placeAt(point: GeoPoint, places: List<Place> = QUICK_PLACES): Place? = places.firstOrNull {
    distanceKm(it.point, point) < 20
}

/** True within about 50 metres. */
fun GeoPoint.isSameSpot(other: GeoPoint): Boolean = distanceKm(this, other) < 0.05

/** Accurate enough for short distances only. */
private fun distanceKm(a: GeoPoint, b: GeoPoint): Double {
    val north = a.latitude - b.latitude
    val east = (a.longitude - b.longitude).IEEErem(360.0) * cos(Math.toRadians(b.latitude))
    return hypot(north, east) * 111.2
}

fun placeTitle(point: GeoPoint, places: List<Place> = QUICK_PLACES): String =
    placeAt(point, places)?.name ?: "${degrees(point.latitude, 'N', 'S')}\n${degrees(point.longitude, 'E', 'W')}"

private fun degrees(value: Double, positive: Char, negative: Char) =
    String.format(Locale.ROOT, "%.4f° %c", abs(value), if (value < 0) negative else positive)
