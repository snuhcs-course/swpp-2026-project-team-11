package com.example.metchu.ui.common

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.metchu.R
import com.example.metchu.ui.theme.Palette
import com.example.metchu.ui.theme.Type
import kotlinx.coroutines.delay

/*
 * The building blocks of the metchu-new design (i5-P22): 40 dp buttons and rows, 20 dp
 * corners, divider-coloured outlines, Churi's speech bubbles and the thin icons.
 */

/** How long a pressed or toggled control takes to change colour. */
const val COLOR_FADE_MS = 150

/** The corner of every box, button and field. */
val BoxShape = RoundedCornerShape(20.dp)

/** A colour that fades to [target] instead of jumping. */
@Composable
fun fadingColor(target: Color, label: String = "color"): Color =
    animateColorAsState(target, tween(COLOR_FADE_MS), label = label).value

/** [content] while [visible], fading in and out over [COLOR_FADE_MS] (at once with animations off). */
@Composable
fun Fading(visible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val spec = tween<Float>(if (rememberMotion()) COLOR_FADE_MS else 0)
    AnimatedVisibility(visible, modifier, fadeIn(spec), fadeOut(spec)) { content() }
}

/** 1 while [visible] and 0 while not, fading between them over [COLOR_FADE_MS]. */
@Composable
fun fadingAlpha(visible: Boolean, label: String = "alpha"): Float =
    animateFloatAsState(if (visible) 1f else 0f, tween(COLOR_FADE_MS), label = label).value

/**
 * [content] while [visible]: it unfolds down from its top edge, fading in and growing from
 * [UNFOLD_SCALE], and folds back up the same way, over [Motion.UNFOLD_MS] (at once with animations
 * off). Shown from the start it is simply there, unless it [appears] later, such as a member who joins.
 */
@Composable
fun Unfolding(visible: Boolean, modifier: Modifier = Modifier, appears: Boolean = false, content: @Composable () -> Unit) {
    val state = remember { MutableTransitionState(visible && !appears) }
    state.targetState = visible
    val ms = if (rememberMotion()) Motion.UNFOLD_MS else 0
    AnimatedVisibility(
        state, modifier,
        enter = expandVertically(tween(ms), Alignment.Top) + fadeIn(tween(ms)) + scaleIn(tween(ms), UNFOLD_SCALE, TopEdge),
        exit = shrinkVertically(tween(ms), Alignment.Top) + fadeOut(tween(ms)) + scaleOut(tween(ms), UNFOLD_SCALE, TopEdge)
    ) { content() }
}

private const val UNFOLD_SCALE = 0.96f
private val TopEdge = TransformOrigin(0.5f, 0f)

/** [value], or while it is null the last value it had: what something on its way out keeps showing. */
@Composable
fun <T : Any> lastNonNull(value: T?): T? {
    var last by remember { mutableStateOf(value) }
    if (value != null) last = value
    return last
}

/** A small underlined link in 12 sp, grey unless [color] says otherwise, such as "Recommend now". */
@Composable
fun TextLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    Text(
        text,
        modifier.clickable(role = Role.Button, onClick = onClick),
        style = Type.Caption.copy(textDecoration = TextDecoration.Underline),
        color = color,
        maxLines = 1
    )
}

enum class ButtonKind { PRIMARY, SECONDARY }

/**
 * The full-width 40 dp button: yellow [ButtonKind.PRIMARY] or white outlined
 * [ButtonKind.SECONDARY]. Disabled, the primary one turns grey until it can be used. A
 * secondary one that is the current pick of several (a language) is [selected]: a yellow outline.
 * An [icon] stands 16 dp in, in the light line grey, and the label centres in the rest.
 * While [busy] (a request it started is running) it looks and acts disabled, and says it is loading.
 */
