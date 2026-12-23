package com.elsewhere.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedPlacesTest {
    private val office = GeoPoint(23.7806, 90.4070)
    private val home = GeoPoint(23.8103, 90.4125)
    private val tokyo = QUICK_PLACES.first { it.name == "Tokyo" }.point

    @Test fun newestPlaceComesFirst() =
        assertEquals(listOf(home, office), emptyList<SavedPlace>().saving(office).saving(home).map { it.point })

    @Test fun savingTheSameSpotTwiceKeepsItsName() {
        val named = emptyList<SavedPlace>().saving(office).renaming(office, "Office")
        assertEquals(named, named.saving(GeoPoint(23.78061, 90.40701)))
    }

    @Test fun nearbySpotsAreDifferentPlaces() =
        assertEquals(2, emptyList<SavedPlace>().saving(office).saving(GeoPoint(23.7816, 90.4070)).size)

    @Test fun removes() =
        assertEquals(listOf(home), emptyList<SavedPlace>().saving(office).saving(home).removing(office).map { it.point })

    @Test fun renamingCleansTheText() {
        val saved = emptyList<SavedPlace>().saving(office)
        assertEquals("My office", saved.renaming(office, "  My\n\toffice ").first().name)
        assertEquals(40, saved.renaming(office, "x".repeat(60)).first().name!!.length)
        assertNull(saved.renaming(office, "Office").renaming(office, "   ").first().name)
    }

    @Test fun labels() {
        val saved = emptyList<SavedPlace>().saving(office).saving(tokyo)
        assertEquals(listOf("Tokyo", "23.7806, 90.407"), saved.map { it.label })
        assertEquals("Office", saved.renaming(office, "Office").last().label)
    }

    @Test fun aSpotNearACityCentreIsNotLabelledAsTheCity() =
        assertEquals("35.7, 139.75", SavedPlace(GeoPoint(35.70, 139.75)).label)

    @Test fun titlesUseTheSavedName() {
        val saved = emptyList<SavedPlace>().saving(office).renaming(office, "Office")
        assertEquals("Office", saved.titleOf(office))
        assertEquals("Tokyo", saved.titleOf(tokyo))
    }

    @Test fun survivesStorage() {
        val saved = emptyList<SavedPlace>().saving(office).renaming(office, "অফিস, 2nd floor").saving(tokyo)
        assertEquals(saved, decodePlaces(encodePlaces(saved)))
        assertTrue(decodePlaces("").isEmpty())
    }

    @Test fun skipsDamagedLines() =
        assertEquals(listOf(SavedPlace(home, "Home")), decodePlaces("rubbish\n99,0\tBad\n23.8103,90.4125\tHome\n"))
}
