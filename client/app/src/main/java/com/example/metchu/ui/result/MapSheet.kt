package com.example.metchu.ui.result

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metchu.R
import com.example.metchu.data.location.LocationAnswer
import com.example.metchu.data.repository.AppContainer
import com.example.metchu.data.telemetry.AppTelemetry
import com.example.metchu.data.telemetry.Feature
import com.example.metchu.ui.common.COLOR_FADE_MS
import com.example.metchu.ui.common.Divider
import com.example.metchu.ui.common.ListBox
import com.example.metchu.ui.common.ListRow
import com.example.metchu.ui.common.Motion
import com.example.metchu.ui.common.NavButton
import com.example.metchu.ui.common.SmallButton
import com.example.metchu.ui.common.ThinIcons
import com.example.metchu.ui.common.TopBar
import com.example.metchu.ui.common.Unfolding
import com.example.metchu.ui.common.askOrOpenSettings
import com.example.metchu.ui.common.cssShadow
import com.example.metchu.ui.common.fadingAlpha
import com.example.metchu.ui.common.fadingColor
import com.example.metchu.ui.common.pressScale
import com.example.metchu.ui.common.rememberLocationPermission
import com.example.metchu.ui.common.rememberMotion
import com.example.metchu.ui.start.CampusAddressPoint
import com.example.metchu.ui.theme.Palette
import com.example.metchu.ui.theme.Type
import com.naver.maps.geometry.LatLngBounds
import com.naver.maps.map.CameraAnimation
import com.naver.maps.map.CameraPosition
import com.naver.maps.map.CameraUpdate
import com.naver.maps.map.LocationTrackingMode
import com.naver.maps.map.NaverMap
import com.naver.maps.map.NaverMapOptions
import com.naver.maps.map.overlay.Align
import com.naver.maps.map.overlay.Marker
import com.naver.maps.map.util.MarkerIcons
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * The map screens of metchu-new (Figma 04-result, group result and the saved restaurants): a
 * map of restaurants under a bar, and a white sheet of them that rests at three stops.
 */

/**
 * A restaurant on the map; [id] tells apart two places of one name, such as a chain's branches.
 * [line] is what the folded sheet says under its name, shown under the pin while it is chosen.
 */
data class MapPlace(val id: String, val name: String, val point: Point, val line: String? = null)

/**
 * The map of [places] ([selected] in yellow; [focus] counts taps that bring it back to the
 * middle) under [bar], which gets whether its bottom line shows, and the sheet over it: [list]
 * while it is up, [peek] once folded. The sheet rests at half the screen, up under the bar, or
 * down to [peek]; its list scrolls at every stop but the lowest. The first line of the list and
 * of [peek] stand [contentTop] below the sheet's top at every stop, so folding only hides what is
 * under it: the list starts that far down less [rowInset], the space its first row keeps above its first line.
 * [overlay] goes over everything but the bar, such as the yellow +, with white fading in under it.
 *
 * It enters with the sheet sliding up a moment after the map; [leaving] (the screen is on its way
 * out) drops the sheet and then blurs the map while the caller fades it.
 */
