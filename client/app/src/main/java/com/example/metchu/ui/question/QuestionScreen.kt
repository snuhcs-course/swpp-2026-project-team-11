package com.example.metchu.ui.question

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import com.example.metchu.R
import com.example.metchu.data.model.SessionState
import com.example.metchu.data.model.Step
import com.example.metchu.ui.common.MetchuButton
import com.example.metchu.ui.common.NavButton
import com.example.metchu.ui.common.ThinIcons
import com.example.metchu.ui.common.TopBar
import com.example.metchu.ui.common.boldened

/**
 * One question at a time in Churi's bubble (Figma qna · v2), then the result's reveal (result ·
 * 째릿, 안내 1, 안내 2). The slider picks an answer, shown in words under Churi, and Continue
 * sends it while Churi nods; Continue waits for an answer and for the bubble to finish typing.
 * Back undoes the last answer (or leaves from the first question), home leaves, and "Recommend
 * now" asks for a dish once there is an answer to go on.
 *
 * Once the session holds a dish the question fades and Churi, surprised, names it ([reason]
 * says why next; null while it is being written, which [reasonWriting] says, or when there is
 * none). On the session's [firstResult], when the dish can be turned down, Churi adds where to
 * find another. Continue on the reason opens the map ([onRevealed]); Back goes from the reason to
 * the dish and from the dish to the last question.
 */
@Composable
fun QuestionScreen(
    session: SessionState,
    loading: Boolean,
    firstResult: Boolean,
    reason: String?,
    reasonWriting: Boolean,
    onAnswer: (String, Step) -> Unit,
    onBack: () -> Unit,
    onRecommendNow: () -> Unit,
    onHome: () -> Unit,
    onRevealed: () -> Unit
) {
    val step = session.step
    val asking = step.type == Step.QUESTION
    // The question stays on screen while it fades for the result.
    var question by remember { mutableStateOf(step.takeIf { asking }) }
    if (asking) question = step
    val reveal = rememberReveal(step.proposalId.takeUnless { asking })
    val phase = reveal.phase
    val view = LocalView.current
    var nods by remember { mutableIntStateOf(0) }
    val asked = question
    var selected by remember(asked?.questionId, asked?.questionCount) { mutableStateOf<String?>(null) }

    val dish = step.group?.displayName ?: step.food?.displayName.orEmpty()
    val say = when (phase) {
        Phase.ASK, Phase.HUSH -> AnnotatedString(asked?.text.orEmpty())
        Phase.NAME -> boldened(stringResource(R.string.result_intro_dish, stringResource(captionFor(session.meal)), dish), dish)
        Phase.REASON -> if (reasonWriting) AnnotatedString(stringResource(R.string.reason_writing))
            else {
                val why = reason ?: stringResource(R.string.result_intro_reason)
                boldened(if (firstResult && step.type == Step.GUESS) "$why\n${stringResource(R.string.result_more_hint)}" else why, dish)
            }
    }
    var typed by remember(say) { mutableStateOf(false) }

    val back = {
        when (phase) {
            Phase.REASON -> reveal.phase = Phase.NAME
            Phase.HUSH -> Unit
            else -> if (!loading) onBack()
        }
    }
    BackHandler(onBack = back)

    SessionStage(
        phase = phase,
        say = say,
        surprised = reveal.surprised,
        nods = nods,
        onTyped = { typed = true },
        top = { askAlpha ->
            TopBar(
                start = { NavButton(ThinIcons.Back, stringResource(R.string.back), back, Modifier.alpha(if (phase == Phase.HUSH) 0f else 1f).testTag("back")) },
                end = { NavButton(ThinIcons.Home, stringResource(R.string.result_home), { if (phase == Phase.ASK) onHome() }, Modifier.alpha(askAlpha).testTag("home")) },
                center = {
                    val count = asked?.questionCount ?: 0
                    val fill = progressFill(count, session.maxQuestions)
                    ProgressHeader(fill, stringResource(phaseText(fill)), Modifier.alpha(askAlpha)) {
                        if (count > 0) {
                            TextLink(stringResource(R.string.recommend_now), { if (phase == Phase.ASK && !loading) onRecommendNow() }, Modifier.testTag("recommendNow"))
                        }
                    }
                }
            )
        },
        under = { AnswerLabel(selected) },
        controls = {
            AnswerSlider(
                "${asked?.questionId}#${asked?.questionCount}",
                asked?.options.orEmpty().map { it.id }.toSet(),
                selected,
                enabled = phase == Phase.ASK && !loading,
                onSelect = { selected = it }
            )
        },
        button = {
            val answer = selected
            MetchuButton(
                stringResource(R.string.intro_continue),
                {
                    when (phase) {
                        Phase.ASK -> if (answer != null && asked != null) {
                            nods++
                            view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS)
                            onAnswer(answer, asked)
                        }
                        Phase.NAME -> reveal.phase = Phase.REASON
                        Phase.REASON -> onRevealed()
                        Phase.HUSH -> Unit
                    }
                },
                Modifier.testTag("continue"),
                enabled = typed && when (phase) {
                    Phase.ASK -> answer != null && !loading
                    Phase.HUSH -> false
                    else -> true
                },
                busy = phase == Phase.ASK && loading
            )
        }
    )
}

/** "For lunch today" and the like, for the meal the session looks at. */
@StringRes
fun captionFor(meal: String?): Int = when (meal) {
    "BR" -> R.string.result_caption_breakfast
    "LU" -> R.string.result_caption_lunch
    "DN" -> R.string.result_caption_dinner
    else -> R.string.result_caption_any
}
