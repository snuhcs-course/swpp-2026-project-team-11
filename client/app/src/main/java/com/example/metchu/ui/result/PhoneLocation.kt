package com.example.metchu.ui.result

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.core.location.LocationListenerCompat
import com.example.metchu.data.location.hasLocationPermission
import com.naver.maps.map.LocationSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * The phone's position for the map's location dot, from Android's own location providers (no
 * Google Play services): the last known fix at once, then every new one while the map tracks it.
 * While [heading] is on, each fix also carries the way the phone faces, from its rotation sensor,
 * which the map turns to in its Face mode. It goes to the map only, never to the server.
 */
internal class PhoneLocation(context: Context) : LocationSource {
    private val context = context.applicationContext
    private val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private var listener: LocationListener? = null
    private var onChanged: LocationSource.OnLocationChangedListener? = null
    private var last: Location? = null
    private var bearing: Float? = null

    private val compass = object : SensorEventListener {
        private val rotation = FloatArray(9)
        private val angles = FloatArray(3)

        override fun onSensorChanged(event: SensorEvent) {
            SensorManager.getRotationMatrixFromVector(rotation, event.values)
            SensorManager.getOrientation(rotation, angles)
            bearing = Math.toDegrees(angles[0].toDouble()).toFloat().mod(360f)
            last?.let(::send)
        }

        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
    }

    var heading: Boolean = false
        set(on) {
            if (field == on) return
            field = on
            val sensor = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) ?: return
            if (on) sensors.registerListener(compass, sensor, SensorManager.SENSOR_DELAY_UI)
            else {
                sensors.unregisterListener(compass)
                bearing = null
            }
        }

    @SuppressLint("MissingPermission") // checked by hasLocationPermission()
    override fun activate(onChanged: LocationSource.OnLocationChangedListener) {
        if (!context.hasLocationPermission()) return
        this.onChanged = onChanged
        val providers = manager.providers()
        manager.lastKnown(providers)?.let(::send)
        val updates = fixListener(::send)
        providers.forEach { manager.requestLocationUpdates(it, UPDATE_MS, 0f, updates, Looper.getMainLooper()) }
        listener = updates
    }

    override fun deactivate() {
        listener?.let(manager::removeUpdates)
        listener = null
        onChanged = null
        heading = false
    }

    private fun send(fix: Location) {
        last = fix
        val turned = bearing?.let { Location(fix).apply { this.bearing = it } } ?: fix
        onChanged?.onLocationChanged(turned)
    }
}

private const val UPDATE_MS = 2_000L

/** The phone's last known fix, of any age, for home's map to open on; null without location or one. Kept on the phone. */
@SuppressLint("MissingPermission") // checked by hasLocationPermission()
internal fun Context.lastFix(): Point? {
    if (!hasLocationPermission()) return null
    val manager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
    return manager.lastKnown(manager.providers())?.point
}

/**
 * The first new fix within [ACCURATE_M] that comes within [wait] ms, for home's map to move to, or
 * null; it listens for that one fix only. Kept on the phone.
 */
@SuppressLint("MissingPermission") // checked by hasLocationPermission()
internal suspend fun Context.freshFix(wait: Long): Point? {
    if (!hasLocationPermission()) return null
    val manager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val providers = manager.providers().ifEmpty { return null }
    return withTimeoutOrNull(wait) {
        suspendCancellableCoroutine { done ->
            lateinit var listener: LocationListener
            listener = fixListener { fix ->
                if (fix.hasAccuracy() && fix.accuracy <= ACCURATE_M) {
                    manager.removeUpdates(listener)
                    if (done.isActive) done.resume(fix.point)
                }
            }
            done.invokeOnCancellation { manager.removeUpdates(listener) }
            providers.forEach { manager.requestLocationUpdates(it, 0L, 0f, listener, Looper.getMainLooper()) }
        }
    }
}

/**
 * A listener for new fixes only. Android 8 to 10 have no default for the provider callbacks of a
 * plain [LocationListener] and fail when a provider is switched on or off; the compat one has them.
 */
internal fun fixListener(onFix: (Location) -> Unit): LocationListener = LocationListenerCompat { onFix(it) }

private fun LocationManager.providers() = getProviders(true) - LocationManager.PASSIVE_PROVIDER

@SuppressLint("MissingPermission") // callers check hasLocationPermission()
private fun LocationManager.lastKnown(providers: List<String>): Location? =
    providers.mapNotNull { getLastKnownLocation(it) }.maxByOrNull { it.time }

private val Location.point get() = Point(latitude, longitude)

/** How close a new fix must be, in metres, for home's map to move to it. */
private const val ACCURATE_M = 100f
