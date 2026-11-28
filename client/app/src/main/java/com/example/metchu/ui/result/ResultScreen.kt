package com.example.metchu.ui.result

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metchu.BuildConfig
import com.example.metchu.R
import com.example.metchu.data.model.MenuDish
import com.example.metchu.data.model.SessionState
import com.example.metchu.data.model.Step
import com.example.metchu.data.network.Bookmark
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
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.CameraPositionState
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The dish found, over a map of the restaurants serving it (Figma 04-result). The bar names the
 * dish; with more than one dish found so far its chevron opens the list of them to look back at.
 * The sheet lists the restaurants, the chosen one in yellow and on the map: what it sells the dish
 * as and for how much, its star (signed in: [bookmarked], toggled with [onBookmark]), all its
 * dishes ([menus], loaded with [onMenu]; null while loading), directions and the place in a map
 * app. The sheet rests at half the screen, up under the bar, or down to the chosen restaurant's
 * name; its list scrolls at every stop but the lowest. The yellow + opens "Find another", which
 * turns the dish down and asks on ([onMore]); back returns to the last question ([onBack]).
 *
 * It enters with the sheet sliding up a moment after the map; [leaving] (the screen is on its way
 * out) drops the sheet and then blurs the map while the caller fades it.
 */
@Composable
fun ResultScreen(
    session: SessionState,
    shown: List<Step>,
    menus: Map<String, List<MenuDish>?>,
    loading: Boolean,
    leaving: Boolean,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onMore: () -> Unit,
    onMenu: (restaurant: String) -> Unit,
    bookmarked: List<Bookmark>?,
    onBookmark: (restaurant: String) -> Unit
) {
    val current = session.step
    var viewing by remember(shown.size, current.guessId) { mutableIntStateOf(shown.indexOfFirst { it.guessId == current.guessId }) }
    val step = shown.getOrNull(viewing) ?: current
    val food = step.food ?: return
    val dish = step.group?.displayName ?: food.displayName
    val cafeterias = remember(food) { cafeteriaList(food) }
    var selected by remember(food) { mutableStateOf(cafeterias.firstOrNull()?.offer?.restaurant) }
    // Counts taps on a restaurant, so tapping the one already chosen brings the map back to it.
    var focus by remember { mutableIntStateOf(0) }
    val select = { restaurant: String -> selected = restaurant; focus += 1 }
    var menuOpen by remember(food) { mutableStateOf<String?>(null) }
    var historyOpen by remember { mutableStateOf(false) }
    var moreOpen by remember { mutableStateOf(false) }
    BackHandler(historyOpen || moreOpen) { historyOpen = false; moreOpen = false }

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

        if (BuildConfig.HAS_MAPS_KEY) {
            // The padding follows the resting sheet, not the finger, so the map does not slide while dragging.
            PlacesMap(
                cafeterias.distinctBy { it.offer.restaurant }, selected, focus,
                top = with(density) { barPx.toDp() },
                bottom = with(density) { (height - stops.top(stop)).toDp() },
                onSelect = select
            )
        }

        val chosen = cafeterias.firstOrNull { it.offer.restaurant == selected } ?: cafeterias.firstOrNull()
        Sheet(
            top = top.value,
            height = height,
            stops = stops,
            stop = stop,
            onTap = { settle(tappedStop(stop)) },
            onDrag = drag,
            onRelease = release,
            peek = { chosen?.let { PeekRow(it, dish) } }
        ) {
            cafeterias.forEachIndexed { index, cafeteria ->
                val restaurant = cafeteria.offer.restaurant
                key(restaurant, cafeteria.offer.meal, cafeteria.offer.menuName) {
                    PlaceRow(
                        cafeteria = cafeteria,
                        dish = dish,
                        foodId = food.foodId,
                        on = restaurant == chosen?.offer?.restaurant,
                        bookmarked = bookmarked?.let { list -> list.any { it.restaurant == restaurant } },
                        menuOpen = menuOpen == restaurant,
                        menu = menus[restaurant],
                        menuLoading = restaurant in menus,
                        divider = index < cafeterias.lastIndex,
                        onSelect = { select(restaurant) },
                        onBookmark = { onBookmark(restaurant) },
                        onMenu = {
                            menuOpen = if (menuOpen == restaurant) null else restaurant
                            if (menuOpen != null) onMenu(restaurant)
                        }
                    )
                }
            }
            if (cafeterias.isEmpty()) Text(stringResource(R.string.offer_none), Modifier.padding(16.dp), style = Type.Body)
        }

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

        ResultBar(
            dish = dish,
            divider = stop != SheetStop.FULL,
            canPick = shown.size > 1,
            onPick = { historyOpen = true },
            onBack = { if (!loading) onBack() },
            onHome = onHome
        )

        if (moreOpen) {
            Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { moreOpen = false } })
        }
        if (current.type == Step.GUESS) {
            val moreIn by animateFloatAsState(if (leaving) 0f else 1f, tween(if (leaving) Motion.SHEET_DOWN_MS else Motion.SHEET_UP_MS), label = "moreIn")
            MoreButton(
                open = moreOpen,
                onClick = {
                    if (!moreOpen) moreOpen = true
                    else if (!loading) { moreOpen = false; onMore() }
                },
                modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 20.dp, bottom = 16.dp).alpha(moreIn)
            )
        }

        if (historyOpen) {
            History(shown, viewing, onClose = { historyOpen = false }) { viewing = it; historyOpen = false }
        }
    }
}

