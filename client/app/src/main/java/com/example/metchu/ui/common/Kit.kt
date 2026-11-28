package com.example.metchu.ui.common

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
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

enum class ButtonKind { PRIMARY, SECONDARY }

/**
 * The full-width 40 dp button: yellow [ButtonKind.PRIMARY] or white outlined
 * [ButtonKind.SECONDARY]. Disabled, the primary one turns grey until it can be used. A
 * secondary one that is the current pick of several (a language) is [selected]: a yellow outline.
 */
@Composable
fun MetchuButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.PRIMARY,
    enabled: Boolean = true,
    busy: Boolean = false,
    selected: Boolean = false
) {
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val primary = kind == ButtonKind.PRIMARY
    val fill = fadingColor(
        when {
            primary && !enabled -> Palette.Divider
            primary -> if (isPressed) Palette.Accent.darken() else Palette.Accent
            else -> if (isPressed) Palette.SurfaceSoft else Palette.Surface
        },
        "fill"
    )
    val ink = fadingColor(if (primary && enabled || selected) Palette.OnAccent else Palette.TextSecondary, "ink")
    val outline = fadingColor(if (selected) Palette.Accent else Palette.Divider, "outline")
    Box(
        modifier
            .fillMaxWidth()
            .height(40.dp)
            .pressScale(interaction, 0.98f)
            .clip(BoxShape)
            .background(fill)
            .then(if (primary) Modifier else Modifier.border(1.dp, outline, BoxShape))
            .clickable(interaction, indication = null, enabled = enabled && !busy, role = Role.Button, onClick = onClick)
            .semantics { if (selected) this.selected = true },
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (busy) Spinner(ink, 14.dp)
            Text(text, style = Type.Button, color = ink, maxLines = 1)
        }
    }
}

/** A 30 dp capsule: soft grey with grey text, or yellow once [on]. For picks like the meal. */
@Composable
fun Capsule(text: String, on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .height(30.dp)
            .pressScale(interaction, 0.95f)
            .clip(CircleShape)
            .background(fadingColor(if (on) Palette.Accent else Palette.SurfaceSoft))
            .clickable(interaction, indication = null, role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = Type.Body, color = fadingColor(if (on) Palette.OnAccent else Palette.TextSecondary), maxLines = 1)
    }
}

/** A white 30 dp outlined capsule with a 12 sp label, such as "All menus" on a place. [on] fills it yellow. */
@Composable
fun SmallButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, on: Boolean = false, icon: ImageVector? = null) {
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    Row(
        modifier
            .height(30.dp)
            .pressScale(interaction, 0.95f)
            .clip(CircleShape)
            .background(fadingColor(if (on) Palette.Accent else if (isPressed) Palette.SurfaceSoft else Palette.Surface))
            .border(1.dp, fadingColor(if (on) Palette.Accent else Palette.Divider), CircleShape)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val ink = fadingColor(if (on) Palette.OnAccent else Palette.TextSecondary)
        if (icon != null) Image(icon, null, Modifier.size(16.dp), colorFilter = ColorFilter.tint(ink))
        Text(text, style = Type.Caption, color = ink, maxLines = 1)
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
            .size(44.dp)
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

@Composable
fun TopBar(
    modifier: Modifier = Modifier,
    title: String? = null,
    start: (@Composable () -> Unit)? = null,
    end: (@Composable () -> Unit)? = null
) {
    Box(modifier.fillMaxWidth().statusBarsPadding().height(TopBarHeight)) {
        Box(Modifier.align(Alignment.TopStart).padding(start = 12.dp, top = 5.dp)) { start?.invoke() }
        if (title != null) {
            Text(title, Modifier.align(Alignment.TopCenter).padding(top = 15.dp, start = 64.dp, end = 64.dp), style = Type.Title, maxLines = 1)
        }
        Box(Modifier.align(Alignment.TopEnd).padding(end = 12.dp, top = 5.dp)) { end?.invoke() }
    }
}

/** A white box with a divider outline and 20 dp corners, holding [ListRow]s. */
@Composable
fun ListBox(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(BoxShape).background(Palette.Surface).border(1.dp, Palette.Divider, BoxShape),
        content = content
    )
}

/**
 * A row of a [ListBox], 40 dp, or 66 dp with a grey [detail] line under the label. After the
 * label: an optional grey [value] (cut short when long), [trailing], a yellow check when
 * [checked] (the label turns yellow too) and a chevron when it opens a page. [divider] draws
 * the line under it. Disabled, the label and value turn the light line grey.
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
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val labelColor = fadingColor(
        when {
            !enabled -> Palette.LineStrong
            checked -> Palette.Accent
            else -> Palette.Text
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
            Column(if (value == null) Modifier.weight(1f) else Modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(label, style = Type.Body, color = labelColor)
                if (detail != null) Text(detail, style = Type.Caption)
            }
            if (value != null) {
                Text(
                    value, Modifier.weight(1f), style = Type.Body, color = if (enabled) Palette.TextSecondary else Palette.LineStrong,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End
                )
            }
            trailing?.invoke()
            if (checked) Image(ThinIcons.Check, null, Modifier.size(20.dp), colorFilter = ColorFilter.tint(Palette.Accent))
            if (chevron) Image(ThinIcons.ChevronRight, null, Modifier.size(20.dp), colorFilter = ColorFilter.tint(Palette.TextSecondary))
        }
        if (divider) Divider(Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp))
    }
}

/**
 * A 40 dp text field as a row of a [ListBox], with a grey [placeholder] until something is
 * typed. [secret] hides what is typed; [onDone] runs on the keyboard's [action] key.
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
    Box(modifier.fillMaxWidth().height(40.dp)) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).semantics { contentDescription = placeholder },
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
        if (divider) Divider(Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp))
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
            text, Modifier.padding(horizontal = 6.dp), style = Type.Body, color = fadingColor(if (on) Palette.OnAccent else Palette.TextSecondary),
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

/** A grey 12 sp label over a [ListBox], 16 dp in like the rows' text. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(start = 16.dp, bottom = 8.dp), style = Type.Caption)
}

enum class Tail { BOTTOM, RIGHT }

/**
 * Churi's speech bubble: white, a divider outline, 12 dp corners and an 18 × 9 tail, below
 * the middle ([Tail.BOTTOM]) or on the right toward a small Churi ([Tail.RIGHT], 27 dp down).
 */
class BubbleShape(private val tail: Tail) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        val radius = 12.dp.toPx()
        val long = 18.dp.toPx()
        val short = 9.dp.toPx()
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

/** Timings shared by the screens, tuned with client/tools/churi-tuner.html. */
object Motion {
    const val TYPE_CHAR_MS = 20L
}

/** False when the system turns animations off: then everything shows at once. */
@Composable
fun rememberMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
    }
}

