package com.example.metchu.ui.result

import android.graphics.PointF
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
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
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metchu.R
import com.example.metchu.data.repository.AppContainer
import com.example.metchu.ui.common.COLOR_FADE_MS
import com.example.metchu.ui.common.Divider
import com.example.metchu.ui.common.ListBox
import com.example.metchu.ui.common.ListRow
import com.example.metchu.ui.common.Motion
import com.example.metchu.ui.common.NavButton
import com.example.metchu.ui.common.SmallButton
import com.example.metchu.ui.common.ThinIcons
import com.example.metchu.ui.common.TopBar
import com.example.metchu.ui.common.cssShadow
import com.example.metchu.ui.common.fadingColor
import com.example.metchu.ui.common.pressScale
import com.example.metchu.ui.common.rememberMotion
import com.example.metchu.ui.start.CampusCenter
import com.example.metchu.ui.theme.Palette
import com.example.metchu.ui.theme.Type
import com.naver.maps.geometry.LatLngBounds
import com.naver.maps.map.CameraAnimation
import com.naver.maps.map.CameraPosition
import com.naver.maps.map.CameraUpdate
import com.naver.maps.map.NaverMap
import com.naver.maps.map.NaverMapOptions
import com.naver.maps.map.overlay.Marker
import com.naver.maps.map.overlay.OverlayImage
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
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
 * down to [peek]; its list starts [listTop] down and scrolls at every stop but the lowest.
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
    listTop: Dp = 16.dp,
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
            // The padding follows the resting sheet, not the finger, so the map does not slide while dragging.
            PlacesMap(
                places, selected, focus,
                top = with(density) { barPx.toDp() },
                bottom = with(density) { (height - stops.top(stop)).toDp() },
                onSelect = onSelect
            )
        }

        Sheet(
            top = top.value,
            height = height,
            stops = stops,
            stop = stop,
            listTop = listTop,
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
 * can be shown instead ([pickLabel] says what).
 */
@Composable
internal fun MapBar(
    title: String,
    divider: Boolean,
    onBack: (() -> Unit)? = null,
    onHome: (() -> Unit)? = null,
    onPick: (() -> Unit)? = null,
    pickLabel: String = ""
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
                        Text(title, Modifier.weight(1f, fill = false).testTag("title"), style = Type.Title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (onPick != null) Image(ThinIcons.ChevronDown, null, Modifier.size(14.dp), colorFilter = ColorFilter.tint(Palette.TextSecondary))
                    }
                }
            )
        }
        val line by animateFloatAsState(if (divider) 1f else 0f, tween(COLOR_FADE_MS), label = "barLine")
        Divider(Modifier.alpha(line))
    }
}

/** What the bar's chevron lists ([labels]), over the bar; the one on screen in yellow. A tap elsewhere closes it. */
@Composable
internal fun PickList(labels: List<String>, viewing: Int, onClose: () -> Unit, onView: (Int) -> Unit) {
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onClose() } }) {
        ListBox(Modifier.statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 9.dp).testTag("picks")) {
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
    listTop: Dp,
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
                    .padding(start = 20.dp, end = 20.dp, top = listTop)
                    .navigationBarsPadding()
                    .padding(bottom = 72.dp)
            ) { list() }
        }
        if (listIn < 1f) {
            Box(grip.fillMaxSize().padding(start = 20.dp, end = 80.dp, top = 16.dp).alpha(1f - listIn)) { peek() }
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

/** The folded sheet: the chosen restaurant and one line about it. */
@Composable
internal fun PeekRow(name: String, line: String?) {
    Column(Modifier.testTag("peek")) {
        Text(name, style = NameStyle.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (line != null) Text(line, style = Type.Caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * The top of a restaurant in a sheet: its name (yellow and bold when [on]) with grey [lines]
 * under it, and [trailing] (a star, a vote) on the right. With [expanded] a chevron follows the
 * name, turned up while the row is open. A tap anywhere but [trailing] runs [onClick], if any.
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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    name, Modifier.weight(1f, fill = false).testTag("placeName"),
                    style = NameStyle.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Normal),
                    color = fadingColor(if (on) Palette.Accent else Palette.Text),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                if (expanded != null) {
                    val turn by animateFloatAsState(if (expanded) 180f else 0f, tween(COLOR_FADE_MS * 2), label = "chevron")
                    Image(ThinIcons.ChevronDown, null, Modifier.size(16.dp).rotate(turn), colorFilter = ColorFilter.tint(Palette.TextSecondary))
                }
            }
            lines.forEach { Text(it, style = Type.Caption) }
        }
        trailing()
    }
}