@Composable
fun MetchuButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.PRIMARY,
    enabled: Boolean = true,
    busy: Boolean = false,
    selected: Boolean = false,
    icon: ImageVector? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val primary = kind == ButtonKind.PRIMARY
    val usable = enabled && !busy
    val fill = fadingColor(
        when {
            primary && !usable -> Palette.Divider
            primary -> if (isPressed) Palette.Accent.darken() else Palette.Accent
            else -> if (isPressed) Palette.SurfaceSoft else Palette.Surface
        },
        "fill"
    )
    val ink = fadingColor(if (primary && usable || selected) Palette.OnAccent else Palette.TextSecondary, "ink")
    val outline = fadingColor(if (selected) Palette.Accent else Palette.Divider, "outline")
    val loading = stringResource(R.string.loading)
    Box(
        modifier
            .fillMaxWidth()
            .height(40.dp)
            .pressScale(interaction, 0.98f)
            .clip(BoxShape)
            .background(fill)
            .then(if (primary) Modifier else Modifier.border(1.dp, outline, BoxShape))
            .clickable(interaction, indication = null, enabled = usable, role = Role.Button, onClick = onClick)
            .semantics {
                if (selected) this.selected = true
                if (busy) stateDescription = loading
            },
        contentAlignment = Alignment.Center
    ) {
        val label = @Composable {
            Crossfade(text, animationSpec = tween(COLOR_FADE_MS), label = "label") { Text(it, style = Type.Button, color = ink, maxLines = 1) }
        }
        if (icon == null) label()
        else Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(icon, null, colorFilter = ColorFilter.tint(Palette.LineStrong))
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { label() }
        }
    }
}

/**
 * A 30 dp capsule: soft grey with grey text, or white with a yellow outline and dark text once
 * [on]. For picks like the meal: one of several ([Role.RadioButton]) or any number ([Role.Checkbox]).
 */
@Composable
fun Capsule(text: String, on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, role: Role = Role.Checkbox) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .height(30.dp)
            .pressScale(interaction, 0.95f)
            .pickedLook(on)
            .selectable(on, interaction, indication = null, role = role, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = pickStyle(), color = pickedInk(on), maxLines = 1)
    }
}

/** A capsule's fill and outline: soft grey, or white with a yellow outline once [on]. */
@Composable
private fun Modifier.pickedLook(on: Boolean): Modifier = clip(CircleShape)
    .background(fadingColor(if (on) Palette.Surface else Palette.SurfaceSoft))
    .border(1.dp, fadingColor(if (on) Palette.Accent else Color.Transparent, "outline"), CircleShape)

@Composable
private fun pickedInk(on: Boolean): Color = fadingColor(if (on) Palette.Text else Palette.TextSecondary, "ink")

/** The text of a pick (a capsule or a round toggle): 14 sp, but 12 in English, whose words run longer. */
@Composable
private fun pickStyle(): TextStyle = if (shownLanguage() == "ko") Type.Body else Type.Caption

/**
 * A 30 dp capsule button with a 12 sp label, such as "All menus" on a place: an unpicked
 * [Capsule]'s look, or a picked one's while [on] (marked selected).
 */
@Composable
fun SmallButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, on: Boolean = false) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .height(30.dp)
            .pressScale(interaction, 0.95f)
            .pickedLook(on)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { if (on) selected = true }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = Type.Caption, color = pickedInk(on), maxLines = 1)
    }
}

/** A white 40 dp round button with a divider outline and a 20 dp grey icon, such as sharing beside a full-width button. */
@Composable
fun RoundIconButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    Box(
        modifier
            .size(40.dp)
            .pressScale(interaction, 0.95f)
            .clip(CircleShape)
            .background(fadingColor(if (isPressed) Palette.SurfaceSoft else Palette.Surface))
            .border(1.dp, Palette.Divider, CircleShape)
            .clickable(interaction, indication = null, role = Role.Button, onClickLabel = description, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Image(icon, null, Modifier.size(20.dp), colorFilter = ColorFilter.tint(Palette.TextSecondary))
    }
}

/**
 * A 28 dp thin icon in the navigation grey, with a 44 dp touch area: put it 12 dp from the
 * screen edge so the icon sits 20 dp in.
 */
@Composable
fun NavButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = Palette.IconNav) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .size(NavTouch)
            .pressScale(interaction, 0.88f)
            .clickable(interaction, indication = null, role = Role.Button, onClickLabel = description, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Image(icon, null, Modifier.size(28.dp), colorFilter = ColorFilter.tint(tint))
    }
}

/** The bar under the status bar: 28 dp icons 20 dp from the edges, a centered title, content from 65 dp. */
val TopBarHeight = 65.dp

private val NavTouch = 44.dp

/**
 * How far below the [TopBar]'s top the middle of its [NavButton] icons and title is: halfway
 * down, so the bar has as much room above them as below. A [TopBar] `center` lines up on it.
 */
val TopBarIconCenter = TopBarHeight / 2

