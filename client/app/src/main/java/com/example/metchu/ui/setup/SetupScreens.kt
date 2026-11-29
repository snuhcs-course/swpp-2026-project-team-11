package com.example.metchu.ui.setup

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.metchu.R
import com.example.metchu.data.model.Allergen
import com.example.metchu.ui.common.ButtonKind
import com.example.metchu.ui.common.ChuriLayout
import com.example.metchu.ui.common.ChuriScreen
import com.example.metchu.ui.common.Divider
import com.example.metchu.ui.common.fadingAlpha
import com.example.metchu.ui.common.Languages
import com.example.metchu.ui.common.MetchuButton
import com.example.metchu.ui.common.setLanguage
import com.example.metchu.ui.common.shownLanguage
import com.example.metchu.ui.settings.AllergenGrid
import com.example.metchu.ui.theme.Palette
import com.example.metchu.ui.theme.Type

/*
 * The first launch (Figma 00-intro): Churi says hello, asks the language, confirms it, asks about allergies,
 * and sends the user off home. Each step is a full screen.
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

/** intro5: all set, Churi still at the top right as on the allergies; Start opens home. */
@Composable
fun ReadyScreen(onBack: () -> Unit, onNext: () -> Unit) {
    ChuriScreen(stringResource(R.string.intro_ready), ChuriLayout.PINNED, onBack = onBack) { typed ->
        MetchuButton(stringResource(R.string.intro_start), onNext, Modifier.testTag("setupNext"), enabled = typed)
    }
}
