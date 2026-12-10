package com.example.metchu.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.metchu.BuildConfig
import com.example.metchu.R
import com.example.metchu.data.auth.GoogleTokenSource
import com.example.metchu.data.location.hasLocationPermission
import com.example.metchu.data.model.Allergen
import com.example.metchu.data.model.RoomState
import com.example.metchu.data.model.SessionState
import com.example.metchu.data.model.Step
import com.example.metchu.data.network.EventRequest
import com.example.metchu.data.repository.AllergyStore
import com.example.metchu.data.repository.AppContainer
import com.example.metchu.data.repository.Price
import com.example.metchu.data.repository.SettingsStore
import com.example.metchu.data.repository.Setup
import com.example.metchu.data.repository.setupStep
import com.example.metchu.data.repository.ids
import com.example.metchu.data.repository.levels
import com.example.metchu.ui.account.AccountScreen
import com.example.metchu.ui.account.AccountViewModel
import com.example.metchu.ui.account.LoginScreen
import com.example.metchu.ui.account.SavedList
import com.example.metchu.ui.account.SavedPlace
import com.example.metchu.ui.account.SavedScreen
import com.example.metchu.ui.account.bookmarkPlace
import com.example.metchu.ui.account.bookmarkRow
import com.example.metchu.ui.account.historyPlace
import com.example.metchu.ui.account.historyRow
import com.example.metchu.ui.common.BoxShape
import com.example.metchu.ui.common.ChuriStage
import com.example.metchu.ui.common.ChuriStaged
import com.example.metchu.ui.common.Motion
import com.example.metchu.ui.common.askOrOpenSettings
import com.example.metchu.ui.common.followSystemLanguage
import com.example.metchu.ui.common.keptWhileLeaving
import com.example.metchu.ui.common.lastNonNull
import com.example.metchu.ui.common.rememberLocationPermission
import com.example.metchu.ui.common.shownLanguage
import com.example.metchu.ui.group.CreateRoomScreen
import com.example.metchu.ui.group.DecideScreen
import com.example.metchu.ui.group.DecidedScreen
import com.example.metchu.ui.group.GroupQuestionScreen
import com.example.metchu.ui.group.GroupResultScreen
import com.example.metchu.ui.group.GroupViewModel
import com.example.metchu.ui.group.JoinScreen
import com.example.metchu.ui.group.LeaveRoomScreen
import com.example.metchu.ui.group.LobbyScreen
import com.example.metchu.ui.group.NameScreen
import com.example.metchu.ui.question.QuestionScreen
import com.example.metchu.ui.result.PlaceScreen
import com.example.metchu.ui.result.ResultScreen
import com.example.metchu.ui.settings.AllergySettingsScreen
import com.example.metchu.ui.settings.DeveloperScreen
import com.example.metchu.ui.settings.LanguageSettingsScreen
import com.example.metchu.ui.settings.RecommendationSettingsScreen
import com.example.metchu.ui.settings.SettingsPage
import com.example.metchu.ui.settings.SettingsScreen
import com.example.metchu.ui.setup.AllergyPickScreen
import com.example.metchu.ui.setup.GreetingScreen
import com.example.metchu.ui.setup.LanguageScreen
import com.example.metchu.ui.setup.LanguageSetScreen
import com.example.metchu.ui.setup.LocationAskScreen
import com.example.metchu.ui.setup.LocationSetScreen
import com.example.metchu.ui.setup.ReadyScreen
import com.example.metchu.ui.start.Entry
import com.example.metchu.ui.start.FilterScreen
import com.example.metchu.ui.start.HomeMapPreload
import com.example.metchu.ui.start.HomeScreen
import com.example.metchu.ui.start.Meal
import com.example.metchu.ui.start.back
import com.example.metchu.ui.start.roomEntry
import com.example.metchu.ui.theme.Palette
import com.example.metchu.ui.theme.Type
import kotlinx.coroutines.flow.first

/**
 * Which screen is up. Before a session: the first launch's steps, then home, the filter, the
 * ways into a room or the settings (whose pages change within). During one: the step's screen.
 * In a group room: the room's stage, ahead of everything else.
 */
