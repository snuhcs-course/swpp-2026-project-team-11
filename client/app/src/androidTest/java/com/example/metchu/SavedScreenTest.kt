package com.example.metchu

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.metchu.data.network.Bookmark
import com.example.metchu.ui.account.SavedList
import com.example.metchu.ui.account.SavedScreen
import com.example.metchu.ui.account.bookmarkRow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SavedScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aListOnItsWayShowsGreyRowsOnlyAfterAMomentAndNoSpinner() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            SavedScreen<Bookmark>(SavedList.BOOKMARKS, null, ::bookmarkRow, failed = false, onRetry = {}, onOpen = null, onBack = {})
        }
        compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithTag("loadingRows").assertDoesNotExist()
        compose.mainClock.advanceTimeBy(400)
        compose.onNodeWithTag("loadingRows").assertExists()
        compose.onNodeWithTag("loading", useUnmergedTree = true).assertDoesNotExist()
    }
}
