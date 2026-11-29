package com.example.metchu.ui.start

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.metchu.R
import com.example.metchu.data.location.hasLocationPermission
import com.example.metchu.data.repository.AppContainer
import com.example.metchu.data.repository.Area
import com.example.metchu.data.repository.Price
import com.example.metchu.ui.common.ButtonKind
import com.example.metchu.ui.common.Capsule
import com.example.metchu.ui.common.ChoiceRow
import com.example.metchu.ui.common.Fading
import com.example.metchu.ui.common.ChuriSpot
import com.example.metchu.ui.common.ChuriLayout
import com.example.metchu.ui.common.ChuriScreen
import com.example.metchu.ui.common.ListBox
import com.example.metchu.ui.common.MetchuButton
import com.example.metchu.ui.common.NavButton
import com.example.metchu.ui.common.TextLink
import com.example.metchu.ui.common.ThinIcons
import com.example.metchu.ui.common.TopBar
import com.example.metchu.ui.common.Wordmark
import com.example.metchu.ui.common.lastNonNull
import com.example.metchu.ui.common.rememberMotion
import com.example.metchu.ui.common.screenSettled
import com.example.metchu.ui.result.NaverMapView
import com.example.metchu.ui.result.Point
import com.example.metchu.ui.result.latLng
import com.example.metchu.ui.result.freshFix
import com.example.metchu.ui.result.lastFix
import com.example.metchu.ui.theme.Palette
import com.example.metchu.ui.theme.Type
import com.naver.maps.map.CameraAnimation
import com.naver.maps.map.CameraPosition
import com.naver.maps.map.CameraUpdate
import com.naver.maps.map.NaverMap
import com.naver.maps.map.NaverMapOptions
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/*
 * Home and the filter (Figma 01-home): what the user can do, then what they are looking for.
 */

/** The point of the SNU Gwanak campus's address (서울대학교 관악캠퍼스, 관악로 1). */
val CampusAddressPoint = Point(37.459882, 126.951905)

/**
 * Where home's map opens: on the phone's [last] known fix when location is [allowed] and has one,
 * else on [CampusAddressPoint]. A fresh fix moves it later ([freshFix]).
 */
fun homeCenter(allowed: Boolean, last: Point?): Point = if (allowed && last != null) last else CampusAddressPoint

/** What the start button reads instead of starting while no area or no price range is picked, or null. */
@StringRes
fun startBlocker(areas: Set<Area>, prices: Set<Price>): Int? = when {
    areas.isEmpty() -> R.string.start_pick_area
    prices.isEmpty() -> R.string.start_pick_price
    else -> null
}

/**
 * Home: the name and what the app does, Churi on a round map around the phone or the campus
 * ([homeCenter]), and the three ways on: a meal for one ([onFind]), a new room ([onCreate]) or
 * someone else's ([onJoin]). The gear opens the settings; [onResume], when a session was left
 * for home, takes it up again from a link over the buttons. Each time home comes in, its map opens
 * out from its centre once the screen has come in and the map has drawn; [onMapLoaded] once it has drawn.
 */
