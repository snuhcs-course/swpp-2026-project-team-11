package com.example.metchu.data.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.core.content.ContextCompat

/*
 * The phone's location is only ever drawn on the result maps: it stays on the phone and no
 * request to the server carries it (sessions and rooms take a picked area instead).
 */

/** Whether Android lets the app give up its own permissions ([Context.revokeSelfPermissionsOnKill], Android 13). */
@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
fun canGiveUpPermissions(sdk: Int = Build.VERSION.SDK_INT): Boolean = sdk >= Build.VERSION_CODES.TIRAMISU

val LOCATION_PERMISSIONS = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

fun Context.hasLocationPermission(): Boolean = LOCATION_PERMISSIONS.any {
    ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
}

/** How a request for location ended: [BLOCKED] when Android will not show its dialog again, so only the app's settings page can allow it. */
enum class LocationAnswer { GRANTED, DENIED, BLOCKED }

/**
 * After the system's answer: Android shows its dialog again only while it would show a rationale
 * ([rationaleAfter]). Without one, the dialog was either closed unanswered (Back or a tap outside a
 * first dialog leaves no trace) or refused for good. The app cannot tell these apart, so no
 * rationale counts as blocked only after an earlier refusal: a rationale before this request, or
 * the last request [refusedBefore].
 */
fun locationAnswer(granted: Boolean, rationaleBefore: Boolean, rationaleAfter: Boolean, refusedBefore: Boolean): LocationAnswer = when {
    granted -> LocationAnswer.GRANTED
    rationaleAfter || !(rationaleBefore || refusedBefore) -> LocationAnswer.DENIED
    else -> LocationAnswer.BLOCKED
}

/** The last answer stored as [name], or null when location was never asked. */
fun storedLocationAnswer(name: String?): LocationAnswer? = LocationAnswer.entries.firstOrNull { it.name == name }
