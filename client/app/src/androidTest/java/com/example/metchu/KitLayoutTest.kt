package com.example.metchu

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.metchu.ui.common.ChuriLayout
import com.example.metchu.ui.common.ChuriScreen
import com.example.metchu.ui.common.ListBox
import com.example.metchu.ui.common.ListRow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The kit's measures from the Figma components (speech bubble, list box). */
@RunWith(AndroidJUnit4::class)
class KitLayoutTest {
    @get:Rule
    val compose = createComposeRule()

    /** The bubble's tag covers its text, 16 dp inside the box. */
    @Test
    fun aCentredBubbleIs72DpTallAndItsBoxEnds16DpAboveChuri() {
        compose.setContent { ChuriScreen("안녕하세요!", ChuriLayout.CENTRED) {} }
        val text = compose.onNodeWithTag("bubble").getBoundsInRoot()
        val churi = compose.onNodeWithTag("churi").getBoundsInRoot()
        assertEquals(72f - 2 * 16f, text.height.value, 0.5f)
        assertEquals(churi.top.value - 16f, text.bottom.value + 16f, 0.5f)
    }

    @Test
    fun aListBoxHoldsItsRowsInsideItsOutline() {
        compose.setContent {
            ListBox(Modifier.testTag("box")) {
                ListRow("즐겨찾기")
                ListRow("추천 기록", divider = false)
            }
        }
        assertEquals(1f + 40f + 40f + 1f, compose.onNodeWithTag("box").getBoundsInRoot().height.value, 0.5f)
    }
}