@Composable
fun HomeScreen(
    onMapLoaded: () -> Unit,
    onFind: () -> Unit,
    onCreate: () -> Unit,
    onJoin: () -> Unit,
    onSettings: () -> Unit,
    onResume: (() -> Unit)?
) {
    var mapLoaded by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Palette.Surface)) {
        TopBar(end = { NavButton(ThinIcons.Settings, stringResource(R.string.settings), onSettings, Modifier.testTag("settings")) })
        Image(Wordmark, stringResource(R.string.app_name), Modifier.padding(start = 20.dp, top = 4.dp))
        Text(
            stringResource(R.string.home_tagline), Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp),
            style = Type.Bubble, color = Palette.TextSecondary
        )
        // The map as large as fits in the middle, Churi standing on its top right edge and sticking out above it.
        Layout(
            content = { HomeMap(Modifier.revealed(mapLoaded)) { mapLoaded = true; onMapLoaded() }; ChuriSpot() },
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp)
        ) { (mapMeasurable, churiMeasurable), constraints ->
            val map = minOf(constraints.maxWidth, (constraints.maxHeight / (1f + 2 * CHURI_RISE)).toInt())
            val churi = (map * CHURI_SIZE).roundToInt()
            val mapPlaced = mapMeasurable.measure(Constraints.fixed(map, map))
            val churiPlaced = churiMeasurable.measure(Constraints.fixed(churi, churi))
            layout(constraints.maxWidth, constraints.maxHeight) {
                val left = (constraints.maxWidth - map) / 2
                val top = (constraints.maxHeight - map) / 2
                mapPlaced.place(left, top)
                churiPlaced.place(left + map - churi, top - (map * CHURI_RISE).roundToInt())
            }
        }
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val resume = lastNonNull(onResume)
            Fading(onResume != null, Modifier.align(Alignment.CenterHorizontally)) {
                if (resume != null) TextLink(stringResource(R.string.resume), resume, Modifier.testTag("resume"), Palette.Text)
            }
            MetchuButton(stringResource(R.string.home_find), onFind, Modifier.testTag("findMenu"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetchuButton(
                    stringResource(R.string.group_create), onCreate, Modifier.weight(1f).testTag("createRoom"),
                    kind = ButtonKind.SECONDARY, icon = ThinIcons.GroupAdd
                )
                MetchuButton(
                    stringResource(R.string.group_join_open), onJoin, Modifier.weight(1f).testTag("joinRoom"),
                    kind = ButtonKind.SECONDARY, icon = ThinIcons.PersonSearch
                )
            }
        }
    }
}

/** Churi's width and how far it rises above the map, as shares of the map's width (161 and 68 of 320). */
private const val CHURI_SIZE = 161f / 320
private const val CHURI_RISE = 68f / 320

/**
 * Hides this until its screen has come in and [loaded] is true (or [MAP_WAIT_MS] has passed),
 * then opens it out as a circle growing from its centre over [REVEAL_MS], without moving or
 * scaling what is inside.
 */
@Composable
private fun Modifier.revealed(loaded: Boolean): Modifier {
    val motion = rememberMotion()
    val radius = remember { Animatable(if (motion) 0f else 1f) }
    val settled = screenSettled()
    val isLoaded by rememberUpdatedState(loaded)
    LaunchedEffect(settled) {
        if (!motion || !settled) return@LaunchedEffect
        withTimeoutOrNull(MAP_WAIT_MS) { snapshotFlow { isLoaded }.first { it } }
        radius.animateTo(1f, tween(REVEAL_MS, easing = FastOutSlowInEasing))
    }
    // Drawn even while fully clipped: a TextureView map that is not drawn stops rendering.
    return drawWithContent {
        val share = radius.value
        if (share >= 1f) drawContent()
        else clipPath(Path().apply { addOval(Rect(center, size.minDimension / 2 * share)) }) { this@drawWithContent.drawContent() }
    }
}

/**
 * The map in a circle, standing still, or a grey circle without maps ([AppContainer.maps]);
 * [onLoaded] once it has first drawn in full, labels and all (at once without maps). It opens at
 * once on [homeCenter]; with location allowed, a fresh fix within [FIX_WAIT_MS] then glides it
 * there. NAVER's logo stays inside the circle; no location dot is drawn.
 */
@Composable
private fun HomeMap(modifier: Modifier, onLoaded: () -> Unit) {
    BoxWithConstraints(modifier.clip(CircleShape).background(Palette.SurfaceSoft).clearAndSetSemantics {}) {
        if (!AppContainer.maps) {
            LaunchedEffect(Unit) { onLoaded() }
            return@BoxWithConstraints
        }
        val loaded by rememberUpdatedState(onLoaded)
        val context = LocalContext.current
        val motion = rememberMotion()
        val allowed = remember { context.hasLocationPermission() }
        val start = remember { homeCenter(allowed, context.lastFix()) }
        var drawnMap by remember { mutableStateOf<NaverMap?>(null) }
        LaunchedEffect(Unit) {
            val fix = (if (allowed) context.freshFix(FIX_WAIT_MS) else null) ?: return@LaunchedEffect
            // After the first full draw, so the move does not hold up the reveal or the splash.
            val map = snapshotFlow { drawnMap }.filterNotNull().first()
            map.moveCamera(CameraUpdate.scrollTo(fix.latLng).animate(if (motion) CameraAnimation.Easing else CameraAnimation.None, MOVE_MS))
        }
        val logo = with(LocalDensity.current) { intArrayOf((maxWidth * 0.22f).roundToPx(), (maxHeight * 0.12f).roundToPx()) }
        NaverMapView(
            NaverMapOptions().camera(CameraPosition(start.latLng, MAP_ZOOM)).allGesturesEnabled(false)
                .logoMargin(logo[0], 0, 0, logo[1]),
            Modifier.fillMaxSize()
        ) { map ->
            map.setBackgroundColor(Palette.SurfaceSoft.toArgb())
            // The first frame with every tile and label in place, once the map has loaded.
            map.addOnMapRenderedListener { fully, stable -> if (fully && stable && map.isLoaded && drawnMap == null) { drawnMap = map; loaded() } }
        }
    }
}

