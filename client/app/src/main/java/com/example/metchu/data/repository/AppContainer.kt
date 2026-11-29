package com.example.metchu.data.repository

import com.example.metchu.BuildConfig
import com.example.metchu.data.auth.CredentialManagerGoogle
import com.example.metchu.data.auth.GoogleTokenSource

/** Where the app gets its repository. UI tests replace it with one backed by a fake server. */
object AppContainer {
    var repository: RecommendRepository = RecommendRepository()

    var rooms: RoomRepository = RoomRepository()

    /** Null: the account kept on the device, with the team server. UI tests set one backed by a fake. */
    var authRepository: AuthRepository? = null

    var google: GoogleTokenSource = CredentialManagerGoogle()

    /** Whether the app draws NAVER maps: not without a client ID, and UI tests turn them off so they never wait for one. */
    var maps: Boolean = BuildConfig.HAS_NAVER_MAP_KEY

    /**
     * Whether resetting the app gives up location and restarts it (Android 13+); UI tests turn it
     * off, since the restart would end the test process with the app's.
     */
    var resetGivesUpLocation: Boolean = true
}
