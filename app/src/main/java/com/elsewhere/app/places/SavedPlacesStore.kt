package com.elsewhere.app.places

import android.content.Context
import com.elsewhere.app.core.SavedPlace
import com.elsewhere.app.core.decodePlaces
import com.elsewhere.app.core.encodePlaces

/** Keeps saved and recent places on this phone only. Backup is turned off in the manifest. */
class SavedPlacesStore(context: Context) {
    private val prefs = context.getSharedPreferences("places", Context.MODE_PRIVATE)

    fun load(): List<SavedPlace> = read("saved")
    fun save(places: List<SavedPlace>) = write("saved", places)

    fun loadRecent(): List<SavedPlace> = read("recent")
    fun saveRecent(places: List<SavedPlace>) = write("recent", places)

    private fun read(key: String) = decodePlaces(prefs.getString(key, null).orEmpty())
    private fun write(key: String, places: List<SavedPlace>) = prefs.edit().putString(key, encodePlaces(places)).apply()
}
