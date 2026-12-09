package com.example.metchu.ui.group

import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.metchu.R
import com.example.metchu.data.model.AnswerId
import com.example.metchu.data.model.Allergen
import com.example.metchu.data.model.RoomState
import com.example.metchu.data.network.ApiError
import com.example.metchu.data.network.RetrofitInstance
import com.example.metchu.data.network.RoomApi
import com.example.metchu.data.repository.Membership
import com.example.metchu.data.repository.RoomRepository
import com.example.metchu.data.repository.RoomStore
import com.example.metchu.data.telemetry.AppTelemetry
import com.example.metchu.data.telemetry.Feature
import com.example.metchu.data.telemetry.Telemetry
import com.example.metchu.data.telemetry.isUnreadableReply
import com.example.metchu.ui.main.AnsweredQuestion
import com.example.metchu.ui.main.UiError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import java.time.LocalDate

/**
 * The group room this phone is in. [room] is null outside one. While in a room the phone
 * asks the server for it every [POLL_MILLIS], since the others' answers, the host's start
 * and the rounds' deadlines all happen elsewhere; it stops once the host has decided.
 *
 * [history] lists the rounds already over, with this member's answer ("not sure" when the
 * time ran out), for the question screen; the server keeps no question texts.
 * [busy] is true while this phone's own request runs, and taps meanwhile are ignored; a
 * vote does not set it, so "Go here" right after one still goes out. Only the reply to this
 * phone's latest request is shown, and a poll is not sent while a request runs nor shown
 * once a newer request has gone out: either may hold the room as it was before.
 * When the host leaves and this member takes over, [error] says so until the next request.
 * Once the room has test bots, this phone's room actions are not counted as feature uses.
 * The room is kept in [store] until this phone leaves it or finds it gone, so [resume] goes back
 * into it after the app was closed.
 */
