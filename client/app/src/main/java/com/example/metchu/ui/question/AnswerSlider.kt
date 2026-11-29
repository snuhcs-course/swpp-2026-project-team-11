package com.example.metchu.ui.question

import android.view.HapticFeedbackConstants
import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.metchu.R
import com.example.metchu.data.model.AnswerId
import com.example.metchu.ui.common.COLOR_FADE_MS
import com.example.metchu.ui.common.ThinIcons
import com.example.metchu.ui.common.fadingColor
import com.example.metchu.ui.common.rememberMotion
import com.example.metchu.ui.theme.Palette
import com.example.metchu.ui.theme.Type
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * The five answers, no (left) to yes (right): the outer circles 64 dp with a cross or a check,
 * the inner ones 52 dp. A picked answer fills its circle in [fill]; its [label] shows under Churi in [ink].
 */
internal enum class Level(val id: String, val size: Dp, @StringRes val label: Int, val fill: Color, val ink: Color) {
    NO(AnswerId.NO, 64.dp, R.string.level_no, Palette.TextSecondary, Palette.TextSecondary),
    PROBABLY_NO(AnswerId.PROBABLY_NO, 52.dp, R.string.level_probably_no, Palette.TextSecondary, Palette.TextSecondary),
    ANY(AnswerId.ANY, 52.dp, R.string.level_any, Palette.LineStrong, Palette.TextSecondary),
    PROBABLY_YES(AnswerId.PROBABLY_YES, 52.dp, R.string.level_probably_yes, Palette.Accent, Palette.Accent),
    YES(AnswerId.YES, 64.dp, R.string.level_yes, Palette.Accent, Palette.Accent);

    companion object {
        fun of(id: String?): Level? = entries.firstOrNull { it.id == id }
    }
}

/** Letting go this far above or below the circles keeps the answer picked before the finger came down. */
private val CancelDistance = 60.dp

/**
 * The scale's captions and its five circles on a line. A tap picks a circle; a finger drawn
 * along the row moves the pick from circle to circle with a tick, and letting go far off the row
 * puts back what was picked before. The picked circle's fill glides to the next one and changes
 * colour. A new [question] drops a press still held, so letting go then picks nothing. Each
 * circle is a radio button for TalkBack and keyboards.
 */
@Composable
fun AnswerSlider(
    question: String,
    offered: Set<String>,
    selected: String?,
    enabled: Boolean,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val select by rememberUpdatedState(onSelect)
    val picked by rememberUpdatedState(selected)
    val tick = { id: String ->
        if (id != picked) {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            select(id)
        }
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val sizes = Level.entries.map { with(density) { it.size.toPx() } }
        val centers = scaleCenters(constraints.maxWidth.toFloat(), sizes)
        val allowed = Level.entries.indices.filter { Level.entries[it].id in offered }
        Column {
            Captions(centers)
            Box(
                Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .height(64.dp)
                    .selectableGroup()
                    .pointerInput(question, enabled, centers, allowed) {
                        if (!enabled) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            val before = picked
                            nearestLevel(down.position.x, centers, allowed)?.let { tick(Level.entries[it].id) }
                            val limit = CancelDistance.toPx()
                            var off = false
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                change.consume()
                                off = abs(change.position.y - size.height / 2) > limit
                                if (!off) nearestLevel(change.position.x, centers, allowed)?.let { tick(Level.entries[it].id) }
                            }
                            if (off && before != null) select(before)
                        }
                    }
                    .drawBehind {
                        val y = size.height / 2
                        // Dimmed with the circles' outlines, to the same colour.
                        val line = Palette.Divider.copy(alpha = if (enabled) 1f else DISABLED_INK)
                        drawLine(line, Offset(centers.first(), y), Offset(centers.last(), y), 1.dp.toPx())
                    }
            ) {
                Level.entries.forEachIndexed { index, level ->
                    Circle(level, centers[index], enabled && level.id in offered, level.id == selected) { tick(level.id) }
                }
                Thumb(Level.of(selected), centers)
            }
        }
    }
}

