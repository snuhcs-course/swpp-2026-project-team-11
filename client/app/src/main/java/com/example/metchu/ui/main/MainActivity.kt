package com.example.metchu.ui.main

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.metchu.BuildConfig
import com.example.metchu.data.repository.AllergyStore
import com.example.metchu.data.repository.AppContainer
import com.example.metchu.data.repository.AuthRepository
import com.example.metchu.data.repository.DeviceAccountStore
import com.example.metchu.data.repository.DeviceRoomStore
import com.example.metchu.data.repository.SettingsStore
import com.example.metchu.data.telemetry.AppTelemetry
import com.example.metchu.ui.account.AccountViewModel
import com.example.metchu.ui.account.AccountViewModelFactory
import com.example.metchu.ui.group.GroupViewModel
import com.example.metchu.ui.group.GroupViewModelFactory
import com.example.metchu.ui.group.inviteCode
import com.example.metchu.ui.theme.MetchuTheme
import com.kakao.sdk.common.KakaoSdk

/**
 * The only activity. [MetchuApp] draws home, the filter and the settings before a
 * session, and the engine's current step during one. The app never sends the phone's
 * location: the user picks an area instead. It starts the telemetry ([AppTelemetry]) first. The activity is an
 * AppCompatActivity so the language picker can switch the app's locale. Each time the app comes
 * to the front it goes back into the room it was in, if it is not in one ([GroupViewModel.resume]),
 * and an invite's KakaoTalk button ([inviteCode]) opens the join screen with its code.
 */
class MainActivity : AppCompatActivity() {

    private val viewModel: RecommendViewModel by viewModels {
        RecommendViewModelFactory(AppContainer.repository)
    }

    private val group: GroupViewModel by viewModels {
        GroupViewModelFactory(AppContainer.rooms, DeviceRoomStore(applicationContext))
    }

    private val accounts: AccountViewModel by viewModels {
        AccountViewModelFactory(AppContainer.authRepository ?: AuthRepository(DeviceAccountStore(applicationContext)))
    }

    /** The code of the invite the app was opened with, until [MetchuApp] has taken it. */
    private var invite by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Before any view model is made: they report to the telemetry they are made with.
        AppTelemetry.current = AppContainer.telemetry(applicationContext)
        if (BuildConfig.KAKAO_NATIVE_APP_KEY.isNotBlank()) KakaoSdk.init(applicationContext, BuildConfig.KAKAO_NATIVE_APP_KEY)
        // A transparent navigation bar, also with the three buttons: screens keep their content
        // above it, and the ones that scroll under it draw their own white fade.
        enableEdgeToEdge(navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
        if (savedInstanceState == null) invite = inviteCode(intent?.dataString)
        val allergies = AllergyStore(this)
        val settings = SettingsStore(this)
        setContent {
            MetchuTheme {
                MetchuApp(viewModel, group, accounts, AppContainer.google, allergies, settings, invite) { invite = null }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        group.resume()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        inviteCode(intent.dataString)?.let { invite = it }
    }
}
