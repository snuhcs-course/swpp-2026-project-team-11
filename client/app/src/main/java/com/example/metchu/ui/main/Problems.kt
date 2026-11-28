package com.example.metchu.ui.main

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.example.metchu.R
import com.example.metchu.data.model.SessionState
import com.example.metchu.ui.common.ButtonKind
import com.example.metchu.ui.common.ChuriLayout
import com.example.metchu.ui.common.ChuriScreen
import com.example.metchu.ui.common.MetchuButton
import com.example.metchu.ui.start.Meal

/** What the one button of a problem's screen does. */
enum class ProblemButton {
    /** "Try again": sends the failed request again. */
    RETRY,

    /** "Go back": to the screen under the problem, such as the room code. */
    BACK,

    /** "Go back": home, since there is nothing left to go back to. */
    HOME
}

/**
 * The button of the full screen that a failed request's [message] gets (Figma 05-states), or null
 * for news that needs no screen: becoming the room's host shows as a passing notice instead.
 */
fun problemButton(@StringRes message: Int): ProblemButton? = when (message) {
    R.string.error_no_server, R.string.error_server -> ProblemButton.RETRY
    R.string.error_session_lost, R.string.error_engine_unavailable, R.string.error_area_llm, R.string.group_error_gone -> ProblemButton.HOME
    R.string.group_now_host -> null
    else -> ProblemButton.BACK
}

/**
 * Why a session has nothing to recommend: everything was turned down, or no dish of the meal
 * fits the price ranges ([priced]: not all are picked), the allergies, or there is no menu yet.
 */
@StringRes
fun unavailableMessage(reason: String?, priced: Boolean, hasAllergies: Boolean): Int = when {
    reason != "empty_candidates" -> R.string.unavailable_exhausted
    priced -> R.string.unavailable_no_priced_menu
    hasAllergies -> R.string.unavailable_no_safe_menu
    else -> R.string.unavailable_no_menu
}

/**
 * Churi in the middle saying what went wrong, back and home at the top and one white button at
 * the bottom: "Try again" when [button] is [ProblemButton.RETRY], otherwise "Go back".
 */
@Composable
fun ProblemScreen(say: String, button: ProblemButton, onButton: () -> Unit, onBack: () -> Unit, onHome: () -> Unit, modifier: Modifier = Modifier) {
    ChuriScreen(say, ChuriLayout.CENTRED, modifier.testTag("problem"), onBack = onBack, onHome = onHome) { typed ->
        MetchuButton(
            stringResource(if (button == ProblemButton.RETRY) R.string.retry else R.string.problem_back),
            onButton, Modifier.testTag("problemButton"), kind = ButtonKind.SECONDARY, enabled = typed
        )
    }
}

/** Nothing to recommend: why, for the session's meal, with the way home. */
@Composable
fun UnavailableScreen(session: SessionState, hasAllergies: Boolean, priced: Boolean, onBack: () -> Unit, onHome: () -> Unit) {
    val meal = Meal.of(session.meal)?.let { stringResource(it.label) } ?: stringResource(R.string.meal_any)
    ProblemScreen(
        stringResource(unavailableMessage(session.step.reason, priced, hasAllergies), meal),
        ProblemButton.HOME, onButton = onHome, onBack = onBack, onHome = onHome
    )
}
