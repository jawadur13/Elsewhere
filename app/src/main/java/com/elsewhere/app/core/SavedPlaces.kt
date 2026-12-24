package com.elsewhere.app.core

/** A place the user saved. Without a name of its own it's labelled by its city or coordinates. */
data class SavedPlace(val point: GeoPoint, val name: String? = null) {
    val label: String
        get() = name ?: QUICK_PLACES.firstOrNull { it.point.isSameSpot(point) }?.name ?: point.asText()
}

private const val MAX_NAME = 40

fun List<SavedPlace>.at(point: GeoPoint): SavedPlace? = firstOrNull { it.point.isSameSpot(point) }

fun List<SavedPlace>.saving(point: GeoPoint): List<SavedPlace> =
    if (at(point) != null) this else listOf(SavedPlace(point)) + this

/** Saves a place with a name. If the spot is already saved, a new name replaces the old one. */
fun List<SavedPlace>.adding(point: GeoPoint, name: String): List<SavedPlace> =
    saving(point).let { if (name.isBlank()) it else it.renaming(point, name) }

fun List<SavedPlace>.removing(point: GeoPoint): List<SavedPlace> = filterNot { it.point.isSameSpot(point) }

/** An empty name goes back to the automatic label. */
fun List<SavedPlace>.renaming(point: GeoPoint, name: String): List<SavedPlace> {
    val clean = name.trim().replace(Regex("""\s+"""), " ").take(MAX_NAME).trim().ifEmpty { null }
    return map { if (it.point.isSameSpot(point)) it.copy(name = clean) else it }
}

fun List<SavedPlace>.titleOf(point: GeoPoint): String = at(point)?.name ?: placeTitle(point)

/** You're in Tokyo, but at a place with a name of your own or at bare coordinates. */
fun List<SavedPlace>.leadFor(point: GeoPoint): String =
    if (at(point)?.name == null && placeAt(point) != null) "Your phone thinks you’re in" else "Your phone thinks you’re at"

/** One place per line: coordinates, then a tab and the name if it has one. */
fun encodePlaces(places: List<SavedPlace>): String =
    places.joinToString("\n") { it.point.asText() + (it.name?.let { name -> "\t$name" } ?: "") }

fun decodePlaces(text: String): List<SavedPlace> = text.lines().mapNotNull { line ->
    val parts = line.split('\t', limit = 2)
    parseCoordinates(parts[0])?.let { SavedPlace(it, parts.getOrNull(1)) }
}
