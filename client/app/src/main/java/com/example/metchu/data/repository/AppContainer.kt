package com.example.metchu.data.repository

import android.content.Context
import com.example.metchu.BuildConfig
import com.example.metchu.data.auth.CredentialManagerGoogle
import com.example.metchu.data.auth.GoogleTokenSource
import com.example.metchu.data.telemetry.FirebaseTelemetry
import com.example.metchu.data.telemetry.Telemetry
import com.example.metchu.ui.common.openAppSettings

/** Where the app gets its repository. UI tests replace it with one backed by a fake server. */
object AppContainer {
    var repository: RecommendRepository = RecommendRepository()

    var rooms: RoomRepository = RoomRepository()

    /** Null: the account kept on the device, with the team server. UI tests set one backed by a fake. */
    var authRepository: AuthRepository? = null

    var google: GoogleTokenSource = CredentialManagerGoogle()

    /** Whether the app draws NAVER maps: not without a client ID, and UI tests turn them off so they never wait for one. */
    var maps: Boolean = BuildConfig.HAS_NAVER_MAP_KEY

    /** Opens the app's page in the system settings, where a reset with location allowed sends the user first. UI tests replace it. */
    var openAppSettings: (Context) -> Unit = { it.openAppSettings() }

    /**
     * Where the app reports crashes, ANRs, feature use and response times: Firebase when telemetry is
     * on for this build (BuildConfig.TELEMETRY) and it has the project's google-services.json, else
     * nowhere. UI tests may replace it.
     */
    var telemetry: (Context) -> Telemetry = {
        (if (BuildConfig.TELEMETRY) FirebaseTelemetry.from(it) else null) ?: Telemetry.None
    }
}
