package com.example.metchu.ui.group

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.metchu.R
import com.example.metchu.data.model.RoomMember
import com.example.metchu.data.model.RoomState
import com.example.metchu.ui.common.ChuriLayout
import com.example.metchu.ui.common.ChuriScreen
import com.example.metchu.ui.common.ListBox
import com.example.metchu.ui.common.ListRow
import com.example.metchu.ui.common.MetchuButton
import com.example.metchu.ui.common.SmallButton
import com.example.metchu.ui.theme.Palette
import com.example.metchu.ui.theme.Type

/**
 * The room's code with an invite to send, and who is here: this phone's member in yellow, the
 * host and everyone's allergies on the right. The host starts once two people are in; everyone
 * else waits for that. Back leaves the room.
 */
@Composable
fun LobbyScreen(room: RoomState, busy: Boolean, onStart: () -> Unit, onLeave: () -> Unit) {
    val present = room.members.filterNot { it.left }
    val context = LocalContext.current
    val invite = stringResource(R.string.group_share_text, room.code)
    ChuriScreen(
        stringResource(if (room.isHost) R.string.group_lobby_title_host else R.string.group_lobby_title_member),
        ChuriLayout.PINNED,
        onBack = onLeave,
        content = {
            CodeCircles(room.code, Modifier.padding(horizontal = 20.dp).testTag("roomCode"))
            SmallButton(
                stringResource(R.string.group_share),
                {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, invite)
                    context.startActivity(Intent.createChooser(send, null))
                },
                Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp).testTag("share")
            )
            // The members sit just above the note; a full room scrolls inside its list.
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.Bottom
            ) {
                Text(stringResource(R.string.group_count, present.size), Modifier.padding(bottom = 6.dp), style = Type.Caption)
                ListBox(Modifier.weight(1f, fill = false)) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        val waiting = present.size < MAX_MEMBERS
                        present.forEachIndexed { i, member ->
                            MemberRow(member, me = member.id == room.me, host = member.id == room.host, divider = waiting || i < present.lastIndex)
                        }
                        if (waiting) ListRow(stringResource(R.string.group_waiting_friends), labelColor = Palette.TextSecondary, divider = false)
                    }
                }
            }
        }
    ) {
        Text(stringResource(R.string.group_note, room.roundSeconds), Modifier.padding(bottom = 8.dp), style = Type.Caption)
        if (room.isHost) {
            // Starting builds the group's menus and can take seconds: the button spins meanwhile.
            val ready = present.size >= 2
            MetchuButton(
                if (ready) stringResource(R.string.group_start, present.size) else stringResource(R.string.group_need_more),
                onStart, Modifier.testTag("startRoom"), enabled = ready, busy = ready && busy
            )
        } else {
            Box(Modifier.fillMaxWidth().height(40.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.group_host_will_start), style = Type.Body, color = Palette.TextSecondary)
            }
        }
    }
}

@Composable
private fun MemberRow(member: RoomMember, me: Boolean, host: Boolean, divider: Boolean) {
    val notes = listOfNotNull(
        stringResource(R.string.group_host).takeIf { host },
        allergyText(member).takeIf { member.allergies.isNotEmpty() }
    )
    ListRow(
        if (me) stringResource(R.string.group_me_row, member.name) else member.name,
        Modifier.testTag("member_${member.id}"),
        value = notes.joinToString(" · ").ifEmpty { null },
        labelColor = Palette.Accent.takeIf { me },
        divider = divider
    )
}

const val MAX_MEMBERS = 8
