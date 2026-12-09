package com.example.metchu.ui.result

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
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
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metchu.R
import com.example.metchu.data.location.LocationAnswer
import com.example.metchu.data.location.hasLocationPermission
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
import com.naver.maps.geometry.LatLng
import com.naver.maps.geometry.LatLngBounds
import com.naver.maps.map.CameraAnimation
import com.naver.maps.map.CameraPosition
import com.naver.maps.map.CameraUpdate
import com.naver.maps.map.CameraUpdateParams
import com.naver.maps.map.LocationTrackingMode
import com.naver.maps.map.NaverMap
import com.naver.maps.map.NaverMapOptions
import com.naver.maps.map.overlay.Align
import com.naver.maps.map.overlay.Marker
import com.naver.maps.map.overlay.OverlayImage
import java.text.NumberFormat
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/*
 * The map screens of metchu-new (Figma 04-result, group result and the saved restaurants): a
 * map of restaurants under a bar, and a white sheet of them that rests at three stops.
 */

/** A restaurant on the map; [id] tells apart two places of one name, such as a chain's branches. */
data class MapPlace(val id: String, val name: String, val point: Point)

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
        val lift = with(density) { 6.dp.toPx() }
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
            // The map keeps clear of the sheet, down to its folded stop but no higher than half; 6 dp more lifts the logo off it.
            PlacesMap(
                places, selected, focus,
                top = barPx.roundToInt(),
                bottom = { (height - top.value.coerceIn(stops.half, stops.peek) + lift).roundToInt() },
                halfBottom = (height - stops.half + lift).roundToInt(),
                onSelect = onSelect
            )
        }

        Sheet(
            top = { top.value },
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

/** The room the bar keeps on each side of its title: an icon's, as in [TopBar]. */
private val TitleInset = 60.dp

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
 * the middle of the screen, with as much room on each side as an icon takes, even with only one
 * of them. With [onPick] a chevron follows the title and a tap on it opens the list of what can
 * be shown instead ([pickLabel] says what); the chevron turns up while it is [picking].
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
        Box {
            TopBar(
                start = onBack?.let { { NavButton(ThinIcons.Back, stringResource(R.string.back), it, Modifier.testTag("back")) } },
                end = onHome?.let { { NavButton(ThinIcons.Home, stringResource(R.string.result_home), it, Modifier.testTag("home")) } },
                height = BarHeight
            )
            Row(
                Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = TitleInset)
                    .height(BarHeight)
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
 * Once its list is scrolled, the list fades out under white at the top. [top] is read only while
 * laying out: the sheet keeps its full size and slides, running past the bottom of the screen, so
 * its shadow is drawn once; only its list fits to what shows.
 */
@Composable
private fun Sheet(
    top: () -> Float,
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
    val toFull by remember(stops) { derivedStateOf { ((top() - stops.full) / (stops.half - stops.full)).coerceIn(0f, 1f) } }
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
    val scroll = rememberScrollState()
    val scrolled by remember { derivedStateOf { scroll.value > 0 } }
    val topFade = fadingAlpha(scrolled, "topFade")
    Box(
        Modifier
            .layout { measurable, constraints ->
                val tall = (height - stops.full).roundToInt()
                val placeable = measurable.measure(constraints.copy(minHeight = tall, maxHeight = tall))
                layout(placeable.width, placeable.height) { placeable.placeWithLayer(0, top().roundToInt()) }
            }
            .fillMaxWidth()
            .cssShadow(shape, (-2).dp, 12.dp, 0.08f * toFull)
            .clip(shape)
            .background(Palette.Surface)
            .testTag("sheet")
    ) {
        // The list stays composed while folded, only hidden, so unfolding builds no rows.
        Box(Modifier.then(if (folded) Modifier.clearAndSetSemantics {} else Modifier)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .layout { measurable, constraints ->
                        val shows = (height - top()).roundToInt().coerceIn(0, constraints.maxHeight)
                        val placeable = measurable.measure(constraints.copy(minHeight = shows, maxHeight = shows))
                        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                    }
                    .graphicsLayer { alpha = listIn }
                    .nestedScroll(pull)
                    .verticalScroll(scroll, enabled = !folded)
                    .padding(start = 20.dp, end = 20.dp, top = contentTop - rowInset)
                    .navigationBarsPadding()
                    .padding(bottom = ListBottom)
            ) { list() }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(contentTop)
                    .graphicsLayer { alpha = listIn * topFade }
                    .background(Brush.verticalGradient(listOf(Palette.Surface, Palette.Surface.copy(alpha = 0f))))
            )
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

/** Below the sheet's list, room for the yellow + and the white under it. */
private val ListBottom = 72.dp

/**
 * A row of the sheet's list that scrolls into view each time [on] turns true after it first
 * shows, such as when its restaurant is chosen on the map: up from under the + and the
 * navigation bar, or down from above the list's top.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun revealing(on: Boolean): Modifier {
    val requester = remember { BringIntoViewRequester() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var shown by remember { mutableStateOf(false) }
    val below = with(LocalDensity.current) { WindowInsets.navigationBars.getBottom(this) + ListBottom.toPx() }
    LaunchedEffect(on) {
        if (on && shown) requester.bringIntoView(Rect(0f, 0f, size.width.toFloat(), size.height + below))
        shown = true
    }
    return Modifier.bringIntoViewRequester(requester).onSizeChanged { size = it }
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
 * The NAVER map of [places], each a small grey pin named by the SDK's own caption: the chosen one
 * a larger yellow pin on top, always named, the others named where their names do not collide
 * (the pins stay). Its content padding keeps the bar ([top]) and the sheet ([bottom], which
 * follows the sheet down to its folded stop but stops at half) clear without moving the map, so
 * the camera fits the places above the sheet, a chosen place glides to the middle of what shows,
 * and NAVER's logo rides just above the sheet. So does the my-location button ([LocateButton]).
 * With location allowed, the phone shows as NAVER's blue dot from the start; the position stays
 * on the phone.
 */
@Composable
private fun PlacesMap(
    places: List<MapPlace>,
    selected: String?,
    focus: Int,
    top: Int,
    bottom: () -> Int,
    halfBottom: Int,
    onSelect: (String) -> Unit
) {
    val start = places.firstOrNull()?.point ?: CampusAddressPoint
    val context = LocalContext.current
    val phone = remember { PhoneLocation(context) }
    var map by remember { mutableStateOf<NaverMap?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var tracking by remember { mutableStateOf(LocationTrackingMode.None) }
    val density = LocalDensity.current
    val pins = remember(density) { Pins(density) }
    val points = places.map { it.point }
    val frame = { naver: NaverMap -> framingUpdate(points, density)?.let { naver.moveCamera(it.animate(CameraAnimation.Easing, CAMERA_MS)) } }

    Box(Modifier.fillMaxSize()) {
        NaverMapView(
            NaverMapOptions().camera(CameraPosition(start.latLng, PLACE_ZOOM)).contentPadding(0, top, 0, bottom())
                .tiltGesturesEnabled(false).rotateGesturesEnabled(false),
            Modifier
                .fillMaxSize()
                .placeTaps({ at -> map?.placeAt(at) }, onSelect)
                .testTag("map")
        ) { naver ->
            naver.setBackgroundColor(Palette.SurfaceSoft.toArgb())
            naver.addOnLoadListener { loaded = true }
            // The SDK drops to NoFollow once the user moves the map; turned with the phone, the
            // map then turns back upright at once (an animated turn could be cut short by the
            // next camera move, leaving it turned), as it cannot be turned by hand.
            naver.addOnOptionChangeListener {
                val turned = tracking == LocationTrackingMode.Face
                tracking = naver.locationTrackingMode
                phone.heading = tracking == LocationTrackingMode.Face
                if (turned && !phone.heading) naver.moveCamera(CameraUpdate.withParams(CameraUpdateParams().rotateTo(0.0)))
            }
            naver.locationSource = phone
            if (context.hasLocationPermission()) naver.locationTrackingMode = LocationTrackingMode.NoFollow
            loaded = naver.isLoaded
            map = naver
        }
        val naver = map ?: return@Box
        LaunchedEffect(naver) {
            snapshotFlow(bottom).collect {
                // Not following, the camera moves with the padding so the map stays where it is;
                // following, the camera stays on the phone (the SDK stops following on any camera
                // move but its own), so the dot keeps to the middle of what shows.
                val following = naver.locationTrackingMode.let { mode -> mode == LocationTrackingMode.Follow || mode == LocationTrackingMode.Face }
                naver.setContentPadding(0, top, 0, it, following)
            }
        }
        LocateButton(
            naver, tracking,
            onUnfollow = { frame(naver) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp)
                .offset { IntOffset(0, -bottom() - 6.dp.roundToPx()) }
        )

        // The first fit waits for the sheet to reach half, else it would fit the places above the
        // folded stop and the rising sheet would cover them.
        var risen by remember { mutableStateOf(false) }
        LaunchedEffect(naver) { snapshotFlow(bottom).first { it >= halfBottom }; risen = true }
        LaunchedEffect(loaded, risen, points.toSet()) { if (loaded && risen) frame(naver) }
        LaunchedEffect(focus) {
            val point = places.firstOrNull { it.id == selected }?.point ?: return@LaunchedEffect
            if (loaded && focus > 0) glide(naver, point.latLng)
        }

        places.forEach { place ->
            key(place.id) { PlaceMarker(naver, place, place.id == selected, pins) }
        }
    }
}

/**
 * Runs [onSelect] with the place that [pick] finds under a tap, as soon as the finger lifts: the
 * SDK's own marker clicks wait to rule out a double tap first. A drag, a long press or a second
 * finger is no tap. Each tap runs the latest [onSelect], as the screen around it changes.
 */
@Composable
internal fun Modifier.placeTaps(pick: (Offset) -> String?, onSelect: (String) -> Unit): Modifier {
    val latestPick by rememberUpdatedState(pick)
    val latestSelect by rememberUpdatedState(onSelect)
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var tap = true
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.size > 1) tap = false
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) tap = false
                if (change.pressed) continue
                if (tap && change.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis) {
                    latestPick(change.position)?.let { latestSelect(it) }
                }
                break
            }
        }
    }
}

