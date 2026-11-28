package com.example.metchu.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutBack
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlin.random.Random
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Churi, the mascot. It breathes, blinks and now and then tilts its head, and nods once each
 * time [nods] grows. Each time [hops] grows it hops with a "!" above its head; while
 * [glaring] it narrows its eye (from the top of a hop on, when it hops) and keeps its head
 * straight. It stands still when the system turns animations off. Screens place Churi with
 * [ChuriSpot], which counts their nods and surprises into these.
 */
@Composable
fun Churi(modifier: Modifier = Modifier, nods: Int = 0, hops: Int = 0, glaring: Boolean = false) {
    val animate = rememberMotion()
    val breath = if (animate) {
        rememberInfiniteTransition(label = "breath").animateFloat(
            0f, 1f, infiniteRepeatable(tween(ChuriTiming.BREATH_MS, easing = ChuriTiming.BREATH_EASING), RepeatMode.Reverse),
            label = "breath",
        )
    } else remember { Animatable(0f) }.asState()
    val lid = remember { Animatable(1f) }
    val tilt = remember { Animatable(0f) }
    val nod = remember { Animatable(0f) }
    val cover = remember { Animatable(if (glaring) 1f else 0f) }
    val hop = remember { Animatable(0f) }
    val squash = remember { Animatable(0f) }
    val bang = remember { Animatable(0f) }
    val bangAlpha = remember { Animatable(0f) }
    val firstNods = remember { nods }
    // The hops Churi has landed from; a hop still in the air closes the eye itself.
    var landed by remember { mutableIntStateOf(hops) }
    val glaringNow by rememberUpdatedState(glaring)

    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        while (true) {
            delay(ChuriTiming.blinkGap(Random))
            repeat(ChuriTiming.blinks(Random)) {
                lid.animateTo(ChuriTiming.LID_CLOSED, tween(ChuriTiming.BLINK_CLOSE_MS, easing = ChuriTiming.BLINK_EASING))
                lid.animateTo(1f, tween(ChuriTiming.BLINK_OPEN_MS, easing = ChuriTiming.BLINK_EASING))
            }
        }
    }
    LaunchedEffect(animate, glaring) {
        if (!animate || glaring) {
            tilt.animateTo(0f, tween(ChuriTiming.TILT_MOVE_MS, easing = ChuriTiming.TILT_EASING))
            return@LaunchedEffect
        }
        while (true) {
            delay(ChuriTiming.tiltGap(Random))
            tilt.animateTo(ChuriTiming.TILT_DEGREES, tween(ChuriTiming.TILT_MOVE_MS, easing = ChuriTiming.TILT_EASING))
            delay(ChuriTiming.TILT_HOLD_MS)
            tilt.animateTo(0f, tween(ChuriTiming.TILT_MOVE_MS, easing = ChuriTiming.TILT_EASING))
        }
    }
    LaunchedEffect(glaring) {
        if (!animate) cover.snapTo(if (glaring) 1f else 0f)
        else if (!glaring || hops == landed) {
            val ms = if (glaring) ChuriTiming.GLARE_IN_MS else ChuriTiming.GLARE_OUT_MS
            cover.animateTo(if (glaring) 1f else 0f, tween(ms, easing = ChuriTiming.GLARE_EASING))
        }
    }
    LaunchedEffect(hops) {
        if (hops == landed) return@LaunchedEffect
        if (animate) coroutineScope {
            launch {
                bangAlpha.snapTo(1f)
                bang.snapTo(0f)
                bang.animateTo(1f, tween(ChuriTiming.BANG_IN_MS, easing = ChuriTiming.BANG_EASING))
                delay(ChuriTiming.BANG_HOLD_MS)
                bangAlpha.animateTo(0f, tween(ChuriTiming.BANG_OUT_MS))
            }
            squash.animateTo(-1f, tween(ChuriTiming.HOP_CROUCH_MS))
            coroutineScope {
                launch { hop.animateTo(1f, tween(ChuriTiming.HOP_UP_MS, easing = ChuriTiming.HOP_UP_EASING)) }
                squash.animateTo(1f, tween(ChuriTiming.HOP_UP_MS))
            }
            if (glaringNow) launch { cover.animateTo(1f, tween(ChuriTiming.HOP_DOWN_MS, easing = ChuriTiming.GLARE_EASING)) }
            coroutineScope {
                launch { hop.animateTo(0f, tween(ChuriTiming.HOP_DOWN_MS, easing = ChuriTiming.HOP_DOWN_EASING)) }
                squash.animateTo(-0.6f, tween(ChuriTiming.HOP_DOWN_MS, easing = ChuriTiming.HOP_DOWN_EASING))
            }
            squash.animateTo(0f, tween(ChuriTiming.HOP_SETTLE_MS))
        }
        landed = hops
        // The eye follows whatever [glaring] became while Churi was in the air.
        if (animate) cover.animateTo(if (glaringNow) 1f else 0f, tween(ChuriTiming.GLARE_IN_MS, easing = ChuriTiming.GLARE_EASING))
        else cover.snapTo(if (glaringNow) 1f else 0f)
    }
    LaunchedEffect(nods) {
        if (!animate || nods == firstNods) return@LaunchedEffect
        repeat(ChuriTiming.NOD_TIMES) {
            nod.animateTo(ChuriTiming.NOD_DEGREES, tween(ChuriTiming.NOD_DOWN_MS, easing = ChuriTiming.NOD_EASING))
            nod.animateTo(0f, tween(ChuriTiming.NOD_UP_MS, easing = ChuriTiming.NOD_EASING))
        }
    }

    Canvas(modifier) {
        val b = breath.value
        val up = hop.value
        val sq = ChuriTiming.HOP_SQUASH * squash.value
        scale(minOf(size.width, size.height) / VIEWBOX, Offset.Zero) {
            // The shadow shrinks as Churi leaves the ground.
            scale((1f - ChuriTiming.SHADOW_SHRINK * b) * (1f - 0.3f * up), 1f - 0.3f * up, Shape.shadowCenter) {
                drawOval(Shadow, Shape.shadowTopLeft, Shape.shadowSize)
            }
            withTransform({
                translate(top = -ChuriTiming.HOP_HEIGHT * up)
                scale(1f - 0.6f * sq, 1f + sq, Shape.ground)
            }) {
                drawPath(Shape.feet, Feet)
                withTransform({
                    rotate(tilt.value + nod.value, ChuriTiming.pivot)
                    translate(top = -ChuriTiming.BREATH_RISE * b)
                    scale(1f - ChuriTiming.BREATH_SQUEEZE * b, 1f + ChuriTiming.BREATH_STRETCH * b, ChuriTiming.pivot)
                }) {
                    drawPath(Shape.body, Body)
                    drawPath(Shape.beak, Body)
                    withTransform({
                        rotate(Shape.EYE_DEGREES, Shape.eyeCenter)
                        scale(1f, lid.value, Shape.eyeCenter)
                    }) {
                        drawOval(Eye, Shape.eyeTopLeft, Shape.eyeSize)
                    }
                    if (cover.value > 0f) {
                        translate(top = -ChuriTiming.GLARE_DROP * (1f - cover.value)) {
                            drawPath(Shape.eyeCover, Body)
                        }
                    }
                }
            }
            // The "!" grows from its foot above Churi's head, outside the canvas.
            if (bang.value > 0f && bangAlpha.value > 0f) {
                withTransform({
                    scale(bang.value, bang.value, Shape.bangFoot)
                    translate(Shape.BANG_LEFT, Shape.BANG_TOP)
                    scale(Shape.BANG_SCALE, Shape.BANG_SCALE, Offset.Zero)
                }) {
                    drawPath(Shape.bang, Feet, alpha = bangAlpha.value)
                }
            }
        }
    }
}