@Composable
internal fun MapSheetScreen(
    places: List<MapPlace>,
    selected: String?,
    focus: Int,
    onSelect: (String) -> Unit,
    bar: @Composable (divider: Boolean) -> Unit,
    peek: @Composable () -> Unit,
    leaving: Boolean = false,
    contentTop: Dp = 24.dp,
    rowInset: Dp = 16.dp,
    overlay: @Composable BoxScope.() -> Unit = {},
    list: @Composable () -> Unit
) {
    val animate = rememberMotion()
    val blur by animateDpAsState(
        if (leaving) Motion.MAP_OUT_BLUR else 0.dp, tween(Motion.MAP_OUT_MS, delayMillis = Motion.SHEET_DOWN_MS), label = "blur"
    )

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Palette.SurfaceSoft)
            .then(if (blur > 0.dp) Modifier.blur(blur) else Modifier)
    ) {
        val density = LocalDensity.current
        val height = constraints.maxHeight.toFloat()
        val statusPx = WindowInsets.statusBars.getTop(density).toFloat()
        val navPx = WindowInsets.navigationBars.getBottom(density).toFloat()
        val barPx = statusPx + with(density) { BarHeight.toPx() }
        val stops = SheetStops(full = barPx, half = height * 0.5f, peek = height - navPx - with(density) { PeekHeight.toPx() })
        val scope = rememberCoroutineScope()
        var stop by remember { mutableStateOf(SheetStop.HALF) }
        val top = remember { Animatable(height) }
        LaunchedEffect(Unit) {
            if (animate) {
                delay(Motion.SHEET_DELAY_MS.toLong())
                top.animateTo(stops.top(SheetStop.HALF), tween(Motion.SHEET_UP_MS, easing = Motion.SHEET_UP_EASING))
            } else top.snapTo(stops.top(SheetStop.HALF))
        }
        LaunchedEffect(leaving) {
            if (leaving) top.animateTo(height, tween(Motion.SHEET_DOWN_MS, easing = Motion.SHEET_DOWN_EASING))
        }
        val settle: (SheetStop) -> Unit = { next ->
            stop = next
            if (!leaving) scope.launch { top.animateTo(stops.top(next), tween(Motion.SHEET_UP_MS, easing = Motion.SHEET_UP_EASING)) }
        }
        val drag: (Float) -> Unit = { dy -> scope.launch { top.snapTo((top.value + dy).coerceIn(stops.full, stops.peek)) } }
        val release: (Float) -> Unit = { moved ->
            settle(draggedStop(stop, stops.nearest(top.value), down = moved > 0, far = abs(moved) > with(density) { 40.dp.toPx() }))
        }

        if (AppContainer.maps) {
            // The map keeps clear of the sheet at its half stop, whatever the sheet does; 6 dp more lifts the logo off it.
            PlacesMap(
                places, selected, focus,
                top = barPx.roundToInt(),
                bottom = (height - stops.half + with(density) { 6.dp.toPx() }).roundToInt(),
                onSelect = onSelect
            )
        }

        Sheet(
            top = top.value,
            height = height,
            stops = stops,
            stop = stop,
            contentTop = contentTop,
            rowInset = rowInset,
            onTap = { settle(tappedStop(stop)) },
            onDrag = drag,
            onRelease = release,
            peek = peek,
            list = list
        )

        // White behind the + button, reaching into the navigation bar, over the list but not the folded sheet.
        val fade by animateFloatAsState(if (stop == SheetStop.PEEK) 0f else 1f, tween(COLOR_FADE_MS), label = "fade")
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(with(density) { navPx.toDp() } + 40.dp)
                .alpha(fade)
                .background(Brush.verticalGradient(listOf(Palette.Surface.copy(alpha = 0f), Palette.Surface)))
        )

        bar(stop != SheetStop.FULL)
        overlay()
    }
}

/** The bar's height under the status bar; a 1 dp line closes it. */
private val BarHeight = 57.dp

/** How much of the folded sheet shows above the navigation bar: the name and a line under it. */
private val PeekHeight = 80.dp

/** The sheet's resting tops, in pixels from the top of the screen. */
private class SheetStops(val full: Float, val half: Float, val peek: Float) {
    fun top(stop: SheetStop): Float = when (stop) {
        SheetStop.FULL -> full
        SheetStop.HALF -> half
        SheetStop.PEEK -> peek
    }

    fun nearest(top: Float): SheetStop = SheetStop.entries.minBy { abs(top(it) - top) }
}

/**
 * The map screens' bar over a 1 dp line ([divider]): back and home when given, and [title] in
 * the middle. With [onPick] a chevron follows the title and a tap on it opens the list of what
 * can be shown instead ([pickLabel] says what); the chevron turns up while it is [picking].
 */