/** The id of the place whose pin is at [at] on this map, if any. */
private fun NaverMap.placeAt(at: Offset): String? =
    pickAll(PointF(at.x, at.y)).firstNotNullOfOrNull { (it as? Marker)?.tag as? String }

/**
 * Moves [map]'s camera to [to] at once and slows down into it, frame by frame (the SDK's own
 * easing starts slowly, so a short glide looked like a pause and then a jump). It stops when
 * the map is moved by hand.
 */
private suspend fun glide(map: NaverMap, to: LatLng) {
    val from = map.cameraPosition.target
    var last = from
    animate(0f, 1f, animationSpec = tween(GLIDE_MS, easing = LinearOutSlowInEasing)) { t, _ ->
        if (map.cameraPosition.target.distanceTo(last) > 1.0) throw CancellationException("moved by hand")
        last = LatLng(from.latitude + (to.latitude - from.latitude) * t, from.longitude + (to.longitude - from.longitude) * t)
        map.moveCamera(CameraUpdate.scrollTo(last))
    }
}

/** The camera move that shows [points] upright, with room for the pins above their places and the captions beside and under them. */
private fun framingUpdate(points: List<Point>, density: Density): CameraUpdate? = when (val frame = framing(points)) {
    null -> null
    is Framing.Around -> CameraUpdate.toCameraPosition(CameraPosition(frame.point.latLng, PLACE_ZOOM))
    is Framing.Span -> with(density) {
        CameraUpdate.fitBounds(
            LatLngBounds(frame.southWest.latLng, frame.northEast.latLng),
            64.dp.roundToPx(), 48.dp.roundToPx(), 64.dp.roundToPx(), 56.dp.roundToPx()
        )
    }
}

