package com.example.metchu.ui.main

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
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
import com.example.metchu.ui.theme.MetchuTheme

/**
 * The only activity. [MetchuApp] draws home, the filter and the settings before a
 * session, and the engine's current step during one. The app never sends the phone's
 * location: the user picks an area instead. It starts the telemetry ([AppTelemetry]) first. The activity is an
 * AppCompatActivity so the language picker can switch the app's locale. Each time the app comes
 * to the front it goes back into the room it was in, if it is not in one ([GroupViewModel.resume]).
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

    override fun onCreate(savedInstanceState: Bundle?) {
        // Before any view model is made: they report to the telemetry they are made with.
        AppTelemetry.current = AppContainer.telemetry(applicationContext)
        // A transparent navigation bar, also with the three buttons: screens keep their content
        // above it, and the ones that scroll under it draw their own white fade.
        enableEdgeToEdge(navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
        val allergies = AllergyStore(this)
        val settings = SettingsStore(this)
        setContent {
            MetchuTheme {
                MetchuApp(viewModel, group, accounts, AppContainer.google, allergies, settings)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        group.resume()
    }
}
