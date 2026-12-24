package com.elsewhere.app.ui

import android.graphics.PointF
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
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
import com.elsewhere.app.places.FoundPlace
import com.elsewhere.app.places.PlaceSearch
import java.io.IOException
import kotlinx.coroutines.launch
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.MultiPoint
import org.maplibre.geojson.Point

private const val STYLE = "https://tiles.openfreemap.org/styles/liberty"
private const val ROUTE = "route"

/** A full-screen map with a search box above it and a panel below it. */
@Composable
fun MapFrame(
    start: GeoPoint,
    onClose: () -> Unit,
    onTap: (MapLibreMap, GeoPoint) -> Unit,
    onSettled: (GeoPoint) -> Unit = {},
    onFound: (FoundPlace) -> Unit = {},
    dots: List<GeoPoint> = emptyList(),
    overlay: @Composable BoxScope.() -> Unit = {},
    panel: @Composable (MapLibreMap?) -> Unit,
) {
    val sky = LocalSky.current
    val links = LocalUriHandler.current
    val tapped by rememberUpdatedState(onTap)
    val settled by rememberUpdatedState(onSettled)
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    var failed by remember { mutableStateOf(false) }
    val view = rememberMapView()
    BackHandler(onBack = onClose)

    fun load(ready: MapLibreMap) = ready.setStyle(STYLE) {
        it.addSource(GeoJsonSource(ROUTE))
        it.addLayer(
            LineLayer("route-line", ROUTE).withProperties(
                lineColor("#0D2A40"), lineWidth(5f), lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
        it.addLayer(
            CircleLayer("route-dots", ROUTE).withProperties(
                circleColor("#FFC93C"), circleRadius(7f), circleStrokeColor("#0D2A40"), circleStrokeWidth(3f),
            ),
        )
        style = it
        failed = false
    }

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
            view.doOnLayout { ready.uiSettings.focalPoint = PointF(it.width / 2f, it.height / 2f) } // Zoom around the middle.
            ready.moveCamera(CameraUpdateFactory.newLatLngZoom(start.latLng, 13.0))
            ready.addOnMapClickListener { tapped(ready, mapPoint(it.latitude, it.longitude)); true }
            ready.addOnCameraIdleListener { ready.centre()?.let { settled(it) } }
            load(ready)
            map = ready
        }
        onDispose { view.removeOnDidFailLoadingMapListener(onFail) }
    }
    LaunchedEffect(style, dots) {
        val points = dots.map { Point.fromLngLat(it.longitude, it.latitude) }
        val shapes = listOfNotNull(
            if (points.size > 1) Feature.fromGeometry(LineString.fromLngLats(points)) else null,
            if (points.isNotEmpty()) Feature.fromGeometry(MultiPoint.fromLngLats(points)) else null,
        )
        style?.getSourceAs<GeoJsonSource>(ROUTE)?.setGeoJson(FeatureCollection.fromFeatures(shapes))
    }

    Column(Modifier.fillMaxSize().background(sky.sheet).statusBarsPadding()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            AndroidView({ view }, Modifier.fillMaxSize())
            overlay()
            SearchBar(onClose) { found ->
                map?.animateCamera(CameraUpdateFactory.newLatLngZoom(found.point.latLng, found.zoom), 900)
                onFound(found)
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
                panel(map)
            }
        }
    }
}

private val GeoPoint.latLng get() = LatLng(latitude, longitude)

internal fun MapLibreMap.centre(): GeoPoint? = cameraPosition.target?.let { mapPoint(it.latitude, it.longitude) }

@Composable
private fun SearchBar(onClose: () -> Unit, onGo: (FoundPlace) -> Unit) {
    val sky = LocalSky.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    var text by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<FoundPlace>?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun search() {
        if (text.isBlank() || busy) return
        focus.clearFocus()
        busy = true
        scope.launch {
            try {
                results = PlaceSearch.find(text)
                message = if (results.isNullOrEmpty()) "Nothing found. Check the spelling, or add the city or country." else null
            } catch (e: IOException) {
                results = null
                message = "Couldn’t search. Check your internet, then try again."
            } finally {
                busy = false
            }
        }
    }

    Column(Modifier.fillMaxWidth().padding(12.dp), Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Surface(onClose, shape = CircleShape, color = sky.sheet, contentColor = sky.onSheet, shadowElevation = 3.dp) {
                Icon(painterResource(R.drawable.ic_back), "Back", Modifier.padding(14.dp).size(24.dp))
            }
            Surface(Modifier.weight(1f), RoundedCornerShape(26.dp), sky.sheet, sky.onSheet, shadowElevation = 3.dp) {
                TextField(
                    value = text,
                    onValueChange = { text = it; results = null; message = null },
                    placeholder = { Text("Search for a place") },
                    trailingIcon = {
                        if (busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                        else if (text.isNotEmpty()) IconButton({ text = ""; results = null; message = null }) {
                            Icon(painterResource(R.drawable.ic_close), "Clear", Modifier.size(20.dp), sky.onSheet)
                        }
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { search() }),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    ),
                )
            }
        }
        val shown = results.orEmpty()
        if (message != null || shown.isNotEmpty()) {
            Surface(Modifier.fillMaxWidth(), RoundedCornerShape(20.dp), sky.sheet, sky.onSheet, shadowElevation = 3.dp) {
                Column(Modifier.padding(vertical = 8.dp)) {
                    message?.let { Text(it, Modifier.padding(horizontal = 18.dp, vertical = 10.dp), style = MaterialTheme.typography.bodyMedium) }
                    shown.forEach { place ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clickable { text = place.name; results = null; onGo(place) }
                                .padding(horizontal = 18.dp, vertical = 8.dp),
                        ) {
                            Text(place.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (place.detail.isNotEmpty()) Text(
                                place.detail, color = sky.onSheetMuted, style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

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