/**
 * The my-location button: a white circle with a grey target, blue while the map follows the
 * phone, and a blue arrow while it also turns the way the phone faces. The first tap asks for
 * location (or, once Android will not ask again, opens the app's settings page); allowed, taps go
 * round: follow the phone, then turn with it, then stop and glide back to the restaurants
 * ([onUnfollow]). Moving the map by hand stops following too.
 */
@Composable
private fun LocateButton(map: NaverMap, tracking: LocationTrackingMode, onUnfollow: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val permission = rememberLocationPermission { if (it == LocationAnswer.GRANTED) map.locationTrackingMode = LocationTrackingMode.Follow }
    DisposableEffect(map) { onDispose { map.locationTrackingMode = LocationTrackingMode.None } }
    val description = stringResource(R.string.result_my_location)
    val facing = tracking == LocationTrackingMode.Face
    val following = facing || tracking == LocationTrackingMode.Follow
    Box(
        modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Palette.Surface)
            .border(1.dp, Palette.Divider, CircleShape)
            .clickable(role = Role.Button, onClickLabel = description) {
                if (!permission.granted) permission.askOrOpenSettings(context)
                else {
                    val next = nextTracking(tracking)
                    map.locationTrackingMode = next
                    if (next == LocationTrackingMode.NoFollow) onUnfollow()
                }
            }
            .semantics { contentDescription = description }
            .testTag("myLocation"),
        contentAlignment = Alignment.Center
    ) {
        Crossfade(facing, animationSpec = tween(COLOR_FADE_MS), label = "facing") {
            Image(
                if (it) ThinIcons.Heading else ThinIcons.MyLocation, null, Modifier.size(20.dp),
                colorFilter = ColorFilter.tint(fadingColor(if (following) Palette.Location else Palette.IconNav))
            )
        }
    }
}

