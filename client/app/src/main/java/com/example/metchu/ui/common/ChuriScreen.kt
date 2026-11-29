package com.example.metchu.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.metchu.R
import com.example.metchu.ui.theme.Palette

/** Where Churi stands on a [ChuriScreen]. */
enum class ChuriLayout {
    /** 161 dp in the middle of the screen, its bubble (tail down) centred 16 dp above it, the tail in the gap. Nothing else but the bottom stack. */
    CENTRED,

    /** 88 dp at the top right, its bubble (tail right) beside it from 20 dp in; the screen's content fills the space below. */
    PINNED
}

/**
 * A full screen where Churi says [say], in one of the two [ChuriLayout]s of metchu-new.
 *
 * - [onBack]: shows the back button at the top left (null: none). System Back is the caller's.
 * - [onHome]: shows the home button at the top right (null: none).
 * - [nods], [glaring]: passed on to its [ChuriSpot].
 * - [bottom]: the buttons, stacked 8 dp apart from 20 dp in, the last 16 dp above the navigation
 *   bar. It gets whether the bubble has finished typing: keep the screen's continue button
 *   disabled until then.
 * - [content]: PINNED only, the space between Churi and [bottom] (16 dp below the taller of
 *   Churi and the bubble). CENTRED screens have none.
 * - [onTyped]: once the bubble has typed [say] out; a new [say] types again.
 */
@Composable
fun ChuriScreen(
    say: AnnotatedString,
    layout: ChuriLayout,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onHome: (() -> Unit)? = null,
    nods: Int = 0,
    glaring: Boolean = false,
    onTyped: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit = {},
    bottom: @Composable ColumnScope.(typed: Boolean) -> Unit
) {
    val say = keptWhileLeaving(say)
    var typed by remember(say) { mutableStateOf(false) }
    val typedOut = { typed = true; onTyped() }
    Box(modifier.fillMaxSize().background(Palette.Surface)) {
        when (layout) {
            ChuriLayout.CENTRED -> {
                CentredChuri(
                    bubble = { SpeechBubble(say, Modifier.widthIn(max = 320.dp), Tail.BOTTOM, onTyped = typedOut) },
                    churi = { ChuriSpot(Modifier.size(161.dp), nods, glaring) }
                )
                BottomStack(Modifier.align(Alignment.BottomCenter)) { bottom(typed) }
            }
            ChuriLayout.PINNED -> Column(Modifier.fillMaxSize().statusBarsPadding().padding(top = 57.dp)) {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp)) {
                    SpeechBubble(say, Modifier.weight(1f).padding(top = 8.dp, end = 3.dp), Tail.RIGHT, onTyped = typedOut)
                    ChuriSpot(Modifier.size(88.dp), nods, glaring)
                }
                Column(Modifier.weight(1f).fillMaxWidth().padding(top = 16.dp), content = content)
                BottomStack(Modifier) { bottom(typed) }
            }
        }
        if (onBack != null || onHome != null) {
            TopBar(
                start = onBack?.let { { NavButton(ThinIcons.Back, stringResource(R.string.back), it, Modifier.testTag("back")) } },
                end = onHome?.let { { NavButton(ThinIcons.Home, stringResource(R.string.result_home), it, Modifier.testTag("home")) } }
            )
        }
    }
}

@Composable
fun ChuriScreen(
    say: String,
    layout: ChuriLayout,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onHome: (() -> Unit)? = null,
    nods: Int = 0,
    glaring: Boolean = false,
    onTyped: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit = {},
    bottom: @Composable ColumnScope.(typed: Boolean) -> Unit
) = ChuriScreen(AnnotatedString(say), layout, modifier, onBack, onHome, nods, glaring, onTyped, content, bottom)

@Composable
internal fun BottomStack(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

/** Churi in the middle of the whole screen, whatever the bars, and its bubble centred 16 dp above it with the tail reaching into the gap. */
@Composable
internal fun CentredChuri(bubble: @Composable () -> Unit, churi: @Composable () -> Unit) {
    Layout(content = { bubble(); churi() }, modifier = Modifier.fillMaxSize()) { (bubbleMeasurable, churiMeasurable), constraints ->
        val loose = Constraints(maxWidth = constraints.maxWidth - 40.dp.roundToPx(), maxHeight = constraints.maxHeight)
        val churiPlaced = churiMeasurable.measure(loose)
        val bubblePlaced = bubbleMeasurable.measure(loose)
        layout(constraints.maxWidth, constraints.maxHeight) {
            val churiTop = (constraints.maxHeight - churiPlaced.height) / 2
            churiPlaced.place((constraints.maxWidth - churiPlaced.width) / 2, churiTop)
            bubblePlaced.place((constraints.maxWidth - bubblePlaced.width) / 2, churiTop - (16.dp - BubbleTail).roundToPx() - bubblePlaced.height)
        }
    }
}
