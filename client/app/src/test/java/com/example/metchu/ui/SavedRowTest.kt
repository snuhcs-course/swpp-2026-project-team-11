package com.example.metchu.ui

import com.example.metchu.data.network.Bookmark
import com.example.metchu.data.network.HistoryEntry
import com.example.metchu.ui.account.SavedList
import com.example.metchu.ui.account.SavedPlace
import com.example.metchu.ui.account.SavedRow
import com.example.metchu.ui.account.bookmarkPlace
import com.example.metchu.ui.account.bookmarkRow
import com.example.metchu.ui.account.historyPlace
import com.example.metchu.ui.account.historyRow
import com.example.metchu.ui.result.Point
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId

class SavedRowTest {
    private val seoul = ZoneId.of("Asia/Seoul")
    private fun entry(createdAt: String) = HistoryEntry("2026-11-07", "LU", 5, "제육볶음", "학생회관 식당", createdAt)

    @Test
    fun aHistoryRowSaysWhereAndWhenInLocalTime() {
        assertEquals(SavedRow("제육볶음", "학생회관 식당 · 26/11/07 오후 1:23"), historyRow(entry("2026-11-07T04:23:10.391Z"), korean = true, seoul))
        assertEquals(SavedRow("제육볶음", "학생회관 식당 · 11/07/26 1:23 PM"), historyRow(entry("2026-11-07T04:23:10.391Z"), korean = false, seoul))
        assertEquals("학생회관 식당 · 26/11/08 오전 8:05", historyRow(entry("2026-11-07T23:05:00+00:00"), korean = true, seoul).detail)
    }

    @Test
    fun anUnreadableTimeFallsBackToTheMenuDate() {
        assertEquals("학생회관 식당 · 2026-11-07", historyRow(entry("yesterday"), korean = true, seoul).detail)
    }

    @Test
    fun aBookmarkRowShowsTheRestaurantAndItsAddress() {
        assertEquals(
            SavedRow("홍콩반점 낙성대점", "서울 관악구 낙성대역길 8"),
            bookmarkRow(Bookmark("홍콩반점 낙성대점", "서울 관악구 낙성대역길 8"))
        )
    }

    @Test
    fun aBookmarkWithoutAnAddressShowsTheCampusAddress() {
        assertEquals(SavedRow("학생회관 식당", "서울 관악구 관악로 1"), bookmarkRow(Bookmark("학생회관 식당")))
    }

    @Test
    fun aBookmarkOpensUnderItsNameWithItsAddressAtTheServersPlace() {
        assertEquals(
            SavedPlace(SavedList.BOOKMARKS, "자하연식당>2층", "자하연식당 2층", listOf("서울 관악구 관악로 1"), Point(37.46, 126.95)),
            bookmarkPlace(Bookmark("자하연식당>2층", "서울 관악구 관악로 1", lat = 37.46, lng = 126.95))
        )
        val bare = bookmarkPlace(Bookmark("학생회관 식당"))
        assertEquals(listOf("서울 관악구 관악로 1"), bare.lines)
        assertNull(bare.point)
    }

    @Test
    fun aHistoryEntryOpensUnderItsDishWithTheServersAddressAndPlace() {
        assertEquals(
            SavedPlace(SavedList.HISTORY, "학생회관 식당", "제육볶음", listOf("제육볶음", "서울 관악구 관악로 1"), null),
            historyPlace(entry("2026-11-07T04:23:10.391Z"))
        )
        val located = entry("2026-11-07T04:23:10.391Z").copy(address = "서울 관악구 낙성대역길 8", lat = 37.46, lng = 126.95)
        assertEquals(listOf("제육볶음", "서울 관악구 낙성대역길 8"), historyPlace(located).lines)
        assertEquals(Point(37.46, 126.95), historyPlace(located).point)
        assertNull(historyPlace(located.copy(lng = null)).point)
    }
}
