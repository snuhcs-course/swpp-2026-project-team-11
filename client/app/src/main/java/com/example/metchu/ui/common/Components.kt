package com.example.metchu.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.metchu.R
import com.example.metchu.ui.theme.Palette

/**
 * A CSS box-shadow (`0 [offsetY] [blur] rgba(26, 31, 38, [alpha])`) behind [shape].
 * Android's elevation shadows come out much fainter than the canvas, so the blur is
 * drawn directly. Put it before `clip` so the shadow is not cut off.
 */
fun Modifier.cssShadow(shape: Shape, offsetY: Dp, blur: Dp, alpha: Float): Modifier = drawBehind {
    val outline = shape.createOutline(size, layoutDirection, this)
    val paint = Paint()
    paint.asFrameworkPaint().apply {
        color = android.graphics.Color.WHITE
        // A CSS blur of B is a Gaussian of sigma B / 2; Skia's radius r is sigma ≈ 0.58 r.
        setShadowLayer(blur.toPx() * 0.87f, 0f, offsetY.toPx(), Palette.Text.copy(alpha = alpha).toArgb())
    }
    drawIntoCanvas { it.drawOutline(outline, paint) }
}

/** No ripple anywhere: pressed things shrink or turn grey instead, as in the canvas. */
object NoIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = object : Modifier.Node() {}
    override fun equals(other: Any?) = other === this
    override fun hashCode() = 0
}

/** Shrinks a little while pressed, like the canvas `.go:active` and `.dot:active` rules. */
@Composable
fun Modifier.pressScale(interaction: MutableInteractionSource, pressed: Float = 0.95f): Modifier {
    val isPressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (isPressed) pressed else 1f, label = "press")
    return scale(scale)
}

/** Whether [loading] has gone on for more than a moment ([SLOW_MS]), so a quick load shows no placeholder. */
@Composable
fun rememberSlow(loading: Boolean): Boolean {
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(loading) {
        slow = false
        if (!loading) return@LaunchedEffect
        // Timed as an animation, so it runs on the frame clock that UI tests drive.
        Animatable(0f).animateTo(1f, tween(SLOW_MS, easing = LinearEasing))
        slow = true
    }
    return loading && slow
}

private const val SLOW_MS = 300

/**
 * The [rows] rows of a [ListBox] on their way: soft grey bars where their text will be, gently
 * pulsing (still when the system turns animations off). TalkBack reads it as loading.
 */
@Composable
fun LoadingRows(rows: Int, modifier: Modifier = Modifier) {
    val pulse by if (rememberMotion()) {
        rememberInfiniteTransition(label = "pulse")
            .animateFloat(1f, PULSE_LOW, infiniteRepeatable(tween(PULSE_MS), RepeatMode.Reverse), label = "pulse")
    } else remember { mutableFloatStateOf(1f) }
    val loading = stringResource(R.string.loading)
    Column(modifier.clearAndSetSemantics { contentDescription = loading; testTag = "loadingRows" }) {
        repeat(rows) { i ->
            Box(Modifier.fillMaxWidth().height(40.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
                Box(
                    Modifier.fillMaxWidth(BarWidths[i % BarWidths.size]).height(12.dp)
                        .graphicsLayer { alpha = pulse }.clip(CircleShape).background(Palette.SurfaceSoft)
                )
                if (i < rows - 1) Divider(Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

private val BarWidths = listOf(0.55f, 0.4f, 0.7f)
private const val PULSE_MS = 700
private const val PULSE_LOW = 0.5f
