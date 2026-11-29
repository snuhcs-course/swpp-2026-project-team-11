package com.example.metchu.ui.setup

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metchu.R
import com.example.metchu.data.model.Allergen
import com.example.metchu.ui.common.ButtonKind
import com.example.metchu.ui.common.ChuriLayout
import com.example.metchu.ui.common.ChuriScreen
import com.example.metchu.ui.common.Divider
import com.example.metchu.ui.common.fadingAlpha
import com.example.metchu.ui.common.Languages
import com.example.metchu.ui.common.MetchuButton
import com.example.metchu.ui.common.rememberLocationPermission
import com.example.metchu.ui.common.setLanguage
import com.example.metchu.ui.common.shownLanguage
import com.example.metchu.ui.settings.AllergenGrid
import com.example.metchu.ui.theme.Palette
import com.example.metchu.ui.theme.Type

/*
 * The first launch (Figma 00-intro): Churi says hello, asks the language, confirms it, asks for location
 * (for the map only) and answers, asks about allergies, and sends the user off home. Each step is a full screen.
 */

/** intro1: Churi says hello in both languages, since none is picked yet. */
@Composable
fun GreetingScreen(onNext: () -> Unit) {
    ChuriScreen(stringResource(R.string.intro_hello), ChuriLayout.CENTRED) { typed ->
        MetchuButton(stringResource(R.string.intro_start), onNext, Modifier.testTag("setupNext"), enabled = typed)
    }
}

/** intro2: a tap switches the app to that language at once; Continue goes on with what is shown. */
@Composable
fun LanguageScreen(onBack: () -> Unit, onNext: () -> Unit) {
    val current = shownLanguage()
    ChuriScreen(stringResource(R.string.intro_language), ChuriLayout.CENTRED, onBack = onBack) { typed ->
        Languages.forEach { (tag, name) ->
            MetchuButton(
                stringResource(name), { setLanguage(tag) }, Modifier.testTag("language_$tag"),
                kind = ButtonKind.SECONDARY, selected = tag == current
            )
        }
        MetchuButton(stringResource(R.string.intro_continue), onNext, Modifier.testTag("setupNext"), enabled = typed)
    }
}

/** intro3: Churi says, in the language just picked, that it will speak it. */
@Composable
fun LanguageSetScreen(onBack: () -> Unit, onNext: () -> Unit) {
    ChuriScreen(stringResource(R.string.intro_language_set), ChuriLayout.CENTRED, onBack = onBack) { typed ->
        MetchuButton(stringResource(R.string.intro_continue), onNext, Modifier.testTag("setupNext"), enabled = typed)
    }
}

/** intro4: the allergies, kept at once. The lines above and below the grid show there is more to scroll to. */
@Composable
fun AllergyPickScreen(allergies: List<Allergen>, onAllergies: (List<Allergen>) -> Unit, onBack: () -> Unit, onNext: () -> Unit) {
    val scroll = rememberScrollState()
    ChuriScreen(
        stringResource(R.string.intro_allergies), ChuriLayout.PINNED, onBack = onBack,
        content = {
            Box(Modifier.weight(1f).fillMaxWidth().padding(bottom = 8.dp)) {
                AllergenGrid(allergies, onAllergies, Modifier.verticalScroll(scroll).padding(horizontal = 20.dp))
                Divider(Modifier.align(Alignment.TopCenter).alpha(fadingAlpha(scroll.value > 0)), Palette.LineStrong)
                Divider(Modifier.align(Alignment.BottomCenter).alpha(fadingAlpha(scroll.canScrollForward)), Palette.LineStrong)
            }
        }
    ) { typed ->
        Text(stringResource(R.string.intro_allergies_note), Modifier.padding(bottom = 8.dp), style = Type.Caption)
        MetchuButton(stringResource(R.string.intro_continue), onNext, Modifier.testTag("setupNext"), enabled = typed)
    }
}

/**
 * intro4-location: Churi asks for location, which only puts the user on the result maps and never
 * leaves the phone, over a drawing of Android's dialog with the button to pick. With location
 * allowed already the step is passed over (`setupStep`). Allow shows that dialog (or goes straight
 * on when location was allowed meanwhile or Android will not ask again); Not now goes on without
 * it. Either way [onNext] follows.
 */
