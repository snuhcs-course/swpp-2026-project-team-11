package com.example.metchu.ui.account

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.metchu.R
import com.example.metchu.data.network.Bookmark
import com.example.metchu.data.network.HistoryEntry
import com.example.metchu.ui.common.ButtonKind
import com.example.metchu.ui.common.COLOR_FADE_MS
import com.example.metchu.ui.common.ListBox
import com.example.metchu.ui.common.ListRow
import com.example.metchu.ui.common.MetchuButton
import com.example.metchu.ui.common.Page
import com.example.metchu.ui.common.LoadingRows
import com.example.metchu.ui.common.rememberSlow
import com.example.metchu.ui.common.ThinIcons
import com.example.metchu.ui.result.Point
import com.example.metchu.ui.result.placeName
import com.example.metchu.ui.theme.Palette
import com.example.metchu.ui.theme.Type
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The account's lists, opened from the settings. */
enum class SavedList { BOOKMARKS, HISTORY }

/** What a row of a saved list shows: a title and, if there is one, a grey line under it. */
data class SavedRow(val title: String, val detail: String?)

/** A bookmark's row: the restaurant, then its address; the campus cafeterias have none. */
fun bookmarkRow(bookmark: Bookmark) = SavedRow(bookmark.restaurant, bookmark.address)

/** A history entry's row: the dish, then where and when it was recommended. */
fun historyRow(entry: HistoryEntry, korean: Boolean, zone: ZoneId = ZoneId.systemDefault()) =
    SavedRow(entry.displayName, "${entry.restaurant} · ${recommendedAt(entry.createdAt, korean, zone) ?: entry.date}")

/**
 * A saved restaurant on its own map: the bar's [title], the grey [lines] under its name and its
 * [point] (null when the server knows none), from [list].
 */
data class SavedPlace(val list: SavedList, val restaurant: String, val title: String, val lines: List<String>, val point: Point?)

/** A bookmark's restaurant, named in the bar, with its address when the server knows one. */
fun bookmarkPlace(bookmark: Bookmark) = SavedPlace(
    SavedList.BOOKMARKS, bookmark.restaurant, placeName(bookmark.restaurant), listOfNotNull(bookmark.address), point(bookmark.lat, bookmark.lng)
)

/** A history entry's restaurant under the dish it was recommended for, with its address when the server knows one. */
fun historyPlace(entry: HistoryEntry) = SavedPlace(
    SavedList.HISTORY, entry.restaurant, entry.displayName, listOfNotNull(entry.displayName, entry.address), point(entry.lat, entry.lng)
)

private fun point(lat: Double?, lng: Double?) = if (lat != null && lng != null) Point(lat, lng) else null

/** [createdAt] (the server's ISO time) in [zone], as "26/11/07 오후 1:23" or "11/07/26 1:23 PM"; null if unreadable. */
fun recommendedAt(createdAt: String, korean: Boolean, zone: ZoneId): String? {
    val time = runCatching { OffsetDateTime.parse(createdAt).atZoneSameInstant(zone) }.getOrNull() ?: return null
    return time.format(if (korean) KoreanTime else EnglishTime)
}

private val KoreanTime = DateTimeFormatter.ofPattern("yy/MM/dd a h:mm", Locale.KOREAN)
private val EnglishTime = DateTimeFormatter.ofPattern("MM/dd/yy h:mm a", Locale.US)

/**
 * The signed-in account's bookmarks or history, newest first, each item shown by [row]
 * (bookmarks with a yellow star), or a short line when there are none. [items] is null while
 * the list loads; [failed] offers [onRetry] instead. [onOpen] makes the rows open an item; null leaves them still.
 */
@Composable
fun <T> SavedScreen(
    list: SavedList,
    items: List<T>?,
    row: (T) -> SavedRow,
    failed: Boolean,
    onRetry: () -> Unit,
    onOpen: ((T) -> Unit)?,
    onBack: () -> Unit
) {
    val bookmarks = list == SavedList.BOOKMARKS
    val slow = rememberSlow(items == null && !failed)
    val state = when {
        items != null -> if (items.isEmpty()) Shown.EMPTY else Shown.LIST
        failed -> Shown.FAILED
        // On its way: nothing for a moment, then grey rows.
        slow -> Shown.LOADING
        else -> null
    }
    Page(stringResource(if (bookmarks) R.string.account_bookmarks else R.string.account_history), onBack) {
        // The grey rows, the list, its absence or the failure fade into one another.
        Crossfade(state, animationSpec = tween(COLOR_FADE_MS), label = "saved") { shown ->
            when (shown) {
                Shown.EMPTY -> Text(
                    stringResource(if (bookmarks) R.string.bookmarks_empty else R.string.history_empty),
                    Modifier.padding(horizontal = 16.dp).testTag("savedEmpty"), style = Type.Caption
                )
                Shown.LIST -> ListBox {
                    val list = items.orEmpty()
                    list.forEachIndexed { i, item ->
                        val saved = row(item)
                        ListRow(
                            saved.title, Modifier.testTag("savedRow"), detail = saved.detail, divider = i < list.lastIndex,
                            trailing = if (bookmarks) ({ Star() }) else null,
                            onClick = onOpen?.let { open -> { open(item) } }
                        )
                    }
                }
                Shown.FAILED -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(stringResource(R.string.saved_failed), Modifier.padding(horizontal = 16.dp), style = Type.Caption, color = Palette.Text)
                    MetchuButton(stringResource(R.string.retry), onRetry, Modifier.testTag("savedRetry"), kind = ButtonKind.SECONDARY)
                }
                Shown.LOADING -> ListBox { LoadingRows(3) }
                null -> Unit
            }
        }
    }
}

private enum class Shown { EMPTY, LIST, FAILED, LOADING }

@Composable
private fun Star() = Image(ThinIcons.StarFilled, null, Modifier.size(24.dp), colorFilter = ColorFilter.tint(Palette.Accent))
