package com.example.metchu.ui.group

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.metchu.R
import com.example.metchu.data.model.MenuDish
import com.example.metchu.data.model.RoomDish
import com.example.metchu.data.model.RoomMember
import com.example.metchu.data.model.RoomPick
import com.example.metchu.data.model.RoomState
import com.example.metchu.ui.common.COLOR_FADE_MS
import com.example.metchu.ui.common.Divider
import com.example.metchu.ui.common.ListBox
import com.example.metchu.ui.common.ListRow
import com.example.metchu.ui.common.ThinIcons
import com.example.metchu.ui.common.Unfolding
import com.example.metchu.ui.common.fadingColor
import com.example.metchu.ui.result.MapBar
import com.example.metchu.ui.result.MapPlace
import com.example.metchu.ui.result.MapSheetScreen
import com.example.metchu.ui.result.MoreAction
import com.example.metchu.ui.result.MoreButton
import com.example.metchu.ui.result.PeekRow
import com.example.metchu.ui.result.PickList
import com.example.metchu.ui.result.PlaceActions
import com.example.metchu.ui.result.PlaceHeader
import com.example.metchu.ui.result.Point
import com.example.metchu.ui.result.RowToggle
import com.example.metchu.ui.result.placeAddress
import com.example.metchu.ui.result.placeName
import com.example.metchu.ui.result.priceText
import com.example.metchu.ui.theme.Palette
import com.example.metchu.ui.theme.Type

/**
 * The room's restaurants over a map (Figma 04-result, group result · 목록): the bar names the one
 * shown, and its chevron lists them all. The sheet lists them too, the newest find first, each
 * with how many agree and this member's vote ([onVote]); a tap opens a restaurant into everyone's
 * dish there (this phone's member first), All menus, directions and the map app, and shows it on
 * the map. The host's yellow + opens "Decide on this place" ([onDecide], which asks first) and,
 * while the room has [RoomState.more], "Find more places" ([onAnother]); every phone then moves to
 * the first new one. Once decided only that restaurant is left, open, with nothing to vote on.
 * Home leaves the room ([onHome]). [leaving]: see [MapSheetScreen].
 */
@Composable
fun GroupResultScreen(
    room: RoomState,
    busy: Boolean,
    leaving: Boolean,
    onVote: (Int, Boolean) -> Unit,
    onDecide: (Int) -> Unit,
    onAnother: () -> Unit,
    onHome: () -> Unit
) {
    val picks = room.picks.orEmpty()
    if (picks.isEmpty()) return
    // Picks are told apart by position: two branches of one chain share a name. Votes change the
    // picks without changing the restaurants, so what is shown follows the restaurants: when a
    // find adds some, every phone moves to the first new one.
    val restaurants = picks.map { Triple(it.restaurant, it.lat, it.lng) }
    var shown by rememberSaveable(restaurants) { mutableIntStateOf(newestFirst(picks)) }
    var expanded by rememberSaveable(restaurants) { mutableStateOf<Int?>(shown) }
    room.decided?.let { shown = it }
    val at = shown.coerceIn(picks.indices)
    val decided = room.decided != null
    val order = shownPicks(room)
    var focus by remember { mutableIntStateOf(0) }
    val show = { index: Int -> shown = index; expanded = index; focus += 1 }
    var menuOpen by remember(restaurants) { mutableStateOf<Int?>(null) }
    var listOpen by remember { mutableStateOf(false) }
    var moreOpen by remember { mutableStateOf(false) }
    BackHandler(listOpen || moreOpen) { listOpen = false; moreOpen = false }

    MapSheetScreen(
        places = order.mapNotNull { i -> picks[i].point()?.let { MapPlace("$i", placeName(picks[i].restaurant), it, agreeLine(picks[i], decided)) } },
        selected = "$at",
        focus = focus,
        onSelect = { show(it.toInt()) },
        leaving = leaving,
        contentTop = 18.dp,
        rowInset = 12.dp,
        bar = { divider ->
            MapBar(
                placeName(picks[at].restaurant), divider,
                onHome = onHome,
                onPick = { listOpen = true }.takeIf { order.size > 1 },
                pickLabel = stringResource(R.string.group_pick_list),
                picking = listOpen
            )
        },
        peek = { PeekRow(placeName(picks[at].restaurant), agreeLine(picks[at], decided)) },
        overlay = {
            if (moreOpen) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { moreOpen = false } })
            if (room.isHost && !decided) {
                MoreButton(
                    open = moreOpen,
                    onOpen = { moreOpen = true },
                    actions = listOfNotNull(
                        MoreAction(stringResource(R.string.group_decide), "decide") { if (!busy) { moreOpen = false; onDecide(at) } },
                        MoreAction(stringResource(R.string.group_more), "findMore") { if (!busy) { moreOpen = false; onAnother() } }.takeIf { room.more }
                    ),
                    modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 20.dp, bottom = 16.dp)
                )
            }
            PickList(listOpen, order.map { placeName(picks[it].restaurant) }, order.indexOf(at), onClose = { listOpen = false }) {
                show(order[it])
                listOpen = false
            }
        }
    ) {
        order.forEachIndexed { row, index ->
            key(index) {
                PickRow(
                    room, picks[index], index,
                    on = index == at,
                    open = decided || expanded == index,
                    menuOpen = menuOpen == index,
                    divider = row < order.lastIndex,
                    onToggle = { if (!decided) { if (expanded == index) expanded = null else show(index) } },
                    onVote = { onVote(index, !picks[index].voted) },
                    onMenu = { menuOpen = if (menuOpen == index) null else index }
                )
            }
        }
    }
}

