package com.elsewhere.app.places

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import com.elsewhere.app.core.GeoPoint
import com.elsewhere.app.mock.MockService
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

sealed interface Located {
    data class Found(val point: GeoPoint, val accuracyMeters: Float) : Located
    enum class Problem : Located { NO_PERMISSION, LOCATION_OFF, STILL_FAKE, NOT_FOUND }
}

/** Finds where the phone really is. Never returns a location set by Elsewhere or another mock app. */
suspend fun findRealLocation(context: Context): Located {
    if (MockService.state.value.running) return Located.Problem.STILL_FAKE
    if (!context.getSystemService(LocationManager::class.java).isLocationEnabled) return Located.Problem.LOCATION_OFF
    val location = freshLocation(context) ?: return Located.Problem.NOT_FOUND
    if (location.isMock) return Located.Problem.STILL_FAKE
    return Located.Found(GeoPoint(location.latitude, location.longitude).rounded(), location.accuracy)
}

@SuppressLint("MissingPermission") // MainActivity checks permission first.
private suspend fun freshLocation(context: Context): Location? = suspendCancellableCoroutine { waiting ->
    val request = CurrentLocationRequest.Builder()
        .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
        .setMaxUpdateAgeMillis(0) // A remembered location could be the last fake one.
        .setDurationMillis(30_000)
        .build()
    val cancel = CancellationTokenSource()
    waiting.invokeOnCancellation { cancel.cancel() }
    LocationServices.getFusedLocationProviderClient(context).getCurrentLocation(request, cancel.token)
        .addOnCompleteListener { if (waiting.isActive) waiting.resume(if (it.isSuccessful) it.result else null) }
}
