package com.example.metchu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.width
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.metchu.data.model.RoomState
import com.example.metchu.data.repository.AppContainer
import com.example.metchu.ui.group.DecideScreen
import com.example.metchu.ui.group.DecidedScreen
import com.example.metchu.ui.group.GroupQuestionScreen
import com.example.metchu.ui.group.GroupResultScreen
import com.example.metchu.ui.group.LobbyScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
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

    /** The result screens draw no NAVER map, so nothing waits for one or reaches the network. */
    @Before
    fun noMaps() {
        AppContainer.maps = false
    }

    /** A room after finds in [batches], one restaurant per entry, named "식당 0", "식당 1", ... */
    private fun found(vararg batches: Int, votes: List<Int> = batches.map { 0 }): RoomState {
        val done = Fixtures.room("room_done").copy(decided = null)
        val base = done.picks!!
        return done.copy(picks = batches.mapIndexed { i, batch ->
            base[i % base.size].copy(restaurant = "식당 $i", batch = batch, votes = votes[i], voted = false)
        })
    }

    private fun showResult(room: RoomState, onVote: (Int, Boolean) -> Unit = { _, _ -> }, onDecide: (Int) -> Unit = {}, onAnother: () -> Unit = {}) =
        compose.setContent { GroupResultScreen(room, busy = false, leaving = false, onVote, onDecide, onAnother, onHome = {}) }

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun title() = compose.onNodeWithTag("title", useUnmergedTree = true)

    @Test
    fun theNewestFindIsShownAndOpenFirst() {
        showResult(found(0, 0, 1, 1, 2))

        title().assertTextEquals("식당 4")
        compose.onNode(hasTestTag("dishes") and hasAnyAncestor(hasTestTag("pick_4"))).assertIsDisplayed()
        compose.onNode(hasTestTag("dishes") and hasAnyAncestor(hasTestTag("pick_2"))).assertDoesNotExist()
        assertTrue(compose.onNodeWithTag("pick_4").getBoundsInRoot().bottom <= compose.onNodeWithTag("pick_2").getBoundsInRoot().top)
    }

    @Test
    fun aTapOpensARestaurantShowsItAndClosesTheOther() {
        showResult(found(0, 0))

        compose.onNode(hasTestTag("placeName") and hasAnyAncestor(hasTestTag("pick_1")), useUnmergedTree = true).performClick()
        title().assertTextEquals("식당 1")
        compose.onNode(hasTestTag("dishes") and hasAnyAncestor(hasTestTag("pick_1"))).assertIsDisplayed()
        compose.onNode(hasTestTag("dishes") and hasAnyAncestor(hasTestTag("pick_0"))).assertDoesNotExist()
        // A second tap folds it and leaves it shown.
        compose.onNode(hasTestTag("placeName") and hasAnyAncestor(hasTestTag("pick_1")), useUnmergedTree = true).performClick()
        compose.onNode(hasTestTag("dishes") and hasAnyAncestor(hasTestTag("pick_1"))).assertDoesNotExist()
        title().assertTextEquals("식당 1")
    }

    @Test
    fun theShownRestaurantHasTheYellowPinAndItsAddressWhenKnown() {
        val room = found(0, 0)
        showResult(room.copy(picks = room.picks!!.mapIndexed { i, pick -> pick.copy(address = "서울 관악구 낙성대역길 8".takeIf { i == 1 }) }))

        fun pin(on: Boolean, index: Int) =
            compose.onNode(hasTestTag(if (on) "pinOn" else "pinOff") and hasAnyAncestor(hasTestTag("pick_$index")), useUnmergedTree = true)
        pin(true, 0).assertExists()
        pin(false, 1).assertExists()
        compose.onNode(hasText("서울 관악구 낙성대역길 8") and hasAnyAncestor(hasTestTag("pick_1")), useUnmergedTree = true).assertIsDisplayed()
        compose.onAllNodesWithText("서울", substring = true, useUnmergedTree = true).assertCountEquals(1)
        compose.onNode(hasTestTag("placeName") and hasAnyAncestor(hasTestTag("pick_1")), useUnmergedTree = true).performClick()
        pin(false, 0).assertExists()
        pin(true, 1).assertExists()
    }

    @Test
    fun theBarListsTheRestaurantsToShow() {
        showResult(found(0, 0, 1))

        compose.onNodeWithTag("pickToggle").performClick()
        compose.onAllNodesWithTag("pickRow")[2].performClick()
        title().assertTextEquals("식당 1")
    }

    @Test
    fun theFirstLineStaysPutAsTheSheetFolds() {
        showResult(found(0, 0))

        fun below(node: SemanticsNodeInteraction) = (node.getBoundsInRoot().top - compose.onNodeWithTag("sheet").getBoundsInRoot().top).value
        assertEquals(18f, below(compose.onAllNodes(hasTestTag("placeName"), useUnmergedTree = true)[0]), 0.5f)
        compose.onNodeWithTag("grabber").performTouchInput { swipeDown(startY = centerY, endY = centerY + 300f, durationMillis = 400) }
        compose.waitForIdle()
        assertEquals(18f, below(compose.onNodeWithTag("peek", useUnmergedTree = true)), 0.5f)
    }

    @Test
    fun backFoldsTheBarsListAwayAndStaysInTheRoom() {
        showResult(found(0, 0, 1))

        compose.onNodeWithTag("pickToggle").performClick()
        compose.onNodeWithTag("picks").assertIsDisplayed()
        Espresso.pressBack()
        compose.onNodeWithTag("picks").assertDoesNotExist()
        title().assertTextEquals("식당 2")
    }

    @Test
    fun theVoteReadsAgreeAndTurnsBoldOnceMine() {
        val votes = mutableListOf<Pair<Int, Boolean>>()
        val room = found(0, 0, votes = listOf(2, 0)).let { r -> r.copy(picks = r.picks!!.mapIndexed { i, p -> p.copy(voted = i == 0) }) }
        showResult(room, onVote = { pick, agree -> votes += pick to agree })

        compose.onNodeWithTag("votes_0", useUnmergedTree = true).assertTextEquals(context.getString(R.string.group_agree, 2))
        compose.onNodeWithTag("votes_1", useUnmergedTree = true).assertTextEquals(context.getString(R.string.group_agree, 0))
        compose.onNodeWithTag("votes_0", useUnmergedTree = true).assert(bold(true))
        compose.onNodeWithTag("votes_1", useUnmergedTree = true).assert(bold(false))
        val agree = context.getString(R.string.group_agree_action)
        compose.onAllNodes(hasContentDescription(agree))[0].performClick()
        compose.onAllNodes(hasContentDescription(agree))[1].performClick()
        assertEquals(listOf(0 to false, 1 to true), votes)
    }

    private fun bold(on: Boolean) = SemanticsMatcher("bold $on") { node ->
        val layout = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layout)
        (layout.single().layoutInput.style.fontWeight == FontWeight.Bold) == on
    }

    @Test
    fun anOpenRestaurantListsEveryonesDishMineFirst() {
        val done = Fixtures.room("room_done").copy(decided = null)
        showResult(done)

        val others = done.members.map { it.id }.filter { it != done.me }
        val mine = compose.onNodeWithTag("dish_${done.me}").assertIsDisplayed().getBoundsInRoot()
        others.forEach { id -> assertTrue(compose.onNodeWithTag("dish_$id").assertIsDisplayed().getBoundsInRoot().top >= mine.bottom) }
        compose.onNodeWithTag("directionsButton").assertHasClickAction()
        compose.onNodeWithTag("menuButton").performClick()
        compose.onNodeWithTag("menu").assertIsDisplayed()
        compose.onNodeWithText(done.picks!![0].others.first().displayName).assertExists()
    }

    @Test
    fun theHostsPlusDecidesHereOrFindsMorePlaces() {
        val decided = mutableListOf<Int>()
        var asked = 0
        showResult(found(0, 0).copy(more = true), onDecide = { decided += it }, onAnother = { asked++ })

        compose.onNodeWithTag("more").performClick()
        compose.onNodeWithTag("findMore").assert(hasText(context.getString(R.string.group_more))).performClick()
        compose.onNodeWithTag("more").performClick()
        compose.onNodeWithTag("decide").assert(hasText(context.getString(R.string.group_decide))).performClick()
        assertEquals(1, asked)
        assertEquals(listOf(0), decided)
    }

    @Test
    fun theHostCannotFindMoreOnceThereIsNone() {
        showResult(found(0, 0))
        compose.onNodeWithTag("more").performClick()
        compose.onNodeWithTag("decide").assertIsDisplayed()
        compose.onNodeWithTag("findMore").assertDoesNotExist()
    }

    @Test
    fun membersHaveNoPlus() {
        showResult(found(0, 0).copy(me = 1, host = 0))
        compose.onNodeWithTag("more").assertDoesNotExist()
        compose.onNodeWithTag("votes_0", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun aFindMovesThePhoneToTheFirstNewRestaurantButVotesDoNot() {
        var room by mutableStateOf(found(0, 0))
        compose.setContent { GroupResultScreen(room, busy = false, leaving = false, { _, _ -> }, {}, {}, onHome = {}) }

        compose.onNode(hasTestTag("placeName") and hasAnyAncestor(hasTestTag("pick_1")), useUnmergedTree = true).performClick()
        room = found(0, 0, votes = listOf(1, 0))
        title().assertTextEquals("식당 1")
        room = found(0, 0, 1, 1, votes = listOf(1, 0, 0, 0))
        title().assertTextEquals("식당 2")
    }

    @Test
    fun onceDecidedOnlyThatRestaurantIsLeftOpenWithNothingToVoteOn() {
        compose.setContent { GroupResultScreen(found(0, 0, 1).copy(decided = 1), busy = false, leaving = false, { _, _ -> }, {}, {}, onHome = {}) }

        title().assertTextEquals("식당 1")
        compose.onNodeWithTag("pick_1").assertIsDisplayed()
        compose.onNodeWithTag("pick_0").assertDoesNotExist()
        compose.onNodeWithTag("pick_2").assertDoesNotExist()
        compose.onNodeWithTag("dishes").assertIsDisplayed()
        compose.onNodeWithTag("votes_1", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("more").assertDoesNotExist()
        compose.onNodeWithTag("pickToggle").assert(!hasClickAction())
    }

    @Test
    fun theDecisionIsAskedAndAnnouncedWithTheRightParticle() {
        var screen by mutableStateOf("ask")
        compose.setContent {
            if (screen == "ask") DecideScreen("학생회관 식당", busy = false, onBack = {}, onDecide = {})
            else DecidedScreen("버거운버거", onContinue = {})
        }
        val ask = context.getString(R.string.group_decide_ask_euro, "학생회관 식당")
        compose.onNode(hasAnyAncestor(hasTestTag("bubble")) and hasText(ask), useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("decideBack").assertIsDisplayed()
        screen = "decided"
        val decided = context.getString(R.string.group_decided_ro, "버거운버거")
        compose.onNode(hasAnyAncestor(hasTestTag("bubble")) and hasText(decided), useUnmergedTree = true).assertExists()
    }

    // --- lobby ---

    @Test
    fun startingTheRoomDisablesItsButtonWithoutASpinner() {
        val host = Fixtures.room("room_lobby").copy(me = 0)
        compose.setContent { LobbyScreen(host, busy = true, onStart = {}, onLeave = {}, onAddBot = {}) }
        compose.onNodeWithTag("startRoom").assertIsNotEnabled()
        compose.onNodeWithTag("loading", useUnmergedTree = true).assertDoesNotExist()
        val loading = context.getString(R.string.loading)
        compose.onNodeWithTag("startRoom").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, loading))
    }

    @Test
    fun whoJoinsComesIntoTheListAndWhoLeavesGoes() {
        val lobby = Fixtures.room("room_lobby")
        val first = lobby.members.first()
        var room by mutableStateOf(lobby.copy(me = first.id, host = first.id, members = listOf(first)))
        compose.setContent { LobbyScreen(room, busy = false, onStart = {}, onLeave = {}, onAddBot = {}) }
        val friend = first.copy(id = 99, name = "친구")
        room = room.copy(members = room.members + friend)
        compose.onNodeWithTag("member_99").assertIsDisplayed()
        compose.onNodeWithTag("memberCount").assertTextEquals(context.getString(R.string.group_count, 2))
        room = room.copy(members = room.members.map { if (it.id == 99) it.copy(left = true) else it })
        compose.onNodeWithTag("member_99").assertDoesNotExist()
        compose.onNodeWithTag("memberCount").assertTextEquals(context.getString(R.string.group_count, 1))
    }

    @Test
    fun theHostAloneCannotStartAndTheShareButtonSitsLeftOfStart() {
        val lobby = Fixtures.room("room_lobby")
        val alone = lobby.copy(me = 0, host = 0, members = lobby.members.take(1))
        compose.setContent { LobbyScreen(alone, busy = false, onStart = {}, onLeave = {}, onAddBot = {}) }
        compose.onNodeWithTag("startRoom").assertIsNotEnabled().assert(hasText(context.getString(R.string.group_start, 1)))
        val share = compose.onNodeWithTag("share").assertHasClickAction().getBoundsInRoot()
        val start = compose.onNodeWithTag("startRoom").getBoundsInRoot()
        assertEquals(40f, share.width.value, 0.5f)
        assertEquals(8f, (start.left - share.right).value, 0.5f)
    }

    @Test
    fun onlyTheHostOfARoomWithSpaceAddsATestBot() {
        val lobby = Fixtures.room("room_lobby")
        var room by mutableStateOf(lobby.copy(me = 0, host = 0))
        var added = 0
        compose.setContent { LobbyScreen(room, busy = false, onStart = {}, onLeave = {}, onAddBot = { added++ }) }
        compose.onNodeWithTag("addBot").performClick()
        assertEquals(1, added)
        room = lobby.copy(me = 1, host = 0)
        compose.onNodeWithTag("addBot").assertDoesNotExist()
    }

    @Test
    fun aMemberWaitsInTheButtonsPlace() {
        val lobby = Fixtures.room("room_lobby")
        compose.setContent { LobbyScreen(lobby.copy(me = 1, host = 0), busy = false, onStart = {}, onLeave = {}, onAddBot = {}) }
        compose.onNodeWithTag("startRoom").assertDoesNotExist()
        compose.onNodeWithTag("hostStarts").assertIsNotEnabled().assert(hasText(context.getString(R.string.group_host_will_start)))
        compose.onNodeWithTag("share").assertIsDisplayed()
    }

    @Test
    fun aFullRoomCountsWithoutTheWaitingRowAndStillShares() {
        val lobby = Fixtures.room("room_lobby")
        val member = lobby.members.first()
        val full = lobby.copy(me = 0, host = 0, members = (0 until 8).map { member.copy(id = it, name = "사람 $it") })
        compose.setContent { LobbyScreen(full, busy = false, onStart = {}, onLeave = {}, onAddBot = {}) }
        compose.onNodeWithTag("memberCount").assertTextEquals(context.getString(R.string.group_count_full, 8))
        compose.onNode(hasAnyAncestor(hasTestTag("bubble")) and hasText(context.getString(R.string.group_lobby_title_host)), useUnmergedTree = true).assertExists()
        compose.onNodeWithText(context.getString(R.string.group_waiting_friends)).assertDoesNotExist()
        compose.onNodeWithTag("addBot").assertDoesNotExist()
        compose.onNodeWithTag("share").assertIsDisplayed()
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
    fun theProgressBarSitsOnTheLineOfTheHomeIcon() {
        showQuestion()
        val bar = compose.onNodeWithTag("progress").getBoundsInRoot()
        val leave = compose.onNodeWithTag("leave").getBoundsInRoot()
        assertEquals((leave.top + leave.bottom).value / 2, (bar.top + bar.bottom).value / 2, 0.5f)
        assertTrue(bar.right <= leave.left)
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