internal enum class Screen {
    GREETING, LANGUAGE, LANGUAGE_SET, ALLERGIES, MY_LOCATION, MY_LOCATION_SET, READY, HOME, FILTER, NAME, CREATE, JOIN, SETTINGS,
    QUESTION, RESULT, UNAVAILABLE, LOBBY, GROUP_QUESTION, GROUP_RESULT, GROUP_NONE, GROUP_DECIDED
}

/** The screens before a session: each fades quickly into the next. */
private val QuickScreens = setOf(
    Screen.GREETING, Screen.LANGUAGE, Screen.LANGUAGE_SET, Screen.ALLERGIES, Screen.MY_LOCATION, Screen.MY_LOCATION_SET, Screen.READY, Screen.HOME, Screen.FILTER, Screen.NAME, Screen.CREATE,
    Screen.JOIN, Screen.SETTINGS
)

private fun quickFade() = fadeIn(tween(180, delayMillis = 90)) togetherWith fadeOut(tween(90))

/** The screens without Churi's bubble. */
private val Bubbleless = setOf(Screen.HOME, Screen.SETTINGS, Screen.RESULT, Screen.GROUP_RESULT)

/** A screen with Churi's bubble fades in once the last one has gone and Churi has nearly reached it (its bubble pops in with it). */
private fun enter() = fadeIn(tween(Motion.ENTER_MS, delayMillis = Motion.ENTER_DELAY_MS))

/** The least time the filter searches, so a quick first question does not cut Churi short. */
private const val SEARCH_MIN_MILLIS = 700

/** A result stays on its question screen until Churi has named it: [revealed] holds the solo proposals named so far. */
private fun screenOf(
    session: SessionState?, room: RoomState?, roomRevealed: Boolean, announced: Boolean, setup: Setup, settingsOpen: Boolean, entry: Entry, revealed: Set<String>
): Screen = if (room != null) roomScreenOf(room, roomRevealed, announced) else soloScreenOf(session, setup, settingsOpen, entry, revealed)

/**
 * The room's screen. A room that ends with no restaurant says so; otherwise its restaurants stay
 * on the question screen until Churi has named them ([revealed]), and once the host decides every
 * phone hears it ([announced]) before seeing where.
 */
internal fun roomScreenOf(room: RoomState, revealed: Boolean, announced: Boolean): Screen = when {
    room.status == RoomState.LOBBY -> Screen.LOBBY
    room.status == RoomState.ASKING -> Screen.GROUP_QUESTION
    room.picks.isNullOrEmpty() -> Screen.GROUP_NONE
    !revealed -> Screen.GROUP_QUESTION
    room.decided != null && !announced -> Screen.GROUP_DECIDED
    else -> Screen.GROUP_RESULT
}

private fun soloScreenOf(session: SessionState?, setup: Setup, settingsOpen: Boolean, entry: Entry, revealed: Set<String>): Screen = when (session?.step?.type) {
    null -> when {
        setup == Setup.GREETING -> Screen.GREETING
        setup == Setup.LANGUAGE -> Screen.LANGUAGE
        setup == Setup.LANGUAGE_SET -> Screen.LANGUAGE_SET
        setup == Setup.ALLERGIES -> Screen.ALLERGIES
        setup == Setup.MY_LOCATION -> Screen.MY_LOCATION
        setup == Setup.MY_LOCATION_SET -> Screen.MY_LOCATION_SET
        setup == Setup.READY -> Screen.READY
        settingsOpen -> Screen.SETTINGS
        else -> when (entry) {
            Entry.HOME -> Screen.HOME
            Entry.FILTER -> Screen.FILTER
            Entry.NAME -> Screen.NAME
            Entry.CREATE -> Screen.CREATE
            Entry.JOIN -> Screen.JOIN
        }
    }
    Step.QUESTION -> Screen.QUESTION
    Step.GUESS, Step.RECOMMENDATION -> if (session.step.proposalId in revealed) Screen.RESULT else Screen.QUESTION
    else -> Screen.UNAVAILABLE
}

