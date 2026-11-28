package com.example.metchu.ui.account

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.metchu.R
import com.example.metchu.data.repository.Account
import com.example.metchu.ui.common.ButtonKind
import com.example.metchu.ui.common.ListBox
import com.example.metchu.ui.common.ListRow
import com.example.metchu.ui.common.MetchuButton
import com.example.metchu.ui.common.Page
import com.example.metchu.ui.common.TextFieldRow
import com.example.metchu.ui.theme.Palette
import com.example.metchu.ui.theme.Type

/**
 * Logging in, or signing up with the link under the button, with a username and password in one box;
 * or with Google ([onGoogle] is null when this build has no Google client ID). [error] takes
 * the place of the line under the box.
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
                if (signUp) {
                    TextFieldRow(
                        confirmation, { confirmation = it }, stringResource(R.string.account_password_again), Modifier.testTag("accountConfirm"),
                        secret = true, action = ImeAction.Done, onDone = submit, divider = false
                    )
                }
            }
            if (error != null) {
                Text(stringResource(error), Modifier.testTag("accountError"), style = Type.Caption, color = Palette.Text)
            } else {
                Text(stringResource(if (signUp) R.string.account_rules else R.string.account_why), style = Type.Caption)
            }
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
        Row(Modifier.fillMaxWidth().padding(top = 9.dp), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
            Text(stringResource(if (signUp) R.string.account_have_one else R.string.account_have_none), style = Type.Caption)
            Text(
                stringResource(if (signUp) R.string.account_log_in else R.string.account_sign_up),
                Modifier.clickable(role = Role.Button) { signUp = !signUp; onModeChange() }.testTag("accountSwitch"),
                style = Type.Caption.copy(textDecoration = TextDecoration.Underline),
                color = Palette.Text
            )
        }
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
        if (error != null) Text(stringResource(error), Modifier.testTag("accountError"), style = Type.Caption, color = Palette.Text)
        ListBox {
            ListRow(stringResource(R.string.account_log_out), Modifier.testTag("accountLogOut"), divider = false, onClick = onLogOut)
        }
    }
}
