package com.elsewhere.app.mock

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.location.provider.ProviderProperties
import android.os.SystemClock
import com.elsewhere.app.core.GeoPoint
import com.google.android.gms.location.LocationServices
import java.util.concurrent.ConcurrentHashMap

@SuppressLint("MissingPermission") // The UI checks permission before starting the service.
class MockEngine(context: Context) {
    private val manager = context.getSystemService(LocationManager::class.java)
    private val google = LocationServices.getFusedLocationProviderClient(context)
    private val providers = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.FUSED_PROVIDER,
    )
    private val failures = ConcurrentHashMap<String, String>()

    val errors: Map<String, String> get() = failures.toMap()
    val allFailed: Boolean get() = failures.size == providers.size + 1

    fun start() {
        failures.clear()
        val properties = ProviderProperties.Builder()
            .setHasAltitudeSupport(true)
            .setHasSpeedSupport(true)
            .setHasBearingSupport(true)
            .setPowerUsage(ProviderProperties.POWER_USAGE_LOW)
            .setAccuracy(ProviderProperties.ACCURACY_FINE)
            .build()
        providers.forEach { name ->
            attempt(name) {
                manager.addTestProvider(name, properties)
                manager.setTestProviderEnabled(name, true)
            }
        }
        attempt(GOOGLE) { google.setMockMode(true).addOnFailureListener { fail(GOOGLE, it) } }
    }

    fun publish(point: GeoPoint) {
        providers.filterNot(failures::containsKey).forEach { name ->
            attempt(name) { manager.setTestProviderLocation(name, location(name, point)) }
        }
        if (!failures.containsKey(GOOGLE)) attempt(GOOGLE) {
            google.setMockLocation(location(LocationManager.GPS_PROVIDER, point))
                .addOnFailureListener { fail(GOOGLE, it) }
        }
    }

    /** Safe to call when nothing is active, including after a crash. */
    fun stop() {
        runCatching { google.setMockMode(false) }
        providers.forEach { name -> runCatching { manager.removeTestProvider(name) } }
    }

    private fun location(provider: String, point: GeoPoint) = Location(provider).apply {
        latitude = point.latitude
        longitude = point.longitude
        accuracy = 5f
        altitude = 10.0
        speed = 0f
        bearing = 0f
        time = System.currentTimeMillis()
        elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
    }

    private inline fun attempt(name: String, action: () -> Unit) {
        try { action() } catch (e: Exception) { fail(name, e) }
    }

    private fun fail(name: String, e: Exception) {
        failures[name] = e.message ?: e.javaClass.simpleName
    }

    private companion object { const val GOOGLE = "google" }
}