/**
 * The top bar, [height] tall, its icons and [title] halfway down. [center] takes the [title]'s
 * place when the bar holds more than a word, such as a progress bar: it spans from 20 dp past the
 * icons (or the screen's 20 dp margin where there is none) and from the bar's top.
 */
@Composable
fun TopBar(
    modifier: Modifier = Modifier,
    title: String? = null,
    start: (@Composable () -> Unit)? = null,
    end: (@Composable () -> Unit)? = null,
    height: Dp = TopBarHeight,
    center: (@Composable () -> Unit)? = null
) {
    Box(modifier.fillMaxWidth().statusBarsPadding().height(height)) {
        Box(Modifier.align(Alignment.CenterStart).padding(start = 12.dp)) { start?.invoke() }
        if (title != null) {
            Crossfade(title, Modifier.align(Alignment.Center).padding(horizontal = 64.dp), tween(COLOR_FADE_MS), label = "title") {
                Text(it, style = Type.Title, maxLines = 1)
            }
        }
        if (center != null) {
            Box(
                Modifier.fillMaxWidth().padding(start = if (start != null) 60.dp else 20.dp, end = if (end != null) 60.dp else 20.dp),
                contentAlignment = Alignment.TopCenter
            ) { center() }
        }
        Box(Modifier.align(Alignment.CenterEnd).padding(end = 12.dp)) { end?.invoke() }
    }
}

/** A white box with a divider outline and 20 dp corners, holding [ListRow]s inside the outline. */
@Composable
fun ListBox(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(BoxShape).background(Palette.Surface).border(1.dp, Palette.Divider, BoxShape).padding(1.dp),
        content = content
    )
}

/**
 * A row of a [ListBox], 40 dp, or 66 dp with a grey [detail] line under the label. After the
 * label: an optional grey [value] (cut short when long), [trailing], a yellow check when
 * [checked] (the label turns yellow too) and a chevron when it opens a page. [divider] draws
 * the line under it. Disabled, the label and value turn the light line grey. [labelColor]
 * colours the label otherwise, such as this phone's own row in yellow.
 */
@Composable
fun ListRow(
    label: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    value: String? = null,
    checked: Boolean = false,
    chevron: Boolean = false,
    divider: Boolean = true,
    enabled: Boolean = true,
    labelColor: Color? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val labelColor = fadingColor(
        when {
            !enabled -> Palette.LineStrong
            checked -> Palette.Accent
            else -> labelColor ?: Palette.Text
        },
        "label"
    )
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .background(fadingColor(if (isPressed) Palette.SurfaceSoft else Palette.Surface))
            .then(
                if (onClick != null) Modifier.clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
                else Modifier
            )
            .semantics { if (checked) selected = true }
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .padding(start = 16.dp, end = 12.dp, top = if (detail == null) 8.dp else 12.dp, bottom = if (detail == null) 8.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // A value keeps its place once shown, so it can fade out (unread once gone) and another fade in.
            val shownValue = lastNonNull(value)
            Column(if (shownValue == null) Modifier.weight(1f) else Modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(label, style = Type.Body, color = labelColor)
                if (detail != null) Text(detail, style = Type.Caption)
            }
            if (shownValue != null) {
                val valueColor = fadingColor(if (enabled) Palette.TextSecondary else Palette.LineStrong, "value")
                val gone = if (value == null) Modifier.clearAndSetSemantics {} else Modifier
                Crossfade(shownValue, Modifier.weight(1f).alpha(fadingAlpha(value != null, "value")).then(gone), tween(COLOR_FADE_MS), label = "value") {
                    Text(
                        it, Modifier.fillMaxWidth(), style = Type.Body, color = valueColor,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End
                    )
                }
            }
            trailing?.invoke()
            Fading(checked) { Image(ThinIcons.Check, null, Modifier.size(20.dp), colorFilter = ColorFilter.tint(Palette.Accent)) }
            if (chevron) Image(ThinIcons.ChevronRight, null, Modifier.size(20.dp), colorFilter = ColorFilter.tint(Palette.TextSecondary))
        }
        Divider(Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp).alpha(fadingAlpha(divider, "divider")))
    }
}

/**
 * A 40 dp text field as a row of a [ListBox], with a grey [placeholder] until something is
 * typed; [modifier] goes to the field. [secret] hides what is typed; [onDone] runs on the keyboard's [action] key.
 */
