package com.example.metchu.ui.result

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import com.example.metchu.data.location.hasLocationPermission
import com.naver.maps.map.LocationSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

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

/**
 * Where the phone is, for home's map to centre on, kept on the phone: the last known fix when it
 * is under [FRESH_MS] old, else the first new one if it comes within [wait] ms; null without
 * location or a fix in time.
 */
@SuppressLint("MissingPermission") // checked by hasLocationPermission()
internal suspend fun Context.phoneFix(wait: Long): Point? {
    if (!hasLocationPermission()) return null
    val manager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val providers = manager.getProviders(true) - LocationManager.PASSIVE_PROVIDER
    val last = providers.mapNotNull { manager.getLastKnownLocation(it) }.maxByOrNull { it.time }
    if (last != null && System.currentTimeMillis() - last.time < FRESH_MS) return last.point
    if (providers.isEmpty()) return null
    return withTimeoutOrNull(wait) {
        suspendCancellableCoroutine { done ->
            val listener = object : LocationListener {
                override fun onLocationChanged(fix: Location) {
                    manager.removeUpdates(this)
                    if (done.isActive) done.resume(fix.point)
                }
            }
            done.invokeOnCancellation { manager.removeUpdates(listener) }
            providers.forEach { manager.requestLocationUpdates(it, 0L, 0f, listener, Looper.getMainLooper()) }
        }
    }
}

private val Location.point get() = Point(latitude, longitude)

private const val FRESH_MS = 2 * 60_000L
