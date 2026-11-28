package com.example.metchu.ui.question

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.metchu.ui.common.BottomStack
import com.example.metchu.ui.common.CentredChuri
import com.example.metchu.ui.common.ChuriSpot
import com.example.metchu.ui.common.Motion
import com.example.metchu.ui.common.SpeechBubble
import com.example.metchu.ui.common.Tail
import com.example.metchu.ui.common.keptWhileLeaving
import com.example.metchu.ui.common.rememberMotion
import com.example.metchu.ui.theme.Palette
import kotlinx.coroutines.delay

/** Where a question screen is: asking, hushed before the result, then Churi naming it and saying why. */
enum class Phase { ASK, HUSH, NAME, REASON }

/** The reveal's [phase] and whether Churi is [surprised] (hopping, then glaring). */
@Stable
class Reveal(initial: Phase) {
    var phase by mutableStateOf(initial)
    var surprised by mutableStateOf(false)
}

/**
 * Asks while [result] (the result found, any key) is null. Once it is set the question fades,
 * Churi hops with a "!" [Motion.REVEAL_BANG_DELAY_MS] later and names the result
 * [Motion.REVEAL_TALK_DELAY_MS] after that; a screen that opens on a result has no question to
 * fade. With animations off Churi names it at once.
 */
@Composable
fun rememberReveal(result: Any?): Reveal {
    val animate = rememberMotion()
    val reveal = remember { Reveal(if (result == null) Phase.ASK else Phase.HUSH) }
    var asked by remember { mutableStateOf(result == null) }
    LaunchedEffect(result) {
        if (result == null) {
            asked = true
            reveal.phase = Phase.ASK
            reveal.surprised = false
            return@LaunchedEffect
        }
        reveal.phase = Phase.HUSH
        if (animate) {
            delay((if (asked) Motion.QUESTION_FADE_MS else 0) + Motion.REVEAL_BANG_DELAY_MS)
            reveal.surprised = true
            delay(Motion.REVEAL_TALK_DELAY_MS)
        }
        reveal.surprised = true
        reveal.phase = Phase.NAME
    }
    return reveal
}

/**
 * The question screens' stage: Churi in the middle saying [say] (hidden while hushed), [above]
 * over its bubble (the room's members), [under] 16 dp below it (the answer picked), and at the
 * bottom [controls] (the answer slider) 16 dp over [button]. [top] is the bar. Everything but
 * Churi, its bubble, [top] and [button] fades out once the phase leaves [Phase.ASK]; [onTyped]
 * runs once the bubble has typed [say] out.
 */
@Composable
internal fun SessionStage(
    phase: Phase,
    say: AnnotatedString,
    surprised: Boolean,
    nods: Int,
    onTyped: () -> Unit,
    top: @Composable (askAlpha: Float) -> Unit,
    button: @Composable () -> Unit,
    above: @Composable () -> Unit = {},
    under: @Composable () -> Unit = {},
    controls: @Composable () -> Unit = {}
) {
    val say = keptWhileLeaving(say)
    val askAlpha by animateFloatAsState(if (phase == Phase.ASK) 1f else 0f, tween(Motion.QUESTION_FADE_MS), label = "ask")
    val talkAlpha by animateFloatAsState(if (phase == Phase.HUSH) 0f else 1f, tween(Motion.QUESTION_FADE_MS), label = "talk")
    Box(Modifier.fillMaxSize().background(Palette.Surface)) {
        CentredChuri(
            bubble = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.alpha(askAlpha)) { above() }
                    SpeechBubble(say, Modifier.widthIn(max = 320.dp).alpha(talkAlpha), Tail.BOTTOM, onTyped = onTyped)
                }
            },
            churi = { ChuriSpot(Modifier.size(161.dp), nods, surprised = surprised) }
        )
        // 16 dp under Churi, whose middle is the screen's.
        Box(Modifier.align(Alignment.Center).offset(y = 80.5.dp + 16.dp + 12.dp).padding(horizontal = 20.dp).alpha(askAlpha)) { under() }
        top(askAlpha)
        BottomStack(Modifier.align(Alignment.BottomCenter)) {
            Box(Modifier.padding(bottom = 8.dp).alpha(askAlpha)) { controls() }
            Box(Modifier.alpha(talkAlpha)) { button() }
        }
    }
}
