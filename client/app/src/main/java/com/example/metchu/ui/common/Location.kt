package com.example.metchu.ui.common

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.metchu.data.location.LOCATION_PERMISSIONS
import com.example.metchu.data.location.LocationAnswer
import com.example.metchu.data.location.canGiveUpPermissions
import com.example.metchu.data.location.hasLocationPermission
import com.example.metchu.data.location.locationAnswer
import com.example.metchu.data.repository.SettingsStore

/**
 * Whether the user allows location ([granted]), whether Android will no longer show its dialog
 * ([blocked]), and [request], which shows it. Declining keeps the app working, without the dot.
 */
class LocationPermission(val granted: Boolean, val blocked: Boolean, val request: () -> Unit)

/**
 * Checked again whenever the app comes back, for location allowed on the app's settings page
 * meanwhile. Every answer is stored and goes to [onAnswer], the one of the latest composition, so
 * a screen recreated while Android's dialog is open still gets it.
 */
@Composable
fun rememberLocationPermission(onAnswer: (LocationAnswer) -> Unit = {}): LocationPermission {
    val context = LocalContext.current
    val settings = remember { SettingsStore(context) }
    var granted by remember { mutableStateOf(context.hasLocationPermission()) }
    var last by remember { mutableStateOf(settings.locationAnswer) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = context.hasLocationPermission() }
    val answer by rememberUpdatedState(onAnswer)
    var rationaleBefore by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = context.hasLocationPermission()
        val refusedBefore = last != null && last != LocationAnswer.GRANTED
        val result = locationAnswer(granted, rationaleBefore, context.canAskForLocation(), refusedBefore)
        settings.locationAnswer = result
        last = result
        answer(result)
    }
    return LocationPermission(granted, !granted && last == LocationAnswer.BLOCKED) {
        rationaleBefore = context.canAskForLocation()
        launcher.launch(LOCATION_PERMISSIONS)
    }
}

/** Asks for location, or opens the app's settings page once Android will not ask again. */
fun LocationPermission.askOrOpenSettings(context: Context) = if (blocked) context.openAppSettings() else request()

/**
 * Gives up location where Android allows it ([canGiveUpPermissions]) and starts the app afresh,
 * since Android takes the permission back only once the app's process has ended. Without
 * location, or on Android 12 and older, it does nothing and the permission stays.
 */
fun Context.giveUpLocation() {
    if (!hasLocationPermission() || !canGiveUpPermissions()) return
    revokeSelfPermissionsOnKill(LOCATION_PERMISSIONS.toList())
    packageManager.getLaunchIntentForPackage(packageName)?.let {
        startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
    }
    Runtime.getRuntime().exit(0)
}

/** The app's page in the system settings, where location can be allowed or taken back. */
fun Context.openAppSettings() =
    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))

private fun Context.canAskForLocation(): Boolean {
    var context = this
    while (context !is Activity && context is ContextWrapper) context = context.baseContext
    val activity = context as? Activity ?: return false
    return LOCATION_PERMISSIONS.any { ActivityCompat.shouldShowRequestPermissionRationale(activity, it) }
}