@Composable
internal fun MapBar(
    title: String,
    divider: Boolean,
    onBack: (() -> Unit)? = null,
    onHome: (() -> Unit)? = null,
    onPick: (() -> Unit)? = null,
    pickLabel: String = "",
    picking: Boolean = false
) {
    Column(Modifier.fillMaxWidth().background(Palette.Surface)) {
        Box(Modifier.fillMaxWidth().statusBarsPadding().height(BarHeight)) {
            TopBar(
                start = onBack?.let { { NavButton(ThinIcons.Back, stringResource(R.string.back), it, Modifier.testTag("back")) } },
                end = onHome?.let { { NavButton(ThinIcons.Home, stringResource(R.string.result_home), it, Modifier.testTag("home")) } },
                center = {
                    Row(
                        Modifier
                            .padding(top = 15.dp)
                            .then(if (onPick != null) Modifier.clickable(role = Role.Button, onClickLabel = pickLabel, onClick = onPick) else Modifier)
                            .testTag("pickToggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Crossfade(title, Modifier.weight(1f, fill = false), tween(COLOR_FADE_MS), label = "title") {
                            Text(it, Modifier.testTag("title"), style = Type.Title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (onPick != null) Chevron(picking, Modifier.size(14.dp))
                    }
                }
            )
        }
        Divider(Modifier.alpha(fadingAlpha(divider, "barLine")))
    }
}

/** A grey chevron that turns to point up while [open], as what it opens unfolds. */
@Composable
private fun Chevron(open: Boolean, modifier: Modifier) {
    val turn by animateFloatAsState(if (open) 180f else 0f, tween(Motion.UNFOLD_MS), label = "chevron")
    Image(ThinIcons.ChevronDown, null, modifier.rotate(turn), colorFilter = ColorFilter.tint(Palette.TextSecondary))
}

/**
 * What the bar's chevron lists ([labels]) while [open], unfolding down over the bar and folding
 * back up; the one on screen in yellow. A tap elsewhere closes it.
 */
@Composable
internal fun PickList(open: Boolean, labels: List<String>, viewing: Int, onClose: () -> Unit, onView: (Int) -> Unit) {
    if (open) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onClose() } })
    Unfolding(open, Modifier.statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 9.dp)) {
        ListBox(Modifier.testTag("picks")) {
            labels.forEachIndexed { index, label ->
                ListRow(
                    label,
                    Modifier.testTag("pickRow"),
                    labelColor = if (index == viewing) Palette.Accent else null,
                    divider = index < labels.lastIndex,
                    onClick = { onView(index) }
                )
            }
        }
    }
}

/**
 * The white sheet from [top] to the bottom of the screen, [height] tall. Its grabber (or, folded,
 * the whole of it) drags it between [stops] and a tap moves it one stop on; pulled down from the
 * top of its list it follows the finger too. Up under the bar it has no grabber and no corners.
 */
@Composable
private fun Sheet(
    top: Float,
    height: Float,
    stops: SheetStops,
    stop: SheetStop,
    contentTop: Dp,
    rowInset: Dp,
    onTap: () -> Unit,
    onDrag: (Float) -> Unit,
    onRelease: (Float) -> Unit,
    peek: @Composable () -> Unit,
    list: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val toFull = ((top - stops.full) / (stops.half - stops.full)).coerceIn(0f, 1f)
    val shape = RoundedCornerShape(topStart = 20.dp * toFull, topEnd = 20.dp * toFull)
    val tap by rememberUpdatedState(onTap)
    val drag by rememberUpdatedState(onDrag)
    val release by rememberUpdatedState(onRelease)
    var moved by remember { mutableFloatStateOf(0f) }
    val grip = Modifier
        .pointerInput(Unit) { detectTapGestures { tap() } }
        .pointerInput(Unit) {
            detectVerticalDragGestures(onDragStart = { moved = 0f }, onDragEnd = { release(moved) }, onDragCancel = { release(moved) }) { change, dy ->
                change.consume()
                moved += dy
                drag(dy)
            }
        }
    // A list scrolled to its top hands a downward pull to the sheet.
    val pull = remember {
        object : NestedScrollConnection {
            var pulled = 0f

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y <= 0f && pulled == 0f) return Offset.Zero
                pulled += available.y
                drag(available.y)
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pulled == 0f) return Velocity.Zero
                release(pulled)
                pulled = 0f
                return available
            }
        }
    }
    val folded = stop == SheetStop.PEEK
    val listIn by animateFloatAsState(if (folded) 0f else 1f, tween(COLOR_FADE_MS), label = "list")
    val handle by animateFloatAsState(if (stop == SheetStop.FULL) 0f else 1f, tween(COLOR_FADE_MS), label = "grabber")
    val toggle = stringResource(R.string.result_sheet_toggle)
    Box(
        Modifier
            .offset { IntOffset(0, top.roundToInt()) }
            .fillMaxWidth()
            .height(with(density) { (height - top).coerceAtLeast(0f).toDp() })
            .cssShadow(shape, (-2).dp, 12.dp, 0.08f * toFull)
            .clip(shape)
            .background(Palette.Surface)
            .testTag("sheet")
    ) {
        if (listIn > 0f) {
            Column(
                Modifier
                    .fillMaxSize()
                    .alpha(listIn)
                    .nestedScroll(pull)
                    .verticalScroll(rememberScrollState(), enabled = !folded)
                    .padding(start = 20.dp, end = 20.dp, top = contentTop - rowInset)
                    .navigationBarsPadding()
                    .padding(bottom = 72.dp)
            ) { list() }
        }
        if (listIn < 1f) {
            Box(grip.fillMaxSize().padding(start = 20.dp, end = 80.dp, top = contentTop).alpha(1f - listIn)) { peek() }
        }
        Box(
            grip
                .fillMaxWidth()
                .height(24.dp)
                .alpha(handle)
                .semantics { contentDescription = toggle; role = Role.Button; onClick(toggle) { tap(); true } }
                .testTag("grabber"),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(Modifier.padding(top = 7.dp).width(48.dp).height(2.dp).clip(CircleShape).background(Palette.Divider))
        }
    }
}

