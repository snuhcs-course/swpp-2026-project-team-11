package com.example.metchu

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.metchu.ui.common.ChuriLayout
import com.example.metchu.ui.common.ChuriScreen
import com.example.metchu.ui.common.ChuriStage
import com.example.metchu.ui.common.ChuriStaged
import com.example.metchu.ui.common.ListBox
import com.example.metchu.ui.common.ListRow
import com.example.metchu.ui.common.NavButton
import com.example.metchu.ui.common.ThinIcons
import com.example.metchu.ui.common.TopBar
import com.example.metchu.ui.question.ProgressHeader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    /** The one Churi of the stage moves into the next screen's spot (straight away here: the tests run without animations). */
    @Test
    fun churiMovesIntoTheNextScreensSpot() {
        var pinned by mutableStateOf(false)
        compose.setContent {
            ChuriStage {
                AnimatedContent(pinned, transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(300)) }, label = "screen") {
                    ChuriStaged { ChuriScreen("안녕하세요!", if (it) ChuriLayout.PINNED else ChuriLayout.CENTRED) {} }
                }
            }
        }
        assertEquals(161f, compose.onNodeWithTag("churi").getBoundsInRoot().width.value, 0.5f)
        assertTrue(drawsChuri())

        pinned = true
        compose.waitForIdle()
        assertEquals(88f, compose.onNodeWithTag("churi").getBoundsInRoot().width.value, 0.5f)
        assertTrue(drawsChuri())
    }

    /** What Churi said stays while its screen fades out, even when the state behind it has moved on. */
    @Test
    fun aLeavingScreenKeepsWhatChuriSaid() {
        var searching by mutableStateOf(true)
        compose.setContent {
            AnimatedContent(searching, transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(300)) }, label = "screen") { shown ->
                ChuriStaged {
                    ChuriScreen(if (searching) "찾고 있어요" else "골라 볼까요?", ChuriLayout.PINNED, Modifier.testTag("screen_$shown")) {}
                }
            }
        }
        compose.mainClock.autoAdvance = false
        searching = false
        compose.mainClock.advanceTimeBy(100)
        compose.onNode(hasText("찾고 있어요") and hasAnyAncestor(hasTestTag("screen_true"))).assertExists()
        compose.onNode(hasText("골라 볼까요?") and hasAnyAncestor(hasTestTag("screen_true"))).assertDoesNotExist()
    }

    private fun drawsChuri(): Boolean {
        val pixels = compose.onNodeWithTag("churi").captureToImage().toPixelMap()
        return (0 until pixels.width).any { x -> (0 until pixels.height).any { y -> pixels[x, y] == ChuriBody } }
    }

    /** A question's progress bar sits between ‹ and home, on the line of their icons, with its caption right under it. */
    @Test
    fun aTopBarProgressBarLinesUpWithTheIcons() {
        compose.setContent {
            TopBar(
                start = { NavButton(ThinIcons.Back, "back", {}, Modifier.testTag("back")) },
                end = { NavButton(ThinIcons.Home, "home", {}, Modifier.testTag("home")) },
                center = { ProgressHeader(0.4f, "후보를 좁히고 있어요") }
            )
        }
        val bar = compose.onNodeWithTag("progress").getBoundsInRoot()
        val back = compose.onNodeWithTag("back").getBoundsInRoot()
        val home = compose.onNodeWithTag("home").getBoundsInRoot()
        assertEquals(middle(back), middle(bar), 0.5f)
        assertEquals(middle(home), middle(bar), 0.5f)
        assertTrue(back.right <= bar.left && bar.right <= home.left)
        assertEquals(bar.bottom.value, compose.onNodeWithTag("phase").getBoundsInRoot().top.value, 0.5f)
    }

    private fun middle(rect: DpRect) = (rect.top.value + rect.bottom.value) / 2

    /** A row's value fades into the next one, and one that goes away is no longer read out. */
    @Test
    fun aRowValueThatGoesAwayIsNotReadAnyMore() {
        var value by mutableStateOf<String?>("지우는 중")
        compose.setContent { ListRow("기록 지우기", value = value) }
        value = "지웠어요"
        compose.onNodeWithText("지웠어요").assertExists()
        compose.onNodeWithText("지우는 중").assertDoesNotExist()
        value = null
        compose.onNodeWithText("지웠어요").assertDoesNotExist()
        compose.onNodeWithText("기록 지우기").assertExists()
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

private val ChuriBody = Color(0xFFFFD945)
