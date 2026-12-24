package com.elsewhere.app.ui

import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.elsewhere.app.R
import com.elsewhere.app.core.GeoPoint
import com.elsewhere.app.core.SavedPlace
import com.elsewhere.app.core.decodePlaces
import com.elsewhere.app.core.encodePlaces
import com.elsewhere.app.core.nameAt
import com.elsewhere.app.core.parseCoordinates
import com.elsewhere.app.core.placeAt
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng

/** Chooses one place with a pin fixed in the middle: search, or move or tap the map. */
@Composable
fun MapPicker(start: GeoPoint, known: List<SavedPlace>, onPick: (SavedPlace) -> Unit, onClose: () -> Unit) {
    var pinned by rememberSaveable { mutableStateOf(start.asText()) }
    var found by rememberSaveable { mutableStateOf("") }
    val point = parseCoordinates(pinned) ?: start
    fun nameOf(at: GeoPoint) = (known + decodePlaces(found)).nameAt(at)
    MapFrame(
        start = point,
        onClose = onClose,
        onTap = { map, at -> map.animateCamera(CameraUpdateFactory.newLatLng(LatLng(at.latitude, at.longitude))) },
        onSettled = { pinned = it.asText() },
        onFound = { found = encodePlaces(listOf(SavedPlace(it.point, it.name))) },
        overlay = {
            // The tip of the pin is 50 dp down a 52 dp picture, so this puts the tip in the exact middle.
            Icon(painterResource(R.drawable.ic_pin), null, Modifier.align(Alignment.Center).offset(y = (-24).dp).size(52.dp), Color.Unspecified)
        },
    ) { map ->
        Label(
            nameOf(point) ?: placeAt(point)?.name ?: "Pinned spot", "${point.asText()}. Move the map to change it.",
            Modifier.padding(horizontal = 24.dp),
        )
        Actions {
            PrimaryButton("Use this place", enabled = map != null) {
                val chosen = map?.centre() ?: point
                onPick(SavedPlace(chosen, nameOf(chosen)))
            }
        }
    }
}