/** Home's map, unseen, so maps have started and drawn the area once before home first opens. */
@Composable
fun HomeMapPreload(modifier: Modifier) {
    if (AppContainer.maps) HomeMap(modifier.alpha(0f)) {}
}

/** How long the map opens out, and the longest a reveal waits for the map to draw. */
private const val REVEAL_MS = 600
internal const val MAP_WAIT_MS = 2_500L

/** How long home's map listens for a fresh fix of the phone, and how long it glides to one. */
private const val FIX_WAIT_MS = 10_000L
private const val MOVE_MS = 700L

/** Half a step out from the street level, so the map shows the area around the centre. */
private const val MAP_ZOOM = 15.5

/**
 * The filter: Churi asks what to look for over the meal, places and price ranges ([FilterList]),
 * and Start begins a session with them. While [searching] Churi says so and the button is disabled;
 * [nods] makes Churi nod as a search begins.
 */
@Composable
fun FilterScreen(
    meal: Meal,
    onMeal: (Meal) -> Unit,
    areas: Set<Area>,
    onAreas: (Set<Area>) -> Unit,
    prices: Set<Price>,
    onPrices: (Set<Price>) -> Unit,
    searching: Boolean,
    nods: Int,
    onBack: () -> Unit,
    onStart: () -> Unit
) {
    ChuriScreen(
        stringResource(if (searching) R.string.search_finding else R.string.filter_ask), ChuriLayout.PINNED,
        onBack = onBack, nods = nods
    ) {
        FilterList(meal, onMeal, areas, onAreas, prices, onPrices)
        FilterNote()
        val blocker = startBlocker(areas, prices)
        MetchuButton(
            stringResource(blocker ?: R.string.start_button), onStart, Modifier.testTag("start"),
            enabled = blocker == null, busy = searching
        )
    }
}

/**
 * The meal (one), the places and the price ranges (any number each) as capsules in a list;
 * [more] adds rows below, such as a room's time limit.
 */
@Composable
fun FilterList(
    meal: Meal,
    onMeal: (Meal) -> Unit,
    areas: Set<Area>,
    onAreas: (Set<Area>) -> Unit,
    prices: Set<Price>,
    onPrices: (Set<Price>) -> Unit,
    more: (@Composable () -> Unit)? = null
) {
    ListBox {
        ChoiceRow(stringResource(R.string.filter_meal)) {
            Meal.entries.forEach {
                Capsule(stringResource(it.label), it == meal, { onMeal(it) }, Modifier.testTag("meal_${it.code}"), Role.RadioButton)
            }
        }
        ChoiceRow(stringResource(R.string.filter_area)) {
            Area.entries.forEach {
                Capsule(stringResource(it.label), it in areas, { onAreas(areas.toggled(it)) }, Modifier.testTag("area_${it.id}"))
            }
        }
        ChoiceRow(stringResource(R.string.filter_price), divider = more != null) {
            Price.entries.forEach {
                Capsule("₩".repeat(it.level), it in prices, { onPrices(prices.toggled(it)) }, Modifier.testTag("price_${it.level}"))
            }
        }
        more?.invoke()
    }
}

/** Under a [FilterList]: pick all that fit, and what each price range covers. */
@Composable
fun FilterNote() {
    Text(stringResource(R.string.filter_note), Modifier.padding(bottom = 8.dp), style = Type.Caption)
}

private val Area.label: Int
    @StringRes get() = when (this) {
        Area.CAMPUS -> R.string.area_campus_option
        Area.SNU_STATION -> R.string.area_snu_station_option
        Area.NAKSEONGDAE -> R.string.area_nakseongdae_option
    }

private fun <T> Set<T>.toggled(item: T): Set<T> = if (item in this) this - item else this + item