/** The folded sheet: the chosen restaurant, its yellow pin and one line about it, fading into the next one chosen. */
@Composable
internal fun PeekRow(name: String, line: String?) {
    Crossfade(name to line, animationSpec = tween(COLOR_FADE_MS), label = "peek") { (name, line) ->
        Column(Modifier.testTag("peek")) {
            NameLine(name, on = true, bold = true)
            if (line != null) Text(line, style = Type.Caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The colour of a restaurant's pin, in the sheet and on the map: yellow when chosen, else grey. */
internal fun pinColor(on: Boolean): Color = if (on) Palette.Accent else Palette.LineStrong

/**
 * A restaurant's name, always dark, with a 16 dp pin 2 dp after it that fades to yellow while
 * [on]; a [chevron] (turned up while true) follows the pin.
 */
@Composable
private fun NameLine(name: String, on: Boolean, bold: Boolean, chevron: Boolean? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            name, Modifier.weight(1f, fill = false).testTag("placeName"),
            style = NameStyle.copy(fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal),
            color = Palette.Text,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Image(
            ThinIcons.Pin, null,
            Modifier.padding(start = 2.dp).size(16.dp).testTag(if (on) "pinOn" else "pinOff"),
            colorFilter = ColorFilter.tint(fadingColor(pinColor(on), "pin"))
        )
        if (chevron != null) Chevron(chevron, Modifier.padding(start = 4.dp).size(16.dp))
    }
}

/**
 * The top of a restaurant in a sheet: its name (bold when [on]) and pin with grey [lines] under
 * it, and [trailing] (a star, a vote) on the right. With [expanded] a chevron follows the pin,
 * turned up while the row is open. A tap anywhere but [trailing] runs [onClick], if any.
 */
@Composable
internal fun PlaceHeader(
    name: String,
    on: Boolean,
    lines: List<String>,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    expanded: Boolean? = null,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onClick)
                else Modifier
            ),
        verticalAlignment = Alignment.Top
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            NameLine(name, on, bold = on, chevron = expanded)
            lines.forEach { Text(it, style = Type.Caption) }
        }
        trailing()
    }
}

/**
 * A restaurant's buttons: All menus when [onMenu] is given (yellow while [menuOpen]), then
 * Directions and Open in maps when its [point] is known. [onDirections] hears when an app opened
 * the directions. Each opened menu, directions or map counts for the telemetry, with the screen it
 * came [from] (`solo`, `group` or `saved`).
 */