/** No, doesn't matter and yes, each centred over its circle. */
@Composable
private fun Captions(centers: List<Float>) {
    val texts = listOf(0 to R.string.answer_no, 2 to R.string.answer_any, 4 to R.string.answer_yes)
    Layout(
        content = { texts.forEach { (_, text) -> Text(stringResource(text), style = Type.Body, color = Palette.TextSecondary, maxLines = 1) } },
        modifier = Modifier.fillMaxWidth()
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0)) }
        layout(constraints.maxWidth, placeables.maxOf { it.height }) {
            placeables.forEachIndexed { i, p ->
                val x = (centers[texts[i].first] - p.width / 2f).roundToInt().coerceIn(0, constraints.maxWidth - p.width)
                p.place(x, 0)
            }
        }
    }
}

/**
 * One answer at rest: a white circle on the line, an outer one with its icon. Disabled, only its
 * outline and icon fade, as the line does; the white stays solid so the line does not show through.
 */
@Composable
private fun Circle(level: Level, center: Float, enabled: Boolean, on: Boolean, onPick: () -> Unit) {
    val description = stringResource(level.label)
    val half = with(LocalDensity.current) { level.size.toPx() / 2 }
    val ink = if (enabled) 1f else DISABLED_INK
    Box(
        Modifier
            .offset { IntOffset((center - half).roundToInt(), 0) }
            .padding(top = (64.dp - level.size) / 2)
            .size(level.size)
            .clip(CircleShape)
            .background(Palette.Surface)
            .border(1.dp, Palette.Divider.copy(alpha = ink), CircleShape)
            .semantics {
                role = Role.RadioButton
                contentDescription = description
                selected = on
                if (enabled) onClick { onPick(); true }
            }
            .testTag("answer_${level.id}"),
        contentAlignment = Alignment.Center
    ) {
        LevelIcon(level, Palette.LineStrong.copy(alpha = ink))
    }
}

/** How strong a disabled circle's outline and icon stay. */
private const val DISABLED_INK = 0.3f

/**
 * The picked answer's fill. It appears where the first pick is, then glides from circle to circle,
 * changing size and colour on the way.
 */
@Composable
private fun Thumb(level: Level?, centers: List<Float>) {
    val animate = rememberMotion()
    val density = LocalDensity.current
    val x = remember { Animatable(0f) }
    val diameter = remember { Animatable(0f) }
    var shown by remember { mutableStateOf(level) }
    LaunchedEffect(level) {
        val target = level ?: return@LaunchedEffect
        val index = target.ordinal
        val size = with(density) { target.size.toPx() }
        if (shown == null || !animate) {
            x.snapTo(centers[index])
            diameter.snapTo(size)
        } else {
            val motion = tween<Float>(THUMB_MS, easing = FastOutSlowInEasing)
            coroutineScope {
                launch { x.animateTo(centers[index], motion) }
                diameter.animateTo(size, motion)
            }
        }
        shown = target
    }
    val alpha by animateFloatAsState(if (level != null) 1f else 0f, tween(COLOR_FADE_MS), label = "thumb")
    val last = level ?: shown ?: return
    val fill = fadingColor(last.fill, "thumbFill")
    val d = with(density) { diameter.value.toDp() }
    Box(
        Modifier
            .offset { IntOffset((x.value - diameter.value / 2).roundToInt(), ((64.dp.toPx() - diameter.value) / 2).roundToInt()) }
            .size(d)
            .alpha(alpha)
            .clip(CircleShape)
            .background(fill)
            .testTag("thumb"),
        contentAlignment = Alignment.Center
    ) {
        Crossfade(last, animationSpec = tween(COLOR_FADE_MS), label = "thumbIcon") {
            LevelIcon(it, if (it == Level.YES) Palette.OnAccent else Palette.Surface)
        }
    }
}

@Composable
private fun LevelIcon(level: Level, tint: Color) {
    val icon = when (level) {
        Level.NO -> ThinIcons.Cross
        Level.YES -> ThinIcons.Check
        else -> return
    }
    Image(icon, null, Modifier.size(28.dp), colorFilter = ColorFilter.tint(tint))
}

/** The picked answer in words, in its colour: the line under Churi. Nothing while none is picked. */
@Composable
fun AnswerLabel(selected: String?, modifier: Modifier = Modifier) {
    Crossfade(Level.of(selected), modifier, tween(COLOR_FADE_MS), label = "answerLabel") { level ->
        Text(
            level?.let { stringResource(it.label) }.orEmpty(),
            Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.testTag("answerLabel"),
            style = LabelStyle,
            color = level?.ink ?: Palette.TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

/** The line under Churi: the bubble's size, bold. */
internal val LabelStyle = Type.Bubble.copy(fontWeight = FontWeight.Bold)

private const val THUMB_MS = 200