/**
 * A restaurant in the sheet: its name, its pin (yellow when shown on the map), the chevron that
 * opens it, its address (the campus's for a cafeteria) and, until the host decides, the votes.
 * Open, it shows each member's dish there in a box, then All menus (the restaurant's dishes, the
 * ones suggested to the room in yellow), directions and the map app.
 */
@Composable
private fun PickRow(
    room: RoomState,
    pick: RoomPick,
    index: Int,
    on: Boolean,
    open: Boolean,
    menuOpen: Boolean,
    divider: Boolean,
    onToggle: () -> Unit,
    onVote: () -> Unit,
    onMenu: () -> Unit
) {
    val decided = room.decided != null
    val name = placeName(pick.restaurant)
    Column(Modifier.fillMaxWidth().testTag("pick_$index")) {
        PlaceHeader(name, on, listOf(placeAddress(pick.address)), onToggle, Modifier.padding(top = 12.dp), expanded = open.takeUnless { decided }) {
            if (!decided) {
                RowToggle(pick.voted, if (pick.voted) ThinIcons.HeartFilled else ThinIcons.Heart, stringResource(R.string.group_agree_action), onVote, Modifier.testTag("agree_$index")) {
                    val color = fadingColor(if (pick.voted) Palette.Accent else Palette.TextSecondary)
                    Crossfade(pick.votes to pick.voted, animationSpec = tween(COLOR_FADE_MS), label = "votes") { (votes, voted) ->
                        Text(
                            stringResource(R.string.group_agree, votes),
                            Modifier.testTag("votes_$index"),
                            style = Type.Caption.copy(fontWeight = if (voted) FontWeight.Bold else FontWeight.Normal),
                            color = color
                        )
                    }
                }
            }
        }
        Unfolding(open) {
            Column {
                ListBox(Modifier.padding(top = 12.dp).testTag("dishes")) {
                    val dishes = dishesMeFirst(room, pick)
                    dishes.forEachIndexed { i, (dish, member) ->
                        ListRow(
                            if (member.id == room.me) stringResource(R.string.group_me_row, member.name) else member.name,
                            Modifier.testTag("dish_${member.id}"),
                            value = stringResource(R.string.offer_line, dish.food.displayName, priceText(priceAt(dish, pick))),
                            divider = i < dishes.lastIndex
                        )
                    }
                }
                PlaceActions(name, pick.point(), menuOpen, onMenu, Modifier.padding(top = 12.dp))
                Unfolding(menuOpen) {
                    val suggested = pick.menus.map { it.food.foodId }.toSet()
                    val menu = restaurantMenu(pick)
                    ListBox(Modifier.padding(top = 12.dp).testTag("menu")) {
                        menu.forEachIndexed { i, dish ->
                            ListRow(
                                dish.displayName,
                                value = priceText(dish.price),
                                labelColor = if (dish.foodId in suggested) Palette.Accent else null,
                                divider = i < menu.lastIndex
                            )
                        }
                    }
                }
            }
        }
        Box(Modifier.padding(top = 12.dp)) { if (divider) Divider() }
    }
}

/** A pick's votes until the host decides, as its folded row and its pin say them. */
@Composable
private fun agreeLine(pick: RoomPick, decided: Boolean): String? = if (decided) null else stringResource(R.string.group_agree, pick.votes)

private fun RoomPick.point(): Point? = if (lat != null && lng != null) Point(lat, lng) else null

/** Each member's dish at [pick] with the member, this phone's member first. */
internal fun dishesMeFirst(room: RoomState, pick: RoomPick): List<Pair<RoomDish, RoomMember>> {
    val byId = room.members.associateBy { it.id }
    return pick.menus.sortedBy { if (it.memberId == room.me) -1 else it.memberId }
        .mapNotNull { dish -> byId[dish.memberId]?.let { dish to it } }
}

/** What [dish] costs at [pick]: a chain's branches can charge differently. */
internal fun priceAt(dish: RoomDish, pick: RoomPick): Int? =
    dish.food.offers.firstOrNull { it.restaurant == pick.restaurant && it.lat == pick.lat && it.lng == pick.lng }?.price

/** Everything [pick] serves at the room's meal: the dishes suggested to the members first, once each, then the others. */
internal fun restaurantMenu(pick: RoomPick): List<MenuDish> =
    pick.menus.distinctBy { it.food.foodId }.map { MenuDish(it.food.foodId, it.food.displayName, "", priceAt(it, pick)) } + pick.others

/** The picks the sheet lists: the newest find first, each find as the server listed it; once decided, that one alone. */
internal fun shownPicks(room: RoomState): List<Int> {
    val picks = room.picks.orEmpty()
    room.decided?.let { return listOf(it.coerceIn(picks.indices)) }
    return picks.indices.sortedWith(compareByDescending<Int> { picks[it].batch }.thenBy { it })
}

/** The first restaurant of the newest find, which every phone shows when a find adds restaurants. */
internal fun newestFirst(picks: List<RoomPick>): Int {
    val newest = picks.maxOfOrNull { it.batch } ?: return 0
    return picks.indexOfFirst { it.batch == newest }
}
