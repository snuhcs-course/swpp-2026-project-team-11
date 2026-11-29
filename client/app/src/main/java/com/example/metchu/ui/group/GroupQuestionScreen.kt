package com.example.metchu.ui.group

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metchu.R
import com.example.metchu.data.model.RoomMember
import com.example.metchu.data.model.RoomPick
import com.example.metchu.data.model.RoomState
import com.example.metchu.ui.common.COLOR_FADE_MS
import com.example.metchu.ui.common.MetchuButton
import com.example.metchu.ui.common.NavButton
import com.example.metchu.ui.common.ThinIcons
import com.example.metchu.ui.common.TopBar
import com.example.metchu.ui.common.boldened
import com.example.metchu.ui.common.endsInConsonant
import com.example.metchu.ui.common.fadingColor
import com.example.metchu.ui.question.AnswerLabel
import com.example.metchu.ui.question.AnswerSlider
import com.example.metchu.ui.question.LabelStyle
import com.example.metchu.ui.question.Phase
import com.example.metchu.ui.question.ProgressHeader
import com.example.metchu.ui.question.SessionStage
import com.example.metchu.ui.question.captionFor
import com.example.metchu.ui.question.phaseText
import com.example.metchu.ui.question.rememberReveal
import com.example.metchu.ui.result.placeName
import com.example.metchu.ui.theme.Palette
import com.example.metchu.ui.theme.Type
import kotlin.math.ceil
import kotlinx.coroutines.delay

/**
 * Everyone's question of this round in Churi's bubble (Figma group qna), the members over it
 * with a check once they have answered (never what), and the seconds left for this phone's
 * answer under Churi. Continue sends the answer picked, which is final; the screen then waits for
 * the others. Silence when the time is up counts as "not sure". In the last seconds the phone
 * ticks once.
 *
 * Once the room has found its restaurants the question fades and Churi, surprised, names them
 * and says why (group result · 안내 1, 2); Continue on that opens the restaurants ([onRevealed]).
 * There is no going back in a room: home leaves it ([onLeave]).
 */
@Composable
fun GroupQuestionScreen(room: RoomState, busy: Boolean, onAnswer: (String) -> Unit, onLeave: () -> Unit, onRevealed: () -> Unit) {
    val picks = room.picks.orEmpty()
    val found = room.status == RoomState.DONE && picks.isNotEmpty()
    var question by remember { mutableStateOf(room.question) }
    room.question?.let { question = it }
    val asked = question
    val reveal = rememberReveal(room.code.takeIf { found })
    val phase = reveal.phase
    var nods by remember { mutableIntStateOf(0) }
    var selected by remember(asked?.questionId) { mutableStateOf<String?>(null) }
    val answered = room.myAnswer != null
    val left = rememberSecondsLeft(asked?.questionId, room.secondsLeft)
    val seconds = ceil(left).toInt()

    val haptics = LocalHapticFeedback.current
    val urgent = phase == Phase.ASK && !answered && seconds in 1..URGENT_SECONDS
    LaunchedEffect(asked?.questionId, urgent) { if (urgent) haptics.performHapticFeedback(HapticFeedbackType.LongPress) }
    val view = LocalView.current

    val say = when (phase) {
        Phase.ASK, Phase.HUSH -> AnnotatedString(asked?.text.orEmpty())
        Phase.NAME -> {
            val names = newestPicks(picks).map { placeName(it.restaurant) }
            val caption = stringResource(captionFor(room.meal))
            boldened(
                when (names.size) {
                    1 -> stringResource(R.string.group_intro_one, caption, names[0])
                    else -> stringResource(orIntro(names[0]), caption, names[0], names[1])
                },
                *names.toTypedArray()
            )
        }
        Phase.REASON -> AnnotatedString(stringResource(reasonFor(newestPicks(picks).first())))
    }
    var typed by remember(say) { mutableStateOf(false) }

    SessionStage(
        phase = phase,
        say = say,
        surprised = reveal.surprised,
        nods = nods,
        onTyped = { typed = true },
        top = { askAlpha ->
            TopBar(
                end = { NavButton(ThinIcons.Home, stringResource(R.string.group_leave), onLeave, Modifier.testTag("leave")) },
                center = {
                    val fill = room.round.toFloat() / room.maxRounds
                    ProgressHeader(
                        fill,
                        stringResource(R.string.group_progress, room.round + 1, room.maxRounds, stringResource(phaseText(fill))),
                        Modifier.alpha(askAlpha)
                    )
                }
            )
        },
        above = { MemberChips(room, Modifier.padding(bottom = 16.dp)) },
        under = {
            val shown = room.myAnswer ?: selected
            // The seconds left fade into the answer once one is picked, and back for the next question.
            Crossfade(shown == null, animationSpec = tween(COLOR_FADE_MS), label = "under") { counting ->
                if (!counting) AnswerLabel(shown)
                else Text(
                    stringResource(R.string.group_answer_within, seconds),
                    Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.testTag("secondsLeft"),
                    style = LabelStyle, color = Palette.Accent, textAlign = TextAlign.Center
                )
            }
        },
        controls = {
            AnswerSlider(
                asked?.questionId.orEmpty(),
                asked?.options.orEmpty().map { it.id }.toSet(),
                room.myAnswer ?: selected,
                enabled = phase == Phase.ASK && !answered && !busy,
                onSelect = { selected = it }
            )
        },
        button = {
            val answer = selected
            MetchuButton(
                stringResource(if (answered && phase == Phase.ASK) R.string.group_waiting else R.string.intro_continue),
                {
                    when (phase) {
                        Phase.ASK -> if (answer != null) {
                            nods++
                            view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS)
                            onAnswer(answer)
                        }
                        Phase.NAME -> reveal.phase = Phase.REASON
                        Phase.REASON -> onRevealed()
                        Phase.HUSH -> Unit
                    }
                },
                Modifier.testTag("continue"),
                enabled = typed && when (phase) {
                    Phase.ASK -> answer != null && !answered && !busy
                    Phase.HUSH -> false
                    else -> true
                },
                busy = phase == Phase.ASK && busy && !answered
            )
        }
    )
}

