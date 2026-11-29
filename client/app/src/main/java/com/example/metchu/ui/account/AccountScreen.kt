package com.example.metchu.ui.account

import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.metchu.R
import com.example.metchu.data.repository.Account
import com.example.metchu.ui.common.ButtonKind
import com.example.metchu.ui.common.COLOR_FADE_MS
import com.example.metchu.ui.common.ListBox
import com.example.metchu.ui.common.ListRow
import com.example.metchu.ui.common.MetchuButton
import com.example.metchu.ui.common.Page
import com.example.metchu.ui.common.TextFieldRow
import com.example.metchu.ui.common.TextLink
import com.example.metchu.ui.common.Unfolding
import com.example.metchu.ui.common.lastNonNull
import com.example.metchu.ui.theme.Palette
import com.example.metchu.ui.theme.Type

/**
 * Logging in, or signing up with the link under the button, with a username and password in one box;
 * or with Google ([onGoogle] is null when this build has no Google client ID). [error] shows in
 * yellow under the line below the box (the sign-up rules), which stays.
 */
@Composable
fun LoginScreen(
    busy: Boolean,
    @StringRes error: Int?,
    onLogIn: (username: String, password: String) -> Unit,
    onSignUp: (username: String, password: String, confirmation: String) -> Unit,
    onGoogle: (() -> Unit)?,
    onModeChange: () -> Unit,
    onBack: () -> Unit
) {
    var signUp by rememberSaveable { mutableStateOf(false) }
    var username by rememberSaveable { mutableStateOf("") }
    // Passwords are not saved with the screen's state.
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    val submit = { if (signUp) onSignUp(username, password, confirmation) else onLogIn(username, password) }

    Page(stringResource(if (signUp) R.string.account_sign_up else R.string.account_log_in), onBack, Modifier.imePadding()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ListBox {
                TextFieldRow(username, { username = it }, stringResource(R.string.account_username), Modifier.testTag("accountUsername"))
                TextFieldRow(
                    password, { password = it }, stringResource(R.string.account_password), Modifier.testTag("accountPassword"),
                    secret = true, action = if (signUp) ImeAction.Next else ImeAction.Done, onDone = submit, divider = signUp
                )
                Unfolding(signUp) {
                    TextFieldRow(
                        confirmation, { confirmation = it }, stringResource(R.string.account_password_again), Modifier.testTag("accountConfirm"),
                        secret = true, action = ImeAction.Done, onDone = submit, divider = false
                    )
                }
            }
            Crossfade(if (signUp) R.string.account_rules else R.string.account_why, animationSpec = tween(COLOR_FADE_MS), label = "rules") {
                Text(stringResource(it), style = Type.Caption)
            }
            ProblemLine(error)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MetchuButton(
                stringResource(if (signUp) R.string.account_sign_up else R.string.account_log_in), submit,
                Modifier.testTag("accountSubmit"), busy = busy
            )
            if (onGoogle != null) {
                MetchuButton(stringResource(R.string.account_google), onGoogle, Modifier.testTag("accountGoogle"), kind = ButtonKind.SECONDARY, enabled = !busy)
            }
        }
        Crossfade(signUp, Modifier.padding(top = 9.dp), tween(COLOR_FADE_MS), label = "switch") { up ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
                Text(stringResource(if (up) R.string.account_have_one else R.string.account_have_none), style = Type.Caption)
                TextLink(
                    stringResource(if (up) R.string.account_log_in else R.string.account_sign_up),
                    { signUp = !up; onModeChange() }, Modifier.testTag("accountSwitch"), Palette.Text
                )
            }
        }
    }
}

/** What went wrong, in yellow, unfolding into place and folding away once it is put right. */
@Composable
private fun ProblemLine(@StringRes error: Int?) {
    val shown = lastNonNull(error)
    Unfolding(error != null) {
        if (shown != null) Text(stringResource(shown), Modifier.testTag("accountError"), style = Type.Caption, color = Palette.Accent)
    }
}

/**
 * The signed-in account: its username, its Google link (tap to link one when [onLinkGoogle]
 * is given and none is linked yet) and logging out.
 */
@Composable
fun AccountScreen(account: Account, @StringRes error: Int?, onLinkGoogle: (() -> Unit)?, onLogOut: () -> Unit, onBack: () -> Unit) {
    val email = account.user.googleEmail
    val link = onLinkGoogle.takeIf { email == null }
    Page(stringResource(R.string.settings_account), onBack) {
        ListBox {
            ListRow(stringResource(R.string.account_username), Modifier.testTag("accountName"), value = account.user.username)
            ListRow(
                stringResource(R.string.account_google_row), Modifier.testTag("accountGoogleLink"),
                value = when {
                    email == null -> stringResource(R.string.account_google_none)
                    email.isEmpty() -> stringResource(R.string.account_google_linked)
                    else -> email
                },
                chevron = link != null, divider = false, onClick = link
            )
        }
        ProblemLine(error)
        ListBox {
            ListRow(stringResource(R.string.account_log_out), Modifier.testTag("accountLogOut"), divider = false, onClick = onLogOut)
        }
    }
}
