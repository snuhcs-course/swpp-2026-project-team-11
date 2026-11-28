package com.example.metchu.ui.result

import android.content.ComponentCallbacks
import android.content.res.Configuration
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
import com.naver.maps.geometry.LatLng
import com.naver.maps.map.MapView
import com.naver.maps.map.NaverMap
import com.naver.maps.map.NaverMapOptions

/**
 * A NAVER map made with [options] and none of the SDK's own controls, following the screen's
 * lifecycle as the SDK asks; [onMap] once it is ready. It draws through a TextureView, so Compose
 * can clip, fade and blur it like any other content.
 */
@Composable
internal fun NaverMapView(options: NaverMapOptions, modifier: Modifier, onMap: (NaverMap) -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val ready by rememberUpdatedState(onMap)
    val view = remember {
        val plain = options.useTextureView(true).compassEnabled(false).scaleBarEnabled(false)
            .zoomControlEnabled(false).indoorLevelPickerEnabled(false).locationButtonEnabled(false)
        MapView(context, plain).apply {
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
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) view.onPause()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) view.onStop()
            view.onDestroy()
        }
    }
    AndroidView({ view }, modifier)
}

internal val Point.latLng: LatLng get() = LatLng(lat, lng)