/** The restaurants of the room's latest find, the ones Churi names. */
internal fun newestPicks(picks: List<RoomPick>): List<RoomPick> {
    val newest = picks.maxOfOrNull { it.batch } ?: return emptyList()
    return picks.filter { it.batch == newest }
}

/** "A이나 B" after a consonant, "A나 B" after a vowel; the same in English. */
@StringRes
internal fun orIntro(first: String): Int = if (endsInConsonant(first)) R.string.group_intro_two_consonant else R.string.group_intro_two_vowel

@StringRes
private fun reasonFor(pick: RoomPick): Int =
    if (pick.kind == "no_one_unhappy") R.string.group_intro_reason_no_one_unhappy else R.string.group_intro_reason_balanced

/** The seconds left in this round, counted down on the phone between the server's replies. */
@Composable
private fun rememberSecondsLeft(questionId: String?, fromServer: Double?): Float {
    var left by remember { mutableFloatStateOf(fromServer?.toFloat() ?: 0f) }
    LaunchedEffect(questionId, fromServer) {
        left = fromServer?.toFloat() ?: return@LaunchedEffect
        while (left > 0f) {
            delay(TICK_MILLIS)
            left = (left - TICK_MILLIS / 1000f).coerceAtLeast(0f)
        }
    }
    return left
}

/**
 * The members as initials over Churi's bubble, this phone's member first: rows of four, filled
 * from the bottom row, each left-aligned in a block the width of a full row. A yellow ring and
 * check mark those who have answered.
 */
@Composable
private fun MemberChips(room: RoomState, modifier: Modifier = Modifier) {
    val present = room.members.filterNot { it.left }
    val members = present.filter { it.id == room.me } + present.filter { it.id != room.me }
    val description = stringResource(R.string.group_answered, members.count { it.answered }, members.size)
    Column(
        modifier.width(32.dp * CHIPS_PER_ROW + 8.dp * (CHIPS_PER_ROW - 1)).semantics { contentDescription = description }.testTag("answered"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        chipRows(members.size).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { row.forEach { MemberChip(members[it]) } }
        }
    }
}

/** The rows of chips for [count] members, top first: the first [CHIPS_PER_ROW] go in the bottom row. */
internal fun chipRows(count: Int): List<List<Int>> = (0 until count).chunked(CHIPS_PER_ROW).reversed()

@Composable
private fun MemberChip(member: RoomMember) {
    Box(Modifier.size(32.dp).testTag("member_${member.id}")) {
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(Palette.SurfaceSoft)
                .border(2.dp, fadingColor(if (member.answered) Palette.Accent else Palette.SurfaceSoft), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                member.name.take(1).uppercase(),
                style = Type.Body.copy(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold),
                color = Palette.TextSecondary
            )
        }
        val check by animateFloatAsState(if (member.answered) 1f else 0f, tween(COLOR_FADE_MS), label = "answered")
        if (check > 0f) {
            Box(
                Modifier.offset(20.dp, 20.dp).size(14.dp).scale(0.6f + 0.4f * check).alpha(check).clip(CircleShape).background(Palette.Accent),
                contentAlignment = Alignment.Center
            ) {
                Image(ThinIcons.Check, null, Modifier.size(10.dp), colorFilter = ColorFilter.tint(Palette.OnAccent))
            }
        }
    }
}

private const val CHIPS_PER_ROW = 4
private const val TICK_MILLIS = 100L
/** The last seconds of a round, when the phone ticks once. */
private const val URGENT_SECONDS = 5
