package com.example.metchu.data.repository

import android.content.Context
import com.example.metchu.data.model.Engine
import com.example.metchu.data.network.RoomApi

/**
 * Where the user picked to eat, instead of the phone's location; [id] is the server's `area`
 * (backend/recommend/areas.py): the campus cafeterias, the restaurants near one station, or all.
 */
enum class Area(val id: String) { CAMPUS("campus"), SNU_STATION("snu_station"), NAKSEONGDAE("nakseongdae"), ALL("all") }

/**
 * The price range, picked as one to three ₩ signs; [level] is what the server filters by
 * (backend/recommend/prices.py), null for any price. The price guide shows each band.
 */
enum class Price(val level: Int?) { ANY(null), LOW(1), MID(2), HIGH(3) }

/**
 * How far the first launch has got: Churi's greeting, the language, the allergies and a last
 * word, then a tip on the start screen. Stored by name, so a step added here does not shift the others.
 */
enum class Setup { GREETING, LANGUAGE, ALLERGIES, READY, TIP, DONE }

/**
 * The step stored as [name]. Steps of older versions that came after the language (an account,
 * location) are gone, so those go on to the allergies; anything else unknown starts over.
 */
fun storedSetup(name: String?): Setup = when (name) {
    "ACCOUNT", "LOCATION" -> Setup.ALLERGIES
    else -> Setup.entries.firstOrNull { it.name == name } ?: Setup.GREETING
}

/** RL unless the decision tree was picked: the LLM engine is switched off, so a stored choice of it falls back too. */
fun usableEngine(stored: String?): String = if (stored == Engine.DECISION_TREE) stored else Engine.RL

/** Whether [engine] can be picked now. */
fun engineAvailable(engine: String): Boolean = usableEngine(engine) == engine

/** The start and settings screens' choices and the first launch's progress, kept on this device between launches. */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** One of the [Engine] IDs. */
    var engine: String
        get() = usableEngine(prefs.getString(ENGINE, null))
        set(value) = prefs.edit().putString(ENGINE, value).apply()

    var area: Area
        get() = runCatching { Area.valueOf(prefs.getString(AREA, null).orEmpty()) }.getOrDefault(Area.ALL)
        set(value) = prefs.edit().putString(AREA, value.name).apply()

    var price: Price
        get() = runCatching { Price.valueOf(prefs.getString(PRICE, null).orEmpty()) }.getOrDefault(Price.ANY)
        set(value) = prefs.edit().putString(PRICE, value.name).apply()

    /** How long each question of a room this phone creates waits: one of [RoomApi.ROUND_SECONDS]. */
    var roundSeconds: Int
        get() = prefs.getInt(ROUND_SECONDS, RoomApi.DEFAULT_ROUND_SECONDS).takeIf { it in RoomApi.ROUND_SECONDS } ?: RoomApi.DEFAULT_ROUND_SECONDS
        set(value) = prefs.edit().putInt(ROUND_SECONDS, value).apply()

    var setup: Setup
        get() = storedSetup(prefs.getString(SETUP, null))
        set(value) = prefs.edit().putString(SETUP, value.name).apply()

    /** Forgets every choice and the first launch's progress. */
    fun clear() = prefs.edit().clear().apply()

    private companion object {
        const val FILE = "settings"
        const val ENGINE = "engine"
        const val AREA = "area"
        const val PRICE = "price"
        const val ROUND_SECONDS = "round_seconds"
        const val SETUP = "setup"
    }
}