/** Motion settings, tuned with client/tools/churi-tuner.html; lengths are in viewBox units. */
internal object ChuriTiming {
    const val BREATH_MS = 1_200
    const val BREATH_RISE = 8f
    const val BREATH_STRETCH = 0.025f
    const val BREATH_SQUEEZE = 0.008f
    const val SHADOW_SHRINK = 0.03f
    val BREATH_EASING: Easing = FastOutSlowInEasing

    const val BLINK_MIN_GAP_MS = 2_500L
    const val BLINK_MAX_GAP_MS = 5_000L
    const val BLINK_CLOSE_MS = 60
    const val BLINK_OPEN_MS = 90
    const val LID_CLOSED = 0.1f
    const val DOUBLE_BLINK = 0.2f
    val BLINK_EASING: Easing = FastOutSlowInEasing

    const val TILT_MIN_GAP_MS = 6_000L
    const val TILT_MAX_GAP_MS = 10_000L
    const val TILT_DEGREES = 6f
    const val TILT_MOVE_MS = 450
    const val TILT_HOLD_MS = 700L
    val TILT_EASING: Easing = FastOutSlowInEasing

    const val NOD_DEGREES = -8f
    const val NOD_DOWN_MS = 140
    const val NOD_UP_MS = 160
    const val NOD_TIMES = 2
    val NOD_EASING: Easing = FastOutSlowInEasing

    const val GLARE_DROP = 70f
    const val GLARE_IN_MS = 180
    const val GLARE_OUT_MS = 250
    val GLARE_EASING: Easing = FastOutSlowInEasing

    const val HOP_HEIGHT = 22f
    const val HOP_SQUASH = 0.1f
    const val HOP_CROUCH_MS = 70
    const val HOP_UP_MS = 150
    val HOP_UP_EASING: Easing = EaseOutCubic
    /** The glare closes over the way down, so it ends as Churi lands. */
    const val HOP_DOWN_MS = 180
    val HOP_DOWN_EASING: Easing = FastOutLinearInEasing
    const val HOP_SETTLE_MS = 160
    const val BANG_IN_MS = 180
    const val BANG_HOLD_MS = 800L
    const val BANG_OUT_MS = 100
    val BANG_EASING: Easing = EaseOutBack

