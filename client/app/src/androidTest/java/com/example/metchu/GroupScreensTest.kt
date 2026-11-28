package com.example.metchu

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.metchu.data.model.RoomState
import com.example.metchu.ui.group.GroupQuestionScreen
import com.example.metchu.ui.group.GroupResultScreen
import com.example.metchu.ui.group.LobbyScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GroupScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private companion object {
        init {
            val assets = InstrumentationRegistry.getInstrumentation().context.assets
            Fixtures.read = { path -> assets.open(path).bufferedReader().use { it.readText() } }
        }
    }

    /** A room after finds in [batches], one restaurant per entry, named "식당 0", "식당 1", ... */
    private fun found(vararg batches: Int, votes: List<Int> = batches.map { 0 }): RoomState {
        val done = Fixtures.room("room_done").copy(decided = null)
        val base = done.picks!!
        return done.copy(picks = batches.mapIndexed { i, batch ->
            base[i % base.size].copy(restaurant = "식당 $i", batch = batch, votes = votes[i], voted = false)
        })
    }

    private fun agree(votes: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.group_agree, votes)

    @Test
    fun aLongRestaurantNameIsCutSoTheNextChipShows() {
        val done = Fixtures.room("room_done").copy(decided = null)
        val picks = done.picks!!
        val long = done.copy(picks = listOf(picks[0].copy(restaurant = "샤로수길 아주 긴 이름의 이탈리안 레스토랑 서울대입구역 본점"), picks[1]))
        compose.setContent { GroupResultScreen(long, busy = false, onVote = { _, _ -> }, onDecide = {}, onAnother = {}, onHome = {}) }

        val screen = compose.onRoot().getBoundsInRoot()
        val first = compose.onNodeWithTag("pick_0").assertIsDisplayed().getBoundsInRoot()
        val second = compose.onNodeWithTag("pick_1").assertIsDisplayed().getBoundsInRoot()
        assertTrue("$first", first.width <= 240.5.dp)
        assertTrue("$first $second", first.right < second.left)
        assertTrue("$second $screen", second.left + 60.dp <= screen.right)
    }

    @Test
    fun theNewestFindComesFirstAndEarlierOnesAreAScrollAway() {
        val room = found(0, 0, 1, 1, 2)
        compose.setContent { GroupResultScreen(room, busy = false, onVote = { _, _ -> }, onDecide = {}, onAnother = {}, onHome = {}) }

        compose.onNodeWithTag("restaurant").assertTextEquals("식당 4")
        val newest = compose.onNodeWithTag("pick_4").assertIsDisplayed().getBoundsInRoot()
        assertTrue(newest.right < compose.onNodeWithTag("pick_2").getBoundsInRoot().left)
        compose.onNodeWithTag("pickChips").performScrollToNode(hasTestTag("pick_0"))
        compose.onNodeWithTag("pick_0").assertIsDisplayed().performClick()
        compose.onNodeWithTag("restaurant").assertTextEquals("식당 0")
    }

    @Test
    fun eachChipShowsHowManyAgreeAndNothingAtNone() {
        compose.setContent { GroupResultScreen(found(0, 0, 1, votes = listOf(2, 0, 1)), busy = false, onVote = { _, _ -> }, onDecide = {}, onAnother = {}, onHome = {}) }

        compose.onNodeWithTag("chipVotes_0", useUnmergedTree = true).assertContentDescriptionEquals(agree(2))
        compose.onNodeWithTag("chipVotes_2", useUnmergedTree = true).assertContentDescriptionEquals(agree(1))
        compose.onNodeWithTag("chipVotes_1", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("popular_0").assertIsDisplayed()
    }

    @Test
    fun aFindMovesThePhoneToTheFirstNewRestaurantButVotesDoNot() {
        var room by mutableStateOf(found(0, 0))
        compose.setContent { GroupResultScreen(room, busy = false, onVote = { _, _ -> }, onDecide = {}, onAnother = {}, onHome = {}) }

        compose.onNodeWithTag("pick_1").performClick()
        room = found(0, 0, votes = listOf(1, 0))
        compose.onNodeWithTag("restaurant").assertTextEquals("식당 1")
        room = found(0, 0, 1, 1, votes = listOf(1, 0, 0, 0))
        compose.onNodeWithTag("restaurant").assertTextEquals("식당 2")
        compose.onNodeWithTag("pick_2").assertIsDisplayed()
    }

    @Test
    fun onceDecidedOnlyTheChosenChipIsLeft() {
        compose.setContent { GroupResultScreen(found(0, 0, 1).copy(decided = 1), busy = false, onVote = { _, _ -> }, onDecide = {}, onAnother = {}, onHome = {}) }

        compose.onNodeWithTag("decidedOk").performClick()
        compose.onNodeWithTag("pick_1").assertIsDisplayed()
        compose.onNodeWithTag("pick_0").assertDoesNotExist()
        compose.onNodeWithTag("pick_2").assertDoesNotExist()
        compose.onNodeWithTag("restaurant").assertTextEquals("식당 1")
    }

    @Test
    fun theHostAsksForOtherPlacesNotOtherMenus() {
        var asked = 0
        compose.setContent { GroupResultScreen(found(0, 0).copy(more = true), busy = false, onVote = { _, _ -> }, onDecide = {}, onAnother = { asked++ }, onHome = {}) }

        val label = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.group_more)
        compose.onNodeWithTag("more").assert(hasText(label)).performClick()
        assertEquals(1, asked)
    }

    @Test
    fun theAgreeButtonTakes48dpTapsAndDirectionsStayClearOfIt() {
        val done = Fixtures.room("room_done").copy(decided = null)
        compose.setContent { GroupResultScreen(done, busy = false, onVote = { _, _ -> }, onDecide = {}, onAnother = {}, onHome = {}) }

        val directions = compose.onNodeWithTag("directionsButton").assertIsDisplayed().assertHasClickAction().getBoundsInRoot()
        val agree = compose.onNodeWithTag("agree").assertIsDisplayed().getBoundsInRoot()
        assertTrue(agree.width >= 48.dp && agree.height >= 48.dp)
        assertTrue(directions.right <= agree.left)
    }

    @Test
    fun thePopularTagGrowsWithTheFontSize() {
        val done = Fixtures.room("room_done").copy(decided = null)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.3f)) {
                GroupResultScreen(done, busy = false, onVote = { _, _ -> }, onDecide = {}, onAnother = {}, onHome = {})
            }
        }
        // 18 sp of line height at 1.3x is about 23 dp; a fixed 18 dp would cut it.
        assertTrue(compose.onNodeWithTag("popular_1").assertIsDisplayed().getBoundsInRoot().height > 18.dp)
    }

    @Test
    fun theDecisionOpensWhereToMeetWithEveryonesDishMineFirst() {
        val done = Fixtures.room("room_done")
        compose.setContent { GroupResultScreen(done, busy = false, onVote = { _, _ -> }, onDecide = {}, onAnother = {}, onHome = {}) }

        compose.onNodeWithTag("decidedDialog").assertIsDisplayed()
        compose.onNodeWithTag("decidedRestaurant").assertTextEquals(done.picks!![done.decided!!].restaurant.replace('>', ' '))
        compose.onNodeWithTag("decidedDirections").assertHasClickAction()
        val others = done.members.map { it.id }.filter { it != done.me }
        val mine = compose.onNodeWithTag("decidedDish_${done.me}").assertIsDisplayed().getBoundsInRoot()
        others.forEach { id -> assertTrue(compose.onNodeWithTag("decidedDish_$id").assertIsDisplayed().getBoundsInRoot().top >= mine.bottom) }
    }

    @Test
    fun okClosesWhereToMeetAndTheMeetPillOpensItAgain() {
        val done = Fixtures.room("room_done")
        compose.setContent { GroupResultScreen(done, busy = false, onVote = { _, _ -> }, onDecide = {}, onAnother = {}, onHome = {}) }

        compose.onNodeWithTag("decidedOk").performClick()
        compose.onNodeWithTag("decidedDialog").assertDoesNotExist()
        compose.onNodeWithTag("decided").assertHasClickAction().performClick()
        compose.onNodeWithTag("decidedDialog").assertIsDisplayed()
    }

    @Test
    fun startOverInWhereToMeetLeavesTheRoom() {
        var left = 0
        compose.setContent { GroupResultScreen(Fixtures.room("room_done"), busy = false, onVote = { _, _ -> }, onDecide = {}, onAnother = {}, onHome = { left++ }) }

        compose.onNodeWithTag("decidedHome").performClick()
        assertEquals(1, left)
        compose.onNodeWithTag("decidedDialog").assertDoesNotExist()
    }

    @Test
    fun noDialogBeforeTheHostDecides() {
        compose.setContent { GroupResultScreen(Fixtures.room("room_done").copy(decided = null), busy = false, onVote = { _, _ -> }, onDecide = {}, onAnother = {}, onHome = {}) }
        compose.onNodeWithTag("decidedDialog").assertDoesNotExist()
    }

    @Test
    fun startingTheRoomSpinsInTheOrangeButton() {
        val host = Fixtures.room("room_lobby").copy(me = 0)
        compose.setContent { LobbyScreen(host, busy = true, onStart = {}, onLeave = {}) }
        compose.onNodeWithTag("startRoom").assertIsNotEnabled()
        compose.onNode(hasTestTag("loading") and hasAnyAncestor(hasTestTag("startRoom")), useUnmergedTree = true).assertIsDisplayed()
        val loading = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.loading)
        compose.onNodeWithTag("startRoom").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, loading))
    }

    // --- question ---

    private val asking: RoomState = Fixtures.room("room_asking").let { r ->
        r.copy(myAnswer = null, members = r.members.map { it.copy(answered = it.id != r.me) })
    }
    private var room by mutableStateOf<RoomState>(asking)
    private val answers = mutableListOf<String>()
    private var revealed = false

    private fun showQuestion() = compose.setContent {
        GroupQuestionScreen(room, busy = false, onAnswer = { answers += it }, onLeave = {}, onRevealed = { revealed = true })
    }

    private fun proceed() {
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("continue") and isEnabled()).fetchSemanticsNodes().size == 1 }
        compose.onNodeWithTag("continue").performClick()
        compose.waitForIdle()
    }

    @Test
    fun theMembersStandOverTheBubbleAndTheSecondsLeftUnderChuri() {
        showQuestion()
        val bubble = compose.onNodeWithTag("bubble").getBoundsInRoot()
        asking.members.forEach { assertTrue(compose.onNodeWithTag("member_${it.id}").assertIsDisplayed().getBoundsInRoot().bottom <= bubble.top) }
        // This phone's member first.
        assertTrue(compose.onNodeWithTag("member_${asking.me}").getBoundsInRoot().left < compose.onNodeWithTag("member_1").getBoundsInRoot().left)
        compose.onNodeWithTag("secondsLeft").assertIsDisplayed()
        compose.onNodeWithTag("continue").assertIsNotEnabled()
        compose.onNodeWithTag("back").assertDoesNotExist()
        compose.onNodeWithTag("recommendNow").assertDoesNotExist()
    }

    @Test
    fun continueSendsThePickThenTheScreenWaitsForTheOthers() {
        showQuestion()
        compose.onNodeWithTag("answer_yes").performClick()
        compose.onNodeWithTag("secondsLeft").assertDoesNotExist()
        proceed()
        compose.runOnIdle {
            assertEquals(listOf("yes"), answers)
            room = asking.copy(myAnswer = "yes")
        }
        val waiting = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.group_waiting)
        compose.onNodeWithTag("continue").assert(hasText(waiting)).assertIsNotEnabled()
    }

    @Test
    fun theFoundRestaurantsAreNamedThenWhyThenTheyOpen() {
        showQuestion()
        compose.runOnIdle { room = found(0, 0) }
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasAnyAncestor(hasTestTag("bubble")) and hasText("식당 0", substring = true) and hasText("식당 1", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        proceed()
        val why = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.group_intro_reason_balanced)
        compose.onNode(hasAnyAncestor(hasTestTag("bubble")) and hasText(why), useUnmergedTree = true).assertExists()
        proceed()
        compose.runOnIdle { assertTrue(revealed) }
    }
}