@Composable
internal fun PlaceActions(
    name: String,
    point: Point?,
    menuOpen: Boolean,
    onMenu: (() -> Unit)?,
    from: String,
    modifier: Modifier = Modifier,
    onDirections: () -> Unit = {}
) {
    if (onMenu == null && point == null) return
    val context = LocalContext.current
    val opened = { feature: String -> AppTelemetry.current.feature(feature, mapOf("from" to from)) }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (onMenu != null) SmallButton(stringResource(R.string.result_menu), {
            if (!menuOpen) opened(Feature.MENU_OPEN)
            onMenu()
        }, Modifier.testTag("menuButton"), on = menuOpen)
        if (point != null) {
            SmallButton(stringResource(R.string.result_directions), {
                if (context.openDirections(name, point)) {
                    opened(Feature.DIRECTIONS_OPEN)
                    onDirections()
                }
            }, Modifier.testTag("directionsButton"))
            SmallButton(stringResource(R.string.result_open_map), {
                if (context.openInMaps(name, point)) opened(Feature.MAP_OPEN)
            }, Modifier.testTag("openMapButton"))
        }
    }
}

/**
 * A 20 dp icon at the right of a restaurant's name, yellow when [on], taking taps 40 dp wide
 * without growing the row: the bookmark star and the group's agree heart. It shrinks while
 * pressed, and a new [icon] (filled once on) fades in over the last.
 */
@Composable
internal fun RowToggle(on: Boolean, icon: ImageVector, description: String, onToggle: () -> Unit, modifier: Modifier = Modifier, label: (@Composable () -> Unit)? = null) {
    val interaction = remember { MutableInteractionSource() }
    Row(modifier.padding(top = 1.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        label?.invoke()
        Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .requiredSize(40.dp)
                    .clickable(interaction, indication = null, role = Role.Button, onClickLabel = description, onClick = onToggle)
                    .semantics { contentDescription = description },
                contentAlignment = Alignment.Center
            ) {
                val tint = fadingColor(if (on) Palette.Accent else Palette.LineStrong)
                Crossfade(icon, Modifier.pressScale(interaction, 0.88f), tween(COLOR_FADE_MS), label = "toggle") {
                    Image(it, null, Modifier.size(20.dp), colorFilter = ColorFilter.tint(tint))
                }
            }
        }
    }
}

/** The bookmark star of a restaurant: filled yellow while saved. */
@Composable
internal fun BookmarkStar(bookmarked: Boolean, onToggle: () -> Unit) = RowToggle(
    bookmarked, if (bookmarked) ThinIcons.StarFilled else ThinIcons.Star,
    stringResource(if (bookmarked) R.string.result_unbookmark else R.string.result_bookmark), onToggle, Modifier.testTag("bookmark")
)

/** One choice of the yellow + once it opens. */
data class MoreAction(val label: String, val tag: String, val onClick: () -> Unit)

/**
 * The yellow + at the bottom right. A tap opens it into a yellow box of [actions], one 40 dp row
 * each parted by a faint line; a tap on one runs it. [onOpen] opens it; the caller closes it on a
 * tap anywhere else.
 */
