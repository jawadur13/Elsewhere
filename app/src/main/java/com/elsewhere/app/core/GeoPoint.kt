package com.elsewhere.app.core

import java.math.BigDecimal

data class GeoPoint(val latitude: Double, val longitude: Double) {
    /** Text that parseCoordinates reads back. Never uses exponents such as 1.0E-4. */
    fun asText() = "${plain(latitude)}, ${plain(longitude)}"

    private fun plain(value: Double) = BigDecimal(value.toString()).toPlainString()
}

private val COORDINATES = Regex("""\s*(-?\d+(?:\.\d+)?)(?:\s*,\s*|\s+)(-?\d+(?:\.\d+)?)\s*""")

/** Parses "latitude, longitude" in decimal degrees. Returns null if it is malformed or out of range. */
fun parseCoordinates(text: String): GeoPoint? {
    val (lat, lon) = COORDINATES.matchEntire(text)?.destructured ?: return null
    val point = GeoPoint(lat.toDouble(), lon.toDouble())
    return point.takeIf { it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0 }
}
