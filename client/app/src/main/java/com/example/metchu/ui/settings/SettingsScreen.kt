package com.example.metchu.ui.settings

import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.metchu.R
import com.example.metchu.data.model.Allergen
import com.example.metchu.data.model.Engine
import com.example.metchu.data.repository.Account
import com.example.metchu.ui.account.Clearing
import com.example.metchu.ui.account.SavedList
import com.example.metchu.ui.common.CircleToggle
import com.example.metchu.ui.common.Languages
import com.example.metchu.ui.common.ListBox
import com.example.metchu.ui.common.ListRow
import com.example.metchu.ui.common.Page
import com.example.metchu.ui.common.askOrOpenSettings
import com.example.metchu.ui.common.openAppSettings
import com.example.metchu.ui.common.rememberLocationPermission
import com.example.metchu.ui.common.setLanguage
import com.example.metchu.ui.common.shownLanguage
import com.example.metchu.ui.result.MapNotices
import com.example.metchu.ui.theme.Type

/** The settings' pages (Figma 02-settings); every one but [MAIN] goes back to it, but a saved [PLACE] to its list. */
enum class SettingsPage { MAIN, LOGIN, ACCOUNT, BOOKMARKS, HISTORY, PLACE, ALLERGIES, RECOMMENDATION, LANGUAGE, DEVELOPER }

/**
 * The settings: the account (the login page for a guest, [onAccount]), a box of the saved lists,
 * one of the allergies, recommendation style, location permission and language (what is picked or allowed on
 * the right), NAVER's map notices ([MapNotices], the SDK's own screens) and the developer menu. Each row
 * opens its page with [onPage]; the location row asks for it, or opens the app's system settings once
 * Android will not ask again or to take it back.
 */
@Composable
fun SettingsScreen(
    account: Account?,
    allergies: List<Allergen>,
    engine: String,
    onAccount: () -> Unit,
    onPage: (SettingsPage) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    Page(stringResource(R.string.settings), onBack) {
        ListBox {
            ListRow(
                account?.user?.username ?: stringResource(R.string.account_guest),
                Modifier.testTag("account"),
                detail = stringResource(if (account == null) R.string.account_why else R.string.account_saving),
                chevron = true, divider = false, onClick = onAccount
            )
        }
        ListBox {
            ListRow(stringResource(R.string.account_bookmarks), Modifier.testTag("settingsBookmarks"), chevron = true) { onPage(SettingsPage.BOOKMARKS) }
            ListRow(stringResource(R.string.account_history), Modifier.testTag("settingsHistory"), chevron = true, divider = false) { onPage(SettingsPage.HISTORY) }
        }
        ListBox {
            ListRow(
                stringResource(R.string.settings_allergies), Modifier.testTag("settingsAllergies"),
                value = if (allergies.isEmpty()) stringResource(R.string.allergies_none) else allergies.map { stringResource(it.label) }.joinToString(", "),
                chevron = true
            ) { onPage(SettingsPage.ALLERGIES) }
            ListRow(
                stringResource(R.string.settings_recommendation), Modifier.testTag("settingsRecommendation"),
                value = stringResource(recommendationStyleLabel(engine)), chevron = true
            ) { onPage(SettingsPage.RECOMMENDATION) }
            val location = rememberLocationPermission()
            ListRow(
                stringResource(R.string.settings_location), Modifier.testTag("settingsLocation"),
                value = stringResource(if (location.granted) R.string.settings_location_on else R.string.settings_location_off),
                chevron = true
            ) { if (location.granted) context.openAppSettings() else location.askOrOpenSettings(context) }
            val language = shownLanguage()
            ListRow(
                stringResource(R.string.language), Modifier.testTag("settingsLanguage"),
                value = stringResource(Languages.first { it.first == language }.second),
                chevron = true, divider = false
            ) { onPage(SettingsPage.LANGUAGE) }
        }
        ListBox {
            MapNotices.forEachIndexed { i, (label, screen) ->
                ListRow(stringResource(label), Modifier.testTag(screen.simpleName), chevron = true, divider = i < MapNotices.lastIndex) {
                    context.startActivity(Intent(context, screen))
                }
            }
        }
        ListBox {
            ListRow(stringResource(R.string.settings_developer), Modifier.testTag("settingsDeveloper"), chevron = true, divider = false) {
                onPage(SettingsPage.DEVELOPER)
            }
        }
        Text(stringResource(R.string.settings_credits), Modifier.fillMaxWidth(), style = Type.Caption, textAlign = TextAlign.Center)
    }
}