@Composable
internal fun MoreButton(open: Boolean, onOpen: () -> Unit, actions: List<MoreAction>, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val opened by animateFloatAsState(if (open) 1f else 0f, tween(COLOR_FADE_MS), label = "more")
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val wide = with(density) { actions.maxOf { measurer.measure(it.label, Type.Button).size.width }.toDp() } + 32.dp
    val label = actions.joinToString(", ") { it.label }
    Box(
        modifier
            .width(40.dp + (wide - 40.dp).coerceAtLeast(0.dp) * opened)
            .height(40.dp + 40.dp * (actions.size - 1) * opened)
            .pressScale(interaction, 0.95f)
            .cssShadow(RoundedCornerShape(20.dp), 4.dp, 16.dp, 0.12f)
            .clip(RoundedCornerShape(20.dp))
            .background(Palette.Accent)
            .clickable(interaction, indication = null, enabled = !open, role = Role.Button, onClickLabel = label, onClick = onOpen)
            .semantics { contentDescription = label }
            .testTag("more"),
        contentAlignment = Alignment.Center
    ) {
        if (opened < 1f) Image(ThinIcons.Plus, null, Modifier.size(22.dp).alpha(1f - opened), colorFilter = ColorFilter.tint(Palette.OnAccent))
        if (opened > 0f) {
            Column(Modifier.fillMaxSize().alpha(opened)) {
                actions.forEachIndexed { index, action ->
                    if (index > 0) Divider(Modifier.padding(horizontal = 16.dp), Palette.OnAccent.copy(alpha = 0.08f))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clickable(enabled = open, role = Role.Button, onClick = action.onClick)
                            .testTag(action.tag)
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(action.label, style = Type.Button, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

/**
 * The NAVER map of [places], each a small pin named by the SDK's own caption: the chosen one a
 * larger yellow pin on top, named in full with its [MapPlace.line] under it, the others grey
 * pins whose names the SDK hides where they would collide (the pins stay). The map stands still
 * whatever the sheet does: its content padding keeps the bar ([top]) and the sheet at its half
 * stop ([bottom]) clear, so the camera fits the places above that stop, a chosen place glides to
 * the middle of it, and NAVER's logo stays just above it. So does the my-location button
 * ([LocateButton]), under the sheet when it is pulled up.
 */
@Composable
private fun PlacesMap(places: List<MapPlace>, selected: String?, focus: Int, top: Int, bottom: Int, onSelect: (String) -> Unit) {
    val start = places.firstOrNull()?.point ?: CampusAddressPoint
    var map by remember { mutableStateOf<NaverMap?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var following by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val points = places.map { it.point }
    val frame = { naver: NaverMap -> framingUpdate(points, density)?.let { naver.moveCamera(it.animate(CameraAnimation.Easing, CAMERA_MS)) } }

    Box(Modifier.fillMaxSize()) {
        NaverMapView(
            NaverMapOptions().camera(CameraPosition(start.latLng, PLACE_ZOOM)).contentPadding(0, top, 0, bottom)
                .tiltGesturesEnabled(false).rotateGesturesEnabled(false),
            Modifier.fillMaxSize().testTag("map")
        ) { naver ->
            naver.setBackgroundColor(Palette.SurfaceSoft.toArgb())
            naver.addOnLoadListener { loaded = true }
            // The SDK stops following once the user moves the map.
            naver.addOnOptionChangeListener { following = naver.locationTrackingMode == LocationTrackingMode.Follow }
            loaded = naver.isLoaded
            map = naver
        }
        val naver = map ?: return@Box
        LocateButton(
            naver, following,
            onUnfollow = { frame(naver) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = with(density) { bottom.toDp() } + 6.dp)
        )

        LaunchedEffect(loaded, points.toSet()) { if (loaded) frame(naver) }
        LaunchedEffect(focus) {
            val point = places.firstOrNull { it.id == selected }?.point ?: return@LaunchedEffect
            if (loaded && focus > 0) naver.moveCamera(CameraUpdate.scrollTo(point.latLng).animate(CameraAnimation.Easing, CAMERA_MS))
        }

        places.forEach { place ->
            key(place.id) { PlaceMarker(naver, place, place.id == selected, density) { onSelect(place.id) } }
        }
    }
}

/** The camera move that shows [points], with room for the pins above their places and the captions beside and under them. */
private fun framingUpdate(points: List<Point>, density: Density): CameraUpdate? = when (val frame = framing(points)) {
    null -> null
    is Framing.Around -> CameraUpdate.scrollAndZoomTo(frame.point.latLng, PLACE_ZOOM)
    is Framing.Span -> with(density) {
        CameraUpdate.fitBounds(
            LatLngBounds(frame.southWest.latLng, frame.northEast.latLng),
            64.dp.roundToPx(), 48.dp.roundToPx(), 64.dp.roundToPx(), 56.dp.roundToPx()
        )
    }
}

/**
 * The my-location button: a white circle, grey, or blue while [following]. The first tap asks
 * for location (or, once Android will not ask again, opens the app's settings page); allowed,
 * a tap shows the phone as NAVER's blue dot and follows it, and a tap while following stops and
 * glides back to the restaurants ([onUnfollow]). The position stays on the phone.
 */
@Composable
private fun LocateButton(map: NaverMap, following: Boolean, onUnfollow: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val follow = {
        if (map.locationSource == null) map.locationSource = PhoneLocation(context)
        map.locationTrackingMode = LocationTrackingMode.Follow
    }
    val permission = rememberLocationPermission { if (it == LocationAnswer.GRANTED) follow() }
    DisposableEffect(map) { onDispose { map.locationTrackingMode = LocationTrackingMode.None } }
    val description = stringResource(R.string.result_my_location)
    Box(
        modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Palette.Surface)
            .border(1.dp, Palette.Divider, CircleShape)
            .clickable(role = Role.Button, onClickLabel = description) {
                when {
                    !permission.granted -> permission.askOrOpenSettings(context)
                    following -> {
                        map.locationTrackingMode = LocationTrackingMode.NoFollow
                        onUnfollow()
                    }
                    else -> follow()
                }
            }
            .semantics { contentDescription = description }
            .testTag("myLocation"),
        contentAlignment = Alignment.Center
    ) {
        Image(ThinIcons.MyLocation, null, Modifier.size(20.dp), colorFilter = ColorFilter.tint(fadingColor(if (following) Palette.Location else Palette.IconNav)))
    }
}

/** The zoom of a single place, and how long the camera glides. */
private const val PLACE_ZOOM = 16.0
private const val CAMERA_MS = 600L

/**
 * [place] on [map] as an SDK marker: a tinted pin with its name under it, yellow, larger and
 * always named when [on]; a tap on it runs [onClick].
 */
@Composable
private fun PlaceMarker(map: NaverMap, place: MapPlace, on: Boolean, density: Density, onClick: () -> Unit) {
    val click by rememberUpdatedState(onClick)
    val marker = remember(map) {
        Marker(place.point.latLng, MarkerIcons.BLACK).apply {
            isHideCollidedSymbols = true
            isHideCollidedCaptions = true
            // Under the pin, else beside or above it, where the name would collide there.
            setCaptionAligns(Align.Bottom, Align.Right, Align.Left, Align.Top)
            captionHaloColor = Palette.Surface.toArgb()
            subCaptionHaloColor = Palette.Surface.toArgb()
            subCaptionColor = Palette.TextSecondary.toArgb()
            subCaptionTextSize = PIN_LINE_SP
            subCaptionRequestedWidth = with(density) { 160.dp.roundToPx() }
            setOnClickListener { click(); true }
        }
    }
    SideEffect {
        val size = if (on) PinOn else PinOff
        marker.width = with(density) { (size * PIN_WIDTH).roundToPx() }
        marker.height = with(density) { size.roundToPx() }
        marker.iconTintColor = pinColor(on).toArgb()
        marker.captionText = place.name
        marker.captionTextSize = if (on) PIN_NAME_ON_SP else PIN_NAME_SP
        marker.captionColor = (if (on) Palette.Text else Palette.TextSecondary).toArgb()
        marker.subCaptionText = if (on) place.line.orEmpty() else ""
        marker.zIndex = if (on) 1 else 0
        marker.isForceShowIcon = on
        marker.isForceShowCaption = on
        if (marker.map == null) marker.map = map
    }
    DisposableEffect(marker) { onDispose { marker.map = null } }
}

/** The pins' heights (the SDK's pin is 4 wide to 5 tall) and their captions' sizes, in sp as the SDK takes them. */
private val PinOn = 30.dp
private val PinOff = 22.dp
private const val PIN_WIDTH = 0.8f
private const val PIN_NAME_ON_SP = 14f
private const val PIN_NAME_SP = 12f
private const val PIN_LINE_SP = 11f

/** A restaurant's name in a sheet: 14 sp on 22. */
internal val NameStyle = Type.Body.copy(lineHeight = 22.sp)

/** "자하연식당>2층" reads "자하연식당 2층"; two floors of one building stay apart. */
internal fun placeName(restaurant: String): String = restaurant.replace('>', ' ')

@Composable
internal fun priceText(price: Int?): String =
    price?.let { stringResource(R.string.price_won, NumberFormat.getIntegerInstance(Locale.US).format(it)) }
        ?: stringResource(R.string.price_unknown)
