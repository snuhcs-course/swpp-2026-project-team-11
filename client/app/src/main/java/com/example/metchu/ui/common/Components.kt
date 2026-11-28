package com.example.metchu.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.metchu.ui.theme.MetchuColors
import com.example.metchu.ui.theme.MetchuType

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
        setShadowLayer(blur.toPx() * 0.87f, 0f, offsetY.toPx(), MetchuColors.Shadow.copy(alpha = alpha).toArgb())
    }
    drawIntoCanvas { it.drawOutline(outline, paint) }
}

/** The shadow of buttons that float over the screen: 0 2 10, 16 %. */
fun Modifier.floating(shape: Shape = CircleShape): Modifier = cssShadow(shape, 2.dp, 10.dp, 0.16f)

/** The shadow of chips and map pins: 0 2 8, 14 %. */
fun Modifier.chipShadow(shape: Shape = CircleShape): Modifier = cssShadow(shape, 2.dp, 8.dp, 0.14f)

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

/** The curve of the old sheets and capsules. */
val SheetEasing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

/** A white 44 dp circle with a shadow, holding a 20 dp icon. */
@Composable
fun CircleIconButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .size(44.dp)
            .pressScale(interaction, 0.92f)
            .floating()
            .clip(CircleShape)
            .background(Color.White)
            .clickable(interaction, indication = null, role = Role.Button, onClickLabel = description, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Image(icon, contentDescription = null, Modifier.size(20.dp), colorFilter = ColorFilter.tint(MetchuColors.Grey900))
    }
}

val TopRowHeight = 64.dp

/** The 64 dp row under the status bar: 44 dp buttons centered, 20 dp from the edges. */
@Composable
fun TopRow(
    modifier: Modifier = Modifier,
    arrangement: Arrangement.Horizontal = Arrangement.SpaceBetween,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier.fillMaxWidth().height(TopRowHeight).padding(horizontal = 20.dp),
        horizontalArrangement = arrangement,
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/**
 * The screen's next step, bottom-right 16 dp above the navigation bar: a 48 dp capsule with
 * a label and an icon. [filled] is the orange main action; otherwise white with orange ink.
 * [expanded] false folds it to the icon alone, as a Material extended FAB does.
 */
@Composable
fun ActionCapsule(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    filled: Boolean,
    modifier: Modifier = Modifier,
    expanded: Boolean = true
) {
    val interaction = remember { MutableInteractionSource() }
    val start by animateDpAsState(if (expanded) 22.dp else 15.dp, tween(260, easing = SheetEasing), label = "start")
    val end by animateDpAsState(if (expanded) 18.dp else 15.dp, tween(260, easing = SheetEasing), label = "end")
    val ink = if (filled) Color.White else MetchuColors.Primary
    Row(
        modifier
            .height(48.dp)
            .pressScale(interaction)
            .then(if (filled) Modifier.cssShadow(CircleShape, 6.dp, 20.dp, 0.2f) else Modifier.floating())
            .clip(CircleShape)
            .background(if (filled) MetchuColors.Primary else Color.White)
            .clickable(interaction, indication = null, role = Role.Button, onClickLabel = text, onClick = onClick)
            .semantics { contentDescription = text }
            .padding(start = start, end = end),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AnimatedVisibility(expanded, enter = fadeIn(tween(200)) + expandHorizontally(tween(260, easing = SheetEasing)), exit = fadeOut(tween(120)) + shrinkHorizontally(tween(260, easing = SheetEasing))) {
            Text(text, Modifier.padding(end = 6.dp), style = MetchuType.Label, color = ink, maxLines = 1)
        }
        Image(icon, null, Modifier.size(18.dp), colorFilter = ColorFilter.tint(ink))
    }
}

/** The canvas's line icons, from their SVG paths on a 24-unit grid; the group result still uses them. */
object Icons {
    private fun line(name: String, pathData: String, width: Float) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(
            pathData = addPathNodes(pathData),
            stroke = SolidColor(Color.Black), strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
        ).build()

    val Home = line("home", "M3.5 11L12 3.8 20.5 11M6 9.2V20h12V9.2M10 20v-5.5h4V20", 2.1f)
    val Plus = line("plus", "M12 5v14M5 12h14", 2.2f)
    /** Directions: a road sign with a right-turn arrow. */
    val Directions = line(
        "directions",
        "M10.6 3.4a2 2 0 0 1 2.8 0l7.2 7.2a2 2 0 0 1 0 2.8l-7.2 7.2a2 2 0 0 1-2.8 0l-7.2-7.2a2 2 0 0 1 0-2.8zM9.5 15v-3a1 1 0 0 1 1-1H15M13 9l2 2-2 2",
        2f
    )

    /** A map pin with a hole: filled, unlike the line icons. */
    val Pin = ImageVector.Builder("pin", 24.dp, 24.dp, 24f, 24f).addPath(
        pathData = addPathNodes("M12 21s-6.5-5.6-6.5-11A6.5 6.5 0 0 1 18.5 10c0 5.4-6.5 11-6.5 11zM14.4 10a2.4 2.4 0 1 0-4.8 0 2.4 2.4 0 1 0 4.8 0z"),
        fill = SolidColor(Color.Black),
        pathFillType = PathFillType.EvenOdd
    ).build()
    /** Agree: a thumb up. */
    val ThumbUp = line("thumbUp", "M7 10v11M14.5 5.5 13.6 10h5.6a2 2 0 0 1 1.9 2.6l-2.2 7A2 2 0 0 1 17 21H4.5a1.5 1.5 0 0 1-1.5-1.5v-8A1.5 1.5 0 0 1 4.5 10h2.7a2 2 0 0 0 1.8-1.1L11.8 3a2.6 2.6 0 0 1 2.7 2.5z", 2f)
    val Check = line("check", "M5 12.5l4.5 4.5L19 7.5", 2.4f)
}