@Composable
fun TextFieldRow(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    secret: Boolean = false,
    action: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {},
    divider: Boolean = true
) {
    Box(Modifier.fillMaxWidth().height(40.dp)) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            // On the field itself, so a test tag reaches what takes the text.
            modifier = modifier.fillMaxSize().padding(horizontal = 16.dp).semantics { contentDescription = placeholder },
            singleLine = true,
            textStyle = Type.Body,
            cursorBrush = SolidColor(Palette.Accent),
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (secret) KeyboardType.Password else KeyboardType.Text,
                autoCorrectEnabled = false,
                imeAction = action
            ),
            keyboardActions = KeyboardActions { onDone() },
            decorationBox = { field ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text(placeholder, style = Type.Body, color = Palette.TextSecondary)
                    field()
                }
            }
        )
        Divider(Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp).alpha(fadingAlpha(divider, "divider")))
    }
}

/** A round pick that fills its width: soft grey with grey text, or yellow once [on]. For grids like the allergies. */
@Composable
fun CircleToggle(text: String, on: Boolean, onToggle: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .aspectRatio(1f)
            .pressScale(interaction, 0.95f)
            .clip(CircleShape)
            .background(fadingColor(if (on) Palette.Accent else Palette.SurfaceSoft))
            .toggleable(on, interaction, indication = null, role = Role.Checkbox, onValueChange = onToggle),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text, Modifier.padding(horizontal = 6.dp), style = pickStyle(), color = fadingColor(if (on) Palette.OnAccent else Palette.TextSecondary),
            textAlign = TextAlign.Center, maxLines = 2
        )
    }
}

/**
 * A page under a [TopBar] with [title] and a back button: [content] scrolls in a column 20 dp
 * from the sides, its boxes 16 dp apart, and stays clear of the navigation bar.
 */
@Composable
fun Page(title: String, onBack: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxSize().background(Palette.Surface)) {
        TopBar(title = title, start = { NavButton(ThinIcons.Back, stringResource(R.string.back), onBack, Modifier.testTag("back")) })
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content
        )
    }
}

/** A 1 dp line, in the divider colour unless [color] says otherwise. */
@Composable
fun Divider(modifier: Modifier = Modifier, color: Color = Palette.Divider) {
    Box(modifier.fillMaxWidth().height(1.dp).background(color))
}

/**
 * A row of a [ListBox] with a grey [label] on the left and its [choices], such as [Capsule]s
 * 6 dp apart, on the right; they wrap onto a second line when the row is too narrow.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChoiceRow(label: String, modifier: Modifier = Modifier, divider: Boolean = true, choices: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 16.dp, end = 12.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(label, style = Type.Body, color = Palette.TextSecondary)
            FlowRow(
                Modifier.weight(1f).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) { choices() }
        }
        if (divider) Divider(Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp))
    }
}

enum class Tail { BOTTOM, RIGHT }

/** How far a bubble's tail sticks out of its box. */
internal val BubbleTail = 9.dp

/**
 * Churi's speech bubble: white, a divider outline, 12 dp corners and an 18 × 9 tail, below
 * the middle ([Tail.BOTTOM]) or on the right toward a small Churi ([Tail.RIGHT], 27 dp down).
 */
class BubbleShape(private val tail: Tail) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        val radius = 12.dp.toPx()
        val long = 18.dp.toPx()
        val short = BubbleTail.toPx()
        val body = Path().apply {
            addRoundRect(
                RoundRect(
                    0f, 0f,
                    if (tail == Tail.RIGHT) size.width - short else size.width,
                    if (tail == Tail.BOTTOM) size.height - short else size.height,
                    CornerRadius(radius)
                )
            )
        }
        val point = Path().apply {
            if (tail == Tail.BOTTOM) {
                val mid = size.width / 2
                val top = size.height - short - 1
                moveTo(mid - long / 2, top); lineTo(mid, size.height); lineTo(mid + long / 2, top); close()
            } else {
                val left = size.width - short - 1
                val top = 27.dp.toPx()
                moveTo(left, top); lineTo(size.width, top + long / 2); lineTo(left, top + long); close()
            }
        }
        Outline.Generic(Path.combine(PathOperation.Union, body, point))
    }
}

/** Timings shared by the screens, tuned with client/tools/churi-tuner.html and churi-result-sim.html. */
object Motion {
    const val TYPE_CHAR_MS = 20L