/** The bar's height under the status bar; a 1 dp line closes it. */
private val BarHeight = 57.dp

/** How much of the folded sheet shows above the navigation bar: the name and the dish's line. */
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

/** Back, the dish (with the chevron that lists the dishes found so far) and home, over a 1 dp line. */
@Composable
private fun ResultBar(dish: String, divider: Boolean, canPick: Boolean, onPick: () -> Unit, onBack: () -> Unit, onHome: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Palette.Surface)) {
        Box(Modifier.fillMaxWidth().statusBarsPadding().height(BarHeight)) {
            TopBar(
                start = { NavButton(ThinIcons.Back, stringResource(R.string.back), onBack, Modifier.testTag("back")) },
                end = { NavButton(ThinIcons.Home, stringResource(R.string.result_home), onHome, Modifier.testTag("home")) },
                center = {
                    val pick = stringResource(R.string.result_history)
                    Row(
                        Modifier
                            .padding(top = 15.dp)
                            .then(if (canPick) Modifier.clickable(role = Role.Button, onClickLabel = pick, onClick = onPick) else Modifier)
                            .testTag("historyToggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(dish, Modifier.weight(1f, fill = false).testTag("dish"), style = Type.Title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (canPick) Image(ThinIcons.ChevronDown, null, Modifier.size(14.dp), colorFilter = ColorFilter.tint(Palette.TextSecondary))
                    }
                }
            )
        }
        val line by animateFloatAsState(if (divider) 1f else 0f, tween(COLOR_FADE_MS), label = "barLine")
        Divider(Modifier.alpha(line))
    }
}

