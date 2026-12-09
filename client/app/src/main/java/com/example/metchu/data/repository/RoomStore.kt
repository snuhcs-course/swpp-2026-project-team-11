package com.example.metchu.data.repository

import android.content.Context

/** The room this phone is in, kept so the app goes back into it after being closed. Unit tests keep it in memory. */
interface RoomStore {
    var membership: Membership?
}

/**
 * Kept in its own preferences file, which Android's backup leaves out
 * (res/xml/backup_rules.xml): the member token stays on this device.
 */
class DeviceRoomStore(context: Context) : RoomStore {
    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    override var membership: Membership?
        get() {
            val code = prefs.getString(CODE, null) ?: return null
            val token = prefs.getString(TOKEN, null) ?: return null
            return Membership(code, token)
        }
        set(value) {
            prefs.edit().apply {
                clear()
                if (value != null) {
                    putString(CODE, value.code)
                    putString(TOKEN, value.token)
                }
            }.apply()
        }

    companion object {
        const val FILE = "room"
        private const val CODE = "code"
        private const val TOKEN = "token"
    }
}