    /**
     * A box that opens under what opened it (a bar's list, a restaurant's dishes) unfolds and
     * folds back with the yellow +'s easing, a little slower since it travels further.
     */
    const val UNFOLD_MS = 220

    /**
     * Overshoots a little and settles, like EaseOutBack, which can throw near its end on
     * this Compose version ("The cubic curve ... has no solution").
     */
    val BACK_OUT = Easing { t -> 1 + 2.70158f * (t - 1) * (t - 1) * (t - 1) + 1.70158f * (t - 1) * (t - 1) }

    /**
     * A screen with Churi's bubble comes in once the last one has faded and Churi has nearly
     * reached its place: its content fades in as the bubble pops, and the bubble types after.
     */
    const val ENTER_DELAY_MS = 300
    const val ENTER_MS = 200

    /** After the last answer the question fades, Churi hops with a "!", and then it speaks. */
    const val QUESTION_FADE_MS = 200
    const val REVEAL_BANG_DELAY_MS = 250L
    const val REVEAL_TALK_DELAY_MS = 1_400L

    /** The result map fades in over Churi, and its sheet slides up a moment later. */
    const val MAP_FADE_MS = 350
    const val SHEET_DELAY_MS = 150
    const val SHEET_UP_MS = 450
    val SHEET_UP_EASING: Easing = EaseOutCubic

    /** Leaving a result, the sheet drops first and then the map fades out, blurring. */
    const val SHEET_DOWN_MS = 280
    val SHEET_DOWN_EASING: Easing = FastOutLinearInEasing
    const val MAP_OUT_MS = 300
    val MAP_OUT_BLUR = 8.dp
}

/** False when the system turns animations off: then everything shows at once. */
@Composable
fun rememberMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
    }
}

/** What Churi says in a box at least 72 dp tall, typed in letter by letter at [Motion.TYPE_CHAR_MS]; [onTyped] once it is all out. */
@Composable
fun SpeechBubble(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    tail: Tail = Tail.BOTTOM,
    typed: Boolean = true,
    onTyped: () -> Unit = {}
) {
    val shape = remember(tail) { BubbleShape(tail) }
    Box(
        modifier
            .popsIn(if (tail == Tail.BOTTOM) TransformOrigin(0.5f, 1f) else TransformOrigin(1f, 0.5f))
            .clip(shape)
            .background(Palette.Surface)
            .border(1.dp, Palette.Divider, shape)
            .padding(
                start = 16.dp, top = 16.dp,
                end = if (tail == Tail.RIGHT) 16.dp + BubbleTail else 16.dp,
                bottom = if (tail == Tail.BOTTOM) 16.dp + BubbleTail else 16.dp
            )
            .heightIn(min = 40.dp)
            .testTag("bubble"),
        contentAlignment = Alignment.CenterStart
    ) {
        TypingText(text, Type.Bubble, typed = typed, onTyped = onTyped)
    }
}

@Composable
fun SpeechBubble(text: String, modifier: Modifier = Modifier, tail: Tail = Tail.BOTTOM, typed: Boolean = true, onTyped: () -> Unit = {}) =
    SpeechBubble(AnnotatedString(text), modifier, tail, typed, onTyped)

/**
 * Text that types itself in from left to right once its screen has come in. The letters still
 * to come take their place (transparent), so the box holding it is its final size from the start.
 */
@Composable
fun TypingText(text: AnnotatedString, style: TextStyle, modifier: Modifier = Modifier, typed: Boolean = true, onTyped: () -> Unit = {}) {
    val animate = rememberMotion()
    var shown by remember(text) { mutableIntStateOf(if (typed && animate) 0 else text.length) }
    // Typing waits for the screen to have come in, and goes on if it then leaves.
    var began by remember { mutableStateOf(!animate) }
    if (screenSettled()) began = true
    LaunchedEffect(text, began) {
        if (!began) return@LaunchedEffect
        while (shown < text.length) {
            if (!text[shown].isWhitespace()) delay(Motion.TYPE_CHAR_MS)
            shown++
        }
        onTyped()
    }
    val visible = if (shown >= text.length) text else buildAnnotatedString {
        append(text)
        addStyle(SpanStyle(color = Color.Transparent), shown, text.length)
    }
    Text(visible, modifier, style = style)
}

/** A darker shade for a pressed yellow button. */
fun Color.darken(by: Float = 0.06f): Color = Color(red * (1 - by), green * (1 - by), blue * (1 - by), alpha)

