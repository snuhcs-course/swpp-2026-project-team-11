package com.example.metchu.data.telemetry

/**
 * What the app reports about itself for the beta (client/README.md, "Telemetry"):
 * - each use of a feature ([feature]), counted by name, which is also a line in the crash
 *   report's log, so a crash shows the steps before it;
 * - each server request's round trip ([request]), the response time;
 * - errors the app recovered from ([error]).
 *
 * Crashes and ANRs are caught by the SDK itself. [None] reports nothing: builds without the
 * Firebase project's google-services.json, and tests. Nothing personal goes in: no names,
 * typed text, allergies, positions or tokens.
 */
interface Telemetry {
    /** One use of the feature [name] (one of [Feature]), with a few non-personal [params]. */
    fun feature(name: String, params: Map<String, String> = emptyMap())

    /** Starts timing a [method] request to [url]; the reply finishes it, or a failure with no code. */
    fun request(method: String, url: String): Request

    /**
     * An unexpected error the app recovered from, sent with the crash reports as a non-fatal one.
     * Only its types and stack go out ([ReportedError]): a message can hold text from a reply.
     */
    fun error(error: Throwable)

    /** A request being timed. */
    fun interface Request {
        /** [code] is null when no reply came; sizes are in bytes, -1 when unknown. */
        fun finish(code: Int?, requestBytes: Long, responseBytes: Long)
    }

    object None : Telemetry {
        private val untimed = Request { _, _, _ -> }
        override fun feature(name: String, params: Map<String, String>) = Unit
        override fun request(method: String, url: String) = untimed
        override fun error(error: Throwable) = Unit
    }
}

/**
 * What a non-fatal report keeps of [error]: the types along its cause chain as the message, and its
 * stack. The original messages and causes stay on the phone, as they can hold a reply's raw values.
 */
class ReportedError(error: Throwable) : Exception(
    generateSequence(error) { it.cause }.take(5).joinToString(" <- ") { it.javaClass.name }
) {
    init {
        stackTrace = error.stackTrace
    }
}

/**
 * Whether [this] is a reply the app could not read (JSON cut short or malformed), not a network
 * failure, although both are IOExceptions.
 */
fun Throwable.isUnreadableReply(): Boolean =
    this is com.google.gson.stream.MalformedJsonException || this is java.io.EOFException

/** The telemetry the running app reports to; MainActivity sets it before anything else runs. */
object AppTelemetry {
    @Volatile
    var current: Telemetry = Telemetry.None
}

/**
 * The features counted, as Firebase Analytics event names (lower case, at most 40 characters).
 * `solo_*` are the one-phone questions, `room_*` the group's, `account_*` signing in and out.
 */
object Feature {
    const val SOLO_START = "solo_start"
    const val SOLO_ANSWER = "solo_answer"
    const val SOLO_RECOMMEND_NOW = "solo_recommend_now"
    const val SOLO_FIND_ANOTHER = "solo_find_another"
    const val SOLO_UNDO = "solo_undo"
    const val SOLO_REVISIT = "solo_revisit"
    const val SOLO_HOME = "solo_home"
    const val SOLO_RESUME = "solo_resume"
    const val MENU_OPEN = "menu_open"
    const val DIRECTIONS_OPEN = "directions_open"
    const val MAP_OPEN = "map_open"
    const val BOOKMARK_ADD = "bookmark_add"
    const val ROOM_CREATE = "room_create"
    const val ROOM_JOIN = "room_join"
    const val ROOM_START = "room_start"
    const val ROOM_ANSWER = "room_answer"
    const val ROOM_RECOMMEND_NOW = "room_recommend_now"
    const val ROOM_FIND_ANOTHER = "room_find_another"
    const val ROOM_VOTE = "room_vote"
    const val ROOM_DECIDE = "room_decide"
    const val ROOM_LEAVE = "room_leave"
    const val ACCOUNT_LOG_IN = "account_log_in"
    const val ACCOUNT_SIGN_UP = "account_sign_up"
    const val ACCOUNT_GOOGLE = "account_google"
    const val ACCOUNT_LOG_OUT = "account_log_out"
    const val SAVED_CLEAR = "saved_clear"
}