@Composable
fun MetchuApp(
    viewModel: RecommendViewModel,
    group: GroupViewModel,
    accounts: AccountViewModel,
    google: GoogleTokenSource,
    allergyStore: AllergyStore,
    settings: SettingsStore,
    invite: String?,
    onInvite: () -> Unit
) {
    val session by viewModel.session.observeAsState()
    val loading by viewModel.loading.observeAsState(false)
    val error by viewModel.error.observeAsState()
    val shown by viewModel.shown.observeAsState(emptyList())
    val reasons by viewModel.reasons.observeAsState(emptyMap())
    val canResume by viewModel.canResume.observeAsState(false)
    val menus by viewModel.menus.observeAsState(emptyMap())
    val account by accounts.account.observeAsState()
    val bookmarks by accounts.bookmarks.observeAsState()
    // The whole app going to the background tells the log, with any session on screen. The process's
    // lifecycle, unlike the activity's, does not stop for a rotation or for one of the app's own screens.
    DisposableEffect(viewModel) {
        val lifecycle = ProcessLifecycleOwner.get().lifecycle
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) viewModel.track(EventRequest.BACKGROUND)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val room by group.room.observeAsState()
    val roomBusy by group.busy.observeAsState(false)
    val roomError by group.error.observeAsState()

    val context = LocalContext.current
    // Stored at once, so a launch picks up where the last one stopped.
    var setup by remember { mutableStateOf(setupStep(settings.setup, Setup.GREETING, context.hasLocationPermission())) }
    val advance = { next: Setup ->
        val step = setupStep(next, setup, context.hasLocationPermission())
        setup = step
        settings.setup = step
    }
    // The settings' page while they are open.
    var settingsPage by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    var allergies by remember { mutableStateOf(allergyStore.allergies) }
    var engine by remember { mutableStateOf(settings.engine) }
    var areas by remember { mutableStateOf(settings.areas) }
    var prices by remember { mutableStateOf(settings.prices) }
    var roundSeconds by remember { mutableIntStateOf(settings.roundSeconds) }
    // Kept while the app runs, so coming back from a session keeps the meal the user picked.
    var meal by rememberSaveable { mutableStateOf(Meal.now()) }
    // The server writes its questions in the language the app is showing.
    val language = shownLanguage()
    // Home, the filter or a way into a room, while no session or room is up.
    var entry by rememberSaveable { mutableStateOf(Entry.HOME) }
    // Where a guest goes once named: creating or joining a room.
    var roomWay by rememberSaveable { mutableStateOf(Entry.CREATE) }
    // The name a guest gave last, offered again next time.
    var guestName by rememberSaveable { mutableStateOf("") }
    val guest = account == null
    val enterRoom = { way: Entry -> group.clearError(); roomWay = way; entry = roomEntry(way, guest) }
    val backFromEntry = { group.clearError(); entry = entry.back(guest) }
    // The code of the last invite opened from KakaoTalk, which the join screen starts with. An invite
    // opens the join screen from anywhere but a room, where it is dropped.
    var invited by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(invite) {
        val code = invite ?: return@LaunchedEffect
        if (room == null) {
            if (session != null) viewModel.startOver()
            settingsPage = null
            invited = code
            enterRoom(Entry.JOIN)
        }
        onInvite()
    }
    // The results Churi has named: a solo session's proposals, and the room whose restaurants it named.
    var revealed by remember { mutableStateOf(emptySet<String>()) }
    var roomRevealed by remember { mutableStateOf<String?>(null) }
    // Nobody can come back into a room once its questions have started, so leaving one is confirmed.
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    val askToLeave = { if (room?.decided != null) group.leave() else confirmLeave = true }
    // The pick the host is asked about before deciding, and the room whose decision this phone has heard.
    var deciding by rememberSaveable { mutableStateOf<Int?>(null) }
    var announced by rememberSaveable { mutableStateOf<String?>(null) }
    // Once in a room, leaving it comes back home.
    LaunchedEffect(room != null) {
        if (room != null) entry = Entry.HOME else confirmLeave = false
    }
    LaunchedEffect(room?.decided, room == null) { if (room?.decided != null || room == null) deciding = null }

    // The filter searches for a moment even when the first question comes back at once, so
    // Churi gets to say so. Timed as an animation, so it runs on the frame clock that UI tests drive.
    var searches by remember { mutableIntStateOf(0) }
    var holding by remember { mutableStateOf(false) }
    val searchTime = remember { Animatable(0f) }
    LaunchedEffect(searches) {
        if (searches == 0) return@LaunchedEffect
        holding = true
        try {
            searchTime.snapTo(0f)
            searchTime.animateTo(1f, tween(SEARCH_MIN_MILLIS, easing = LinearEasing))
            snapshotFlow { session != null || !loading }.first { it }
        } finally {
            holding = false
        }
    }
    val held = holding && session != null
    val screen = if (held) Screen.FILTER
    else screenOf(session, room, room?.code == roomRevealed, room?.code == announced, setup, settingsPage != null, entry, revealed)
    // Home from a session's screen; Back from its first step goes to the filter it started from.
    val goHome = { entry = Entry.HOME; viewModel.startOver() }
    // Whether home's map has drawn, which the launch splash waits for.
    var mapLoaded by remember { mutableStateOf(false) }
    // Back to the first launch, signed in as before.
    val resetApp = {
        settings.clear()
        viewModel.forgetParked()
        allergyStore.clear()
        followSystemLanguage()
        allergies = emptyList()
        engine = settings.engine
        areas = settings.areas
        prices = settings.prices
        roundSeconds = settings.roundSeconds
        setup = settings.setup
        settingsPage = null
        entry = Entry.HOME
    }
    // An app cannot take back its own location permission, so with location allowed the reset first
    // opens the app's settings page for the user to turn it off, and runs once they come back. Kept
    // through the process's end, which Android brings about when the permission is taken back.
    var resetOnReturn by rememberSaveable { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (resetOnReturn) {
            resetOnReturn = false
            resetApp()
        }
    }
    val askReset = {
        if (context.hasLocationPermission()) {
            resetOnReturn = true
            AppContainer.openAppSettings(context)
        } else resetApp()
    }

    // The launch splash shows once, over the first screen, which it uncovers as it fades.
    var splashing by rememberSaveable { mutableStateOf(true) }

    ChuriStage(Modifier.fillMaxSize().background(Palette.Surface)) {
        // Maps start during the first launch's steps, so home's map opens at once after them.
        if (setup != Setup.DONE) HomeMapPreload(Modifier.fillMaxWidth().aspectRatio(1f))
        AnimatedContent(
            targetState = screen,
            transitionSpec = {
                when {
                    // Churi has named the result, or the room's decision: its map fades in over Churi.
                    initialState == Screen.QUESTION && targetState == Screen.RESULT ||
                        initialState in setOf(Screen.GROUP_QUESTION, Screen.GROUP_DECIDED) && targetState == Screen.GROUP_RESULT ->
                        fadeIn(tween(Motion.MAP_FADE_MS)) togetherWith ExitTransition.KeepUntilTransitionsFinished
                    // Leaving a result: its sheet drops, then the map fades out, blurring, over the next screen.
                    initialState == Screen.RESULT || initialState == Screen.GROUP_RESULT ->
                        (EnterTransition.None togetherWith fadeOut(tween(Motion.MAP_OUT_MS, delayMillis = Motion.SHEET_DOWN_MS)))
                            .apply { targetContentZIndex = -1f }
                    // Home stays (unseen) until the next screen is in, so its map goes after Churi has landed.
                    initialState == Screen.HOME && targetState !in Bubbleless ->
                        enter() togetherWith (fadeOut(tween(180)) + ExitTransition.KeepUntilTransitionsFinished)
                    targetState !in Bubbleless -> enter() togetherWith fadeOut(tween(180))
                    initialState in QuickScreens && targetState in QuickScreens -> quickFade()
                    // Otherwise one screen fades out before the next fades in, so two never show through each other.
                    else -> fadeIn(tween(260, delayMillis = 160)) togetherWith fadeOut(tween(180))
                }
            },
            label = "screen"
        ) { target -> ChuriStaged(hidden = splashing) {
            // A leaving screen keeps the session, dishes or room it showed, so it fades out whole (and its Churi can fly on).
            val current = keptWhileLeaving(session)
            val shownRoom = keptWhileLeaving(room)
            val shownSteps = keptWhileLeaving(shown)
            when (target) {
                Screen.GREETING -> GreetingScreen(onNext = { advance(Setup.GREETING.next) })
                Screen.LANGUAGE -> SetupStep(Setup.LANGUAGE, advance) { back, next -> LanguageScreen(back, next) }
                Screen.LANGUAGE_SET -> SetupStep(Setup.LANGUAGE_SET, advance) { back, next -> LanguageSetScreen(back, next) }
                Screen.ALLERGIES -> SetupStep(Setup.ALLERGIES, advance) { back, next ->
                    AllergyPickScreen(allergies, { allergies = it; allergyStore.allergies = it }, back, next)
                }
                Screen.MY_LOCATION -> SetupStep(Setup.MY_LOCATION, advance) { back, next -> LocationAskScreen(back, next) }
                Screen.MY_LOCATION_SET -> SetupStep(Setup.MY_LOCATION_SET, advance) { back, next ->
                    val location = rememberLocationPermission()
                    LocationSetScreen(location.granted, { location.askOrOpenSettings(context) }, back, next)
                }
                Screen.READY -> SetupStep(Setup.READY, advance) { back, next -> ReadyScreen(back, next) }
                Screen.HOME -> HomeScreen(
                    onMapLoaded = { mapLoaded = true },
                    onFind = { entry = Entry.FILTER },
                    onCreate = { enterRoom(Entry.CREATE) },
                    onJoin = { invited = ""; enterRoom(Entry.JOIN) },
                    onSettings = { settingsPage = SettingsPage.MAIN },
                    onResume = viewModel::resume.takeIf { canResume }
                )
                Screen.FILTER -> {
                    BackHandler(onBack = backFromEntry)
                    LaunchedEffect(meal, allergies, areas) {
                        if (areas.isNotEmpty()) viewModel.prewarm(meal.code, allergies, areas.ids())
                    }
                    FilterScreen(
                        meal = meal,
                        onMeal = { meal = it },
                        areas = areas,
                        onAreas = { areas = it; settings.areas = it },
                        prices = prices,
                        onPrices = { prices = it; settings.prices = it },
                        // Still searching while the filter gives way to the first question.
                        searching = loading || session != null,
                        nods = searches,
                        onBack = backFromEntry,
                        onStart = {
                            searches++
                            revealed = emptySet()
                            viewModel.start(meal.code, engine, allergies, language, areas.ids(), prices.levels(), account?.token)
                        }
                    )
                }
                Screen.NAME -> {
                    BackHandler(onBack = backFromEntry)
                    NameScreen(guestName, onBack = backFromEntry, onName = { guestName = it; entry = roomWay })
                }
                Screen.CREATE -> {
                    BackHandler(onBack = backFromEntry)
                    CreateRoomScreen(
                        meal = meal,
                        onMeal = { meal = it },
                        areas = areas,
                        onAreas = { areas = it; settings.areas = it },
                        prices = prices,
                        onPrices = { prices = it; settings.prices = it },
                        roundSeconds = roundSeconds,
                        onRoundSeconds = { roundSeconds = it; settings.roundSeconds = it },
                        busy = roomBusy,
                        onBack = backFromEntry,
                        onCreate = {
                            group.create(
                                account?.token, guestName.takeIf { guest }, allergies, language, meal.code, areas.ids(), prices.levels(), roundSeconds
                            )
                        }
                    )
                }
                Screen.JOIN -> {
                    BackHandler(onBack = backFromEntry)
                    JoinScreen(
                        busy = roomBusy,
                        onJoin = { code -> group.join(account?.token, code, guestName.takeIf { guest }, allergies, language) },
                        onBack = backFromEntry,
                        invited = invited
                    )
                }
                Screen.SETTINGS -> {
                    // Kept while the settings fade out, so they neither blank nor jump to their first page.
                    var shownPage by remember { mutableStateOf(SettingsPage.MAIN) }
                    settingsPage?.let { shownPage = it }
                    Settings(
                        page = shownPage,
                        onPage = { settingsPage = it },
                        accounts = accounts,
                        google = google,
                        allergies = allergies,
                        onAllergies = { allergies = it; allergyStore.allergies = it },
                        engine = engine,
                        onEngine = { engine = it; settings.engine = it },
                        onReset = askReset
                    )
                }
                Screen.QUESTION -> if (current != null) {
                    QuestionScreen(
                        session = current,
                        loading = loading,
                        reason = reasons[current.step.proposalId],
                        reasonWriting = current.step.proposalId in reasons && reasons[current.step.proposalId] == null,
                        onAnswer = viewModel::answer,
                        onBack = { if (current.canUndo) viewModel.undo() else viewModel.startOver() },
                        onRecommendNow = viewModel::recommendNow,
                        onHome = goHome,
                        onRevealed = { current.step.proposalId?.let { revealed = revealed + it } }
                    )
                }
                Screen.RESULT -> if (current != null) {
                    BackHandler { viewModel.undo() }
                    // The stars show once the account's bookmarks are known; a failed load is tried again at the next result.
                    LaunchedEffect(account?.token, current) { if (account != null && bookmarks == null) accounts.loadBookmarks() }
                    ResultScreen(
                        session = current,
                        shown = shownSteps,
                        menus = menus,
                        loading = loading,
                        leaving = transition.targetState == EnterExitState.PostExit,
                        onBack = viewModel::undo,
                        onHome = goHome,
                        onMore = { viewModel.feedback(accepted = false) },
                        onMenu = viewModel::menu,
                        bookmarked = bookmarks?.takeIf { account != null },
                        onBookmark = { restaurant ->
                            // Only a save the server kept tells the log, for the session on screen at the tap;
                            // removing a bookmark is not choosing a place.
                            val sessionId = current.sessionId
                            accounts.toggleBookmark(restaurant) { viewModel.track(EventRequest.BOOKMARK, restaurant, sessionId) }
                        },
                        onDirections = { viewModel.track(EventRequest.DIRECTIONS, it) }
                    )
                }
                Screen.LOBBY -> shownRoom?.let {
                    BackHandler(onBack = group::leave)
                    LobbyScreen(it, roomBusy, onStart = group::start, onLeave = group::leave, onAddBot = group::addBot)
                }
                Screen.GROUP_QUESTION -> shownRoom?.let {
                    BackHandler(onBack = askToLeave)
                    GroupQuestionScreen(it, roomBusy, group::answer, askToLeave, onRevealed = { roomRevealed = it.code })
                }
                Screen.GROUP_RESULT -> shownRoom?.let {
                    BackHandler(onBack = askToLeave)
                    GroupResultScreen(
                        it, roomBusy,
                        leaving = transition.targetState == EnterExitState.PostExit,
                        onVote = group::vote,
                        onDecide = { pick -> deciding = pick },
                        onAnother = group::another,
                        onHome = askToLeave
                    )
                }
                Screen.GROUP_NONE -> {
                    BackHandler(onBack = group::leave)
                    ProblemScreen(
                        stringResource(R.string.group_error_unavailable), ProblemButton.HOME,
                        onButton = group::leave, onBack = group::leave, onHome = group::leave
                    )
                }
                Screen.GROUP_DECIDED -> shownRoom?.let {
                    val heard = { announced = it.code }
                    BackHandler(onBack = heard)
                    DecidedScreen(it.picks.orEmpty()[it.decided ?: 0].restaurant, onContinue = heard)
                }
                Screen.UNAVAILABLE -> if (current != null) {
                    val back = { if (current.canUndo) viewModel.undo() else viewModel.startOver() }
                    BackHandler(onBack = back)
                    UnavailableScreen(
                        current, hasAllergies = allergies.isNotEmpty(), priced = prices.size < Price.entries.size, onBack = back, onHome = goHome
                    )
                }
            }
        } }

        // Asking before deciding or leaving covers the screen under it, which keeps its state.
        val decidePick = deciding.takeIf { screen == Screen.GROUP_RESULT && room?.decided == null }
        Cover(decidePick) { pick ->
            val back = { deciding = null }
            BackHandler(onBack = back)
            room?.picks?.getOrNull(pick)?.let { DecideScreen(it.restaurant, roomBusy, onBack = back, onDecide = { group.decide(pick) }) }
        }
        Cover(Unit.takeIf { confirmLeave && room != null && room?.status != RoomState.LOBBY }) {
            val stay = { confirmLeave = false }
            BackHandler(onBack = stay)
            LeaveRoomScreen(onLeave = { confirmLeave = false; group.leave() }, onStay = stay)
        }

        // A failed request covers the screen until it is retried or put away; the room's first.
        val roomProblem = roomError?.takeIf { problemButton(it.message) != null }
        val problem = roomProblem ?: error?.takeIf { problemButton(it.message) != null }
        Cover(problem) { shownProblem ->
            val fromRoom = shownProblem == roomProblem
            val dismiss = { if (fromRoom) group.clearError() else viewModel.clearError() }
            val home = {
                if (fromRoom) {
                    group.clearError()
                    if (room != null) group.leave() else entry = Entry.HOME
                } else goHome()
            }
            BackHandler(onBack = dismiss)
            val button = problemButton(shownProblem.message) ?: ProblemButton.BACK
            ProblemScreen(
                stringResource(shownProblem.message),
                button,
                onButton = {
                    when (button) {
                        ProblemButton.RETRY -> if (fromRoom) group.retry() else viewModel.retry()
                        ProblemButton.BACK -> dismiss()
                        ProblemButton.HOME -> home()
                    }
                },
                onBack = dismiss,
                onHome = home
            )
        }
        // Becoming the host is news, not a problem: it shows for a moment over the screen.
        Notice(roomError?.takeIf { problemButton(it.message) == null }, Modifier.align(Alignment.TopCenter))
        Splash(splashing, ready = screen != Screen.HOME || mapLoaded, onDone = { splashing = false })
    }
}