/** The thin icons of metchu-new, from the Figma icon page (1.5 strokes on a 24 grid, 1.75 on 28). */
object ThinIcons {
    private fun stroke(name: String, size: Float, width: Float, vararg paths: String): ImageVector {
        val builder = ImageVector.Builder(name, size.dp, size.dp, size, size)
        for (p in paths) {
            builder.addPath(
                pathData = addPathNodes(p), stroke = SolidColor(Color.Black), strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
            )
        }
        return builder.build()
    }

    private fun fill(name: String, d: String) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(pathData = addPathNodes(d), fill = SolidColor(Color.Black)).build()

    val Back = stroke("back", 28f, 1.75f, "M22.17 14H5.83", "M14 22.17L5.83 14L14 5.83")
    val Home = stroke(
        "home", 28f, 1.75f, "M4.08 12.25L14 4.08L23.92 12.25",
        "M6.42 10.5V22.75a1.17 1.17 0 0 0 1.17 1.17h4.08v-7h4.67v7h4.08a1.17 1.17 0 0 0 1.17-1.17V10.5"
    )
    /** Lucide's settings gear scaled from 24 to 28. */
    val Settings = stroke(
        "settings", 24f, 1.5f,
        "M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z",
        "M15 12a3 3 0 1 1-6 0 3 3 0 0 1 6 0z"
    )
    val ChevronDown = stroke("chevronDown", 24f, 1.5f, "M6 9L12 15L18 9")
    val Cross = stroke("cross", 24f, 1.5f, "M18 6L6 18", "M6 6L18 18")
    val Check = stroke("check", 24f, 1.5f, "M20 6L9 17L4 12")
    val Plus = stroke("plus", 24f, 1.5f, "M12 5V19M5 12H19")
    val Star = stroke("star", 24f, 1.5f, "M12 3.5L14.6 8.8L20.5 9.7L16.25 13.8L17.25 19.65L12 16.9L6.75 19.65L7.75 13.8L3.5 9.7L9.4 8.8L12 3.5Z")
    val StarFilled = fill("starFilled", "M12 17.27L18.18 21L16.54 13.97L22 9.24L14.81 8.63L12 2L9.19 8.63L2 9.24L7.46 13.97L5.82 21L12 17.27Z")
    /** Lucide's heart, for agreeing on a group's restaurant; [HeartFilled] once agreed. */
    val Heart = stroke("heart", 24f, 1.5f, "M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7z")
    val HeartFilled = fill("heartFilled", "M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7z")
    /** Figma's icon/my-location: a dot in a ring with four ticks. */
    val MyLocation = fill(
        "myLocation",
        "M12 8C9.79 8 8 9.79 8 12C8 14.21 9.79 16 12 16C14.21 16 16 14.21 16 12C16 9.79 14.21 8 12 8ZM20.94 11C20.48 6.83 17.17 3.52 13 3.06V1H11V3.06C6.83 3.52 3.52 6.83 3.06 11H1V13H3.06C3.52 17.17 6.83 20.48 11 20.94V23H13V20.94C17.17 20.48 20.48 17.17 20.94 13H23V11H20.94ZM12 19C8.13 19 5 15.87 5 12C5 8.13 8.13 5 12 5C15.87 5 19 8.13 19 12C19 15.87 15.87 19 12 19Z"
    )
    /** Material's navigation arrow: the map turns the way the phone faces. */
    val Heading = fill("heading", "M12 2L4.5 20.29L5.21 21L12 18L18.79 21L19.5 20.29L12 2Z")
    /** Lucide's share: a box with an arrow up out of it. */
    val Share = stroke("share", 24f, 1.5f, "M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8", "M16 6l-4-4-4 4", "M12 2v13")
    /** A map pin with a hole, marking a restaurant beside its name. */
    val Pin = ImageVector.Builder("pin", 24.dp, 24.dp, 24f, 24f).addPath(
        pathData = addPathNodes("M12 21s-6.5-5.6-6.5-11A6.5 6.5 0 0 1 18.5 10c0 5.4-6.5 11-6.5 11zM14.4 10a2.4 2.4 0 1 0-4.8 0 2.4 2.4 0 1 0 4.8 0z"),
        fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd
    ).build()
    val ChevronRight = fill("chevronRight", "M10 6L8.59 7.41L13.17 12L8.59 16.59L10 18L16 12L10 6Z")
    /** Lucide's delete key, for a number pad. */
    val Backspace = stroke(
        "backspace", 24f, 1.5f,
        "M10 5a2 2 0 0 0-1.34.52l-6.33 5.74a1 1 0 0 0 0 1.48l6.33 5.74A2 2 0 0 0 10 19h10a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2z",
        "M12 9l6 6", "M18 9l-6 6"
    )

