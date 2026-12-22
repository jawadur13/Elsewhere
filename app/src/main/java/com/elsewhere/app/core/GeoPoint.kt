package com.elsewhere.app.core

data class GeoPoint(val latitude: Double, val longitude: Double)

private val COORDINATES = Regex("""\s*(-?\d+(?:\.\d+)?)(?:\s*,\s*|\s+)(-?\d+(?:\.\d+)?)\s*""")

/** Parses "latitude, longitude" in decimal degrees. Returns null if it is malformed or out of range. */
fun parseCoordinates(text: String): GeoPoint? {
    val (lat, lon) = COORDINATES.matchEntire(text)?.destructured ?: return null
    val point = GeoPoint(lat.toDouble(), lon.toDouble())
    return point.takeIf { it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0 }
}
