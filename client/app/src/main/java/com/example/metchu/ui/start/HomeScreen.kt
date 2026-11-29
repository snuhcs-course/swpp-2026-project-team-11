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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.metchu.R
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
import com.example.metchu.ui.result.Point
import com.example.metchu.ui.theme.Palette
import com.example.metchu.ui.theme.Type
import com.google.android.gms.maps.GoogleMapOptions
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.rememberCameraPositionState
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/*
 * Home and the filter (Figma 01-home): what the user can do, then what they are looking for.
 */

/** The SNU administration building (Building 60). */
val CampusCenter = Point(37.4600, 126.9520)

/** The middle of [Area]: the campus, or the station (backend/recommend/areas.py STATIONS). */
fun Area.center(): Point = when (this) {
    Area.CAMPUS -> CampusCenter
    Area.SNU_STATION -> Point(37.481247, 126.952739)
    Area.NAKSEONGDAE -> Point(37.476930, 126.963693)
}

/** Where the home map centres for the picked [areas]: the first of them, or the campus for none. */
fun mapCenter(areas: Set<Area>): Point = Area.entries.firstOrNull { it in areas }?.center() ?: CampusCenter

/** What the start button reads instead of starting while no area or no price range is picked, or null. */
@StringRes
fun startBlocker(areas: Set<Area>, prices: Set<Price>): Int? = when {
    areas.isEmpty() -> R.string.start_pick_area
    prices.isEmpty() -> R.string.start_pick_price
    else -> null
}

/**
 * Home: the name and what the app does, Churi on a round map of where the user last looked
 * ([areas]), and the three ways on: a meal for one ([onFind]), a new room ([onCreate]) or
 * someone else's ([onJoin]). The gear opens the settings; [onResume], when a session was left
 * for home, takes it up again from a link over the buttons. [onMapLoaded] once the map has drawn; with
 * [reveal], the map then opens out from its centre once the screen has come in, and [onRevealed].
 */
@Composable
fun HomeScreen(
    areas: Set<Area>,
    reveal: Boolean,
    onMapLoaded: () -> Unit,
    onRevealed: () -> Unit,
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
            content = { HomeMap(mapCenter(areas), Modifier.revealed(reveal, mapLoaded, onRevealed)) { mapLoaded = true; onMapLoaded() }; ChuriSpot() },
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
 * With [reveal], hides this until its screen has come in and [loaded] is true (or [MAP_WAIT_MS]
 * has passed), then opens it out as a circle growing from its centre over [REVEAL_MS], without
 * moving or scaling what is inside, and calls [onRevealed].
 */
@Composable
private fun Modifier.revealed(reveal: Boolean, loaded: Boolean, onRevealed: () -> Unit): Modifier {
    val motion = rememberMotion()
    val radius = remember { Animatable(if (reveal && motion) 0f else 1f) }
    val settled = screenSettled()
    val isLoaded by rememberUpdatedState(loaded)
    LaunchedEffect(reveal, settled) {
        if (!reveal || !settled) return@LaunchedEffect
        if (motion) {
            withTimeoutOrNull(MAP_WAIT_MS) { snapshotFlow { isLoaded }.first { it } }
            radius.animateTo(1f, tween(REVEAL_MS, easing = FastOutSlowInEasing))
        }
        onRevealed()
    }
    return drawWithContent {
        val share = radius.value
        if (share >= 1f) drawContent()
        else if (share > 0f) clipPath(Path().apply { addOval(Rect(center, size.minDimension / 2 * share)) }) { this@drawWithContent.drawContent() }
    }
}

/**
 * A still picture of the map around [center] in a circle, or a grey circle without maps
 * ([AppContainer.maps]); [onLoaded] once it has drawn (at once without maps). Lite mode draws
 * it as an image, so it clips to the circle and costs little; the padding keeps Google's logo
 * inside the circle.
 */
@Composable
private fun HomeMap(center: Point, modifier: Modifier, onLoaded: () -> Unit) {
    BoxWithConstraints(modifier.clip(CircleShape).background(Palette.SurfaceSoft).clearAndSetSemantics {}) {
        if (!AppContainer.maps) {
            LaunchedEffect(Unit) { onLoaded() }
            return@BoxWithConstraints
        }
        val camera = rememberCameraPositionState { position = CameraPosition.fromLatLngZoom(LatLng(center.lat, center.lng), MAP_ZOOM) }
        LaunchedEffect(center) { camera.position = CameraPosition.fromLatLngZoom(LatLng(center.lat, center.lng), MAP_ZOOM) }
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = camera,
            googleMapOptionsFactory = { GoogleMapOptions().liteMode(true) },
            contentPadding = PaddingValues(horizontal = maxWidth * 0.22f, vertical = maxHeight * 0.12f),
            uiSettings = MapUiSettings(mapToolbarEnabled = false, myLocationButtonEnabled = false, zoomControlsEnabled = false),
            // Without a listener a tap on a lite map opens Google Maps.
            onMapClick = {},
            onMapLoaded = onLoaded
        )
    }
}

/** Home's map, unseen, so maps have started and drawn the area once before home first opens. */
@Composable
fun HomeMapPreload(areas: Set<Area>, modifier: Modifier) {
    if (AppContainer.maps) HomeMap(mapCenter(areas), modifier.alpha(0f)) {}
}

/** How long the map opens out, and the longest a reveal waits for the map to draw. */
private const val REVEAL_MS = 600
internal const val MAP_WAIT_MS = 2_500L

/** One step out from the street level, so the map shows the area around the centre. */
private const val MAP_ZOOM = 15f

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