@Composable
fun LocationAskScreen(onBack: () -> Unit, onNext: () -> Unit) {
    val permission = rememberLocationPermission { onNext() }
    ChuriScreen(
        stringResource(R.string.intro_location), ChuriLayout.PINNED, onBack = onBack,
        content = { Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { LocationDialogPicture() } }
    ) { typed ->
        MetchuButton(stringResource(R.string.intro_location_later), onNext, Modifier.testTag("setupNext"), kind = ButtonKind.SECONDARY, enabled = typed)
        MetchuButton(
            stringResource(R.string.intro_location_allow),
            { if (permission.granted || permission.blocked) onNext() else permission.request() },
            Modifier.testTag("allowLocation"), enabled = typed
        )
    }
}

/**
 * Android's location dialog as a picture (Figma "permission dialog example"): the pin, the
 * question, precise picked over approximate, and "While using the app" ringed in yellow; the
 * other two buttons are left blank on purpose.
 */
@Composable
private fun LocationDialogPicture() {
    val button = RoundedCornerShape(17.dp)
    Column(
        Modifier
            .width(238.dp)
            .background(Palette.SurfaceSoft, RoundedCornerShape(20.4.dp))
            .padding(horizontal = 13.6.dp, vertical = 17.dp)
            .clearAndSetSemantics {},
        verticalArrangement = Arrangement.spacedBy(11.9.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(painterResource(R.drawable.location_pin), null, Modifier.size(20.4.dp))
        Text(
            stringResource(R.string.intro_location_dialog),
            style = Type.Caption.copy(lineHeight = 17.sp, lineBreak = LineBreak.Paragraph.copy(wordBreak = LineBreak.WordBreak.Phrase)),
            textAlign = TextAlign.Center
        )
        Row(horizontalArrangement = Arrangement.spacedBy(27.2.dp)) {
            PrecisionOption(stringResource(R.string.intro_location_precise), picked = true)
            PrecisionOption(stringResource(R.string.intro_location_approximate), picked = false)
        }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.8.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        val halo = 6.dp.toPx()
                        drawRoundRect(
                            Palette.Accent.copy(alpha = 0.33f), Offset(-halo, -halo), Size(size.width + 2 * halo, size.height + 2 * halo),
                            CornerRadius(17.dp.toPx() + halo)
                        )
                    }
                    .background(Palette.Surface, button)
                    .border(1.7.dp, Palette.Accent, button)
                    .padding(vertical = 8.5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    stringResource(R.string.intro_location_while_using),
                    style = Type.Caption.copy(lineHeight = 17.sp, fontWeight = FontWeight.Bold), color = Palette.Accent
                )
            }
            repeat(2) { Box(Modifier.fillMaxWidth().height(34.dp).background(Palette.Surface, button)) }
        }
    }
}

/** A precision choice in [LocationDialogPicture]: a yellow circle and bold label when [picked], else grey. */
@Composable
private fun PrecisionOption(label: String, picked: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.1.dp)) {
        Box(Modifier.size(40.8.dp).background(if (picked) Palette.Accent else Palette.Divider, CircleShape))
        Text(
            label,
            style = Type.Caption.copy(fontSize = 10.sp, lineHeight = 13.6.sp, fontWeight = if (picked) FontWeight.Bold else FontWeight.Normal),
            color = if (picked) Palette.Accent else Palette.Divider
        )
    }
}

/**
 * Churi's answer to the location step (intro4-granted, intro4-denied): it thanks the user once
 * [granted], or else says location can be allowed later in the settings, with a white Allow
 * ([onAllow]) above Continue for a change of mind.
 */
@Composable
fun LocationSetScreen(granted: Boolean, onAllow: () -> Unit, onBack: () -> Unit, onNext: () -> Unit) {
    ChuriScreen(
        stringResource(if (granted) R.string.intro_location_granted else R.string.intro_location_denied), ChuriLayout.PINNED, onBack = onBack
    ) { typed ->
        if (!granted) {
            MetchuButton(stringResource(R.string.intro_location_allow), onAllow, Modifier.testTag("allowLocation"), kind = ButtonKind.SECONDARY, enabled = typed)
        }
        MetchuButton(stringResource(R.string.intro_continue), onNext, Modifier.testTag("setupNext"), enabled = typed)
    }
}

/** intro5: all set, Churi still at the top right as on the allergies; Start opens home. */
@Composable
fun ReadyScreen(onBack: () -> Unit, onNext: () -> Unit) {
    ChuriScreen(stringResource(R.string.intro_ready), ChuriLayout.PINNED, onBack = onBack) { typed ->
        MetchuButton(stringResource(R.string.intro_start), onNext, Modifier.testTag("setupNext"), enabled = typed)
    }
}
