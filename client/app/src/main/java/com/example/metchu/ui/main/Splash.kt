package com.example.metchu.ui.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import com.example.metchu.ui.common.Wordmark
import com.example.metchu.ui.common.rememberMotion
import com.example.metchu.ui.theme.Palette
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * How long the launch splash stays at least, how much longer it waits for the first screen to be
 * [ready] at most, and how long its fade takes.
 */
private const val SPLASH_MS = 700
private const val SPLASH_WAIT_MS = 1_800L
private const val SPLASH_FADE_MS = 300

/**
 * The launch splash (Figma 00-intro splash): the yellow "metchu!" in the middle of white while
 * [showing]. [onDone] after [SPLASH_MS] once the screen under it is [ready] (home: its map has
 * drawn), or [SPLASH_WAIT_MS] later at most; then it fades out over that screen. Android 12 and
 * later show a plain white system splash before it (values-v31/themes.xml), so the two read as one.
 */
@Composable
internal fun Splash(showing: Boolean, ready: Boolean, onDone: () -> Unit) {
    val isReady by rememberUpdatedState(ready)
    LaunchedEffect(Unit) {
        if (!showing) return@LaunchedEffect
        // Timed as an animation, so it runs on the frame clock that UI tests drive.
        Animatable(0f).animateTo(1f, tween(SPLASH_MS, easing = LinearEasing))
        withTimeoutOrNull(SPLASH_WAIT_MS) { snapshotFlow { isReady }.first { it } }
        onDone()
    }
    val exit = if (rememberMotion()) fadeOut(tween(SPLASH_FADE_MS)) else ExitTransition.None
    AnimatedVisibility(showing, enter = EnterTransition.None, exit = exit) {
        Box(Modifier.fillMaxSize().background(Palette.Surface).clearAndSetSemantics { testTag = "splash" }, contentAlignment = Alignment.Center) {
            Image(Wordmark, null)
        }
    }
}
