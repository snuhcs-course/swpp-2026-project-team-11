package com.example.metchu.ui.group

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.example.metchu.R
import com.example.metchu.ui.common.ButtonKind
import com.example.metchu.ui.common.ChuriLayout
import com.example.metchu.ui.common.ChuriScreen
import com.example.metchu.ui.common.MetchuButton
import com.example.metchu.ui.common.boldened
import com.example.metchu.ui.common.takesEuro
import com.example.metchu.ui.result.placeName

/*
 * The room's full-screen questions and news, with Churi in the middle (Figma 04-result, group
 * result · 결정 확인 and 결정 알림): no dialogs.
 */

/** The host asks before deciding on [restaurant]: "Go back" ([onBack], also the bar's back) or "Decide" ([onDecide]). */
@Composable
fun DecideScreen(restaurant: String, busy: Boolean, onBack: () -> Unit, onDecide: () -> Unit) {
    val name = placeName(restaurant)
    val say = stringResource(if (takesEuro(name)) R.string.group_decide_ask_euro else R.string.group_decide_ask_ro, name)
    ChuriScreen(boldened(say, name), ChuriLayout.CENTRED, Modifier.testTag("decideAsk"), onBack = onBack) { typed ->
        MetchuButton(stringResource(R.string.problem_back), onBack, Modifier.testTag("decideBack"), kind = ButtonKind.SECONDARY)
        MetchuButton(stringResource(R.string.group_decide_confirm), onDecide, Modifier.testTag("decideConfirm"), enabled = typed, busy = busy)
    }
}

/** Every phone hears where the room is going once the host decides; Continue shows that restaurant. */
@Composable
fun DecidedScreen(restaurant: String, onContinue: () -> Unit) {
    val name = placeName(restaurant)
    val say = stringResource(if (takesEuro(name)) R.string.group_decided_euro else R.string.group_decided_ro, name)
    ChuriScreen(boldened(say, name), ChuriLayout.CENTRED, Modifier.testTag("decidedNews")) { typed ->
        MetchuButton(stringResource(R.string.intro_continue), onContinue, Modifier.testTag("continue"), enabled = typed)
    }
}

/** Asks before leaving a room whose questions have started, since nobody can come back into it. */
@Composable
fun LeaveRoomScreen(onLeave: () -> Unit, onStay: () -> Unit) {
    ChuriScreen(stringResource(R.string.group_leave_ask), ChuriLayout.CENTRED, Modifier.testTag("leaveAsk"), onBack = onStay) { typed ->
        MetchuButton(stringResource(R.string.group_leave_confirm), onLeave, Modifier.testTag("leaveConfirm"), kind = ButtonKind.SECONDARY)
        MetchuButton(stringResource(R.string.group_leave_stay), onStay, Modifier.testTag("leaveStay"), enabled = typed)
    }
}
