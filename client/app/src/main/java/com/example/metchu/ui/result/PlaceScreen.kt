package com.example.metchu.ui.result

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.metchu.ui.common.Fading

/**
 * One saved restaurant on its own map (Figma 02-settings, 즐겨찾기 → 식당 and 추천 기록 → 식당):
 * the bar's [title] (the restaurant, or the dish it was recommended for) and back, and the sheet
 * with only this restaurant: its grey [lines], its star (null [bookmarked] hides it) and
 * directions and the map app when its [point] is known. Without a [point] the map shows campus
 * with no pin. There is no session here, so no All menus.
 */
@Composable
fun PlaceScreen(
    restaurant: String,
    title: String,
    lines: List<String>,
    point: Point?,
    bookmarked: Boolean?,
    onBookmark: () -> Unit,
    onBack: () -> Unit
) {
    val name = placeName(restaurant)
    MapSheetScreen(
        places = listOfNotNull(point?.let { MapPlace(restaurant, name, it, lines.firstOrNull()) }),
        selected = restaurant,
        focus = 0,
        onSelect = {},
        bar = { divider -> MapBar(title, divider, onBack = onBack) },
        peek = { PeekRow(name, lines.firstOrNull()) }
    ) {
        Column(Modifier.fillMaxWidth().padding(top = 16.dp).testTag("place")) {
            PlaceHeader(name, on = true, lines = lines, onClick = null) {
                Fading(bookmarked != null) { BookmarkStar(bookmarked == true, onBookmark) }
            }
            PlaceActions(name, point, menuOpen = false, onMenu = null, from = "saved", modifier = Modifier.padding(top = 12.dp))
        }
    }
}
