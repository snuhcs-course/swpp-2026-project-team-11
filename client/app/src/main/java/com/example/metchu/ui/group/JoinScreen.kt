package com.example.metchu.ui.group

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metchu.R
import com.example.metchu.ui.common.COLOR_FADE_MS
import com.example.metchu.ui.common.ChuriLayout
import com.example.metchu.ui.common.ChuriScreen
import com.example.metchu.ui.common.MetchuButton
import com.example.metchu.ui.common.Motion
import com.example.metchu.ui.common.ThinIcons
import com.example.metchu.ui.common.fadingColor
import com.example.metchu.ui.common.pressScale
import com.example.metchu.ui.theme.Palette
import com.example.metchu.ui.theme.Type

const val CODE_LENGTH = 4
const val MAX_NAME = 20

/** The number pad's delete key. */
const val DELETE_KEY = '<'

/** [code] after a tap on [key]: a digit while there is room for one, or [DELETE_KEY]. */
fun typedCode(code: String, key: Char): String = when {
    key == DELETE_KEY -> code.dropLast(1)
    code.length < CODE_LENGTH -> code + key
    else -> code
}

/**
 * Four circles filled from the app's own number pad, or from an invite ([invited]); Join goes
 * once all four are there.
 */
@Composable
fun JoinScreen(busy: Boolean, onJoin: (code: String) -> Unit, onBack: () -> Unit, invited: String = "") {
    var code by rememberSaveable(invited) { mutableStateOf(invited) }
    ChuriScreen(
        stringResource(R.string.group_join_ask), ChuriLayout.PINNED, onBack = onBack,
        content = {
            CodeCircles(code, Modifier.padding(horizontal = 20.dp).testTag("code"), entering = true)
            Spacer(Modifier.weight(1f))
            Keypad(
                { key -> code = typedCode(code, key) },
                Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp)
            )
        }
    ) {
        MetchuButton(
            stringResource(R.string.group_join), { onJoin(code) }, Modifier.testTag("join"),
            enabled = code.length == CODE_LENGTH, busy = busy
        )
    }
}

/**
 * The room code as four soft circles with yellow digits. [entering] rings the circle the next
 * digit goes into.
 */
@Composable
fun CodeCircles(code: String, modifier: Modifier = Modifier, entering: Boolean = false) {
    val description = stringResource(R.string.group_code)
    Row(
        modifier.fillMaxWidth().semantics { contentDescription = "$description $code" },
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        repeat(CODE_LENGTH) { i ->
            val ring = fadingColor(if (entering && i == code.length) Palette.Accent else Color.Transparent, "ring")
            Box(
                Modifier.weight(1f).aspectRatio(1f).clip(CircleShape).background(Palette.SurfaceSoft).border(1.dp, ring, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                // A digit pops in as it is typed and fades as it is deleted.
                AnimatedContent(
                    code.getOrNull(i),
                    transitionSpec = {
                        (fadeIn(tween(COLOR_FADE_MS)) + scaleIn(tween(COLOR_FADE_MS, easing = Motion.BACK_OUT), DIGIT_POP) togetherWith
                            fadeOut(tween(COLOR_FADE_MS))) using null
                    },
                    contentAlignment = Alignment.Center,
                    label = "digit"
                ) { digit ->
                    Text(digit?.toString().orEmpty(), style = Type.Key.copy(fontSize = 24.sp, lineHeight = 36.sp), color = Palette.Accent)
                }
            }
        }
    }
}

private const val DIGIT_POP = 0.6f

/** 1–9, then 0 and delete on the bottom row, like a phone's dial pad; a pressed key lights up round. */
@Composable
private fun Keypad(onKey: (Char) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        listOf("123", "456", "789", " 0$DELETE_KEY").forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { key ->
                    if (key == ' ') Spacer(Modifier.weight(1f))
                    else Key(key, { onKey(key) }, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun Key(key: Char, onClick: () -> Unit, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier.height(68.dp).clickable(interaction, indication = null, role = Role.Button, onClick = onClick).testTag("key_$key"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(60.dp).pressScale(interaction, 0.92f).clip(CircleShape)
                .background(fadingColor(if (pressed) Palette.SurfaceSoft else Palette.Surface, "key")),
            contentAlignment = Alignment.Center
        ) {
            if (key == DELETE_KEY) {
                Image(
                    ThinIcons.Backspace, stringResource(R.string.group_keypad_delete), Modifier.size(24.dp),
                    colorFilter = ColorFilter.tint(Palette.Text)
                )
            } else {
                Text(key.toString(), style = Type.Key)
            }
        }
    }
}
