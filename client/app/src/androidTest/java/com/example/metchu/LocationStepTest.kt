package com.example.metchu

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.metchu.ui.setup.LocationAskScreen
import com.example.metchu.ui.setup.LocationSetScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The first launch's location step, without Android's dialog: Not now goes on, and Churi answers either way. */
@RunWith(AndroidJUnit4::class)
class LocationStepTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun waitForText(id: Int) =
        compose.waitUntil(5_000) { compose.onAllNodesWithText(context.getString(id)).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun notNowGoesOnWithoutAsking() {
        var next = 0
        compose.setContent { LocationAskScreen(onBack = {}, onNext = { next++ }) }
        waitForText(R.string.intro_location)
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("setupNext") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("allowLocation").assertExists()
        compose.onNodeWithTag("setupNext").performClick()
        assertEquals(1, next)
    }

    @Test
    fun onceAllowedChuriThanksTheUserAndOnlyContinueIsLeft() {
        compose.setContent { LocationSetScreen(granted = true, onAllow = {}, onBack = {}, onNext = {}) }
        waitForText(R.string.intro_location_granted)
        compose.onNodeWithTag("allowLocation").assertDoesNotExist()
    }

    @Test
    fun withoutLocationChuriPointsToTheSettingsAndOffersAllowAgain() {
        var allow = 0
        compose.setContent { LocationSetScreen(granted = false, onAllow = { allow++ }, onBack = {}, onNext = {}) }
        waitForText(R.string.intro_location_denied)
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("allowLocation") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("allowLocation").performClick()
        assertEquals(1, allow)
    }
}