/** The dishes found so far, as a list over the bar; the one on screen in yellow. A tap elsewhere closes it. */
@Composable
private fun History(shown: List<Step>, viewing: Int, onClose: () -> Unit, onView: (Int) -> Unit) {
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onClose() } }) {
        ListBox(Modifier.statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 9.dp).testTag("history")) {
            shown.forEachIndexed { index, step ->
                ListRow(
                    step.group?.displayName ?: step.food?.displayName.orEmpty(),
                    Modifier.testTag("historyRow"),
                    labelColor = if (index == viewing) Palette.Accent else null,
                    divider = index < shown.lastIndex,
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
                    .padding(start = 20.dp, end = 20.dp, top = 16.dp)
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

/** The folded sheet: the chosen restaurant and what it sells the dish as, for how much. */
@Composable
private fun PeekRow(cafeteria: Cafeteria, dish: String) {
    Column(Modifier.testTag("peek")) {
        Text(placeName(cafeteria.offer.restaurant), style = NameStyle.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(dishLine(cafeteria, dish), style = Type.Caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun dishLine(cafeteria: Cafeteria, dish: String) =
    stringResource(R.string.offer_line, cafeteria.offer.menuName ?: dish, priceText(cafeteria.offer.price))

/**
 * A restaurant in the sheet: its name (yellow and bold when chosen), the dish's line and, signed
 * in, a star; then All menus, Directions and Open in maps. All menus turns yellow and opens the
 * restaurant's dishes at this meal under it, the dish found in yellow. A tap on the row chooses
 * the restaurant. Rows are parted by a line, but not after the last.
 */
@Composable
private fun PlaceRow(
    cafeteria: Cafeteria,
    dish: String,
    foodId: Int,
    on: Boolean,
    bookmarked: Boolean?,
    menuOpen: Boolean,
    menu: List<MenuDish>?,
    menuLoading: Boolean,
    divider: Boolean,
    onSelect: () -> Unit,
    onBookmark: () -> Unit,
    onMenu: () -> Unit
) {
    val offer = cafeteria.offer
    val name = placeName(offer.restaurant)
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().animateContentSize(tween(COLOR_FADE_MS * 2)).testTag("place")) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onSelect)
                .padding(top = 16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    name, Modifier.testTag("placeName"),
                    style = NameStyle.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Normal),
                    color = fadingColor(if (on) Palette.Accent else Palette.Text),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(dishLine(cafeteria, dish), style = Type.Caption)
            }
            if (bookmarked != null) {
                val description = stringResource(if (bookmarked) R.string.result_unbookmark else R.string.result_bookmark)
                Image(
                    if (bookmarked) ThinIcons.StarFilled else ThinIcons.Star, description,
                    Modifier
                        .padding(top = 1.dp)
                        .size(20.dp)
                        .clickable(role = Role.Button, onClick = onBookmark)
                        .testTag("bookmark"),
                    colorFilter = ColorFilter.tint(fadingColor(if (bookmarked) Palette.Accent else Palette.LineStrong))
                )
            }
        }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SmallButton(stringResource(R.string.result_menu), onMenu, Modifier.testTag("menuButton"), on = menuOpen)
            val point = cafeteria.point
            if (point != null) {
                SmallButton(stringResource(R.string.result_directions), { context.openDirections(name, point) }, Modifier.testTag("directionsButton"))
                SmallButton(stringResource(R.string.result_open_map), { context.openInMaps(name, point) }, Modifier.testTag("openMapButton"))
            }
        }
        if (menuOpen) {
            ListBox(Modifier.padding(top = 12.dp).testTag("menu")) {
                val dishes = menu?.filter { it.meal == offer.meal }
                when {
                    dishes != null -> dishes.forEachIndexed { index, item ->
                        ListRow(
                            item.displayName,
                            value = priceText(item.price),
                            labelColor = if (item.foodId == foodId) Palette.Accent else null,
                            divider = index < dishes.lastIndex
                        )
                    }
                    menuLoading -> ListRow(stringResource(R.string.loading), enabled = false, divider = false)
                    else -> ListRow(stringResource(R.string.result_menu_failed), divider = false, onClick = onMenu)
                }
            }
        }
        Box(Modifier.padding(top = 16.dp)) { if (divider) Divider() }
    }
}

/** A restaurant's name in the sheet: 14 sp on 22. */
private val NameStyle = Type.Body.copy(lineHeight = 22.sp)

/**
 * The yellow + at the bottom right. One tap opens it into "Find another"; a tap on that asks
 * for another dish ([onClick] both times: the caller knows which). A tap anywhere else closes it.
 */
@Composable
private fun MoreButton(open: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val label = stringResource(R.string.result_more)
    val opened by animateFloatAsState(if (open) 1f else 0f, tween(COLOR_FADE_MS), label = "more")
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val wide = with(density) { measurer.measure(label, Type.Button).size.width.toDp() } + 32.dp
    Box(
        modifier
            .width(40.dp + (wide - 40.dp).coerceAtLeast(0.dp) * opened)
            .height(40.dp)
            .pressScale(interaction, 0.95f)
            .cssShadow(CircleShape, 4.dp, 16.dp, 0.12f)
            .clip(CircleShape)
            .background(Palette.Accent)
            .clickable(interaction, indication = null, role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label }
            .testTag("more"),
        contentAlignment = Alignment.Center
    ) {
        if (opened < 1f) Image(ThinIcons.Plus, null, Modifier.size(22.dp).alpha(1f - opened), colorFilter = ColorFilter.tint(Palette.OnAccent))
        if (opened > 0f) Text(label, Modifier.alpha(opened), style = Type.Button, maxLines = 1, softWrap = false)
    }
}

/**
 * Google's map with each restaurant's name on a pill, the chosen one yellow. When the names
 * would overlap, only the chosen one keeps its name and the others are yellow dots until the
 * map is zoomed in far enough. The camera fits the restaurants clear of the bar ([top]) and
 * the sheet ([bottom]); a chosen restaurant glides to the middle. Google's logo stays visible.
 */
@Composable
private fun PlacesMap(cafeterias: List<Cafeteria>, selected: String?, focus: Int, top: Dp, bottom: Dp, onSelect: (String) -> Unit) {
    val start = cafeterias.firstNotNullOfOrNull { it.point } ?: CampusCenter
    val camera = rememberCameraPositionState { position = CameraPosition.fromLatLngZoom(LatLng(start.lat, start.lng), 16f) }
    var loaded by remember { mutableStateOf(false) }
    val places = cafeterias.mapNotNull { c -> c.point?.let { c.offer.restaurant to LatLng(it.lat, it.lng) } }
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()

    LaunchedEffect(loaded, places.map { it.second }.toSet()) {
        if (!loaded || places.isEmpty()) return@LaunchedEffect
        val update = if (places.size == 1) CameraUpdateFactory.newLatLngZoom(places.single().second, 16f)
        else {
            val bounds = LatLngBounds.builder().apply { places.forEach { include(it.second) } }.build()
            CameraUpdateFactory.newLatLngBounds(bounds, with(density) { 48.dp.roundToPx() })
        }
        camera.animate(update, 600)
    }
    LaunchedEffect(focus) {
        val point = places.firstOrNull { it.first == selected }?.second ?: return@LaunchedEffect
        if (loaded && focus > 0) camera.animate(CameraUpdateFactory.newLatLng(point), 600)
    }
    val crowded = loaded && !camera.isMoving && crowded(camera, places, measurer, density)

    GoogleMap(
        modifier = Modifier.fillMaxSize().testTag("map"),
        cameraPositionState = camera,
        contentPadding = PaddingValues(start = 14.dp, top = top, bottom = bottom + 6.dp),
        uiSettings = MapUiSettings(mapToolbarEnabled = false, myLocationButtonEnabled = false, zoomControlsEnabled = false),
        onMapLoaded = { loaded = true }
    ) {
        places.forEach { (restaurant, point) ->
            val on = restaurant == selected
            val named = on || !crowded
            key(restaurant) {
                MarkerComposable(
                    restaurant, on, named,
                    state = remember { MarkerState(point) },
                    anchor = Offset(0.5f, 0.5f),
                    zIndex = if (on) 2f else if (named) 1f else 0f,
                    onClick = { onSelect(restaurant); true }
                ) {
                    if (named) PinLabel(placeName(restaurant), on) else PinDot()
                }
            }
        }
    }
}

/** Whether the names of [places] would overlap where the camera now shows them. */
private fun crowded(camera: CameraPositionState, places: List<Pair<String, LatLng>>, measurer: TextMeasurer, density: Density): Boolean {
    val projection = camera.projection ?: return false
    val pad = with(density) { 20.dp.toPx() }
    val tall = with(density) { 30.dp.toPx() }
    return labelsOverlap(places.map { (restaurant, point) ->
        val at = projection.toScreenLocation(point)
        LabelBox(at.x.toFloat(), at.y.toFloat(), measurer.measure(placeName(restaurant), PinStyle).size.width + pad, tall)
    })
}

private val PinStyle = Type.Caption

@Composable
private fun PinLabel(name: String, on: Boolean) {
    Box(
        Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (on) Palette.Accent else Palette.SurfaceSoft)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(name, style = PinStyle, color = if (on) Palette.OnAccent else Palette.TextSecondary, maxLines = 1)
    }
}

/** A restaurant whose name does not fit: a yellow dot ringed in white. */
@Composable
private fun PinDot() {
    Box(Modifier.size(16.dp).clip(CircleShape).background(Palette.Surface).padding(2.dp).clip(CircleShape).background(Palette.Accent))
}

/** "자하연식당>2층" reads "자하연식당 2층"; two floors of one building stay apart. */
internal fun placeName(restaurant: String): String = restaurant.replace('>', ' ')

@Composable
internal fun priceText(price: Int?): String =
    price?.let { stringResource(R.string.price_won, NumberFormat.getIntegerInstance(Locale.US).format(it)) }
        ?: stringResource(R.string.price_unknown)
