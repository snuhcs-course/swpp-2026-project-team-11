package com.example.metchu.ui.common

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.toSize
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/*
 * One Churi for the whole app. Each screen puts a [ChuriSpot] where its Churi stands, and the
 * [ChuriStage] at the root draws Churi in it. When the next screen has a spot too, Churi leaves
 * its screen and flies over both to the new spot while they fade, keeping its breath, blinks,
 * nods and glare, and settles into the new screen once the old one has gone. A screen without a
 * spot lets Churi fade out with the screen it is in.
 */

/** How long Churi takes to fly from one screen's spot to the next. */
internal const val CHURI_FLIGHT_MS = 420

/**
 * Where a screen stands in its transition ([scope]): [leaving] while it fades out, [settled]
 * once it has fully come in, and whether it is a [cover] over the others.
 */
private data class SpotScreen(
    val leaving: Boolean = false,
    val settled: Boolean = true,
    val cover: Boolean = false,
    val scope: AnimatedVisibilityScope? = null
)

private val LocalSpotScreen = compositionLocalOf { SpotScreen() }
private val LocalStage = compositionLocalOf<Stage?> { null }

/** One place a screen keeps for Churi, and what Churi does there. */
private class Spot(var nods: Int, var hops: Int, glaring: Boolean, val cover: Boolean) {
    var bounds by mutableStateOf<Rect?>(null)
    var leaving by mutableStateOf(false)
    var glaring by mutableStateOf(glaring)
}

@Stable
private class Stage {
    val spots = mutableStateListOf<Spot>()

    /** The spot Churi stands in, or null while it is flying (or nowhere). */
    var host by mutableStateOf<Spot?>(null)
    var flying by mutableStateOf(false)
    val position = Animatable(Rect.Zero, Rect.VectorConverter)

    /** Every nod and hop of the spot Churi showed at the time. */
    var nods by mutableIntStateOf(0)
    var hops by mutableIntStateOf(0)

    /** Where Churi goes: the newest spot whose screen is staying, a cover's before a screen's. */
    val target: Spot?
        get() = spots.filterNot { it.leaving }.let { staying -> staying.lastOrNull { it.cover } ?: staying.lastOrNull() }

    /** The spot whose glare Churi shows. */
    val shown: Spot? get() = target ?: host ?: spots.lastOrNull()

    /** [spot]'s latest; only the shown one makes Churi nod or hop, so a new screen's counts start nothing. */
    fun update(spot: Spot, nods: Int, hops: Int, glaring: Boolean) {
        if (shown === spot) {
            if (nods != spot.nods) this.nods++
            if (hops != spot.hops) this.hops++
        }
        spot.nods = nods
        spot.hops = hops
        spot.glaring = glaring
    }

    /**
     * Follows [target]: Churi steps straight into a spot when it was nowhere (or without motion),
     * and otherwise flies there from where it is, then waits for the screen it left to go.
     */
    suspend fun direct(animate: Boolean) {
        snapshotFlow { target }.collectLatest { to ->
            val from = host
            when {
                to == null -> if (flying) {
                    flying = false
                    host = spots.lastOrNull()
                }
                to === from -> Unit
                !animate || (from == null && !flying) -> {
                    flying = false
                    host = to
                }
                else -> {
                    from?.bounds?.let { position.snapTo(it) }
                    host = null
                    flying = true
                    val end = snapshotFlow { to.bounds }.filterNotNull().first()
                    position.animateTo(end, tween(CHURI_FLIGHT_MS, easing = FastOutSlowInEasing))
                    snapshotFlow { to.bounds to spots.size }.first { (bounds, count) ->
                        bounds?.let { position.snapTo(it) }
                        count == 1
                    }
                    flying = false
                    host = to
                }
            }
        }
    }
}

/**
 * The root of the app's screens: [content] puts its [ChuriSpot]s, and Churi is drawn in one of
 * them or, while it flies between two, above everything.
 */
