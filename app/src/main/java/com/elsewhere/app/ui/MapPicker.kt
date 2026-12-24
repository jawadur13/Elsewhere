package com.elsewhere.app.ui

import android.graphics.PointF
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.doOnLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.elsewhere.app.R
import com.elsewhere.app.core.GeoPoint
import com.elsewhere.app.core.mapPoint
import com.elsewhere.app.core.parseCoordinates
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView

private const val STYLE = "https://tiles.openfreemap.org/styles/liberty"

/** A full-screen map with a pin fixed in the middle. Moving or tapping the map chooses the place. */
@Composable
fun MapPicker(start: GeoPoint, nameOf: (GeoPoint) -> String?, onPick: (GeoPoint) -> Unit, onClose: () -> Unit) {
    val sky = LocalSky.current
    val links = LocalUriHandler.current
    var pinned by rememberSaveable { mutableStateOf(start.asText()) }
    val point = parseCoordinates(pinned) ?: start
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var failed by remember { mutableStateOf(false) }
    val view = rememberMapView()
    BackHandler(onBack = onClose)

    fun load(ready: MapLibreMap) = ready.setStyle(STYLE) { failed = false }

    DisposableEffect(view) {
        val onFail = MapView.OnDidFailLoadingMapListener { failed = true }
        view.addOnDidFailLoadingMapListener(onFail)
        view.getMapAsync { ready ->
            ready.uiSettings.apply {
                isRotateGesturesEnabled = false
                isTiltGesturesEnabled = false
                isCompassEnabled = false
                isLogoEnabled = false
                isAttributionEnabled = false // Shown below instead, always in full.
            }
            view.doOnLayout { ready.uiSettings.focalPoint = PointF(it.width / 2f, it.height / 2f) } // Zoom around the pin.
            ready.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(point.latitude, point.longitude), 13.0))
            ready.addOnMapClickListener { ready.animateCamera(CameraUpdateFactory.newLatLng(it)); true }
            ready.addOnCameraIdleListener { ready.centre()?.let { pinned = it.asText() } }
            load(ready)
            map = ready
        }
        onDispose { view.removeOnDidFailLoadingMapListener(onFail) }
    }

    Column(Modifier.fillMaxSize().background(sky.sheet).statusBarsPadding()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            AndroidView({ view }, Modifier.fillMaxSize())
            // The tip of the pin is 50 dp down a 52 dp picture, so this puts the tip in the exact middle.
            Icon(painterResource(R.drawable.ic_pin), null, Modifier.align(Alignment.Center).offset(y = (-24).dp).size(52.dp), Color.Unspecified)
            Row(
                Modifier.padding(12.dp).fillMaxWidth(),
                Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
            ) {
                Surface(onClose, shape = CircleShape, color = sky.sheet, contentColor = sky.onSheet, shadowElevation = 3.dp) {
                    Icon(painterResource(R.drawable.ic_back), "Back", Modifier.padding(12.dp).size(24.dp))
                }
                Surface(shape = RoundedCornerShape(50), color = sky.sheet, contentColor = sky.onSheet, shadowElevation = 3.dp) {
                    Text("Move the map to place the pin", Modifier.padding(horizontal = 18.dp, vertical = 13.dp), style = MaterialTheme.typography.labelLarge)
                }
            }
            Text(
                "OpenFreeMap © OpenMapTiles, data from OpenStreetMap",
                Modifier
                    .align(Alignment.BottomStart)
                    .background(Color.White.copy(alpha = 0.85f))
                    .clickable { links.openUri("https://www.openstreetmap.org/copyright") }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                Color(0xFF243642), 11.sp,
            )
        }
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(top = 18.dp, bottom = 20.dp),
            Arrangement.spacedBy(14.dp),
        ) {
            if (failed) {
                Label("The map won’t load", "Check your internet, then try again.", Modifier.padding(horizontal = 24.dp))
                Actions { PrimaryButton("Try again") { map?.let(::load) } }
            } else {
                Label(nameOf(point) ?: "Pinned spot", point.asText(), Modifier.padding(horizontal = 24.dp))
                Actions { PrimaryButton("Use this place", enabled = map != null) { onPick(map?.centre() ?: point) } }
            }
        }
    }
}

private fun MapLibreMap.centre(): GeoPoint? = cameraPosition.target?.let { mapPoint(it.latitude, it.longitude) }

/** A map view that starts, pauses and ends together with the screen. */
@Composable
private fun rememberMapView(): MapView {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val view = remember {
        MapLibre.getInstance(context)
        MapView(context).apply { onCreate(null) }
    }
    DisposableEffect(view, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> view.onStart()
                Lifecycle.Event.ON_RESUME -> view.onResume()
                Lifecycle.Event.ON_PAUSE -> view.onPause()
                Lifecycle.Event.ON_STOP -> view.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer) // Also passes on the events that have already happened.
        onDispose {
            lifecycle.removeObserver(observer)
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) view.onPause()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) view.onStop()
            view.onDestroy()
        }
    }
    return view
}