/** Where a tap on the my-location button moves the map's tracking: follow, then face, then stop. */
internal fun nextTracking(from: LocationTrackingMode): LocationTrackingMode = when (from) {
    LocationTrackingMode.Follow -> LocationTrackingMode.Face
    LocationTrackingMode.Face -> LocationTrackingMode.NoFollow
    else -> LocationTrackingMode.Follow
}

/** The zoom of a single place, how long the camera frames the places, and how long it glides to one. */
private const val PLACE_ZOOM = 16.0
private const val CAMERA_MS = 600L
private const val GLIDE_MS = 450

/**
 * [place] on [map] as an SDK marker tagged with its id: a pin with its name under it, yellow,
 * larger and always named when [on]. It changes only when [on] or the name does, so the map
 * redraws nothing while the screen around it moves. Taps on it are [placeTaps]'.
 */
@Composable
private fun PlaceMarker(map: NaverMap, place: MapPlace, on: Boolean, pins: Pins) {
    val marker = remember(map) {
        Marker(place.point.latLng).apply {
            tag = place.id
            isHideCollidedSymbols = true
            isHideCollidedCaptions = true
            // Under the pin, else beside or above it, where the name would collide there.
            setCaptionAligns(Align.Bottom, Align.Right, Align.Left, Align.Top)
            captionHaloColor = Palette.Surface.toArgb()
            // Taken, so the tap goes no further; placeTaps has already chosen the place.
            setOnClickListener { true }
        }
    }
    LaunchedEffect(marker, on, place.name) {
        marker.icon = if (on) pins.on else pins.off
        marker.captionText = place.name
        marker.captionTextSize = if (on) PIN_NAME_ON_SP else PIN_NAME_SP
        marker.captionColor = (if (on) Palette.Text else Palette.TextSecondary).toArgb()
        marker.zIndex = if (on) 1 else 0
        marker.isForceShowIcon = on
        marker.isForceShowCaption = on
        if (marker.map == null) marker.map = map
    }
    DisposableEffect(marker) { onDispose { marker.map = null } }
}

/** The markers' two pins, drawn once: [on] for the chosen place, [off] for the others. */
private class Pins(density: Density) {
    val on = with(density) { pin(pinColor(true), PinOn.toPx()) }
    val off = with(density) { pin(pinColor(false), PinOff.toPx()) }
}

/**
 * A [color] map pin [tall] px high (4 wide to 5 tall, its point at the bottom) with a round white
 * hole, as beside the names in the sheet, and a faint dark edge so it shows on white roads.
 */
private fun pin(color: Color, tall: Float): OverlayImage {
    val edge = 1f
    val scale = (tall - 2 * edge) / 25f
    val bitmap = Bitmap.createBitmap((20 * scale + 2 * edge).roundToInt(), tall.roundToInt(), Bitmap.Config.ARGB_8888)
    // A 20 × 25 drop: a round head of radius 10 over a point at the bottom.
    val drop = Path().apply {
        moveTo(10f, 25f)
        cubicTo(10f, 25f, 0f, 15.5f, 0f, 10f)
        arcTo(RectF(0f, 0f, 20f, 20f), 180f, 180f)
        cubicTo(20f, 15.5f, 10f, 25f, 10f, 25f)
        close()
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    Canvas(bitmap).apply {
        translate(edge, edge)
        scale(scale, scale)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2 * edge / scale
        paint.color = Color.Black.copy(alpha = 0.16f).toArgb()
        drawPath(drop, paint)
        paint.style = Paint.Style.FILL
        paint.color = color.toArgb()
        drawPath(drop, paint)
        paint.color = Palette.Surface.toArgb()
        drawCircle(10f, 10f, 3.7f, paint)
    }
    return OverlayImage.fromBitmap(bitmap)
}

/** The pins' heights and their captions' sizes, in sp as the SDK takes them. */
private val PinOn = 30.dp
private val PinOff = 22.dp
private const val PIN_NAME_ON_SP = 13f
private const val PIN_NAME_SP = 12f

/** A restaurant's name in a sheet: 14 sp on 22. */
internal val NameStyle = Type.Body.copy(lineHeight = 22.sp)

/** "자하연식당>2층" reads "자하연식당 2층"; two floors of one building stay apart. */
internal fun placeName(restaurant: String): String = restaurant.replace('>', ' ')

@Composable
internal fun priceText(price: Int?): String =
    price?.let { stringResource(R.string.price_won, NumberFormat.getIntegerInstance(Locale.US).format(it)) }
        ?: stringResource(R.string.price_unknown)