    /** Material's filled group_add and person_search at their drawn sizes, as on the home buttons. */
    val GroupAdd = ImageVector.Builder("groupAdd", 24.dp, 16.dp, 24f, 16f).addPath(
        pathData = addPathNodes(
            "M12.5 7.95C13.47 6.88 14 5.47 14 4C14 2.53 13.47 1.12 12.5 0.05C13.5 0.18 14.33 0.63 15 1.38C15.67 2.13 16 3 16 4C16 5 15.67 5.88 15 6.63C14.33 7.38 13.5 7.82 12.5 7.95Z" +
                "M18 16V13C18 12.4 17.87 11.83 17.6 11.29C17.33 10.74 16.98 10.27 16.55 9.85C17.4 10.15 18.19 10.54 18.91 11.01C19.64 11.49 20 12.15 20 13V16H18Z" +
                "M20 9V7H18V5H20V3H22V5H24V7H22V9H20Z" +
                "M5.18 6.82C4.39 6.04 4 5.1 4 4C4 2.9 4.39 1.96 5.18 1.18C5.96 0.39 6.9 0 8 0C9.1 0 10.04 0.39 10.82 1.18C11.61 1.96 12 2.9 12 4C12 5.1 11.61 6.04 10.82 6.82C10.04 7.61 9.1 8 8 8C6.9 8 5.96 7.61 5.18 6.82Z" +
                "M0 16V13.2C0 12.63 0.15 12.11 0.44 11.64C0.73 11.16 1.12 10.8 1.6 10.55C2.63 10.03 3.68 9.65 4.75 9.39C5.82 9.13 6.9 9 8 9C9.1 9 10.18 9.13 11.25 9.39C12.32 9.65 13.37 10.03 14.4 10.55C14.88 10.8 15.27 11.16 15.56 11.64C15.85 12.11 16 12.63 16 13.2V16H0Z"
        ),
        fill = SolidColor(Color.Black)
    ).build()
    val PersonSearch = ImageVector.Builder("personSearch", 22.dp, 19.dp, 22f, 19f).addPath(
        pathData = addPathNodes(
            "M5.18 6.83C4.39 6.04 4 5.1 4 4C4 2.9 4.39 1.96 5.18 1.18C5.96 0.39 6.9 0 8 0C9.1 0 10.04 0.39 10.82 1.18C11.61 1.96 12 2.9 12 4C12 5.1 11.61 6.04 10.82 6.83C10.04 7.61 9.1 8 8 8C6.9 8 5.96 7.61 5.18 6.83Z" +
                "M17.41 14.5C17.79 14.17 17.98 13.67 18 13C18.02 12.43 17.83 11.96 17.44 11.58C17.05 11.19 16.57 11 16 11C15.43 11 14.96 11.19 14.57 11.58C14.19 11.96 14 12.43 14 13C14 13.57 14.19 14.04 14.57 14.43C14.96 14.81 15.43 15 16 15C16.57 15 17.04 14.83 17.41 14.5Z" +
                "M20.6 19L18.05 16.45C17.75 16.63 17.43 16.77 17.09 16.86C16.75 16.96 16.38 17 16 17C14.9 17 13.96 16.61 13.18 15.83C12.39 15.04 12 14.1 12 13C12 11.9 12.39 10.96 13.18 10.18C13.96 9.39 14.9 9 16 9C17.1 9 18.04 9.39 18.83 10.18C19.61 10.96 20 11.9 20 13C20 13.38 19.95 13.75 19.86 14.09C19.77 14.43 19.63 14.75 19.45 15.05L22 17.6L20.6 19Z" +
                "M0 16V13.2C0 12.63 0.15 12.11 0.44 11.64C0.73 11.16 1.12 10.8 1.6 10.55C2.63 10.03 3.68 9.65 4.75 9.39C5.82 9.13 6.9 9 8 9C8.53 9 9.07 9.03 9.61 9.09C10.15 9.15 10.69 9.24 11.23 9.38C10.83 9.91 10.52 10.48 10.31 11.1C10.1 11.72 10 12.35 10 13C10 13.53 10.07 14.05 10.2 14.56C10.33 15.07 10.53 15.55 10.8 16H0Z" +
                "M16.83 6.83C16.04 7.61 15.1 8 14 8C13.82 8 13.58 7.98 13.3 7.94C13.02 7.9 12.78 7.85 12.6 7.8C13.05 7.27 13.4 6.68 13.64 6.03C13.88 5.38 14 4.7 14 4C14 3.3 13.88 2.63 13.64 1.98C13.4 1.33 13.05 0.73 12.6 0.2C12.83 0.12 13.07 0.06 13.3 0.04C13.53 0.01 13.77 0 14 0C15.1 0 16.04 0.39 16.83 1.18C17.61 1.96 18 2.9 18 4C18 5.1 17.61 6.04 16.83 6.83Z"
        ),
        fill = SolidColor(Color.Black)
    ).build()
}

