package com.example.metchu.ui.question

import androidx.annotation.StringRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.metchu.R
import com.example.metchu.ui.common.TopBarIconCenter
import com.example.metchu.ui.theme.Palette
import com.example.metchu.ui.theme.Type
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * How full the progress bar is after [answered] answers: quickly at first, then less
 * with each answer, so it feels closer to the end without promising a count. With a
 * question cap the bar is never behind answered / cap. It stops at 95 % until a dish is found.
 */
fun progressFill(answered: Int, maxQuestions: Int?): Float {
    val curve = 1f - 0.72f.pow(answered)
    val capped = maxQuestions?.let { answered.toFloat() / it } ?: 0f
    return min(MAX_FILL, max(curve, capped))
}

@StringRes
fun phaseText(fill: Float): Int = when {
    fill < 0.3f -> R.string.phase_start
    fill < 0.75f -> R.string.phase_narrowing
    else -> R.string.phase_almost
}

private const val MAX_FILL = 0.95f

/**
 * The bar across the top of a question, as a [com.example.metchu.ui.common.TopBar] `center` on
 * the line of its icons: how far the questions have come ([fill], gliding there), yellow on the
 * divider grey, with [caption] under its left end and [action], such as "Recommend now", under its right.
 */
@Composable
fun ProgressHeader(fill: Float, caption: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    val width by animateFloatAsState(fill, tween(PROGRESS_MS, easing = FastOutSlowInEasing), label = "progress")
    val label = stringResource(R.string.progress)
    Column(modifier.fillMaxWidth().padding(top = TopBarIconCenter - BarHeight / 2)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(BarHeight)
                .clip(CircleShape)
                .background(Palette.Divider)
                .semantics {
                    contentDescription = label
                    progressBarRangeInfo = ProgressBarRangeInfo(fill, 0f..1f)
                }
                .testTag("progress")
        ) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(width).clip(CircleShape).background(Palette.Accent))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(caption, Modifier.weight(1f).testTag("phase"), style = Type.Caption, maxLines = 1)
            action?.invoke()
        }
    }
}

/** A small underlined grey link, such as "Recommend now" under the progress bar. */
@Composable
fun TextLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.clickable(role = Role.Button, onClick = onClick),
        style = Type.Caption.copy(textDecoration = TextDecoration.Underline),
        maxLines = 1
    )
}

private const val PROGRESS_MS = 450
private val BarHeight = 8.dp
