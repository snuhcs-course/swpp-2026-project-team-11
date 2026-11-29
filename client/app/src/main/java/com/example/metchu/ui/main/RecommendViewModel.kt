package com.example.metchu.ui.main

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.metchu.R
import com.example.metchu.data.model.Allergen
import com.example.metchu.data.model.MenuDish
import com.example.metchu.data.model.SessionState
import com.example.metchu.data.model.Step
import com.example.metchu.data.network.ApiError
import com.example.metchu.data.network.EventRequest
import com.example.metchu.data.repository.RecommendRepository
import com.example.metchu.data.telemetry.AppTelemetry
import com.example.metchu.data.telemetry.Feature
import com.example.metchu.data.telemetry.Telemetry
import com.example.metchu.data.telemetry.isUnreadableReply
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

/** What went wrong, as a message for the screen that shows it. [canRetry] offers to repeat the failed request. */
data class UiError(@StringRes val message: Int, val canRetry: Boolean)

/** A question the user has answered in this session, newest last. */
data class AnsweredQuestion(val text: String, val answerId: String)

/**
 * Owns the session and the coroutine boundary. The Activity observes LiveData and
 * forwards taps; it never touches Retrofit.
 *
 * [session] is null before a session starts. Every successful call replaces it with
 * the server's state, so the screen is always drawn from the engine's current step.
 * One request runs at a time: taps while [loading] is true are ignored, which is
 * what keeps a double tap from answering the next question by accident.
 *
 * [history] lists the answered questions for the question screen. The server keeps
 * no question texts, so the phone remembers them, and trims the list to the
 * server's `question_count` after every reply so the two never disagree.
 * [shown] lists the guesses this session has proposed, for the result screen.
 * [reasons] holds the latest explanation for each proposal, null while it is being
 * written; changing the answers invalidates that proposal's explanation.
 * [canResume] is true while a session left with [startOver] can be taken up again with
 * [resume]; starting a new session or [forgetParked] forgets it.
 * [menus] holds the dishes of each restaurant asked for in this session, null while
 * they load; a failed request leaves no entry, so asking again retries it.
 * Each action the user takes is counted for [telemetry] as a [Feature] (a retry is not), and a
 * reply the app cannot use is reported as a non-fatal error.
 */
