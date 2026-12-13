package com.example.metchu

import android.content.Context
import android.os.SystemClock
import androidx.annotation.StringRes
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.metchu.data.location.LOCATION_PERMISSIONS
import com.example.metchu.data.location.hasLocationPermission
import com.example.metchu.data.model.Allergen
import com.example.metchu.data.model.Engine
import com.example.metchu.data.model.Reason
import com.example.metchu.data.model.RoomReply
import com.example.metchu.data.model.RoomState
import com.example.metchu.data.model.SessionState
import com.example.metchu.data.network.Bookmark
import com.example.metchu.data.network.BookmarksReply
import com.example.metchu.data.network.HistoryReply
import com.example.metchu.data.network.RetrofitInstance
import com.example.metchu.data.repository.AllergyStore
import com.example.metchu.data.repository.AppContainer
import com.example.metchu.data.repository.Area
import com.example.metchu.data.repository.AuthRepository
import com.example.metchu.data.repository.RecommendRepository
import com.example.metchu.data.repository.RoomRepository
import com.example.metchu.data.repository.SettingsStore
import com.example.metchu.data.repository.Setup
import com.example.metchu.ui.common.Motion
import com.example.metchu.ui.main.MainActivity
import com.example.metchu.ui.start.Meal
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred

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
    private val roomApi = FakeRoomApi()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private var settingsOpened = 0

    private val question = Fixtures.state("question")
    private val guess = Fixtures.state("guess_food")
    private val groupGuess = Fixtures.state("guess_group")
    private val unavailable = Fixtures.state("unavailable_empty")

    /** Past the first launch, with no allergies and the decision tree, unless a test says otherwise. */
    @Before
    fun setUp() {
        AppContainer.repository = RecommendRepository(api)
        AppContainer.rooms = RoomRepository(roomApi)
        AppContainer.authRepository = AuthRepository(MemoryAccountStore(), authApi)
        // The app draws no NAVER map, so nothing waits for one to load.
        AppContainer.maps = false
        // Location may be allowed by an earlier test; a reset then counts the settings page it would open.
        AppContainer.openAppSettings = { settingsOpened++ }
        clearPrefs()
        SettingsStore(context).setup = Setup.DONE
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun tearDown() = scenario.close()

    private fun clearPrefs() {
        for (file in listOf("profile", "settings", "account", "places", "room")) {
            context.getSharedPreferences(file, Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    private fun relaunch() {
        scenario.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun text(@StringRes id: Int) = context.getString(id)

    private fun tap(tag: String) = compose.onNodeWithTag(tag).performClick()

    /** Waits for Churi to finish speaking, then taps Continue. */
    private fun proceed() {
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("continue") and isEnabled()).fetchSemanticsNodes().size == 1 }
        tap("continue")
        compose.waitForIdle()
    }

    /** Picks [id] on the slider and sends it with Continue. */
    private fun answer(id: String) {
        val sent = api.calls.size
        tap("answer_$id")
        proceed()
        compose.waitUntil(3_000) { api.calls.size > sent }
        compose.waitForIdle()
    }

    /** Past Churi naming the dish and saying why, to the map. */
    private fun toMap() {
        proceed()
        proceed()
        compose.onNodeWithTag("sheet").assertExists()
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
            assertEquals("create $code decision_tree @campus,snu_station,nakseongdae en", api.calls.last())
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
        assertEquals("create ${other.code} decision_tree @campus,snu_station,nakseongdae en", api.calls.last())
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

    /** Past the greeting, English picked, to Churi confirming it; the locale switch arrives a moment later, which Compose does not wait for. */
    private fun pickEnglish() {
        clearPrefs()
        relaunch()
        next()
        tap("language_en")
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Continue").fetchSemanticsNodes().isNotEmpty() }
        next()
        compose.onNodeWithText("Let’s talk in English!").assertIsDisplayed()
    }

    /**
     * On to the allergies: past the language's confirmation and the location step (Not now, then
     * Churi's answer; with location allowed by an earlier test, only Churi's yes).
     */
    private fun pickEnglishFirst() {
        pickEnglish()
        if (!context.hasLocationPermission()) {
            next()
            compose.onNodeWithTag("allowLocation").assertExists()
        }
        next()
        next()
    }

    /** The user leaves the app, as for its settings page, and comes back to it. */
    private fun comeBack() {
        scenario.moveToState(Lifecycle.State.STARTED)
        scenario.moveToState(Lifecycle.State.RESUMED)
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

    /** Allows location as Android's dialog would, so no dialog covers the screen (it stays allowed for the run). */
    private fun allowLocation() {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        for (permission in LOCATION_PERMISSIONS) automation.grantRuntimePermission(context.packageName, permission)
    }

    @Test
    fun withLocationAllowedAlreadyTheLocationStepIsChurisYesBothWays() {
        allowLocation()
        pickEnglish()
        next()
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text(R.string.intro_location_granted)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(text(R.string.intro_location)).assertDoesNotExist()
        compose.onNodeWithTag("allowLocation").assertDoesNotExist()
        next()
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text(R.string.intro_allergies)).fetchSemanticsNodes().isNotEmpty() }
        Espresso.pressBack()
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text(R.string.intro_location_granted)).fetchSemanticsNodes().isNotEmpty() }
        Espresso.pressBack()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Let’s talk in English!").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun withLocationAllowedResettingOpensTheSettingsPageAndResetsOnTheWayBack() {
        allowLocation()
        AllergyStore(context).allergies = listOf(Allergen.MILK)
        relaunch()
        tap("settings")
        tap("settingsDeveloper")
        tap("resetApp")
        assertEquals(1, settingsOpened)
        compose.onNodeWithTag("resetApp").assertIsDisplayed()
        assertEquals(Setup.DONE, SettingsStore(context).setup)
        assertEquals(listOf(Allergen.MILK), AllergyStore(context).allergies)
        comeBack()
        compose.onNodeWithText(text(R.string.intro_start)).assertIsDisplayed()
        assertEquals(Setup.GREETING, SettingsStore(context).setup)
        assertEquals(emptyList<Allergen>(), AllergyStore(context).allergies)
        comeBack()
        assertEquals(1, settingsOpened)
    }

    @Test
    fun theSettingsShowWhetherLocationIsAllowed() {
        allowLocation()
        tap("settings")
        compose.onNodeWithTag("settingsLocation").assert(hasText(text(R.string.settings_location_on), substring = true))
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
        assertEquals("create LU decision_tree @campus,snu_station,nakseongdae egg,pine_nut en", api.calls.last())

        // Done, so the next launch goes straight home.
        relaunch()
        compose.onNodeWithTag("findMenu").assertIsDisplayed()
        assertEquals(emptyList<String>(), authApi.calls)
    }

    @Test
    fun churiConfirmsThePickedLanguageAndBackReturnsToTheChoice() {
        pickEnglish()
        assertEquals(Setup.LANGUAGE_SET, SettingsStore(context).setup)
        tap("back")
        compose.onNodeWithTag("language_en").assertIsSelected()
        assertEquals(Setup.LANGUAGE, SettingsStore(context).setup)
    }

    @Test
    fun backOnTheFirstLaunchKeepsTheLanguagePicked() {
        pickEnglishFirst()
        // From the allergies back past Churi's answer and the location step (passed over while location is allowed).
        repeat(if (context.hasLocationPermission()) 2 else 3) { tap("back") }
        compose.onNodeWithText("Let’s talk in English!").assertIsDisplayed()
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
    fun anEmptyListSaysSoWithoutOfferingARetry() {
        tap("settings")
        logIn()
        authApi.reply(BookmarksReply(emptyList()))
        tap("settingsBookmarks")
        compose.onNodeWithTag("savedEmpty").assertTextEquals(text(R.string.bookmarks_empty))
        compose.onNodeWithTag("savedRetry").assertDoesNotExist()
        compose.onNodeWithText(text(R.string.saved_failed)).assertDoesNotExist()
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
        // The problem shows under the line about accounts, which stays.
        compose.onNodeWithText(text(R.string.account_why)).assertIsDisplayed()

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
        SettingsStore(context).engine = Engine.RL
        AllergyStore(context).allergies = listOf(Allergen.MILK)
        relaunch()
        tap("settings")
        logIn()
        tap("settingsDeveloper")
        tap("resetApp")
        // With location allowed by an earlier test, the reset waits for the return from the settings page.
        if (context.hasLocationPermission()) comeBack()
        compose.onNodeWithText(text(R.string.intro_start)).assertIsDisplayed()
        assertEquals(Setup.GREETING, SettingsStore(context).setup)
        assertEquals(Engine.DECISION_TREE, SettingsStore(context).engine)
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
        assertEquals("create LU decision_tree @campus,snu_station,nakseongdae milk en", api.calls.last())
    }

    @Test
    fun recommendationStyleShowsTheDefaultAndQuickChoices() {
        tap("settings")
        compose.onNodeWithTag("settingsRecommendation").assert(hasText(text(R.string.recommendation_default)))
        tap("settingsRecommendation")
        compose.onNodeWithTag("engine_decision_tree").assertIsSelected()
        compose.onNodeWithTag("engine_rl").assert(!isSelected())
        compose.onNodeWithTag("engine_llm").assertDoesNotExist()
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
    fun aSavedLlmChoiceRunsTheDefaultAfterRelaunch() {
        SettingsStore(context).engine = Engine.LLM
        relaunch()
        tap("settings")
        tap("settingsRecommendation")
        compose.onNodeWithTag("engine_decision_tree").assertIsSelected()
        tap("back")
        tap("back")
        pickMeal(R.string.meal_lunch)
        api.reply(question)
        tap("start")
        assertEquals("create LU decision_tree @campus,snu_station,nakseongdae en", api.calls.last())
    }

    @Test
    fun quickPicksChosenInTheSettingsSurviveRelaunch() {
        tap("settings")
        tap("settingsRecommendation")
        tap("engine_rl")
        tap("back")
        compose.onNodeWithTag("settingsRecommendation").assert(hasText(text(R.string.recommendation_quick)))
        tap("back")
        relaunch()
        pickMeal(R.string.meal_lunch)
        api.reply(Fixtures.state("question_rl"))
        tap("start")
        assertEquals("create LU rl @campus,snu_station,nakseongdae en", api.calls.last())
    }

    @Test
    fun theDecisionTreeChosenInTheSettingsSurvivesRelaunch() {
        SettingsStore(context).engine = Engine.RL
        relaunch()
        tap("settings")
        tap("settingsRecommendation")
        tap("engine_decision_tree")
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
        compose.waitUntil(3_000) { compose.onAllNodes(hasTestTag("start") and isBusy()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("start").assertIsNotEnabled()
        gate.complete(question)
        compose.onNodeWithText(question.step.text).assertIsDisplayed()
        compose.onAllNodes(isBusy()).assertCountEquals(0)
    }

    /** A button whose request is running: disabled, and read out as loading (no spinner). */
    private fun isBusy() = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, text(R.string.loading))

    @Test
    fun aQuickFirstQuestionLetsTheSearchShowFirst() {
        api.reply(question)
        filter()
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        tap("start")
        compose.mainClock.advanceTimeBy(600)
        compose.onNode(hasTestTag("start") and isBusy()).assertExists()
        compose.onNodeWithText(question.step.text).assertDoesNotExist()
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText(question.step.text).assertIsDisplayed()
    }

    @Test
    fun anUnavailableEngineSaysSoAndGoesHome() {
        api.fail(Fixtures.httpError(503, Fixtures.json("error_engine_unavailable")))
        start()
        compose.onNodeWithTag("problem").assertIsDisplayed()
        compose.onNodeWithText(text(R.string.error_engine_unavailable)).assertIsDisplayed()
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("problemButton") and isEnabled()).fetchSemanticsNodes().size == 1 }
        compose.onNodeWithTag("problemButton").assert(hasText(text(R.string.problem_back))).performClick()
        compose.onNodeWithTag("findMenu").assertIsDisplayed()
        compose.onNodeWithTag("problem").assertDoesNotExist()
    }

    // --- question ---

    @Test
    fun eachCircleSendsItsOwnAnswerId() {
        for (id in listOf("no", "probably_no", "any", "probably_yes", "yes")) {
            startWith(question)
            api.reply(question)
            answer(id)
            assertEquals(listOf("answer ${question.sessionId} ${question.step.questionId} $id"), api.calls.toList())
            tap("back")
        }
    }

    @Test
    fun continueWaitsForAnAnswerAndThePickShowsUnderChuri() {
        startWith(question)
        compose.waitUntil(5_000) { compose.onAllNodesWithText(question.step.text).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        compose.onNodeWithTag("continue").assertIsNotEnabled()
        tap("answer_probably_yes")
        compose.onNodeWithTag("answerLabel").assertTextEquals(text(R.string.level_probably_yes))
        compose.onNodeWithTag("answer_probably_yes").assertIsSelected()
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("continue") and isEnabled()).fetchSemanticsNodes().size == 1 }
        assertEquals(emptyList<String>(), api.calls.toList())
    }

    @Test
    fun aNewQuestionStartsWithNothingPicked() {
        startWith(question)
        val next = question.copy(canUndo = true, step = question.step.copy(questionId = "q:next", questionCount = 1, text = "Do you feel like noodles?"))
        api.reply(next)
        answer("yes")
        compose.onNodeWithText("Do you feel like noodles?").assertIsDisplayed()
        compose.onNodeWithTag("answer_yes").assertIsNotSelected()
        compose.onNodeWithTag("continue").assertIsNotEnabled()
    }

    @Test
    fun aSlowAnswerDisablesContinue() {
        startWith(question)
        val gate = api.hold()
        answer("yes")
        compose.waitUntil(3_000) { compose.onAllNodes(hasTestTag("continue") and isBusy()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("continue").assertIsNotEnabled()
        compose.onNodeWithTag("loading", useUnmergedTree = true).assertDoesNotExist()
        gate.complete(guess)
        toMap()
        compose.onNodeWithTag("title").assertIsDisplayed()
    }

    @Test
    fun theQuestionTextComesFromTheServer() {
        startWith(question)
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
    fun theLastAnswerNamesTheDishThenSaysWhyThenShowsTheMap() {
        startWith(question)
        api.reply(guess)
        answer("yes")
        val dish = guess.step.food!!.displayName
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(dish, substring = true) and hasAnyAncestor(hasTestTag("bubble")), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("sheet").assertDoesNotExist()
        proceed()
        compose.onNodeWithText(text(R.string.result_intro_reason), substring = true).assertIsDisplayed()
        // Back goes from why to the dish, and from the dish to the last question.
        Espresso.pressBack()
        compose.onNode(hasText(dish, substring = true) and hasAnyAncestor(hasTestTag("bubble")), useUnmergedTree = true).assertExists()
        api.reply(question)
        tap("back")
        assertEquals("undo ${guess.sessionId}", api.calls.last())
        compose.onNodeWithText(question.step.text).assertIsDisplayed()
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
        toMap()
        compose.onNodeWithTag("title").assertIsDisplayed()
    }

    // --- result ---

    @Test
    fun aGuessShowsTheDishAndItsCafeteria() {
        startWith(guess)
        toMap()
        val food = guess.step.food!!
        compose.onNodeWithTag("title", useUnmergedTree = true).assertTextEquals(food.displayName)
        compose.onNodeWithTag("placeName", useUnmergedTree = true).assertTextEquals(food.offers.single().restaurant.replace('>', ' '))
    }

    @Test
    fun theChosenRestaurantHasTheYellowPinAndItsAddressShowsWhenKnown() {
        val food = guess.step.food!!
        val cafeteria = food.offers.single()
        val station = cafeteria.copy(restaurant = "홍콩반점 낙성대점", lat = 37.4769, lng = 126.9637, address = "서울 관악구 낙성대역길 8")
        startWith(guess.copy(step = guess.step.copy(food = food.copy(offers = listOf(station, cafeteria)))))
        toMap()
        fun pin(on: Boolean, restaurant: String) = compose.onNode(
            hasTestTag(if (on) "pinOn" else "pinOff") and hasAnyAncestor(hasTestTag("place") and hasAnyDescendant(hasText(restaurant.replace('>', ' ')))),
            useUnmergedTree = true
        )
        pin(true, station.restaurant).assertExists()
        pin(false, cafeteria.restaurant).assertExists()
        compose.onNodeWithText("서울 관악구 낙성대역길 8").assertIsDisplayed()
        compose.onAllNodesWithText("서울", substring = true).assertCountEquals(1)
        compose.onAllNodes(hasTestTag("placeName"), useUnmergedTree = true)[1].performClick()
        pin(false, station.restaurant).assertExists()
        pin(true, cafeteria.restaurant).assertExists()
    }

    @Test
    fun churiSaysTheReasonWhenTheServerSendsOne() {
        api.reason = Reason(guess.step.food!!.foodId, "Spicy, as you wanted.")
        startWith(guess)
        proceed()
        compose.onNodeWithText("Spicy, as you wanted.", substring = true).assertIsDisplayed()
    }

    @Test
    fun aReasonBeingWrittenSaysSoUntilItComes() {
        val held = CompletableDeferred<Reason>()
        api.heldReason = held
        startWith(guess)
        proceed()
        compose.onNodeWithText(text(R.string.reason_writing)).assertIsDisplayed()
        held.complete(Reason(guess.step.food!!.foodId, "Spicy, as you wanted."))
        compose.onNodeWithText("Spicy, as you wanted.", substring = true).assertIsDisplayed()
    }

    @Test
    fun aFailedReasonFallsBackToAShortLine() {
        startWith(guess)
        proceed()
        compose.onNodeWithText(text(R.string.result_intro_reason), substring = true).assertIsDisplayed()
    }

    @Test
    fun aCafeteriaOffersDirectionsAndTheMapApp() {
        startWith(guess)
        toMap()
        compose.onNodeWithTag("directionsButton").assertIsDisplayed().assertHasClickAction()
        compose.onNodeWithTag("openMapButton").assertIsDisplayed().assertHasClickAction()
    }

    @Test
    fun allMenusListsWhatTheCafeteriaServesUnderIt() {
        val menu = Fixtures.menu()
        api.menu = menu
        startWith(guess)
        toMap()
        tap("menuButton")
        assertEquals(listOf("${guess.sessionId} ${guess.step.food!!.offers.single().restaurant}"), api.menuCalls.toList())
        compose.onNodeWithTag("menu").assertIsDisplayed()
        compose.onNodeWithTag("menuButton").assertIsSelected()
        compose.onNodeWithText(menu.dishes.first { it.meal == guess.step.food!!.offers.single().meal }.displayName).assertExists()

        // A second tap folds it away and stays on the dish.
        tap("menuButton")
        compose.onNodeWithTag("menu").assertDoesNotExist()
        compose.onNodeWithTag("title").assertIsDisplayed()
        assertEquals(emptyList<String>(), api.calls.toList())
    }

    @Test
    fun theStarShowsOnlyWhenSignedIn() {
        startWith(guess)
        toMap()
        compose.onNodeWithTag("bookmark").assertDoesNotExist()
    }

    @Test
    fun thePlusOpensFindAnotherAndATapElsewhereClosesIt() {
        startWith(guess)
        toMap()
        tap("more")
        compose.onNodeWithText(text(R.string.result_more)).assertIsDisplayed()
        compose.onNodeWithTag("title").performClick()
        compose.onNodeWithText(text(R.string.result_more)).assertDoesNotExist()
        assertEquals(emptyList<String>(), api.calls.toList())
    }

    @Test
    fun aGroupProposedAgainOffersOnlyFindAnother() {
        // The group used to get a ban link once it made up two of the last three proposals.
        assertEquals(guess.step.food!!.foodGroup, groupGuess.step.food!!.foodGroup)
        startWith(guess)
        toMap()
        api.reply(groupGuess)
        findAnother()
        assertEquals("feedback ${guess.sessionId} ${guess.step.guessId} false", api.calls.last())
        toMap()
        compose.onNodeWithTag("title", useUnmergedTree = true).assertTextEquals(groupGuess.step.group!!.displayName)
        compose.onNodeWithTag("more").assertIsDisplayed()
    }

    @Test
    fun theGrabberMovesTheSheetBetweenItsStops() {
        startWith(guess)
        toMap()
        val before = compose.onNodeWithTag("sheet").getBoundsInRoot().top
        // The first line stands as far below the sheet's top at half as once folded, so folding only hides what is under it.
        val half = compose.onNodeWithTag("placeName", useUnmergedTree = true).getBoundsInRoot().top - before
        assertEquals(24f, half.value, 0.5f)
        tap("grabber")
        settle()
        assertTrue(compose.onNodeWithTag("sheet").getBoundsInRoot().top < before)
        tap("grabber")
        settle()
        assertEquals(before, compose.onNodeWithTag("sheet").getBoundsInRoot().top)
        compose.onNodeWithTag("grabber").performTouchInput { swipeDown(startY = centerY, endY = centerY + 300f, durationMillis = 400) }
        settle()
        val folded = compose.onNodeWithTag("sheet").getBoundsInRoot().top
        assertTrue(folded > before)
        assertEquals(half.value, (compose.onNodeWithTag("peek", useUnmergedTree = true).getBoundsInRoot().top - folded).value, 0.5f)
    }

    @Test
    fun draggingTheGrabberUpRaisesTheSheet() {
        startWith(guess)
        toMap()
        val before = compose.onNodeWithTag("sheet").getBoundsInRoot().top
        compose.onNodeWithTag("grabber").performTouchInput { swipeUp(startY = centerY, endY = centerY - 300f, durationMillis = 400) }
        settle()
        assertTrue(compose.onNodeWithTag("sheet").getBoundsInRoot().top < before)
    }

    @Test
    fun findAnotherTurnsTheDishDownAndBackUndoes() {
        startWith(guess)
        toMap()
        api.reply(question)
        findAnother()
        assertEquals("feedback ${guess.sessionId} ${guess.step.guessId} false", api.calls.last())
        compose.onNodeWithText(question.step.text).assertIsDisplayed()
        tap("back")

        startWith(guess)
        toMap()
        api.reply(question)
        tap("back")
        assertEquals("undo ${guess.sessionId}", api.calls.last())
    }

    @Test
    fun findAnotherStaysOnEveryDishAndTurnsDownTheCurrentOne() {
        startWith(guess)
        toMap()
        api.reply(question)
        findAnother()
        api.reply(groupGuess)
        answer("yes")
        toMap()

        // The dishes found so far, oldest first: back to the one turned down.
        tap("pickToggle")
        compose.onAllNodesWithTag("pickRow")[0].performClick()
        compose.onNodeWithTag("title", useUnmergedTree = true).assertTextEquals(guess.step.food!!.displayName)
        api.reply(question)
        findAnother()
        assertEquals("feedback ${groupGuess.sessionId} ${groupGuess.step.guessId} false", api.calls.last())
    }

    @Test
    fun startOverLeavesTheResultAndResumeBringsItBack() {
        startWith(guess)
        toMap()
        tap("home")
        compose.onNodeWithTag("findMenu").assertIsDisplayed()
        // The way back is a link centred 8 dp over "Find my meal".
        val link = compose.onNodeWithTag("resume").assertTextEquals(text(R.string.resume)).getBoundsInRoot()
        val find = compose.onNodeWithTag("findMenu").getBoundsInRoot()
        assertEquals(8f, (find.top - link.bottom).value, 0.5f)
        assertEquals((find.left + find.right).value / 2, (link.left + link.right).value / 2, 0.5f)
        tap("resume")
        compose.onNodeWithTag("title").assertIsDisplayed()
        assertEquals(emptyList<String>(), api.calls.toList())
    }

    @Test
    fun nothingToRecommendSaysWhyAndGoesHome() {
        startWith(unavailable)
        compose.onNodeWithTag("problem").assertIsDisplayed()
        tap("back")
        compose.onNodeWithTag("start").assertIsDisplayed()

        startWith(unavailable)
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("problemButton") and isEnabled()).fetchSemanticsNodes().size == 1 }
        tap("problemButton")
        compose.onNodeWithTag("findMenu").assertIsDisplayed()
    }

    // --- saved restaurants ---

    @Test
    fun aBookmarkOpensOnItsOwnMapAndBackReturnsToTheList() {
        tap("settings")
        logIn()
        authApi.reply(BookmarksReply(listOf(Bookmark("홍콩반점 낙성대점", "서울 관악구 낙성대역길 8", id = 1, lat = 37.4769, lng = 126.9637))))
        tap("settingsBookmarks")
        tap("savedRow")
        compose.onNodeWithTag("title", useUnmergedTree = true).assertTextEquals("홍콩반점 낙성대점")
        compose.onNodeWithText("서울 관악구 낙성대역길 8").assertIsDisplayed()
        compose.onNodeWithTag("pinOn", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithContentDescription(text(R.string.result_unbookmark)).assertExists()
        compose.onNodeWithTag("directionsButton").assertIsDisplayed()
        compose.onNodeWithTag("home").assertDoesNotExist()
        compose.onNodeWithTag("more").assertDoesNotExist()
        compose.onNodeWithTag("pickToggle").assert(!hasClickAction())
        tap("back")
        compose.onNodeWithTag("savedRow").assertIsDisplayed()
    }

    @Test
    fun aHistoryEntryOpensUnderItsDishAtTheServersPlaceAndOneWithoutHasNoDirections() {
        tap("settings")
        logIn()
        val history = RetrofitInstance.gson.fromJson(Fixtures.json("history"), HistoryReply::class.java).history
        authApi.reply(HistoryReply(history))
        tap("settingsHistory")
        authApi.reply(BookmarksReply(emptyList()))
        compose.onAllNodesWithTag("savedRow")[0].performClick()
        compose.onNodeWithTag("title", useUnmergedTree = true).assertTextEquals(history[0].displayName)
        compose.onNodeWithContentDescription(text(R.string.result_bookmark)).assertExists()
        compose.onNodeWithTag("directionsButton").assertIsDisplayed()
        Espresso.pressBack()
        compose.onAllNodesWithTag("savedRow").assertCountEquals(history.size)
        authApi.reply(HistoryReply(listOf(history[0].copy(lat = null, lng = null))))
        Espresso.pressBack()
        tap("settingsHistory")
        compose.onNodeWithTag("savedRow").performClick()
        compose.onNodeWithTag("directionsButton").assertDoesNotExist()
    }

    // --- group rooms ---

    /** Creates a room as a guest; the server replies with [state] and then answers nothing more. */
    private fun enterRoom(state: RoomState) {
        roomApi.reply(RoomReply("member-token", state))
        tap("createRoom")
        type("name", "지민")
        tap("nameNext")
        tap("create")
        compose.waitForIdle()
    }

    private val found = Fixtures.room("room_done").copy(decided = null)

    @Test
    fun theHostAsksBeforeDecidingAndThenHearsWhereToMeet() {
        enterRoom(found)
        toMap()
        tap("more")
        tap("decide")
        compose.onNodeWithTag("decideAsk").assertIsDisplayed()
        tapOnceTyped("decideBack")
        compose.onNodeWithTag("sheet").assertExists()

        tap("more")
        tap("decide")
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("decideConfirm") and isEnabled()).fetchSemanticsNodes().size == 1 }
        roomApi.reply(found.copy(decided = 0))
        tap("decideConfirm")
        val name = found.picks!![0].restaurant
        compose.onNodeWithTag("decidedNews").assertIsDisplayed()
        compose.onNode(hasAnyAncestor(hasTestTag("bubble")) and hasText(context.getString(R.string.group_decided_ro, name)), useUnmergedTree = true).assertExists()
        proceed()
        compose.onNodeWithTag("title", useUnmergedTree = true).assertTextEquals(name)
        compose.onNodeWithTag("more").assertDoesNotExist()
        compose.onNodeWithTag("pick_1").assertDoesNotExist()
        assertTrue(roomApi.calls.toList().toString(), "decide ${found.code} member-token 0" in roomApi.calls)
    }

    @Test
    fun leavingARoomAfterItsQuestionsAsksOnAFullScreen() {
        enterRoom(found)
        toMap()
        val second = found.picks!![1].restaurant.replace('>', ' ')
        compose.onNode(hasTestTag("placeName") and hasAnyAncestor(hasTestTag("pick_1")), useUnmergedTree = true).performClick()
        tap("home")
        compose.onNodeWithTag("leaveAsk").assertIsDisplayed()
        tapOnceTyped("leaveStay")
        // Staying finds the room as it was left.
        compose.onNodeWithTag("title", useUnmergedTree = true).assertTextEquals(second)
        tap("home")
        tap("leaveConfirm")
        compose.onNodeWithTag("findMenu").assertIsDisplayed()
        assertTrue("leave ${found.code} member-token" in roomApi.calls)
    }

    @Test
    fun aRoomThatFoundNothingSaysSoAndGoesHome() {
        enterRoom(found.copy(picks = emptyList()))
        compose.onNodeWithTag("problem").assertIsDisplayed()
        tapOnceTyped("problemButton")
        compose.onNodeWithTag("findMenu").assertIsDisplayed()
        assertTrue("leave ${found.code} member-token" in roomApi.calls)
    }

    // --- errors ---

    @Test
    fun aFailedRequestCoversTheScreenAndTryAgainRepeatsIt() {
        startWith(question)
        api.fail(IOException("offline"))
        answer("no")
        compose.onNodeWithTag("problem").assertIsDisplayed()
        compose.onNodeWithText(text(R.string.error_no_server)).assertIsDisplayed()

        api.reply(question)
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("problemButton") and isEnabled()).fetchSemanticsNodes().size == 1 }
        compose.onNodeWithTag("problemButton").assert(hasText(text(R.string.retry))).performClick()
        assertEquals(
            List(2) { "answer ${question.sessionId} ${question.step.questionId} no" },
            api.calls.toList()
        )
        compose.onNodeWithTag("problem").assertDoesNotExist()
    }

    @Test
    fun backOnAFailedRequestPutsItAwayWithoutRetrying() {
        startWith(question)
        api.fail(IOException("offline"))
        answer("no")
        compose.onNodeWithTag("problem").assertIsDisplayed()
        Espresso.pressBack()
        compose.onNodeWithTag("problem").assertDoesNotExist()
        compose.onNodeWithText(question.step.text).assertIsDisplayed()
        assertEquals(1, api.calls.size)
    }

    /** The sheet moves on a coroutine the test's idling does not wait for. */
    private fun settle() {
        SystemClock.sleep(Motion.SHEET_UP_MS + 200L)
        compose.waitForIdle()
    }

    /** Waits for Churi to finish speaking, until [tag] can be tapped, and taps it. */
    private fun tapOnceTyped(tag: String) {
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag(tag) and isEnabled()).fetchSemanticsNodes().size == 1 }
        tap(tag)
        compose.waitForIdle()
    }

    /** Opens the + into Find another and taps it. */
    private fun findAnother() {
        tap("more")
        tap("more")
        compose.waitForIdle()
    }
}