@Composable
fun ChuriStage(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val stage = remember { Stage() }
    val churi = remember {
        movableContentOf { churiModifier: Modifier -> Churi(churiModifier, stage.nods, stage.hops, stage.shown?.glaring == true) }
    }
    val animate = rememberMotion()
    LaunchedEffect(animate) { stage.direct(animate) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(modifier.onPlaced { origin = it.positionInRoot() }) {
        CompositionLocalProvider(LocalStage provides stage, LocalChuri provides churi) { content() }
        // Always there, so Churi moves in and out of it and not out of a node that is going away.
        Box(
            Modifier.layout { measurable, _ ->
                val at = stage.position.value
                val placeable = measurable.measure(Constraints.fixed(at.width.roundToInt(), at.height.roundToInt()))
                layout(0, 0) { placeable.place((at.left - origin.x).roundToInt(), (at.top - origin.y).roundToInt()) }
            }
        ) { if (stage.flying) churi(Modifier.fillMaxSize()) }
    }
}

private val LocalChuri = compositionLocalOf<@Composable (Modifier) -> Unit> { {} }

/**
 * Marks [content] as one screen of an [androidx.compose.animation.AnimatedContent], or a
 * [cover] shown over the screens, so its [ChuriSpot] knows when the screen is leaving and its
 * bubble pops in with it and types once it has come in. While [hidden] (under the launch
 * splash) it has not come in yet.
 */
@Composable
fun AnimatedVisibilityScope.ChuriStaged(cover: Boolean = false, hidden: Boolean = false, content: @Composable () -> Unit) {
    val leaving = transition.targetState == EnterExitState.PostExit
    val settled = transition.currentState == EnterExitState.Visible && !leaving && !hidden
    CompositionLocalProvider(LocalSpotScreen provides SpotScreen(leaving, settled, cover, this), content = content)
}

/** Whether this screen has fully come in (always, outside a [ChuriStaged] screen). */
@Composable
internal fun screenSettled(): Boolean = LocalSpotScreen.current.settled

/**
 * Scales and fades this in from [origin] as its screen fades in ([Motion.ENTER_DELAY_MS] after
 * the screen starts coming in, over [Motion.ENTER_MS]), at its final size from the start.
 */
@Composable
internal fun Modifier.popsIn(origin: TransformOrigin): Modifier {
    val scope = LocalSpotScreen.current.scope ?: return this
    if (!rememberMotion()) return this
    val enter = fadeIn(tween(Motion.ENTER_MS, Motion.ENTER_DELAY_MS)) +
        scaleIn(tween(Motion.ENTER_MS, Motion.ENTER_DELAY_MS, Motion.BACK_OUT), initialScale = POP_SCALE, transformOrigin = origin)
    return with(scope) { animateEnterExit(enter = enter, exit = ExitTransition.None) }
}

private const val POP_SCALE = 0.8f

/**
 * Where a screen's Churi stands, sized by [modifier]: it nods each time [nods] grows, hops
 * with a "!" each time [surprised] turns true, and glares while [glaring] or [surprised].
 * Under a [ChuriStage] the one Churi comes here; without one (a preview, a test of one screen)
 * the spot draws its own.
 */
@Composable
fun ChuriSpot(modifier: Modifier = Modifier, nods: Int = 0, glaring: Boolean = false, surprised: Boolean = false) {
    val hops = rememberHops(surprised)
    val glare = glaring || surprised
    val stage = LocalStage.current
    if (stage == null) {
        Churi(modifier.testTag("churi"), nods, hops, glare)
    } else {
        val screen = LocalSpotScreen.current
        val spot = remember { Spot(nods, hops, glare, screen.cover) }
        SideEffect {
            stage.update(spot, nods, hops, glare)
            spot.leaving = screen.leaving
        }
        DisposableEffect(spot) {
            stage.spots += spot
            onDispose {
                stage.spots -= spot
                if (stage.host === spot) stage.host = null
            }
        }
        val churi = LocalChuri.current
        Box(modifier.onGloballyPositioned { spot.bounds = Rect(it.positionInRoot(), it.size.toSize()) }.testTag("churi")) {
            if (stage.host === spot) churi(Modifier.fillMaxSize())
        }
    }
}

/**
 * [value] as it was when the screen began to leave ([ChuriStaged]), so what Churi says does
 * not change under the screen's fade, such as a problem's message once its cause is gone.
 */
@Composable
fun <T> keptWhileLeaving(value: T): T {
    var kept by remember { mutableStateOf(value) }
    if (!LocalSpotScreen.current.leaving) kept = value
    return kept
}

/** How many times [surprised] has turned true. */
@Composable
private fun rememberHops(surprised: Boolean): Int {
    var last by remember { mutableStateOf(surprised) }
    var hops by remember { mutableIntStateOf(0) }
    if (surprised != last) {
        if (surprised) hops++
        last = surprised
    }
    return hops
}