/** "metchu!" in the logo's rounded type (All Round Gothic Bold, outlined), in yellow. */
val Wordmark = ImageVector.Builder("wordmark", 140.dp, 27.dp, 140f, 27f).addPath(
    pathData = addPathNodes(
        "M0 25.56V15.55C0 9.83 3.31 7.31 7.63 7.31C10.15 7.31 12.28 8.28 13.61 10.15C14.94 8.28 17.03 7.31 19.58 7.31C23.9 7.31 27.22 9.83 27.22 15.55V25.56H21.82V15.55C21.82 13.18 20.66 12.35 19.04 12.35C17.46 12.35 16.31 13.18 16.31 15.55V25.56H10.91V15.55C10.91 13.18 9.76 12.35 8.17 12.35C6.55 12.35 5.4 13.18 5.4 15.55V25.56H0Z" +
            "M39.58 26.03C33.97 26.03 30.01 22.07 30.01 16.67C30.01 11.27 33.97 7.31 39.58 7.31C45.2 7.31 49.05 11.27 49.05 16.67V18.18H35.62C36.05 20.27 37.64 21.2 39.58 21.2C41.13 21.2 42.28 20.88 42.97 19.91H48.55C47.39 23.58 44.01 26.03 39.58 26.03Z" +
            "M35.73 14.76H43.51C42.89 12.92 41.45 12.13 39.58 12.13C37.71 12.13 36.27 12.96 35.73 14.76Z" +
            "M59.31 26.03C54.88 26.03 51.86 23.62 51.86 18.54V1.48H57.26V7.78H65.68V12.64H57.26V18.54C57.26 20.41 58.12 20.99 59.31 20.99C60.5 20.99 61.36 20.41 61.36 18.54V18H66.76V18.54C66.76 23.62 63.74 26.03 59.31 26.03Z" +
            "M78.22 26.03C72.6 26.03 68.64 22.07 68.64 16.67C68.64 11.27 72.6 7.31 78.22 7.31C83.15 7.31 86.75 10.37 87.51 14.76H82.04C81.42 13.28 80.02 12.35 78.22 12.35C75.77 12.35 74.12 14.11 74.12 16.67C74.12 19.22 75.77 20.99 78.22 20.99C80.02 20.99 81.42 20.05 82.04 18.58H87.51C86.75 22.97 83.15 26.03 78.22 26.03Z" +
            "M90.82 25.56V0H96.22V9.68C97.3 8.14 98.81 7.31 100.65 7.31C104.39 7.31 108.39 9.83 108.39 16.34V25.56H102.99V16.34C102.99 13.54 101.62 12.35 99.61 12.35C97.66 12.35 96.22 13.61 96.22 16.34V25.56H90.82Z" +
            "M120.69 26.03C115.43 26.03 111.9 23 111.9 16.99V7.78H117.3V16.99C117.3 19.8 118.67 20.99 120.69 20.99C122.7 20.99 124.07 19.8 124.07 16.99V7.78H129.47V16.99C129.47 22.97 125.94 26.03 120.69 26.03Z" +
            "M133.97 17.5L133.25 2.02H139.37L138.65 17.5H133.97Z" +
            "M136.31 26.03C134.33 26.03 132.85 24.55 132.85 22.57C132.85 20.59 134.33 19.12 136.31 19.12C138.29 19.12 139.76 20.59 139.76 22.57C139.76 24.55 138.29 26.03 136.31 26.03Z"
    ),
    fill = SolidColor(Palette.Accent)
).build()