class RecommendViewModel(
    private val repository: RecommendRepository,
    private val telemetry: Telemetry = AppTelemetry.current
) : ViewModel() {

    private val _session = MutableLiveData<SessionState?>(null)
    val session: LiveData<SessionState?> = _session

    private val _loading = MutableLiveData(false)
    val loading: LiveData<Boolean> = _loading

    private val _error = MutableLiveData<UiError?>(null)
    val error: LiveData<UiError?> = _error

    private val _history = MutableLiveData<List<AnsweredQuestion>>(emptyList())
    val history: LiveData<List<AnsweredQuestion>> = _history

    private val _shown = MutableLiveData<List<Step>>(emptyList())
    val shown: LiveData<List<Step>> = _shown

    private data class ReasonContext(val foodId: Int, val answers: List<AnsweredQuestion>)
    private val _reasons = MutableLiveData<Map<String, String?>>(emptyMap())
    val reasons: LiveData<Map<String, String?>> = _reasons
    private val reasonContexts = mutableMapOf<String, ReasonContext>()

    /** A session left for home, kept whole so [resume] shows it as it was. */
    private data class Parked(
        val session: SessionState,
        val history: List<AnsweredQuestion>,
        val shown: List<Step>,
        val reasons: Map<String, String?>,
        val contexts: Map<String, ReasonContext>
    )
    private var parked: Parked? = null
    private val _canResume = MutableLiveData(false)
    val canResume: LiveData<Boolean> = _canResume

    private val _menus = MutableLiveData<Map<String, List<MenuDish>?>>(emptyMap())
    val menus: LiveData<Map<String, List<MenuDish>?>> = _menus

    private var lastRequest: (suspend () -> SessionState)? = null
    private var lastAnswered: AnsweredQuestion? = null

    /**
     * [meal] is "BR", "LU", "DN" or null for the whole day. [engine] is one of the
     * Engine IDs, or null for the server's default. [areas] are where the user picked to eat,
     * Area IDs. No dish with one of [allergies] is proposed. [language] ("en" or "ko") is the language of every
     * text the server sends. With [priceLevels] (1 to 3 ₩ signs each) only dishes in one of those price
     * ranges are proposed. With the signed-in account's [token] the server keeps the dishes
     * proposed in the account's history.
     */
    fun start(
        meal: String?,
        engine: String? = null,
        allergies: List<Allergen> = emptyList(),
        language: String? = null,
        areas: List<String>? = null,
        priceLevels: List<Int>? = null,
        token: String? = null
    ) {
        if (_loading.value == true) return
        forgetSession()
        park(null)
        val choices = mapOf(
            "engine" to (engine ?: "default"), "meal" to (meal ?: "day"),
            "areas" to areas.orEmpty().sorted().joinToString(","),
            "prices" to (priceLevels?.sorted()?.joinToString(",") ?: "any"), "signed_in" to (token != null).toString()
        )
        request(feature = Feature.SOLO_START, params = choices) {
            repository.createSession(meal, engine, allergies, language, areas, priceLevels, token)
        }
    }

    /**
     * Lets the server build what a session with these fields reads, so [start] does not wait
     * for it. It runs beside other requests, and a failure only means Start does the work.
     */
    fun prewarm(meal: String?, allergies: List<Allergen>, areas: List<String>?) {
        viewModelScope.launch {
            try {
                repository.prewarm(meal, allergies, areas)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "prewarm failed", e)
            }
        }
    }

    /**
     * Answers the current question if it is still [asked]: the question screen holds a
     * picked answer for a moment, and Back can move the session on meanwhile.
     */
    fun answer(answerId: String, asked: Step) {
        val current = _session.value ?: return
        if (current.step != asked) return
        val questionId = current.step.questionId ?: return
        request(
            answered = AnsweredQuestion(current.step.text, answerId), feature = Feature.SOLO_ANSWER,
            params = mapOf("answer" to answerId, "answered" to current.step.questionCount.toString())
        ) {
            repository.answer(current.sessionId, questionId, answerId)
        }
    }

    fun feedback(accepted: Boolean) {
        val current = _session.value ?: return
        val guessId = current.step.guessId ?: return
        // The app never accepts a guess: directions, a map or a bookmark show a choice instead.
        request(feature = Feature.SOLO_FIND_ANOTHER.takeUnless { accepted }) {
            repository.feedback(current.sessionId, guessId, accepted)
        }
    }

    fun recommendNow() {
        val current = _session.value ?: return
        request(feature = Feature.SOLO_RECOMMEND_NOW, params = mapOf("answered" to current.step.questionCount.toString())) {
            repository.recommendNow(current.sessionId)
        }
    }

    /**
     * The server cannot tell a repeated undo from a second one: sent twice, it goes
     * back two steps. If the reply to an undo is lost the server may already have
     * gone back, so Try again first reads the state and sends undo again only when
     * the server is still on the step this screen shows.
     */
    fun undo() {
        val current = _session.value ?: return
        request(retry = {
            val now = repository.state(current.sessionId)
            if (now != current) now else repository.undo(current.sessionId)
        }, feature = Feature.SOLO_UNDO) { repository.undo(current.sessionId) }
    }

    /**
     * Returns to the question at [index] in [history] by undoing one step at a time
     * until the server is back on it. Try again first reads where the server is.
     */
    fun revisit(index: Int) {
        val current = _session.value ?: return
        val walkBack: suspend (SessionState) -> SessionState = { from ->
            var state = from
            while (state.canUndo && !(state.step.type == Step.QUESTION && state.step.questionCount <= index)) {
                state = repository.undo(state.sessionId)
            }
            state
        }
        request(retry = { walkBack(repository.state(current.sessionId)) }, feature = Feature.SOLO_REVISIT) {
            walkBack(current)
        }
    }

    /**
     * Leaves the session for home or the filter. A session with an answer or a
     * proposal in it is kept for [resume], in case home was tapped by mistake.
     */
    fun startOver() {
        if (_loading.value == true) return
        val left = _session.value
        left?.let {
            send(it.sessionId, EventRequest.HOME)
            telemetry.feature(Feature.SOLO_HOME, mapOf("step" to it.step.type))
        }
        park(left?.takeIf { it.step.type == Step.GUESS || it.step.type == Step.RECOMMENDATION || it.step.type == Step.QUESTION && it.step.questionCount > 0 }?.let {
            Parked(it, _history.value.orEmpty(), _shown.value.orEmpty(), _reasons.value.orEmpty(), reasonContexts.toMap())
        })
        _session.value = null
        _error.value = null
        forgetSession()
        lastRequest = null
    }

    /** Shows the session [startOver] left, as it was. */
    fun resume() {
        val left = parked ?: return
        if (_loading.value == true) return
        park(null)
        _history.value = left.history
        _shown.value = left.shown
        _reasons.value = left.reasons
        reasonContexts.putAll(left.contexts)
        _session.value = left.session
        send(left.session.sessionId, EventRequest.RESUME)
        telemetry.feature(Feature.SOLO_RESUME)
    }

    /**
     * Tells the server's interaction log what the user did in the app with the session on screen,
     * or with [sessionId] when the event comes later than the tap (a bookmark the server saved): an
     * [EventRequest] name, with the [restaurant] for directions and a bookmark. Without a session it
     * sends nothing. It runs beside other requests and never shows an error or [loading]: a lost
     * event only leaves a gap in the log.
     */
    fun track(event: String, restaurant: String? = null, sessionId: String? = _session.value?.sessionId) {
        send(sessionId ?: return, event, restaurant)
        // Opened directions are counted where they open (PlaceActions), on every screen.
        if (event == EventRequest.BOOKMARK) telemetry.feature(Feature.BOOKMARK_ADD)
    }

    private fun send(sessionId: String, event: String, restaurant: String? = null) {
        viewModelScope.launch {
            try {
                repository.event(sessionId, event, restaurant)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "event not logged", e)
            }
        }
    }

    /** Forgets the session [startOver] left, so it can no longer be resumed. */
    fun forgetParked() = park(null)

    private fun park(left: Parked?) {
        parked = left
        _canResume.value = left != null
    }

    fun retry() {
        lastRequest?.let { request(answered = lastAnswered, call = it) }
    }

    /** Puts an error away without retrying, back to the screen it covered. */
    fun clearError() {
        _error.value = null
    }

    /**
     * [retry] is what Try again runs if [call] fails; by default [call] itself.
     * [answered] joins the history if the reply moves past the question.
     */
    private fun request(
        retry: (suspend () -> SessionState)? = null,
        answered: AnsweredQuestion? = null,
        feature: String? = null,
        params: Map<String, String> = emptyMap(),
        call: suspend () -> SessionState
    ) {
        if (_loading.value == true) return
        feature?.let { telemetry.feature(it, params) }
        lastRequest = retry ?: call
        lastAnswered = answered
        viewModelScope.launch {
            _loading.value = true
            _error.value = null
            try {
                show(call(), answered)
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                Log.e(TAG, "request rejected: ${e.code()}", e)
                handleHttpError(e)
            } catch (e: IOException) {
                if (e.isUnreadableReply()) unusable(e) else {
                    Log.e(TAG, "request failed", e)
                    _error.value = UiError(R.string.error_no_server, canRetry = true)
                }
            } catch (e: Exception) {
                // For example a reply whose fields are not what this app expects.
                unusable(e)
            } finally {
                _loading.value = false
            }
        }
    }

    private fun handleHttpError(e: HttpException) {
        val body = repository.errorBody(e)
        when {
            // The server moved on (for example an answer whose reply was lost, sent again):
            // show the step it is actually on, with the answer if it was recorded.
            e.code() == 409 && body?.state != null -> show(body.state, lastAnswered)
            // The server restarted and forgot the session.
            e.code() == 404 -> {
                lastRequest = null
                _session.value = null
                forgetSession()
                _error.value = UiError(R.string.error_session_lost, canRetry = false)
            }
            e.code() == 400 && body?.error?.code == ApiError.AREA_LLM_UNSUPPORTED && _session.value == null -> {
                lastRequest = null
                _error.value = UiError(R.string.error_area_llm, canRetry = false)
            }
            // An older API can reject a new engine ID at session creation.
            e.code() == 400 && body?.error?.code == ApiError.INVALID_REQUEST && _session.value == null -> {
                lastRequest = null
                _error.value = UiError(R.string.error_session_settings, canRetry = false)
            }
            // Missing engine configuration or incompatible catalogue features.
            e.code() == 503 && body?.error?.code == ApiError.ENGINE_UNAVAILABLE -> {
                lastRequest = null
                _error.value = UiError(R.string.error_engine_unavailable, canRetry = false)
            }
            // Cloudflare answers 530 when nothing is behind a tunnel (serve_public stopped).
            e.code() == 530 -> _error.value = UiError(R.string.error_no_server, canRetry = true)
            else -> _error.value = UiError(R.string.error_server, canRetry = true)
        }
    }

    private fun show(state: SessionState, answered: AnsweredQuestion? = null) {
        _history.value = (_history.value.orEmpty() + listOfNotNull(answered)).take(state.step.questionCount)
        if (state.step.type == Step.GUESS) {
            val shown = _shown.value.orEmpty()
            _shown.value = if (shown.none { it.guessId == state.step.guessId }) shown + state.step
                else shown.map { if (it.guessId == state.step.guessId) state.step else it }
        }
        _session.value = state
        val proposal = state.step.proposalId ?: return
        val food = state.step.food ?: return
        val context = ReasonContext(food.foodId, _history.value.orEmpty())
        if (reasonContexts[proposal] == context) return
        reasonContexts[proposal] = context
        _reasons.value = _reasons.value.orEmpty() + (proposal to null)
        explain(state.sessionId, proposal, context)
    }

    private fun explain(sessionId: String, proposal: String, context: ReasonContext) {
        viewModelScope.launch {
            try {
                val reason = repository.reason(sessionId)
                if (current(sessionId, proposal, context)) {
                    _reasons.value = if (reason.foodId == context.foodId) _reasons.value.orEmpty() + (proposal to reason.reason)
                        else _reasons.value.orEmpty() - proposal
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "no reason for the dish", e)
                if (current(sessionId, proposal, context)) _reasons.value = _reasons.value.orEmpty() - proposal
            }
        }
    }

    /** A reply the server sent but this app cannot use: shown as a server error, reported as non-fatal. */
    private fun unusable(e: Exception) {
        Log.e(TAG, "unusable reply", e)
        telemetry.error(e)
        _error.value = UiError(R.string.error_server, canRetry = true)
    }

    /**
     * Loads what [restaurant] serves, unless it is loaded or loading. Runs beside other requests.
     * Opening a menu is counted where it opens (PlaceActions), on every screen.
     */
    fun menu(restaurant: String) {
        val sessionId = _session.value?.sessionId ?: return
        if (restaurant in _menus.value.orEmpty()) return
        _menus.value = _menus.value.orEmpty() + (restaurant to null)
        viewModelScope.launch {
            val dishes = try {
                repository.menu(sessionId, restaurant)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "no menu for the restaurant", e)
                null
            }
            if (_session.value?.sessionId != sessionId) return@launch
            _menus.value = if (dishes != null) _menus.value.orEmpty() + (restaurant to dishes)
                else _menus.value.orEmpty() - restaurant
        }
    }

    private fun current(sessionId: String, proposal: String, context: ReasonContext) =
        _session.value?.sessionId == sessionId && reasonContexts[proposal] === context

    private fun forgetSession() {
        _history.value = emptyList()
        _shown.value = emptyList()
        _reasons.value = emptyMap()
        reasonContexts.clear()
        _menus.value = emptyMap()
    }

    private companion object {
        const val TAG = "RecommendViewModel"
    }
}

/** Supplies the repository dependency when Android creates the ViewModel. */
class RecommendViewModelFactory(
    private val repository: RecommendRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(RecommendViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return RecommendViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
