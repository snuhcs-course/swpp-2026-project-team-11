package com.example.metchu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import com.example.metchu.ui.result.placeTaps
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Taps on the result map's pins, without a real map: [placeTaps] with a fake pick. */
class PlaceTapsTest {

    @get:Rule
    val compose = createComposeRule()

    private val picked = mutableListOf<String>()
    private var dish by mutableStateOf("A")

    private fun showMap() = compose.setContent {
        val shown = dish
        Box(Modifier.size(200.dp).placeTaps({ "pin" }) { picked += "$shown:$it" }.testTag("map"))
    }

    @Test
    fun aTapAfterTheDishChangesChoosesForTheNewDish() {
        showMap()
        compose.onNodeWithTag("map").performClick()
        compose.runOnIdle { dish = "B" }
        compose.onNodeWithTag("map").performClick()
        compose.runOnIdle { assertEquals(listOf("A:pin", "B:pin"), picked) }
    }

    @Test
    fun aDragChoosesNothing() {
        showMap()
        compose.onNodeWithTag("map").performTouchInput { swipeLeft() }
        compose.runOnIdle { assertEquals(emptyList<String>(), picked) }
    }
}