    /** The body sways and breathes around where it sits on its feet. */
    val pivot = Offset(560f, 740f)

    fun blinkGap(random: Random): Long = random.nextLong(BLINK_MIN_GAP_MS, BLINK_MAX_GAP_MS)

    /** Now and then a quick double blink. */
    fun blinks(random: Random): Int = if (random.nextFloat() < DOUBLE_BLINK) 2 else 1

    fun tiltGap(random: Random): Long = random.nextLong(TILT_MIN_GAP_MS, TILT_MAX_GAP_MS)
}

private const val VIEWBOX = 1024f
private val Body = Color(0xFFFFD945)
private val Feet = Color(0xFFFFC242)
private val Eye = Color(0xFF141400)
private val Shadow = Color(0xFFE3E3E3)

/** Geometry of the Illustrator export (viewBox 0 0 1024 1024). */
private object Shape {
    private fun path(d: String) = PathParser().parsePathString(d).toPath()

    val body = path(
        "M974,403.69c0,185.71-170.41,336.26-380.63,336.26-116.35,0-220.5-46.11-290.33-118.8-48.14-13.44-90.81-38.9-124.1-72.7" +
            "-22.27-22.62-40.35-48.98-53.05-77.96-13.44-30.69-20.86-64.33-20.86-99.6,0-102.59,60.58-196.34,154.03-233.99" +
            ",23.66-9.53,54.92-24.81,70.26-32.46,4.43-2.21,9.87-.88,12.64,3.23,1.65,2.45,3.94,4.27,6.9,3.24,26.02-9.12," +
            "45.69-16.13,55.24-19.56,3.63-1.3,7.7-.42,10.41,2.32,3.07,3.09,7.34,6.35,10.69,4.88,51.14-22.59,107.09-31.13," +
            "168.17-31.13C803.59,67.42,974,217.97,974,403.69Z",
    )
    /** Body-coloured lid that slides down over the top of the eye for the glare. */
    val eyeCover = path("M261.47 521.63L512 444.7L381.21 413.87Z")
    val beak = path("M178.94,548.45l-103.77,20.26c-8.94,1.74-15.37-8.4-9.97-15.74l60.69-82.48C138.59,499.47,156.67,525.83,178.94,548.45Z")
    val feet = path(
        "M251.18 826.44L228.47 787.59L325.15 731.09L502.08 553.75L533.94 585.53L352.89 767Z" +
            "M356.14 834.15L331.12 756.2L258.8 736.22L270.78 692.85L366.53 719.3L398.99 820.4Z" +
            "M609.5 921.87L581.28 886.81L670.86 814.72L779.42 586.65L820.05 605.99L707.08 843.33Z" +
            "M729.03 907.17L677.07 849.43L592.58 830.73L602.31 786.79L700.87 808.61L762.48 877.07Z",
    )

    val shadowCenter = Offset(539.51f, 754.26f)
    val shadowSize = Size(2 * 434.49f, 2 * 202.32f)
    val shadowTopLeft = shadowCenter - Offset(434.49f, 202.32f)

    const val EYE_DEGREES = -11.08f
    val eyeCenter = Offset(346.02f, 500.64f)
    val eyeSize = Size(2 * 48.31f, 2 * 32.63f)
    val eyeTopLeft = eyeCenter - Offset(48.31f, 32.63f)

    /** Where Churi stands: it squashes and stretches around here when it hops. */
    val ground = Offset(540f, 900f)

    /** The "!" of the Figma frame "result · 째릿": 13 × 43 dp beside a 161 dp Churi, in its own units. */
    val bang = path(
        "M1.984 27.52L0.704 0H11.584L10.304 27.52H1.984Z" +
            "M6.144 42.688C2.624 42.688 0 40.064 0 36.544C0 33.024 2.624 30.4 6.144 30.4C9.664 30.4 12.288 33.024 12.288 36.544C12.288 40.064 9.664 42.688 6.144 42.688Z",
    )
    const val BANG_SCALE = VIEWBOX / 161f
    const val BANG_LEFT = 470.7f
    const val BANG_TOP = -381.7f
    val bangFoot = Offset(BANG_LEFT + 6.144f * BANG_SCALE, BANG_TOP + 42.688f * BANG_SCALE)
}

@Preview(showBackground = true)
@Composable
private fun ChuriPreview() {
    var nods by remember { mutableIntStateOf(0) }
    var hops by remember { mutableIntStateOf(0) }
    var glaring by remember { mutableStateOf(false) }
    Column {
        Churi(Modifier.size(161.dp), nods, hops, glaring)
        Button(onClick = { nods++ }) { Text("Nod") }
        Button(onClick = { glaring = !glaring }) { Text("Glare") }
        Button(onClick = { hops++; glaring = true }) { Text("Surprise") }
    }
}
