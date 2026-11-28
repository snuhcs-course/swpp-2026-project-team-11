package com.example.metchu.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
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

/** The spinner shown while a request runs. */
@Composable
fun Spinner(color: Color, size: Dp, modifier: Modifier = Modifier) {
    CircularProgressIndicator(modifier.size(size).testTag("loading"), color = color, strokeWidth = size / 9)
}
