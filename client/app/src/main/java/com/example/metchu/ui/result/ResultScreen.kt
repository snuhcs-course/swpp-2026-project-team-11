package com.example.metchu.ui.result

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.metchu.R
import com.example.metchu.data.model.MenuDish
import com.example.metchu.data.model.SessionState
import com.example.metchu.data.model.Step
import com.example.metchu.data.network.Bookmark
import com.example.metchu.ui.common.COLOR_FADE_MS
import com.example.metchu.ui.common.rememberSlow
import com.example.metchu.ui.common.Divider
import com.example.metchu.ui.common.Fading
import com.example.metchu.ui.common.ListBox
import com.example.metchu.ui.common.LoadingRows
import com.example.metchu.ui.common.ListRow
import com.example.metchu.ui.common.Motion
import com.example.metchu.ui.common.Unfolding
import com.example.metchu.ui.theme.Palette
import com.example.metchu.ui.theme.Type

/**
 * The dish found, over a map of the restaurants serving it (Figma 04-result). The bar names the
 * dish; with more than one dish found so far its chevron opens the list of them to look back at.
 * The sheet lists the restaurants, the chosen one with a yellow pin and on the map: what it sells
 * the dish as and for how much, its address when known, its star (signed in: [bookmarked], toggled with [onBookmark]), all its
 * dishes ([menus], loaded with [onMenu]; null while loading), directions and the place in a map
 * app. The yellow + opens "Find another", which turns the dish down and asks on ([onMore]); back
 * returns to the last question ([onBack]). [leaving]: see [MapSheetScreen]. [onDirections] hears
 * of each restaurant whose walking directions a map app or the browser opened; nothing when no app could.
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
    onBookmark: (restaurant: String) -> Unit,
    onDirections: (restaurant: String) -> Unit = {}
) {
    val current = session.step
    var viewing by remember(shown.size, current.guessId) { mutableIntStateOf(shown.indexOfFirst { it.guessId == current.guessId }) }
    val step = shown.getOrNull(viewing) ?: current
    val food = step.food ?: return
    val dish = step.group?.displayName ?: food.displayName
    val cafeterias = remember(food) { cafeteriaList(food) }
    var selected by remember(food) { mutableStateOf(cafeterias.firstOrNull()?.restaurant) }
    // Counts taps on a restaurant, so tapping the one already chosen brings the map back to it.
    var focus by remember { mutableIntStateOf(0) }
    val select = { restaurant: String -> selected = restaurant; focus += 1 }
    var menuOpen by remember(food) { mutableStateOf<String?>(null) }
    var historyOpen by remember { mutableStateOf(false) }
    var moreOpen by remember { mutableStateOf(false) }
    BackHandler(historyOpen || moreOpen) { historyOpen = false; moreOpen = false }

    val chosen = cafeterias.firstOrNull { it.restaurant == selected } ?: cafeterias.firstOrNull()
    MapSheetScreen(
        places = cafeterias.mapNotNull { c -> c.point?.let { MapPlace(c.restaurant, placeName(c.restaurant), it) } },
        selected = selected,
        focus = focus,
        onSelect = select,
        leaving = leaving,
        bar = { divider ->
            MapBar(
                dish, divider,
                onBack = { if (!loading) onBack() },
                onHome = onHome,
                onPick = { historyOpen = true }.takeIf { shown.size > 1 },
                pickLabel = stringResource(R.string.result_history),
                picking = historyOpen
            )
        },
        peek = { chosen?.let { PeekRow(placeName(it.restaurant), dishLines(it, dish).joinToString(", ")) } },
        overlay = {
            if (moreOpen) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { moreOpen = false } })
            if (current.type == Step.GUESS) {
                val moreIn by animateFloatAsState(if (leaving) 0f else 1f, tween(if (leaving) Motion.SHEET_DOWN_MS else Motion.SHEET_UP_MS), label = "moreIn")
                MoreButton(
                    open = moreOpen,
                    onOpen = { moreOpen = true },
                    actions = listOf(MoreAction(stringResource(R.string.result_more), "findAnother") { if (!loading) { moreOpen = false; onMore() } }),
                    modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 20.dp, bottom = 16.dp).alpha(moreIn)
                )
            }
            PickList(historyOpen, shown.map { it.group?.displayName ?: it.food?.displayName.orEmpty() }, viewing, onClose = { historyOpen = false }) {
                viewing = it
                historyOpen = false
            }
        }
    ) {
        cafeterias.forEachIndexed { index, cafeteria ->
            val restaurant = cafeteria.restaurant
            key(restaurant) {
                PlaceRow(
                    cafeteria = cafeteria,
                    dish = dish,
                    foodId = food.foodId,
                    on = restaurant == chosen?.restaurant,
                    bookmarked = bookmarked?.let { list -> list.any { it.restaurant == restaurant } },
                    menuOpen = menuOpen == restaurant,
                    menu = menus[restaurant],
                    menuLoading = restaurant in menus,
                    divider = index < cafeterias.lastIndex,
                    onSelect = { select(restaurant) },
                    onBookmark = { onBookmark(restaurant) },
                    onDirections = { onDirections(restaurant) },
                    onMenu = {
                        menuOpen = if (menuOpen == restaurant) null else restaurant
                        if (menuOpen != null) onMenu(restaurant)
                    }
                )
            }
        }
        if (cafeterias.isEmpty()) Text(stringResource(R.string.offer_none), Modifier.padding(16.dp), style = Type.Body)
    }
}

/** What [cafeteria] sells the dish as and for how much, a line for each menu and price. */
@Composable
private fun dishLines(cafeteria: Cafeteria, dish: String): List<String> =
    cafeteria.offers.map { stringResource(R.string.offer_line, it.menuName ?: dish, priceText(it.price)) }.distinct()

