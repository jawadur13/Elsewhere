package com.elsewhere.app.places

import android.content.Context
import com.elsewhere.app.core.SavedPlace
import com.elsewhere.app.core.decodePlaces
import com.elsewhere.app.core.encodePlaces

/** Keeps saved places on this phone only. Backup is turned off in the manifest. */
class SavedPlacesStore(context: Context) {
    private val prefs = context.getSharedPreferences("places", Context.MODE_PRIVATE)

    fun load(): List<SavedPlace> = decodePlaces(prefs.getString("saved", null).orEmpty())

    fun save(places: List<SavedPlace>) = prefs.edit().putString("saved", encodePlaces(places)).apply()
}