/** The allergies to avoid, kept at once. */
@Composable
fun AllergySettingsScreen(allergies: List<Allergen>, onAllergies: (List<Allergen>) -> Unit, onBack: () -> Unit) {
    Page(stringResource(R.string.settings_allergies), onBack) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AllergenGrid(allergies, onAllergies)
            Text(stringResource(R.string.allergies_disclaimer), style = Type.Caption)
        }
    }
}

/** The app's languages; a tap switches at once. */
@Composable
fun LanguageSettingsScreen(onBack: () -> Unit) {
    val current = shownLanguage()
    Page(stringResource(R.string.language), onBack) {
        ListBox {
            Languages.forEachIndexed { i, (tag, name) ->
                ListRow(
                    stringResource(name), Modifier.testTag("language_$tag"),
                    checked = tag == current, divider = i < Languages.lastIndex
                ) { setLanguage(tag) }
            }
        }
    }
}

private fun recommendationStyleLabel(engine: String): Int =
    if (engine == Engine.RL) R.string.recommendation_quick else R.string.recommendation_default

@Composable
fun RecommendationSettingsScreen(engine: String, onEngine: (String) -> Unit, onBack: () -> Unit) {
    Page(stringResource(R.string.settings_recommendation), onBack) {
        ListBox {
            ListRow(
                stringResource(recommendationStyleLabel(Engine.DECISION_TREE)),
                Modifier.testTag("engine_${Engine.DECISION_TREE}"),
                detail = stringResource(R.string.recommendation_default_detail),
                checked = engine == Engine.DECISION_TREE
            ) { onEngine(Engine.DECISION_TREE) }
            ListRow(
                stringResource(recommendationStyleLabel(Engine.RL)),
                Modifier.testTag("engine_${Engine.RL}"),
                detail = stringResource(R.string.recommendation_quick_detail),
                checked = engine == Engine.RL, divider = false
            ) { onEngine(Engine.RL) }
        }
    }
}

/**
 * For the team: [onReset] takes the app back to its first launch. Clearing the
 * account's lists needs an account ([signedIn]); each row then says how it went ([cleared]).
 */
@Composable
fun DeveloperScreen(
    signedIn: Boolean,
    cleared: Map<SavedList, Clearing>,
    onClear: (SavedList) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit
) {
    Page(stringResource(R.string.settings_developer), onBack) {
        ListBox {
            ListRow(stringResource(R.string.dev_reset), Modifier.testTag("resetApp"), onClick = onReset)
            ClearRow(R.string.dev_clear_bookmarks, cleared[SavedList.BOOKMARKS], signedIn, Modifier.testTag("clearBookmarks"), divider = true) {
                onClear(SavedList.BOOKMARKS)
            }
            ClearRow(R.string.dev_clear_history, cleared[SavedList.HISTORY], signedIn, Modifier.testTag("clearHistory"), divider = false) {
                onClear(SavedList.HISTORY)
            }
        }
    }
}

@Composable
private fun ClearRow(@StringRes label: Int, state: Clearing?, signedIn: Boolean, modifier: Modifier, divider: Boolean, onClick: () -> Unit) {
    ListRow(
        stringResource(label), modifier,
        value = when (state) {
            Clearing.WORKING -> stringResource(R.string.dev_clearing)
            Clearing.DONE -> stringResource(R.string.dev_cleared)
            Clearing.FAILED -> stringResource(R.string.dev_clear_failed)
            null -> null
        },
        enabled = signedIn && state != Clearing.WORKING, divider = divider, onClick = onClick
    )
}

/** Every allergen as a round toggle, four to a row, in [Allergen] order. */
@Composable
fun AllergenGrid(picked: List<Allergen>, onChange: (List<Allergen>) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Allergen.entries.chunked(COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { allergen ->
                    CircleToggle(
                        stringResource(allergen.label), allergen in picked,
                        { on -> onChange(Allergen.entries.filter { if (it == allergen) on else it in picked }) },
                        Modifier.weight(1f).testTag("allergen_${allergen.id}")
                    )
                }
                repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

private const val COLUMNS = 4
