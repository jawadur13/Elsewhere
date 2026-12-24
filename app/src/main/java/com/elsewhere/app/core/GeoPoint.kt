package com.elsewhere.app.core

import java.math.BigDecimal
import kotlin.math.IEEErem
import kotlin.math.round

data class GeoPoint(val latitude: Double, val longitude: Double) {
    /** Text that parseCoordinates reads back. Never uses exponents such as 1.0E-4. */
    fun asText() = "${plain(latitude)}, ${plain(longitude)}"

    /** Six decimals, about 10 cm. Measured locations come with far more digits than they're worth. */
    fun rounded() = GeoPoint(round(latitude * 1e6) / 1e6, round(longitude * 1e6) / 1e6)

    private fun plain(value: Double) = BigDecimal(value.toString()).toPlainString()
}

/** Dragging a map around the world can push its longitude past 180. */
fun mapPoint(latitude: Double, longitude: Double): GeoPoint =
    GeoPoint(latitude.coerceIn(-90.0, 90.0), longitude.IEEErem(360.0)).rounded()

private val COORDINATES = Regex("""\s*(-?\d+(?:\.\d+)?)(?:\s*,\s*|\s+)(-?\d+(?:\.\d+)?)\s*""")

/** Parses "latitude, longitude" in decimal degrees. Returns null if it is malformed or out of range. */
fun parseCoordinates(text: String): GeoPoint? {
    val (lat, lon) = COORDINATES.matchEntire(text)?.destructured ?: return null
    val point = GeoPoint(lat.toDouble(), lon.toDouble())
    return point.takeIf { it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0 }
}
