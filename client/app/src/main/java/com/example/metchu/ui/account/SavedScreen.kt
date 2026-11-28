package com.example.metchu.ui.account

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.metchu.R
import com.example.metchu.data.network.Bookmark
import com.example.metchu.data.network.HistoryEntry
import com.example.metchu.ui.common.ButtonKind
import com.example.metchu.ui.common.ListBox
import com.example.metchu.ui.common.ListRow
import com.example.metchu.ui.common.MetchuButton
import com.example.metchu.ui.common.Page
import com.example.metchu.ui.common.Spinner
import com.example.metchu.ui.common.ThinIcons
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

/** A saved restaurant on its own map: the bar's [title] and the grey [lines] under its name, from [list]. */
data class SavedPlace(val list: SavedList, val restaurant: String, val title: String, val lines: List<String>)

/** A bookmark's restaurant, named in the bar, with its address when the server knows one. */
fun bookmarkPlace(bookmark: Bookmark) = SavedPlace(SavedList.BOOKMARKS, bookmark.restaurant, placeName(bookmark.restaurant), listOfNotNull(bookmark.address))

/** A history entry's restaurant under the dish it was recommended for, with its [address] if a bookmark gives one. */
fun historyPlace(entry: HistoryEntry, address: String?) =
    SavedPlace(SavedList.HISTORY, entry.restaurant, entry.displayName, listOfNotNull(entry.displayName, address))

/** [createdAt] (the server's ISO time) in [zone], as "26/11/07 오후 1:23" or "11/07/26 1:23 PM"; null if unreadable. */
fun recommendedAt(createdAt: String, korean: Boolean, zone: ZoneId): String? {
    val time = runCatching { OffsetDateTime.parse(createdAt).atZoneSameInstant(zone) }.getOrNull() ?: return null
    return time.format(if (korean) KoreanTime else EnglishTime)
}

private val KoreanTime = DateTimeFormatter.ofPattern("yy/MM/dd a h:mm", Locale.KOREAN)
private val EnglishTime = DateTimeFormatter.ofPattern("MM/dd/yy h:mm a", Locale.US)

/**
 * The signed-in account's bookmarks or history, newest first, each item shown by [row]
 * (bookmarks with a yellow star). [items] is null while the list loads; [failed] offers
 * [onRetry] instead. [onOpen] makes the rows open an item; null leaves them still.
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
    Page(stringResource(if (bookmarks) R.string.account_bookmarks else R.string.account_history), onBack) {
        when {
            items != null && items.isEmpty() -> Text(
                stringResource(if (bookmarks) R.string.bookmarks_empty else R.string.history_empty),
                Modifier.padding(horizontal = 16.dp).testTag("savedEmpty"), style = Type.Caption
            )
            items != null -> ListBox {
                items.forEachIndexed { i, item ->
                    val shown = row(item)
                    ListRow(
                        shown.title, Modifier.testTag("savedRow"), detail = shown.detail, divider = i < items.lastIndex,
                        trailing = if (bookmarks) ({ Star() }) else null,
                        onClick = onOpen?.let { open -> { open(item) } }
                    )
                }
            }
            failed -> {
                Text(stringResource(R.string.saved_failed), Modifier.padding(horizontal = 16.dp), style = Type.Caption, color = Palette.Text)
                MetchuButton(stringResource(R.string.retry), onRetry, Modifier.testTag("savedRetry"), kind = ButtonKind.SECONDARY)
            }
            else -> Box(Modifier.fillMaxWidth().padding(top = 24.dp), contentAlignment = Alignment.Center) {
                Spinner(Palette.Accent, 28.dp)
            }
        }
    }
}

@Composable
private fun Star() = Image(ThinIcons.StarFilled, null, Modifier.size(24.dp), colorFilter = ColorFilter.tint(Palette.Accent))