/** What Churi says, typed in letter by letter at [Motion.TYPE_CHAR_MS]; [onTyped] once it is all out. */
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
            .clip(shape)
            .background(Palette.Surface)
            .border(1.dp, Palette.Divider, shape)
            .padding(
                start = 16.dp, top = 16.dp,
                end = if (tail == Tail.RIGHT) 25.dp else 16.dp,
                bottom = if (tail == Tail.BOTTOM) 25.dp else 16.dp
            )
            .heightIn(min = if (tail == Tail.RIGHT) 40.dp else 0.dp)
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
 * Text that types itself in from left to right. The letters still to come take their place
 * (transparent), so the box holding it is its final size from the start.
 */
@Composable
fun TypingText(text: AnnotatedString, style: TextStyle, modifier: Modifier = Modifier, typed: Boolean = true, onTyped: () -> Unit = {}) {
    val animate = rememberMotion()
    var shown by remember(text) { mutableIntStateOf(if (typed && animate) 0 else text.length) }
    LaunchedEffect(text) {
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

/** A gap of [height]. */
@Composable
fun Gap(height: Dp) = Spacer(Modifier.height(height))

/** A horizontal gap of [width]. */
@Composable
fun HGap(width: Dp) = Spacer(Modifier.width(width))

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
    val ThumbsUp = stroke(
        "thumbsUp", 24f, 1.5f, "M7 10v12",
        "M15 5.88L14 10h5.83a2 2 0 0 1 1.92 2.56l-2.33 8A2 2 0 0 1 17.5 22H4a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2h2.76a2 2 0 0 0 1.79-1.11L12 2a3.13 3.13 0 0 1 3 3.88z"
    )
    val MyLocation = fill(
        "myLocation",
        "M12 8C9.79 8 8 9.79 8 12C8 14.21 9.79 16 12 16C14.21 16 16 14.21 16 12C16 9.79 14.21 8 12 8ZM20.94 11C20.48 6.83 17.17 3.52 13 3.06V1H11V3.06C6.83 3.52 3.52 6.83 3.06 11H1V13H3.06C3.52 17.17 6.83 20.48 11 20.94V23H13V20.94C17.17 20.48 20.48 17.17 20.94 13H23V11H20.94ZM12 19C8.13 19 5 15.87 5 12C5 8.13 8.13 5 12 5C15.87 5 19 8.13 19 12C19 15.87 15.87 19 12 19Z"
    )
    val ChevronRight = fill("chevronRight", "M10 6L8.59 7.41L13.17 12L8.59 16.59L10 18L16 12L10 6Z")
}