/**
 * The settings' [page] and the pages it opens with [onPage], each fading into the next. A guest
 * who opens a saved list logs in first and then sees it; signing out leaves the account's pages.
 * A saved restaurant opens on its own map, at the place the server gives (campus with no pin when none).
 */
@Composable
private fun Settings(
    page: SettingsPage,
    onPage: (SettingsPage?) -> Unit,
    accounts: AccountViewModel,
    google: GoogleTokenSource,
    allergies: List<Allergen>,
    onAllergies: (List<Allergen>) -> Unit,
    engine: String,
    onEngine: (String) -> Unit,
    onReset: () -> Unit
) {
    val account by accounts.account.observeAsState()
    val busy by accounts.busy.observeAsState(false)
    val error by accounts.error.observeAsState()
    val bookmarks by accounts.bookmarks.observeAsState()
    val history by accounts.history.observeAsState()
    val failed by accounts.savedFailed.observeAsState(false)
    val cleared by accounts.cleared.observeAsState(emptyMap())
    // Google's account picker opens over the activity.
    val context = LocalContext.current
    val googleToken: suspend () -> String? = { google.idToken(context) }
    // Where a guest was headed when the login page opened.
    var afterLogIn by rememberSaveable { mutableStateOf(SettingsPage.MAIN) }
    // The saved restaurant on the place page.
    var place by remember { mutableStateOf<SavedPlace?>(null) }
    val openPlace = { opened: SavedPlace ->
        if (bookmarks == null) accounts.loadBookmarks()
        place = opened
        onPage(SettingsPage.PLACE)
    }
    val korean = shownLanguage() == "ko"

    val open = { next: SettingsPage ->
        accounts.clearError()
        if (account == null && next in AccountPages) {
            afterLogIn = next
            onPage(SettingsPage.LOGIN)
        } else {
            when (next) {
                SettingsPage.LOGIN -> afterLogIn = SettingsPage.MAIN
                SettingsPage.BOOKMARKS -> accounts.loadBookmarks()
                SettingsPage.HISTORY -> accounts.loadHistory()
                SettingsPage.DEVELOPER -> accounts.forgetCleared()
                else -> Unit
            }
            onPage(next)
        }
    }
    val back = {
        accounts.clearError()
        onPage(
            when (page) {
                SettingsPage.MAIN -> null
                SettingsPage.PLACE -> if (place?.list == SavedList.BOOKMARKS) SettingsPage.BOOKMARKS else SettingsPage.HISTORY
                else -> SettingsPage.MAIN
            }
        )
    }
    LaunchedEffect(account != null) {
        if (account != null && page == SettingsPage.LOGIN) open(afterLogIn)
        if (account == null && page in AccountPages) onPage(SettingsPage.MAIN)
    }
    // The place is not kept when the app is recreated: back to its list.
    LaunchedEffect(page) { if (page == SettingsPage.PLACE && place == null) onPage(SettingsPage.MAIN) }
    BackHandler(onBack = back)

    AnimatedContent(page, transitionSpec = { quickFade() }, label = "settings") { shown ->
        when (shown) {
            SettingsPage.MAIN -> SettingsScreen(
                account = account,
                allergies = allergies,
                engine = engine,
                onAccount = { open(if (account == null) SettingsPage.LOGIN else SettingsPage.ACCOUNT) },
                onPage = open,
                onBack = back
            )
            SettingsPage.LOGIN -> LoginScreen(
                busy = busy,
                error = error,
                onLogIn = accounts::logIn,
                onSignUp = accounts::signUp,
                onGoogle = { accounts.google(googleToken) }.takeIf { BuildConfig.HAS_GOOGLE_SIGN_IN },
                onModeChange = accounts::clearError,
                onBack = back
            )
            SettingsPage.ACCOUNT -> account?.let {
                AccountScreen(
                    account = it,
                    error = error,
                    onLinkGoogle = { accounts.linkGoogle(googleToken) }.takeIf { BuildConfig.HAS_GOOGLE_SIGN_IN },
                    onLogOut = accounts::logOut,
                    onBack = back
                )
            }
            SettingsPage.BOOKMARKS -> SavedScreen(
                SavedList.BOOKMARKS, bookmarks, ::bookmarkRow, failed, accounts::loadBookmarks,
                onOpen = { openPlace(bookmarkPlace(it)) }, onBack = back
            )
            SettingsPage.HISTORY -> SavedScreen(
                SavedList.HISTORY, history, { historyRow(it, korean) }, failed, accounts::loadHistory,
                onOpen = { openPlace(historyPlace(it)) },
                onBack = back
            )
            SettingsPage.PLACE -> place?.let {
                PlaceScreen(
                    restaurant = it.restaurant,
                    title = it.title,
                    lines = it.lines,
                    point = it.point,
                    bookmarked = bookmarks?.any { saved -> saved.restaurant == it.restaurant },
                    onBookmark = { accounts.toggleBookmark(it.restaurant) },
                    onBack = back
                )
            }
            SettingsPage.ALLERGIES -> AllergySettingsScreen(allergies, onAllergies, back)
            SettingsPage.RECOMMENDATION -> RecommendationSettingsScreen(engine, onEngine, back)
            SettingsPage.LANGUAGE -> LanguageSettingsScreen(back)
            SettingsPage.DEVELOPER -> DeveloperScreen(
                signedIn = account != null,
                cleared = cleared,
                onClear = accounts::clear,
                onReset = onReset,
                onBack = back
            )
        }
    }
}

