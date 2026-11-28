package com.example.metchu.ui

import com.example.metchu.data.network.Bookmark
import com.example.metchu.data.network.HistoryEntry
import com.example.metchu.ui.account.SavedRow
import com.example.metchu.ui.account.bookmarkRow
import com.example.metchu.ui.account.historyRow
import org.junit.Assert.assertEquals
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
    fun aBookmarkWithoutAnAddressHasNoDetailLine() {
        assertEquals(SavedRow("학생회관 식당", null), bookmarkRow(Bookmark("학생회관 식당")))
    }
}
