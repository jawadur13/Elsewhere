package com.elsewhere.app.places

import android.os.SystemClock
import com.elsewhere.app.core.GeoPoint
import com.elsewhere.app.core.mapPoint
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.log2
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException

data class FoundPlace(val name: String, val detail: String, val point: GeoPoint, val zoom: Double)

/**
 * Finds places by name with OpenStreetMap's free search. Its rules: say which app is asking, no more
 * than one search a second, and no searching while the user is still typing.
 */
object PlaceSearch {
    private const val ADDRESS = "https://nominatim.openstreetmap.org/search?format=jsonv2&limit=6&q="
    private val oneAtATime = Mutex()
    private var lastAt = 0L

    /** Throws IOException if the search couldn't be done. */
    suspend fun find(text: String): List<FoundPlace> = oneAtATime.withLock {
        delay(lastAt + 1_000 - SystemClock.elapsedRealtime())
        try {
            withContext(Dispatchers.IO) { parsePlaces(fetch(text.trim())) }
        } catch (e: JSONException) {
            throw IOException(e)
        } finally {
            lastAt = SystemClock.elapsedRealtime()
        }
    }

    private fun fetch(text: String): String {
        val connection = URL(ADDRESS + URLEncoder.encode(text, "UTF-8")).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 15_000
        connection.setRequestProperty("User-Agent", "Elsewhere Android app")
        connection.setRequestProperty("Accept-Language", Locale.getDefault().toLanguageTag())
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${connection.responseCode}")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}

fun parsePlaces(json: String): List<FoundPlace> {
    val entries = JSONArray(json)
    return (0 until entries.length()).mapNotNull { i ->
        val entry = entries.getJSONObject(i)
        val lat = entry.optString("lat").toDoubleOrNull()?.takeIf { it in -90.0..90.0 } ?: return@mapNotNull null
        val lon = entry.optString("lon").toDoubleOrNull()?.takeIf { it in -180.0..180.0 } ?: return@mapNotNull null
        val parts = entry.optString("display_name").split(", ")
        val short = entry.optString("name")
        // An address without a name of its own starts with a house number, which means little alone.
        val used = if (short.isNotEmpty() && parts.first() == short) 1 else if (short.isNotEmpty()) 0 else 2
        val box = entry.optJSONArray("boundingbox")?.let { b -> (0 until b.length()).mapNotNull { b.optString(it).toDoubleOrNull() } }
        FoundPlace(
            name = short.ifEmpty { parts.take(2).joinToString() },
            detail = parts.drop(used).joinToString(),
            point = mapPoint(lat, lon),
            zoom = if (box?.size == 4) zoomFor(box[0], box[1], box[2], box[3]) else 14.0,
        )
    }
}

/** The map zoom that fits an area on a phone screen, from the whole world (2) to a building (17). */
fun zoomFor(south: Double, north: Double, west: Double, east: Double): Double {
    val span = maxOf(north - south, east - west)
    return if (span <= 0) 17.0 else (log2(360 / span)).coerceIn(2.0, 17.0)
}