/**
 * A first-launch [step] after the greeting: [content] gets Back (also the system's) to the step
 * before and the way on to the next. Both name their step rather than the current one, so a
 * second tap while the screen fades out does not skip a step.
 */
@Composable
private fun SetupStep(step: Setup, advance: (Setup) -> Unit, content: @Composable (back: () -> Unit, next: () -> Unit) -> Unit) {
    val back = { advance(step.previous) }
    BackHandler(onBack = back)
    content(back) { advance(step.next) }
}

/** [content] for [value] over the whole screen while [value] is set, fading in and out with the last one. */
@Composable
private fun <T : Any> Cover(value: T?, content: @Composable (T) -> Unit) {
    val last = lastNonNull(value)
    AnimatedVisibility(value != null, enter = enter(), exit = fadeOut(tween(180))) {
        ChuriStaged(cover = true) { last?.let { content(it) } }
    }
}

/** The settings' pages that need an account. */
private val AccountPages = setOf(SettingsPage.ACCOUNT, SettingsPage.BOOKMARKS, SettingsPage.HISTORY, SettingsPage.PLACE)

/** A passing note under the top bar, such as becoming the room's host. It stays until the next request. */
@Composable
private fun Notice(note: UiError?, modifier: Modifier = Modifier) {
    val last = lastNonNull(note)
    AnimatedVisibility(note != null, modifier.statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 72.dp), enter = fadeIn(), exit = fadeOut()) {
        val shown = last ?: return@AnimatedVisibility
        Text(
            stringResource(shown.message),
            Modifier
                .clip(BoxShape)
                .background(Palette.SurfaceSoft)
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag("notice"),
            style = Type.Body
        )
    }
}