class GroupViewModel(
    private val repository: RoomRepository,
    private val store: RoomStore,
    private val telemetry: Telemetry = AppTelemetry.current,
    private val today: () -> LocalDate = LocalDate::now
) : ViewModel() {

    private val _room = MutableLiveData<RoomState?>(null)
    val room: LiveData<RoomState?> = _room

    private val _history = MutableLiveData<List<AnsweredQuestion>>(emptyList())
    val history: LiveData<List<AnsweredQuestion>> = _history

    private val _busy = MutableLiveData(false)
    val busy: LiveData<Boolean> = _busy

    private val _error = MutableLiveData<UiError?>(null)
    val error: LiveData<UiError?> = _error

    private var membership: Membership? = null
    /** The answer this phone last sent, with its question ID. */
    private var sent: Pair<String, String>? = null
    private var polling: Job? = null
    /** This phone's requests so far, and how many are still out. */
    private var actions = 0
    private var acting = 0
    /** Sends the request that failed last again, for [retry]. */
    private var failed: (() -> Unit)? = null

    /** [account] is the signed-in account's token; without one, [name] names the member. */
    fun create(
        account: String?,
        name: String?,
        allergies: List<Allergen>,
        language: String,
        meal: String?,
        areas: List<String>,
        priceLevels: List<Int>? = null,
        roundSeconds: Int = RoomApi.DEFAULT_ROUND_SECONDS
    ) = enter(Feature.ROOM_CREATE, mapOf("round_seconds" to roundSeconds.toString(), "signed_in" to (account != null).toString())) {
        repository.create(account, name, allergies, language, meal, areas, priceLevels, roundSeconds)
    }

    fun join(account: String?, code: String, name: String?, allergies: List<Allergen>, language: String) =
        enter(Feature.ROOM_JOIN, mapOf("signed_in" to (account != null).toString())) {
            repository.join(account, code, name, allergies, language)
        }

    /**
     * Like [another], a failed one is not sent again: the bot may have taken a seat already.
     * A test aid, so not counted as a feature use.
     */
    fun addBot() = act(resend = false) { repository.addBot(it) }

    fun start() = act(feature = Feature.ROOM_START) { repository.start(it) }

    fun answer(answerId: String) {
        val question = _room.value?.question ?: return
        act(feature = Feature.ROOM_ANSWER, params = mapOf("answer" to answerId)) {
            // Kept for the history: when this answer ends the round, the reply already holds the next question.
            sent = question.questionId to answerId
            repository.answer(it, question.questionId, answerId)
        }
    }

    fun recommendNow() = act(feature = Feature.ROOM_RECOMMEND_NOW) { repository.recommendNow(it) }

    /**
     * Replaces the restaurants with ones the room has not been shown. A failed one is not sent
     * again: the server may have replaced them already, so [retry] fetches the room instead.
     */
    fun another() = act(resend = false, feature = Feature.ROOM_FIND_ANOTHER) { repository.another(it) }

    fun vote(pick: Int, agree: Boolean) =
        act(blocking = false, feature = Feature.ROOM_VOTE, params = mapOf("agree" to agree.toString())) { repository.vote(it, pick, agree) }

    fun decide(pick: Int) = act(feature = Feature.ROOM_DECIDE) { repository.decide(it, pick) }

    /** Leaves at once on this phone; the server is told on the side. */
    fun leave() {
        val left = membership ?: return
        count(Feature.ROOM_LEAVE, mapOf("status" to (_room.value?.status ?: "unknown")))
        reset()
        viewModelScope.launch {
            try {
                repository.leave(left)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "could not tell the room we left", e)
            }
        }
    }

    fun clearError() {
        _error.value = null
    }

    /**
     * Goes back into the room kept from the last time the app ran, unless this phone is in one.
     * A room that is gone, already decided or from another day is forgotten quietly (and left, so
     * the server knows); any other failure keeps it for the next try.
     */
    fun resume() {
        if (membership != null) return
        val saved = store.membership ?: return
        viewModelScope.launch {
            try {
                val state = repository.state(saved)
                if (membership != null) return@launch
                if (state.decided != null || state.date != today().toString()) {
                    if (store.membership == saved) store.membership = null
                    repository.leave(saved)
                    return@launch
                }
                membership = saved
                show(state)
                poll()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (code(e) in GONE) {
                    if (store.membership == saved) store.membership = null
                } else {
                    Log.w(TAG, "could not go back into the room", e)
                }
            }
        }
    }

    /** Sends the request that failed last again. */
    fun retry() {
        val again = failed ?: return
        failed = null
        again()
    }

    /** [feature] is the feature to count, with [params]; null for a retry. */
    private fun enter(
        feature: String?,
        params: Map<String, String> = emptyMap(),
        request: suspend () -> Pair<Membership, RoomState>
    ) {
        if (_busy.value == true) return
        feature?.let { telemetry.feature(it, params) }
        _busy.value = true
        _error.value = null
        viewModelScope.launch {
            try {
                val (joined, state) = request()
                membership = joined
                store.membership = joined
                _history.value = emptyList()
                show(state)
                poll()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed = { enter(null, request = request) }
                fail(e, code(e))
            } finally {
                _busy.value = false
            }
        }
    }

    /** Counts a room action, unless the room has test bots: their runs stay out of the numbers. */
    private fun count(feature: String, params: Map<String, String>) {
        if ((_room.value?.bots ?: 0) == 0) telemetry.feature(feature, params)
    }

    /** [feature] is the feature to count, with [params]; null for a retry or a refresh. */
    private fun act(
        blocking: Boolean = true,
        resend: Boolean = true,
        feature: String? = null,
        params: Map<String, String> = emptyMap(),
        request: suspend (Membership) -> RoomState
    ) {
        val room = membership ?: return
        if (blocking && _busy.value == true) return
        feature?.let { count(it, params) }
        if (blocking) _busy.value = true
        _error.value = null
        val mine = ++actions
        acting++
        viewModelScope.launch {
            try {
                val state = request(room)
                if (membership == room && actions == mine) show(state)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The room moved on meanwhile (a deadline, another phone): the next poll redraws it.
                val code = code(e)
                if (code != RoomApi.STALE_STEP) {
                    failed = if (resend) {
                        { act(blocking, resend, request = request) }
                    } else {
                        { act { repository.state(it) } }
                    }
                    fail(e, code)
                }
            } finally {
                acting--
                if (blocking) _busy.value = false
            }
        }
    }

    private fun poll() {
        polling?.cancel()
        polling = viewModelScope.launch {
            while (isActive) {
                delay(POLL_MILLIS)
                val room = membership ?: return@launch
                if (_room.value?.decided != null) return@launch
                if (acting > 0) continue
                val seen = actions
                try {
                    val state = repository.state(room)
                    if (membership == room && actions == seen) show(state)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Removed from the room, or the server forgot it: back to the start.
                    if (code(e) in GONE) {
                        reset()
                        _error.value = UiError(R.string.group_error_gone, canRetry = false)
                    } else {
                        Log.w(TAG, "poll failed", e)
                    }
                }
            }
        }
    }

    private fun show(state: RoomState) {
        val before = _room.value
        val asked = before?.question
        if (asked != null && asked.questionId != state.question?.questionId) {
            val mine = before.myAnswer ?: sent?.takeIf { it.first == asked.questionId }?.second
            _history.value = _history.value.orEmpty() + AnsweredQuestion(asked.text, mine ?: AnswerId.UNKNOWN)
        }
        if (before != null && !before.isHost && state.isHost) _error.value = UiError(R.string.group_now_host, canRetry = false)
        _room.value = state
    }

    private fun reset() {
        polling?.cancel()
        membership = null
        store.membership = null
        sent = null
        failed = null
        _room.value = null
        _history.value = emptyList()
        _error.value = null
    }

    private fun fail(e: Exception, code: String?) {
        _error.value = when {
            e is IOException && !e.isUnreadableReply() -> UiError(R.string.error_no_server, canRetry = true)
            else -> when (code) {
                RoomApi.ROOM_NOT_FOUND -> UiError(R.string.group_error_not_found, canRetry = false)
                RoomApi.ROOM_STARTED -> UiError(R.string.group_error_started, canRetry = false)
                RoomApi.ROOM_FULL -> UiError(R.string.group_error_full, canRetry = false)
                RoomApi.TOO_MANY_ATTEMPTS -> UiError(R.string.group_error_attempts, canRetry = false)
                RoomApi.GROUP_UNAVAILABLE -> UiError(R.string.group_error_unavailable, canRetry = false)
                else -> UiError(R.string.error_server, canRetry = true)
            }
        }
        // A reply this app cannot use is reported; a refusal or a network failure is not.
        if (e !is HttpException && (e !is IOException || e.isUnreadableReply())) {
            Log.w(TAG, "room request failed", e)
            telemetry.error(e)
        }
    }

    private fun code(e: Exception): String? = (e as? HttpException)?.response()?.errorBody()?.let { body ->
        try {
            RetrofitInstance.gson.fromJson(body.charStream(), ErrorBody::class.java)?.error?.code
        } catch (_: Exception) {
            null
        }
    }

    private companion object {
        const val TAG = "GroupViewModel"
        const val POLL_MILLIS = 1000L
        val GONE = setOf(RoomApi.ROOM_NOT_FOUND, RoomApi.NOT_MEMBER)
    }
}

/** A room error's body; its 409 state is left to the next poll. */
private data class ErrorBody(val error: ApiError?)

class GroupViewModelFactory(private val repository: RoomRepository, private val store: RoomStore) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(GroupViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return GroupViewModel(repository, store) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
