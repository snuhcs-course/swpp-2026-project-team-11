package com.example.metchu.ui.result

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import com.example.metchu.data.location.hasLocationPermission
import com.naver.maps.map.LocationSource

/**
 * The phone's position for the map's location dot, from Android's own location providers (no
 * Google Play services): the last known fix at once, then every new one while the map tracks it.
 * It goes to the map only, never to the server.
 */
internal class PhoneLocation(context: Context) : LocationSource {
    private val context = context.applicationContext
    private val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private var listener: LocationListener? = null

    @SuppressLint("MissingPermission") // checked by hasLocationPermission()
    override fun activate(onChanged: LocationSource.OnLocationChangedListener) {
        if (!context.hasLocationPermission()) return
        val providers = manager.getProviders(true) - LocationManager.PASSIVE_PROVIDER
        providers.mapNotNull { manager.getLastKnownLocation(it) }.maxByOrNull { it.time }?.let(onChanged::onLocationChanged)
        val updates = LocationListener { fix: Location -> onChanged.onLocationChanged(fix) }
        providers.forEach { manager.requestLocationUpdates(it, UPDATE_MS, 0f, updates, Looper.getMainLooper()) }
        listener = updates
    }

    override fun deactivate() {
        listener?.let(manager::removeUpdates)
        listener = null
    }
}

private const val UPDATE_MS = 2_000L
