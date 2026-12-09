package com.example.metchu

import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.DpRect
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.metchu.ui.result.MapBar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The map screens' title sits in the middle of the screen, whichever icons the bar has. */
@RunWith(AndroidJUnit4::class)
class MapBarLayoutTest {
    @get:Rule
    val compose = createComposeRule()

    /** The group result has home but no back: its title must not lean towards the empty side. */
    @Test
    fun aTitleWithOnlyHomeIsCentredOnTheScreen() {
        compose.setContent { MapBar("당나발포차 샤로수길점", divider = true, onHome = {}, onPick = {}) }
        assertEquals(middle(compose.onRoot().getBoundsInRoot()), middle(compose.onNodeWithTag("pickToggle").getBoundsInRoot()), 0.5f)
    }

    @Test
    fun aTitleWithBackAndHomeIsCentredOnTheScreen() {
        compose.setContent { MapBar("된장술밥", divider = true, onBack = {}, onHome = {}) }
        assertEquals(middle(compose.onRoot().getBoundsInRoot()), middle(compose.onNodeWithTag("pickToggle").getBoundsInRoot()), 0.5f)
    }

    @Test
    fun aLongTitleStopsShortOfTheHomeIcon() {
        compose.setContent { MapBar("아주 긴 이름의 식당 서울대입구역 샤로수길 본점 이층", divider = true, onHome = {}, onPick = {}) }
        assertTrue(compose.onNodeWithTag("pickToggle").getBoundsInRoot().right <= compose.onNodeWithTag("home").getBoundsInRoot().left)
    }

    private fun middle(rect: DpRect) = (rect.left.value + rect.right.value) / 2
}
