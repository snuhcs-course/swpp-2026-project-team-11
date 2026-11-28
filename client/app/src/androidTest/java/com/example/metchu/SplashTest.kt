package com.example.metchu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.metchu.ui.main.Splash
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SplashTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theSplashStaysAMomentThenGoes() {
        compose.mainClock.autoAdvance = false
        var showing by mutableStateOf(true)
        compose.setContent { Splash(showing, onDone = { showing = false }) }
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithTag("splash").assertExists()

        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithTag("splash").assertDoesNotExist()
    }
}
