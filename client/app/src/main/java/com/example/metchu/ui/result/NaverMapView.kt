package com.example.metchu.ui.result

import android.content.ComponentCallbacks
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.metchu.R
import com.naver.maps.geometry.LatLng
import com.naver.maps.map.MapView
import com.naver.maps.map.NaverMap
import com.naver.maps.map.NaverMapOptions
import com.naver.maps.map.app.LegalNoticeActivity
import com.naver.maps.map.app.OpenSourceLicenseActivity

/**
 * A NAVER map made with [options] ([plainOptions]), following the screen's lifecycle as the SDK
 * asks; [onMap] once it is ready. It draws through a TextureView, so Compose can clip, fade and
 * blur it like any other content. Once it leaves the screen it shuts down a moment later, so the
 * work does not stall the screen change under way.
 */
@Composable
internal fun NaverMapView(options: NaverMapOptions, modifier: Modifier, onMap: (NaverMap) -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val ready by rememberUpdatedState(onMap)
    val view = remember {
        MapView(context, plainOptions(options)).apply {
            onCreate(null)
            getMapAsync { ready(it) }
        }
    }
    DisposableEffect(lifecycle, view) {
        // Adding the observer replays the events up to the current state.
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> view.onStart()
                Lifecycle.Event.ON_RESUME -> view.onResume()
                Lifecycle.Event.ON_PAUSE -> view.onPause()
                Lifecycle.Event.ON_STOP -> view.onStop()
                else -> Unit
            }
        }
        val memory = object : ComponentCallbacks {
            override fun onConfigurationChanged(newConfig: Configuration) = Unit
            @Deprecated("Deprecated in Java")
            override fun onLowMemory() = view.onLowMemory()
        }
        lifecycle.addObserver(observer)
        context.registerComponentCallbacks(memory)
        onDispose {
            lifecycle.removeObserver(observer)
            context.unregisterComponentCallbacks(memory)
            val resumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            val started = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            Handler(Looper.getMainLooper()).postDelayed({
                if (resumed) view.onPause()
                if (started) view.onStop()
                view.onDestroy()
            }, TEARDOWN_DELAY_MS)
        }
    }
    AndroidView({ view }, modifier)
}

/** How long a map that left the screen waits before it shuts down, so a screen change finishes first. */
private const val TEARDOWN_DELAY_MS = 600L

/**
 * [options] drawn through a TextureView, with none of the SDK's own controls and a logo that
 * takes no tap: Settings offers what the tap would ([MapNotices]).
 */
internal fun plainOptions(options: NaverMapOptions): NaverMapOptions =
    options.useTextureView(true).compassEnabled(false).scaleBarEnabled(false).zoomControlEnabled(false)
        .indoorLevelPickerEnabled(false).locationButtonEnabled(false).logoClickEnabled(false)

/**
 * The SDK's screens that NAVER asks an app to offer elsewhere once its logo takes no tap, as
 * Settings' rows: their label and the SDK's activity.
 */
internal val MapNotices = listOf(
    R.string.settings_map_legal to LegalNoticeActivity::class.java,
    R.string.settings_map_licences to OpenSourceLicenseActivity::class.java
)

internal val Point.latLng: LatLng get() = LatLng(lat, lng)