/**
 * A restaurant's buttons: All menus when [onMenu] is given (yellow while [menuOpen]), then
 * Directions and Open in maps when its [point] is known.
 */
@Composable
internal fun PlaceActions(name: String, point: Point?, menuOpen: Boolean, onMenu: (() -> Unit)?, modifier: Modifier = Modifier) {
    if (onMenu == null && point == null) return
    val context = LocalContext.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (onMenu != null) SmallButton(stringResource(R.string.result_menu), onMenu, Modifier.testTag("menuButton"), on = menuOpen)
        if (point != null) {
            SmallButton(stringResource(R.string.result_directions), { context.openDirections(name, point) }, Modifier.testTag("directionsButton"))
            SmallButton(stringResource(R.string.result_open_map), { context.openInMaps(name, point) }, Modifier.testTag("openMapButton"))
        }
    }
}

/**
 * A 20 dp icon at the right of a restaurant's name, yellow when [on], taking taps 40 dp wide
 * without growing the row: the bookmark star and the group's agree thumb.
 */
@Composable
internal fun RowToggle(on: Boolean, icon: ImageVector, description: String, onToggle: () -> Unit, modifier: Modifier = Modifier, label: (@Composable () -> Unit)? = null) {
    Row(modifier.padding(top = 1.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        label?.invoke()
        Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .requiredSize(40.dp)
                    .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClickLabel = description, onClick = onToggle)
                    .semantics { contentDescription = description },
                contentAlignment = Alignment.Center
            ) {
                Image(icon, null, Modifier.size(20.dp), colorFilter = ColorFilter.tint(fadingColor(if (on) Palette.Accent else Palette.LineStrong)))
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
 * The NAVER map with each place's name on a pill, the chosen one yellow. When the names would
 * overlap, only the chosen one keeps its name and the others are yellow dots until the map is
 * zoomed in far enough. The camera fits the places clear of the bar ([top]) and the sheet
 * ([bottom]); a chosen place glides to the middle. NAVER's logo stays visible above the sheet.
 */
@Composable
private fun PlacesMap(places: List<MapPlace>, selected: String?, focus: Int, top: Dp, bottom: Dp, onSelect: (String) -> Unit) {
    val start = places.firstOrNull()?.point ?: CampusCenter
    var map by remember { mutableStateOf<NaverMap?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    var stops by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()

    NaverMapView(
        NaverMapOptions().camera(CameraPosition(start.latLng, PLACE_ZOOM)).tiltGesturesEnabled(false).rotateGesturesEnabled(false),
        Modifier.fillMaxSize().testTag("map")
    ) { naver ->
        naver.setBackgroundColor(Palette.SurfaceSoft.toArgb())
        naver.addOnLoadListener { loaded = true }
        naver.addOnCameraChangeListener { _, _ -> moving = true }
        naver.addOnCameraIdleListener { moving = false; stops++ }
        loaded = naver.isLoaded
        map = naver
    }
    val naver = map ?: return

    LaunchedEffect(naver, top, bottom) {
        val topPx = with(density) { top.roundToPx() }
        val bottomPx = with(density) { (bottom + 6.dp).roundToPx() }
        // The camera keeps its target, now in the middle of what shows; the logo moves up with the padding.
        naver.setContentPadding(0, topPx, 0, bottomPx, true)
    }
    val points = places.map { it.point }
    LaunchedEffect(loaded, points.toSet()) {
        if (!loaded) return@LaunchedEffect
        val update = when (val frame = framing(points)) {
            null -> return@LaunchedEffect
            is Framing.Around -> CameraUpdate.scrollAndZoomTo(frame.point.latLng, PLACE_ZOOM)
            is Framing.Span -> CameraUpdate.fitBounds(
                LatLngBounds(frame.southWest.latLng, frame.northEast.latLng), with(density) { 48.dp.roundToPx() }
            )
        }
        naver.moveCamera(update.animate(CameraAnimation.Easing, CAMERA_MS))
    }
    LaunchedEffect(focus) {
        val point = places.firstOrNull { it.id == selected }?.point ?: return@LaunchedEffect
        if (loaded && focus > 0) naver.moveCamera(CameraUpdate.scrollTo(point.latLng).animate(CameraAnimation.Easing, CAMERA_MS))
    }
    // Recounted each time the camera stops; names show while it moves.
    val crowded = remember(loaded, moving, stops, places) { loaded && !moving && crowded(naver, places, measurer, density) }

    places.forEach { place ->
        val on = place.id == selected
        key(place.id) { PlaceMarker(naver, place, on, named = on || !crowded, measurer, density) { onSelect(place.id) } }
    }
}

/** The zoom of a single place, and how long the camera glides. */
private const val PLACE_ZOOM = 16.0
private const val CAMERA_MS = 600L

/** [place] on [map]: a pill with its name when [named], else a dot; a tap on it runs [onClick]. */
@Composable
private fun PlaceMarker(map: NaverMap, place: MapPlace, on: Boolean, named: Boolean, measurer: TextMeasurer, density: Density, onClick: () -> Unit) {
    val click by rememberUpdatedState(onClick)
    val marker = remember(map) {
        Marker(place.point.latLng).apply {
            anchor = PointF(0.5f, 0.5f)
            setOnClickListener { click(); true }
        }
    }
    val icon = remember(place.name, on, named, density) {
        OverlayImage.fromBitmap((if (named) pinLabel(place.name, on, measurer, density) else pinDot(density)).asAndroidBitmap())
    }
    SideEffect {
        marker.icon = icon
        marker.zIndex = if (on) 2 else if (named) 1 else 0
        if (marker.map == null) marker.map = map
    }
    DisposableEffect(marker) { onDispose { marker.map = null } }
}

/** Whether the names of [places] would overlap where the camera now shows them. */
private fun crowded(map: NaverMap, places: List<MapPlace>, measurer: TextMeasurer, density: Density): Boolean {
    val pad = with(density) { (PinPad * 2).toPx() }
    val tall = with(density) { PinHeight.toPx() }
    return labelsOverlap(places.map { place ->
        val at = map.projection.toScreenLocation(place.point.latLng)
        LabelBox(at.x, at.y, measurer.measure(place.name, PinStyle).size.width + pad, tall)
    })
}

private val PinStyle = Type.Caption
private val PinHeight = 30.dp
private val PinPad = 10.dp

/** A place's name on a pill: yellow when [on], else light grey. */
private fun pinLabel(name: String, on: Boolean, measurer: TextMeasurer, density: Density): ImageBitmap {
    val text = measurer.measure(name, PinStyle.copy(color = if (on) Palette.OnAccent else Palette.TextSecondary), maxLines = 1, density = density)
    val pad = with(density) { PinPad.toPx() }
    val size = Size(text.size.width + pad * 2, with(density) { PinHeight.toPx() })
    return drawPin(size, density) {
        drawRoundRect(if (on) Palette.Accent else Palette.SurfaceSoft, cornerRadius = CornerRadius(size.height / 2))
        drawText(text, topLeft = Offset(pad, (size.height - text.size.height) / 2))
    }
}

/** A place whose name does not fit: a yellow dot ringed in white. */
private fun pinDot(density: Density): ImageBitmap {
    val side = with(density) { 16.dp.toPx() }
    return drawPin(Size(side, side), density) {
        drawCircle(Palette.Surface)
        drawCircle(Palette.Accent, radius = side / 2 - with(density) { 2.dp.toPx() })
    }
}

private fun drawPin(size: Size, density: Density, draw: DrawScope.() -> Unit): ImageBitmap {
    val image = ImageBitmap(ceil(size.width).toInt(), ceil(size.height).toInt())
    CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(image), size, draw)
    return image
}

/** A restaurant's name in a sheet: 14 sp on 22. */
internal val NameStyle = Type.Body.copy(lineHeight = 22.sp)

/** "자하연식당>2층" reads "자하연식당 2층"; two floors of one building stay apart. */
internal fun placeName(restaurant: String): String = restaurant.replace('>', ' ')

@Composable
internal fun priceText(price: Int?): String =
    price?.let { stringResource(R.string.price_won, NumberFormat.getIntegerInstance(Locale.US).format(it)) }
        ?: stringResource(R.string.price_unknown)
