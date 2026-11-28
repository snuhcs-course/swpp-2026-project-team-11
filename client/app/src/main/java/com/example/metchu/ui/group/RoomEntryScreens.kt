package com.example.metchu.ui.group

import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.metchu.R
import com.example.metchu.data.network.RoomApi
import com.example.metchu.data.repository.Area
import com.example.metchu.data.repository.Price
import com.example.metchu.ui.common.Capsule
import com.example.metchu.ui.common.ChoiceRow
import com.example.metchu.ui.common.ChuriLayout
import com.example.metchu.ui.common.ChuriScreen
import com.example.metchu.ui.common.ListBox
import com.example.metchu.ui.common.MetchuButton
import com.example.metchu.ui.common.TextFieldRow
import com.example.metchu.ui.main.UiError
import com.example.metchu.ui.start.FilterList
import com.example.metchu.ui.start.FilterNote
import com.example.metchu.ui.start.Meal
import com.example.metchu.ui.start.startBlocker
import com.example.metchu.ui.theme.Type

/*
 * The ways into a room (Figma 01-home, group): a guest's name, then a new room's choices or
 * the code of someone else's.
 */

/** A guest names themselves before creating or joining a room; [initial] is the name they gave last. */
@Composable
fun NameScreen(initial: String, onBack: () -> Unit, onName: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial) }
    val next = { if (name.isNotBlank()) onName(name.trim()) }
    // The keyboard pushes the field and the button up instead of covering them.
    ChuriScreen(stringResource(R.string.group_name_ask), ChuriLayout.PINNED, Modifier.imePadding(), onBack = onBack) {
        ListBox {
            TextFieldRow(
                name, { name = it.take(MAX_NAME) }, stringResource(R.string.group_name_hint), Modifier.testTag("name"),
                action = ImeAction.Done, onDone = next, divider = false
            )
        }
        Text(stringResource(R.string.group_name_body), Modifier.padding(bottom = 8.dp), style = Type.Caption)
        MetchuButton(stringResource(R.string.group_name_next), next, Modifier.testTag("nameNext"), enabled = name.isNotBlank())
    }
}

/**
 * A new room: the filter's choices and how long each question waits ([roundSeconds]). When
 * creating fails Churi says why ([error]) instead of asking.
 */
@Composable
fun CreateRoomScreen(
    meal: Meal,
    onMeal: (Meal) -> Unit,
    areas: Set<Area>,
    onAreas: (Set<Area>) -> Unit,
    prices: Set<Price>,
    onPrices: (Set<Price>) -> Unit,
    roundSeconds: Int,
    onRoundSeconds: (Int) -> Unit,
    busy: Boolean,
    error: UiError?,
    onBack: () -> Unit,
    onCreate: () -> Unit
) {
    ChuriScreen(stringResource(error?.message ?: R.string.group_create_ask), ChuriLayout.PINNED, onBack = onBack) {
        FilterList(meal, onMeal, areas, onAreas, prices, onPrices) {
            ChoiceRow(stringResource(R.string.filter_round), divider = false) {
                RoomApi.ROUND_SECONDS.forEach {
                    Capsule(
                        stringResource(R.string.start_round_seconds, it), it == roundSeconds, { onRoundSeconds(it) },
                        Modifier.testTag("roundSeconds_$it"), Role.RadioButton
                    )
                }
            }
        }
        FilterNote()
        val blocker = startBlocker(areas, prices)
        MetchuButton(
            stringResource(blocker ?: R.string.group_create), onCreate, Modifier.testTag("create"),
            enabled = blocker == null, busy = busy
        )
    }
}
