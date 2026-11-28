package com.example.metchu.data.repository

import android.content.Context

/**
 * Where each restaurant a result has shown on this device stands, by name. Bookmarks and history
 * entries carry only the name (and a bookmark its address), so this is how they find their place
 * on the map; a restaurant this device has never shown has none.
 */
class PlaceStore(context: Context) {
    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun remember(restaurant: String, lat: Double, lng: Double) {
        val stored = storedPlace(lat, lng)
        if (prefs.getString(restaurant, null) != stored) prefs.edit().putString(restaurant, stored).apply()
    }

    /** Latitude and longitude, or null when unknown. */
    fun find(restaurant: String): Pair<Double, Double>? = prefs.getString(restaurant, null)?.let(::readPlace)

    private companion object {
        const val FILE = "places"
    }
}

/** A place as [PlaceStore] keeps it: "lat,lng". */
fun storedPlace(lat: Double, lng: Double): String = "$lat,$lng"

/** The latitude and longitude [storedPlace] wrote, or null for anything else. */
fun readPlace(stored: String): Pair<Double, Double>? {
    val parts = stored.split(',')
    if (parts.size != 2) return null
    val lat = parts[0].toDoubleOrNull() ?: return null
    val lng = parts[1].toDoubleOrNull() ?: return null
    return lat to lng
}
