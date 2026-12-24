package com.elsewhere.app.places

import com.elsewhere.app.core.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceSearchTest {
    private val coxsBazar = """[{"lat":"21.4420039","lon":"91.9812464","name":"Cox's Bazar District",
        "display_name":"Cox's Bazar District, Chattogram Division, Bangladesh",
        "boundingbox":["20.3679092","21.9837086","91.1296658","92.4294444"]}]"""

    @Test fun readsNameDetailAndPoint() {
        val place = parsePlaces(coxsBazar).single()
        assertEquals("Cox's Bazar District", place.name)
        assertEquals("Chattogram Division, Bangladesh", place.detail)
        assertEquals(GeoPoint(21.442004, 91.981246), place.point)
    }

    @Test fun zoomsToTheSizeOfThePlace() {
        assertEquals(8.0, parsePlaces(coxsBazar).single().zoom, 0.6)
        assertEquals(17.0, zoomFor(48.8583, 48.8584, 2.2944, 2.2945), 0.0) // a building
        assertEquals(2.0, zoomFor(-90.0, 90.0, -180.0, 180.0), 0.0) // the whole world
    }

    @Test fun usesTheFullNameWhenThereIsNoShortOne() {
        val place = parsePlaces("""[{"lat":"1","lon":"2","name":"","display_name":"12, Some Road, Dhaka"}]""").single()
        assertEquals("12, Some Road", place.name)
        assertEquals("Dhaka", place.detail)
        assertEquals(14.0, place.zoom, 0.0)
    }

    @Test fun skipsBrokenEntries() {
        assertTrue(parsePlaces("[]").isEmpty())
        assertTrue(parsePlaces("""[{"lat":"abc","lon":"2","display_name":"X"},{"lat":"95","lon":"2","display_name":"Y"},{"name":"Z"}]""").isEmpty())
    }
}
