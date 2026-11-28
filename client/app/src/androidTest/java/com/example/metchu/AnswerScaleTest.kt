package com.example.metchu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.metchu.data.model.AnswerId
import com.example.metchu.ui.question.AnswerSlider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The five circles pick an answer by tap or by a finger drawn along them; a new question drops a press still held. */
@RunWith(AndroidJUnit4::class)
class AnswerScaleTest {
    @get:Rule
    val compose = createComposeRule()

    private var question by mutableStateOf("q:spicy")
    private var selected by mutableStateOf<String?>(null)

    private fun show() = compose.setContent {
        AnswerSlider(question, OFFERED, selected, enabled = true, onSelect = { selected = it })
    }

    @Test
    fun aTapPicksItsCircle() {
        show()
        compose.onNodeWithTag("answer_${AnswerId.PROBABLY_YES}").performClick()
        compose.onNodeWithTag("answer_${AnswerId.PROBABLY_YES}").assertIsSelected()
        compose.runOnIdle { assertEquals(AnswerId.PROBABLY_YES, selected) }
    }

    @Test
    fun aFingerDrawnAlongTheRowMovesThePick() {
        show()
        compose.onNodeWithTag("answer_${AnswerId.NO}").performTouchInput { down(center) }
        compose.runOnIdle { assertEquals(AnswerId.NO, selected) }
        val yes = compose.onNodeWithTag("answer_${AnswerId.YES}").fetchSemanticsNode().boundsInRoot.center
        val no = compose.onNodeWithTag("answer_${AnswerId.NO}").fetchSemanticsNode().boundsInRoot.center
        compose.onNodeWithTag("answer_${AnswerId.NO}").performTouchInput { moveBy(yes - no); up() }
        compose.runOnIdle { assertEquals(AnswerId.YES, selected) }
    }

    @Test
    fun lettingGoFarOffTheRowKeepsTheEarlierPick() {
        show()
        compose.onNodeWithTag("answer_${AnswerId.ANY}").performClick()
        compose.onNodeWithTag("answer_${AnswerId.NO}").performTouchInput { down(center); moveBy(Offset(0f, 600f)); up() }
        compose.runOnIdle { assertEquals(AnswerId.ANY, selected) }
    }

    @Test
    fun aSliderHeldIntoTheNextQuestionPicksNothingThere() {
        show()
        compose.onNodeWithTag("answer_${AnswerId.YES}").performTouchInput { down(center) }
        compose.runOnIdle { question = "q:soupy"; selected = null }
        compose.onNodeWithTag("answer_${AnswerId.YES}").performTouchInput { moveBy(Offset(-200f, 0f)); up() }
        compose.runOnIdle { assertNull(selected) }
    }

    private companion object {
        val OFFERED = setOf(AnswerId.YES, AnswerId.PROBABLY_YES, AnswerId.ANY, AnswerId.PROBABLY_NO, AnswerId.NO)
    }
}