/**
 * A restaurant in the sheet: its name and pin (yellow when chosen), a line for each menu it sells
 * the dish as, its address when known and, signed in, a star; then All menus, Directions and Open
 * in maps. All menus turns yellow and opens the restaurant's dishes at these meals under it, the
 * dish found in yellow. A tap on the row chooses the restaurant, and choosing it on the map scrolls
 * the list to it. Rows are parted by a line, but not after the last.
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
    onDirections: () -> Unit,
    onMenu: () -> Unit
) {
    val name = placeName(cafeteria.restaurant)
    Column(Modifier.fillMaxWidth().then(revealing(on)).testTag("place")) {
        PlaceHeader(name, on, dishLines(cafeteria, dish) + listOfNotNull(cafeteria.address), onSelect, Modifier.padding(top = 16.dp)) {
            Fading(bookmarked != null) { BookmarkStar(bookmarked == true, onBookmark) }
        }
        PlaceActions(name, cafeteria.point, menuOpen, onMenu, "solo", Modifier.padding(top = 12.dp), onDirections)
        val dishes = menu?.filter { it.meal in cafeteria.meals }?.distinctBy { it.displayName to it.price }
        // A menu on its way shows nothing for a moment, then grey rows.
        val slow = rememberSlow(menuOpen && dishes == null && menuLoading)
        Unfolding(menuOpen && (dishes != null || !menuLoading || slow)) {
            // The grey rows fade into the dishes as the box grows or shrinks to fit them.
            ListBox(Modifier.padding(top = 12.dp).animateContentSize(tween(Motion.UNFOLD_MS)).testTag("menu")) {
                Crossfade(dishes, animationSpec = tween(COLOR_FADE_MS), label = "menu") { shown ->
                    Column {
                        when {
                            shown != null -> shown.forEachIndexed { index, item ->
                                ListRow(
                                    item.displayName,
                                    value = priceText(item.price),
                                    labelColor = if (item.foodId == foodId) Palette.Accent else null,
                                    divider = index < shown.lastIndex
                                )
                            }
                            menuLoading -> LoadingRows(3)
                            else -> ListRow(stringResource(R.string.result_menu_failed), divider = false, onClick = onMenu)
                        }
                    }
                }
            }
        }
        Box(Modifier.padding(top = 16.dp)) { if (divider) Divider() }
    }
}
