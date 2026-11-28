package com.example.metchu

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.metchu.data.model.Allergen
import com.example.metchu.data.model.Reason
import com.example.metchu.data.model.SessionState
import com.example.metchu.data.network.Bookmark
import com.example.metchu.data.network.BookmarksReply
import com.example.metchu.data.repository.AllergyStore
import com.example.metchu.data.repository.AppContainer
import com.example.metchu.data.repository.Area
import com.example.metchu.data.repository.AuthRepository
import com.example.metchu.data.repository.RecommendRepository
import com.example.metchu.data.model.Engine
import com.example.metchu.data.repository.SettingsStore
import com.example.metchu.data.repository.Setup
import com.example.metchu.ui.main.MainActivity
import com.example.metchu.ui.start.Meal
import kotlinx.coroutines.CompletableDeferred
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performTouchInput
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

/**
 * The real screens against a fake server: what each tap sends, which screen each
 * step draws, and what the user sees when a request fails.
 */
@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val api = FakeApi()
    private val authApi = FakeAuthApi()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private val question = Fixtures.state("question")
    private val guess = Fixtures.state("guess_food")
    private val groupGuess = Fixtures.state("guess_group")
    private val unavailable = Fixtures.state("unavailable_empty")

    /** Past the first launch, with no allergies and the decision tree, unless a test says otherwise. */
    @Before
    fun setUp() {
        AppContainer.repository = RecommendRepository(api)
        AppContainer.authRepository = AuthRepository(MemoryAccountStore(), authApi)
        clearPrefs()
        SettingsStore(context).setup = Setup.DONE
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun tearDown() = scenario.close()

    private fun clearPrefs() {
        for (file in listOf("profile", "settings", "account")) {
            context.getSharedPreferences(file, Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    private fun relaunch() {
        scenario.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun text(@StringRes id: Int) = context.getString(id)

    private fun tap(tag: String) = compose.onNodeWithTag(tag).performClick()

    /** A picked answer is held a moment before it is sent; that wait is not one Compose tracks. */
    private fun answer(id: String) {
        val sent = api.calls.size
        tap("answer_$id")
        compose.waitUntil(3_000) { api.calls.size > sent }
        compose.waitForIdle()
    }

    private fun tapText(@StringRes id: Int) = compose.onNodeWithText(text(id)).performClick()

    /** Opens the filter from home, unless it is up already. */
    private fun filter() {
        if (compose.onAllNodesWithTag("start").fetchSemanticsNodes().isEmpty()) tap("findMenu")
    }

    private fun pickMeal(@StringRes meal: Int) {
        filter()
        compose.onNodeWithText(text(meal)).performClick()
    }

    private fun start() {
        filter()
        tap("start")
    }

    /** Starts a session whose first reply is [state], then forgets the create call. */
    private fun startWith(state: SessionState) {
        api.reply(state)
        start()
        compose.waitForIdle()
        api.calls.clear()
    }

    private companion object {
        init {
            val assets = InstrumentationRegistry.getInstrumentation().context.assets
            Fixtures.read = { path -> assets.open(path).bufferedReader().use { it.readText() } }
        }
    }

    // --- home and filter ---

    @Test
    fun everyAreaAndEveryPriceRangeIsTheDefault() {
        filter()
        Area.entries.forEach { compose.onNodeWithTag("area_${it.id}").assertIsSelected() }
        (1..3).forEach { compose.onNodeWithTag("price_$it").assertIsSelected() }
        api.reply(question)
        tap("start")
        assertEquals(listOf("campus", "snu_station", "nakseongdae"), api.lastCreateRequest?.areas)
        assertEquals(listOf(1, 2, 3), api.lastCreateRequest?.priceLevels)
    }

    @Test
    fun thePickedAreasAreSentAndKeptForTheNextLaunch() {
        filter()
        // Each tap turns one off.
        tap("area_campus")
        tap("area_nakseongdae")
        compose.onNodeWithTag("area_snu_station").assertIsSelected()
        compose.onNodeWithTag("area_campus").assertIsNotSelected()
        api.reply(question)
        tap("start")
        assertEquals(listOf("snu_station"), api.lastCreateRequest?.areas)
        assertEquals(setOf(Area.SNU_STATION), SettingsStore(context).areas)
    }

    @Test
    fun withNoAreaPickedStartAsksForOne() {
        filter()
        Area.entries.forEach { tap("area_${it.id}") }
        compose.onNodeWithTag("start").assert(hasText(text(R.string.start_pick_area))).assertIsNotEnabled()
        tap("start")
        assertTrue(api.calls.none { it.startsWith("create") })
    }

    @Test
    fun thePriceRangesArePickedAsWonSigns() {
        filter()
        tap("price_1")
        tap("price_3")
        api.reply(question)
        tap("start")
        assertEquals(listOf(2), api.lastCreateRequest?.priceLevels)
        tap("back")
        tap("price_2")
        compose.onNodeWithTag("start").assert(hasText(text(R.string.start_pick_price))).assertIsNotEnabled()
    }

    @Test
    fun startSendsTheMealPickedInTheFilter() {
        for ((meal, code) in listOf(R.string.meal_breakfast to "BR", R.string.meal_lunch to "LU", R.string.meal_dinner to "DN")) {
            pickMeal(meal)
            api.reply(question)
            tap("start")
            assertEquals("create $code rl @campus,snu_station,nakseongdae en", api.calls.last())
            tap("back")
        }
    }

    @Test
    fun theMealPickedStaysAfterASession() {
        val other = Meal.entries.first { it != Meal.now() }
        pickMeal(other.label)
        api.reply(question)
        tap("start")
        tap("back")
        api.reply(question)
        tap("start")
        assertEquals("create ${other.code} rl @campus,snu_station,nakseongdae en", api.calls.last())
    }

    @Test
    fun backFromTheFilterGoesHome() {
        filter()
        tap("back")
        compose.onNodeWithTag("findMenu").assertIsDisplayed()
        compose.onNodeWithTag("start").assertDoesNotExist()
    }

    /** Taps the step's continue button once Churi has finished talking and it can be used. */
    private fun next() {
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("setupNext") and isEnabled()).fetchSemanticsNodes().size == 1 }
        tap("setupNext")
    }

    /** Past the greeting to the language; the locale switch arrives a moment later, which Compose does not wait for. */
    private fun pickEnglishFirst() {
        clearPrefs()
        relaunch()
        next()
        tap("language_en")
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Continue").fetchSemanticsNodes().isNotEmpty() }
        next()
    }

    private fun type(tag: String, text: String) = compose.onNodeWithTag(tag).performTextInput(text)

    /** Logs in from the settings' first page and comes back to it. */
    private fun logIn() {
        tap("account")
        type("accountUsername", "metchu_user")
        type("accountPassword", "bap-meokja-2026")
        authApi.reply(Fixtures.signedIn())
        tap("accountSubmit")
        compose.onNodeWithText("metchu_user").assertIsDisplayed()
    }

    @Test
    fun theFirstLaunchGreetsThenAsksTheLanguageAndTheAllergiesThenGoesHome() {
        pickEnglishFirst()
        tap("allergen_${Allergen.EGG.id}")
        tap("allergen_${Allergen.PINE_NUT.id}")
        next()
        next()
        compose.onNodeWithTag("findMenu").assertIsDisplayed()
        assertEquals(Setup.DONE, SettingsStore(context).setup)

        pickMeal(R.string.meal_lunch)
        api.reply(question)
        tap("start")
        assertEquals("create LU rl @campus,snu_station,nakseongdae egg,pine_nut en", api.calls.last())

        // Done, so the next launch goes straight home.
        relaunch()
        compose.onNodeWithTag("findMenu").assertIsDisplayed()
        assertEquals(emptyList<String>(), authApi.calls)
    }

    @Test
    fun backOnTheFirstLaunchKeepsTheLanguagePicked() {
        pickEnglishFirst()
        tap("back")
        compose.onNodeWithTag("language_en").assertIsSelected()
        // The kit marks only the picked one; the others carry no selection state.
        compose.onNodeWithTag("language_ko").assert(!isSelected())
    }

    @Test
    fun aGuestOpeningTheBookmarksLogsInFirstAndThenSeesThem() {
        tap("settings")
        tap("settingsBookmarks")
        type("accountUsername", "metchu_user")
        type("accountPassword", "bap-meokja-2026")
        authApi.reply(Fixtures.signedIn())
        authApi.reply(BookmarksReply(listOf(Bookmark("홍콩반점 낙성대점", "서울 관악구 낙성대역길 8", id = 1))))
        tap("accountSubmit")
        compose.onNodeWithText("홍콩반점 낙성대점").assertIsDisplayed()
        compose.onNodeWithText("서울 관악구 낙성대역길 8").assertIsDisplayed()
        assertEquals(listOf("login metchu_user", "bookmarks Token ${Fixtures.signedIn().token}"), authApi.calls)
    }

    @Test
    fun aGuestLogsInFromTheSettingsAndOutAgain() {
        tap("settings")
        compose.onNodeWithText(text(R.string.account_guest)).assertIsDisplayed()
        tap("account")
        type("accountUsername", "metchu_user")
        type("accountPassword", "wrong-pass-2026")
        authApi.fail(Fixtures.httpError(401, Fixtures.json("error_invalid_credentials")))
        tap("accountSubmit")
        compose.onNodeWithTag("accountError").assertTextEquals(text(R.string.account_error_credentials))

        compose.onNodeWithTag("accountPassword").performTextClearance()
        type("accountPassword", "bap-meokja-2026")
        authApi.reply(Fixtures.signedIn())
        tap("accountSubmit")
        // Signed in: back on the settings, which name the account.
        compose.onNodeWithText("metchu_user").assertIsDisplayed()

        tap("account")
        authApi.reply(retrofit2.Response.success(Unit))
        tap("accountLogOut")
        compose.onNodeWithText(text(R.string.account_guest)).assertIsDisplayed()
        assertEquals(listOf("login metchu_user", "login metchu_user", "logout Token ${Fixtures.signedIn().token}"), authApi.calls)
    }

    @Test
    fun theDeveloperMenuClearsTheHistoryOnceSignedIn() {
        tap("settings")
        tap("settingsDeveloper")
        compose.onNodeWithTag("clearHistory").assertIsNotEnabled()
        tap("back")
        logIn()
        tap("settingsDeveloper")
        authApi.reply(retrofit2.Response.success(Unit))
        tap("clearHistory")
        compose.onNodeWithText(text(R.string.dev_cleared)).assertIsDisplayed()
        assertEquals("clear history Token ${Fixtures.signedIn().token}", authApi.calls.last())
    }

    @Test
    fun resettingTheAppStartsTheFirstLaunchAgainStillSignedIn() {
        SettingsStore(context).engine = Engine.DECISION_TREE
        AllergyStore(context).allergies = listOf(Allergen.MILK)
        relaunch()
        tap("settings")
        logIn()
        tap("settingsDeveloper")
        tap("resetApp")
        compose.onNodeWithText(text(R.string.intro_start)).assertIsDisplayed()
        assertEquals(Setup.GREETING, SettingsStore(context).setup)
        assertEquals(Engine.RL, SettingsStore(context).engine)
        assertEquals(emptyList<Allergen>(), AllergyStore(context).allergies)
        assertEquals(listOf("login metchu_user"), authApi.calls)
    }

    @Test
    fun pickingAnAllergyMovesNoChip() {
        tap("settings")
        tap("settingsAllergies")
        val chips = Allergen.entries.map { "allergen_${it.id}" }
        fun bounds() = chips.map { compose.onNodeWithTag(it).getBoundsInRoot() }
        val before = bounds()
        tap("allergen_${Allergen.EGG.id}")
        tap("allergen_${Allergen.SOYBEAN.id}")
        assertEquals(before, bounds())
    }

    @Test
    fun startSendsTheAreasWithTheAllergies() {
        AllergyStore(context).allergies = listOf(Allergen.MILK)
        relaunch()
        pickMeal(R.string.meal_lunch)
        api.reply(question)
        tap("start")
        assertEquals("create LU rl @campus,snu_station,nakseongdae milk en", api.calls.last())
    }

    @Test
    fun theLlmEngineCannotBeChosen() {
        tap("settings")
        tap("settingsDeveloper")
        compose.onNodeWithTag("engine_llm").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("engine_rl").assertIsSelected()
    }

    /** The language is the app's, not the test's: it is switched back the same way before the test ends. */
    @Test
    fun theLanguagePickedInTheSettingsRunsTheSession() {
        pickLanguage("ko", "언어")
        api.reply(question)
        start()
        assertEquals("ko", api.calls.last().substringAfterLast(" "))
        tap("back")
        tap("back")
        pickLanguage("en", "Language")
    }

    /**
     * Picks [language] in the settings, whose title then reads [titleAfter], and comes back home. The locale changes a moment later,
     * which Compose does not wait for. The activity redraws in the new language instead of being
     * recreated, which flashes black.
     */
    private fun pickLanguage(language: String, titleAfter: String) {
        var before: MainActivity? = null
        scenario.onActivity { before = it }
        tap("settings")
        tap("settingsLanguage")
        tap("language_$language")
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText(titleAfter)).fetchSemanticsNodes().isNotEmpty()
        }
        scenario.onActivity { assertSame(before, it) }
        tap("back")
        tap("back")
    }

    @Test
    fun aSavedLlmChoiceRunsRlAfterRelaunch() {
        SettingsStore(context).engine = Engine.LLM
        relaunch()
        tap("settings")
        tap("settingsDeveloper")
        compose.onNodeWithTag("engine_rl").performScrollTo().assertIsSelected()
        compose.onNodeWithTag("engine_llm").assert(!isSelected())
        tap("back")
        tap("back")
        pickMeal(R.string.meal_lunch)
        api.reply(Fixtures.state("question_rl"))
        tap("start")
        assertEquals("create LU rl @campus,snu_station,nakseongdae en", api.calls.last())
    }

    @Test
    fun theDecisionTreeChosenInTheSettingsSurvivesRelaunch() {
        tap("settings")
        tap("settingsDeveloper")
        compose.onNodeWithTag("engine_decision_tree").performScrollTo().performClick()
        tap("back")
        tap("back")
        relaunch()
        pickMeal(R.string.meal_lunch)
        api.reply(question)
        tap("start")
        assertEquals("create LU decision_tree @campus,snu_station,nakseongdae en", api.calls.last())
    }

    @Test
    fun aSlowStartSearchesUntilTheQuestionComes() {
        val gate = api.hold()
        start()
        compose.waitUntil(3_000) { compose.onAllNodesWithTag("loading").fetchSemanticsNodes().isNotEmpty() }
        gate.complete(question)
        compose.onNodeWithTag("question").assertIsDisplayed()
        compose.onNodeWithTag("loading").assertDoesNotExist()
    }

    @Test
    fun aQuickFirstQuestionLetsTheSearchShowFirst() {
        api.reply(question)
        filter()
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        tap("start")
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithTag("loading").assertExists()
        compose.onNodeWithTag("question").assertDoesNotExist()
        compose.mainClock.autoAdvance = true
        compose.onNodeWithTag("question").assertIsDisplayed()
    }

    @Test
    fun anUnavailableEngineSaysSoOnTheFilter() {
        api.fail(Fixtures.httpError(503, Fixtures.json("error_engine_unavailable")))
        start()
        compose.onNodeWithText(text(R.string.error_engine_unavailable)).assertIsDisplayed()
        compose.onNodeWithTag("start").assertIsDisplayed()
        compose.onNodeWithText(text(R.string.retry)).assertDoesNotExist()
    }

    // --- question ---

    @Test
    fun eachCircleSendsItsOwnAnswerId() {
        for (id in listOf("no", "probably_no", "any", "probably_yes", "yes", "unknown")) {
            startWith(question)
            api.reply(question)
            answer(id)
            assertEquals(listOf("answer ${question.sessionId} ${question.step.questionId} $id"), api.calls.toList())
            tap("back")
        }
    }

    @Test
    fun aSlowAnswerShowsASpinnerUnderTheBar() {
        startWith(question)
        val gate = api.hold()
        answer("yes")
        compose.waitUntil(3_000) { compose.onAllNodesWithTag("loading").fetchSemanticsNodes().isNotEmpty() }
        gate.complete(guess)
        compose.onNodeWithTag("dish").assertIsDisplayed()
    }

    @Test
    fun theQuestionTextComesFromTheServer() {
        startWith(question)
        compose.onNodeWithTag("question").assertIsDisplayed()
        compose.onNodeWithText(question.step.text).assertIsDisplayed()
        // First question: there is nothing to recommend from yet, and Back leaves the session instead of undoing.
        compose.onNodeWithTag("recommendNow").assertDoesNotExist()
        tap("back")
        compose.onNodeWithTag("start").assertIsDisplayed()
        assertEquals(emptyList<String>(), api.calls.toList())
    }

    @Test
    fun startOverLeavesAQuestion() {
        startWith(question.copy(canUndo = true, step = question.step.copy(questionCount = 1)))
        tap("home")
        compose.onNodeWithTag("findMenu").assertIsDisplayed()
        assertEquals(emptyList<String>(), api.calls.toList())
    }

    @Test
    fun theNextQuestionTakesAnAnswerWhenTheReplyComesWithinAFrame() {
        startWith(question)
        val next = question.copy(
            canUndo = true,
            step = question.step.copy(questionId = "q:next", questionCount = 1, text = "Do you feel like noodles?")
        )
        // The fake server replies at once, so loading never shows as true to the screen.
        api.reply(next)
        answer("yes")
        api.reply(next.copy(step = next.step.copy(questionId = "q:third", questionCount = 2)))
        answer("yes")
        assertEquals("answer ${question.sessionId} q:next yes", api.calls.last())
    }

    @Test
    fun theSliderHandleGlidesHomeOnTheNextQuestion() {
        startWith(question)
        val next = question.copy(
            canUndo = true,
            step = question.step.copy(questionId = "q:next", questionCount = 1, text = "Do you feel like noodles?")
        )
        api.reply(next)
        val sent = api.calls.size
        tap("answer_yes")
        compose.waitUntil(3_000) { api.calls.size > sent }
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Do you feel like noodles?").assertExists()
        compose.onNodeWithTag("handle").assertExists()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithTag("handle").assertDoesNotExist()
        compose.mainClock.autoAdvance = true
    }

    @Test
    fun anUndoDuringTheReturnKeepsTheHandleUntilItsOwnReturnEnds() {
        startWith(question)
        val next = question.copy(
            canUndo = true,
            step = question.step.copy(questionId = "q:next", questionCount = 1, text = "Do you feel like noodles?")
        )
        api.reply(next)
        val sent = api.calls.size
        tap("answer_yes")
        compose.waitUntil(3_000) { api.calls.size > sent }
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(200)
        api.reply(question)
        tap("back")
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText(question.step.text).assertExists()
        // The first return would have ended here; the second one is still running.
        compose.mainClock.advanceTimeBy(300)
        compose.onNodeWithTag("handle").assertExists()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithTag("handle").assertDoesNotExist()
        compose.mainClock.autoAdvance = true
    }

    @Test
    fun anAnsweredQuestionStaysAboveAndCanBeRevisited() {
        startWith(question)
        val next = question.copy(
            canUndo = true,
            step = question.step.copy(questionId = "q:next", questionCount = 1, text = "Do you feel like noodles?")
        )
        api.reply(next)
        answer("yes")
        compose.onNodeWithText("Do you feel like noodles?").assertIsDisplayed()
        compose.onNodeWithText(question.step.text).assertIsDisplayed()

        api.reply(question)
        val sent = api.calls.size
        compose.onNodeWithText(question.step.text).performClick()
        // The row shows itself held for a moment before it goes back.
        compose.waitUntil(3_000) { api.calls.size > sent }
        assertEquals("undo ${question.sessionId}", api.calls.last())
    }

    @Test
    fun theDishsStepNeverShowsAsAQuestionWhileTheScreenFades() {
        startWith(question)
        api.reply(guess)
        val sent = api.calls.size
        tap("answer_yes")
        compose.waitUntil(3_000) { api.calls.size > sent }
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeByFrame()
        compose.onAllNodes(hasText(guess.step.text)).assertCountEquals(0)
        compose.onNodeWithTag("question").assertTextEquals(question.step.text)
        compose.mainClock.autoAdvance = true
        compose.onNodeWithTag("dish").assertIsDisplayed()
    }

    @Test
    fun backAndRecommendNowSendTheirRequests() {
        startWith(question.copy(canUndo = true, step = question.step.copy(questionCount = 1)))
        api.reply(question)
        tap("back")
        assertEquals("undo ${question.sessionId}", api.calls.last())
        tap("back")

        startWith(question.copy(canUndo = true, step = question.step.copy(questionCount = 1)))
        api.reply(guess)
        tap("recommendNow")
        assertEquals("recommend-now ${question.sessionId}", api.calls.last())
        compose.onNodeWithTag("dish").assertIsDisplayed()
    }

    // --- result ---

    @Test
    fun aGuessShowsTheDishAndItsCafeteria() {
        startWith(guess)
        val food = guess.step.food!!
        compose.onNodeWithText(food.displayName).assertIsDisplayed()
        compose.onNodeWithText(food.offers.single().restaurant).assertIsDisplayed()
    }

    @Test
    fun aGuessShowsItsReasonWhenTheServerSendsOne() {
        api.reason = Reason(guess.step.food!!.foodId, "Spicy, as you wanted.")
        startWith(guess)
        compose.onNodeWithText("Spicy, as you wanted.").assertIsDisplayed()
    }

    @Test
    fun aReasonBeingWrittenHoldsItsPlace() {
        val held = CompletableDeferred<Reason>()
        api.heldReason = held
        startWith(guess)
        compose.onNodeWithTag("reasonWriting").assertIsDisplayed()
        held.complete(Reason(guess.step.food!!.foodId, "Spicy, as you wanted."))
        compose.onNodeWithText("Spicy, as you wanted.").assertIsDisplayed()
        compose.onNodeWithTag("reasonWriting").assertDoesNotExist()
    }

    @Test
    fun aFailedReasonLeavesNoPlaceholder() {
        startWith(guess)
        compose.onNodeWithTag("dish").assertIsDisplayed()
        compose.onNodeWithTag("reasonWriting").assertDoesNotExist()
    }

    @Test
    fun aCafeteriaOnTheMapOffersWalkingDirections() {
        startWith(guess)
        compose.onNodeWithTag("directionsButton").assertIsDisplayed()
        compose.onNodeWithContentDescription(text(R.string.result_directions)).assertHasClickAction()
    }

    @Test
    fun menuListsWhatTheCafeteriaServes() {
        val menu = Fixtures.menu()
        api.menu = menu
        startWith(guess)
        tap("menuButton")
        assertEquals(listOf("${guess.sessionId} ${guess.step.food!!.offers.single().restaurant}"), api.menuCalls.toList())
        compose.onNodeWithTag("menu").assertIsDisplayed()
        compose.onNodeWithText(text(R.string.result_menu_note)).assertIsDisplayed()
        compose.onNodeWithText(menu.dishes.first().displayName).assertIsDisplayed()

        // Back closes the list and stays on the dish.
        Espresso.pressBack()
        compose.onNodeWithTag("menu").assertDoesNotExist()
        compose.onNodeWithTag("dish").assertIsDisplayed()
        assertEquals(emptyList<String>(), api.calls.toList())
    }

    @Test
    fun aGroupProposedAgainOffersOnlyFindAnother() {
        // The group used to get a ban link once it made up two of the last three proposals.
        assertEquals(guess.step.food!!.foodGroup, groupGuess.step.food!!.foodGroup)
        startWith(guess)
        api.reply(groupGuess)
        tapText(R.string.result_more)
        compose.onNodeWithTag("dish").assertTextEquals(groupGuess.step.group!!.displayName)
        compose.onNodeWithTag("ban").assertDoesNotExist()
        compose.onNodeWithTag("more").assertIsDisplayed()
        assertEquals("feedback ${guess.sessionId} ${guess.step.guessId} false", api.calls.last())
    }

    @Test
    fun aGroupGuessNamesTheGroup() {
        startWith(groupGuess)
        compose.onNodeWithTag("dish").assertIsDisplayed()
        compose.onNodeWithText(groupGuess.step.group!!.displayName).assertIsDisplayed()
    }

    @Test
    fun theDishNameMovesTheSheetLikeItsHandle() {
        startWith(guess)
        val before = compose.onNodeWithTag("dish").getBoundsInRoot().top
        compose.onNodeWithTag("dish").performClick()
        compose.waitForIdle()
        assertNotEquals(before, compose.onNodeWithTag("dish").getBoundsInRoot().top)
    }

    @Test
    fun draggingTheHeaderUpRaisesTheSheet() {
        // One cafeteria, and still the sheet rises from half to full.
        startWith(guess)
        val before = compose.onNodeWithTag("dish").getBoundsInRoot().top
        compose.onNodeWithTag("dish").performTouchInput { swipeUp(startY = centerY, endY = centerY - 300f, durationMillis = 400) }
        compose.waitForIdle()
        assertTrue(compose.onNodeWithTag("dish").getBoundsInRoot().top < before)
    }

    @Test
    fun findAnotherTurnsTheDishDownAndBackUndoes() {
        startWith(guess)
        api.reply(question)
        tapText(R.string.result_more)
        assertEquals("feedback ${guess.sessionId} ${guess.step.guessId} false", api.calls.last())
        compose.onNodeWithTag("question").assertIsDisplayed()
        tap("back")

        startWith(guess)
        api.reply(question)
        tap("back")
        assertEquals("undo ${guess.sessionId}", api.calls.last())
    }

    @Test
    fun findAnotherStaysOnEveryDishAndTurnsDownTheCurrentOne() {
        startWith(guess)
        api.reply(question)
        tapText(R.string.result_more)
        api.reply(groupGuess)
        answer("yes")
        compose.onNodeWithText(text(R.string.result_more)).assertIsDisplayed()

        // The chips list the newest first; the second is the dish turned down.
        compose.onAllNodesWithTag("dishChip")[1].performClick()
        api.reply(question)
        tapText(R.string.result_more)
        assertEquals("feedback ${groupGuess.sessionId} ${groupGuess.step.guessId} false", api.calls.last())
    }

    @Test
    fun startOverLeavesTheResultAndResumeBringsItBack() {
        startWith(guess)
        tap("home")
        compose.onNodeWithTag("findMenu").assertIsDisplayed()
        tap("resume")
        compose.onNodeWithTag("dish").assertIsDisplayed()
        assertEquals(emptyList<String>(), api.calls.toList())
    }

    @Test
    fun nothingToRecommendSaysWhy() {
        startWith(unavailable)
        compose.onNodeWithTag("unavailable").assertIsDisplayed()
        tap("back")
        compose.onNodeWithTag("start").assertIsDisplayed()
    }

    // --- errors ---

    @Test
    fun aFailedRequestShowsABannerAndTryAgainRepeatsIt() {
        startWith(question)
        api.fail(IOException("offline"))
        answer("no")
        compose.onNodeWithText(text(R.string.error_no_server)).assertIsDisplayed()
        compose.onNodeWithTag("question").assertIsDisplayed()

        api.reply(guess)
        tapText(R.string.retry)
        assertEquals(
            List(2) { "answer ${question.sessionId} ${question.step.questionId} no" },
            api.calls.toList()
        )
        compose.onNodeWithTag("errorBanner").assertDoesNotExist()
    }
}
