package com.example.metchu.ui.group

import android.content.Intent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.metchu.R
import com.example.metchu.data.model.RoomMember
import com.example.metchu.data.model.RoomState
import com.example.metchu.ui.common.COLOR_FADE_MS
import com.example.metchu.ui.common.ChuriLayout
import com.example.metchu.ui.common.ChuriScreen
import com.example.metchu.ui.common.ListBox
import com.example.metchu.ui.common.ListRow
import com.example.metchu.ui.common.MetchuButton
import com.example.metchu.ui.common.RoundIconButton
import com.example.metchu.ui.common.ThinIcons
import com.example.metchu.ui.common.Unfolding
import com.example.metchu.ui.theme.Palette
import com.example.metchu.ui.theme.Type

/**
 * The room's code and who is here: this phone's member in yellow, the host and everyone's
 * allergies on the right. At the bottom a round button sends the invite, beside the host's start,
 * which needs someone else in the room, or, for everyone else, a grey note that the host starts.
 * With [onAddBot] (debug builds) the host also has a row that adds a test bot.
 * Back leaves the room.
 */
@Composable
fun LobbyScreen(room: RoomState, busy: Boolean, onStart: () -> Unit, onLeave: () -> Unit, onAddBot: (() -> Unit)? = null) {
    val present = room.members.filterNot { it.left }
    val full = present.size >= MAX_MEMBERS
    val context = LocalContext.current
    val invite = stringResource(R.string.group_share_text, room.code)
    ChuriScreen(
        stringResource(
            if (room.isHost) R.string.group_lobby_title_host else R.string.group_lobby_title_member
        ),
        ChuriLayout.PINNED,
        onBack = onLeave,
        content = {
            CodeCircles(room.code, Modifier.padding(horizontal = 20.dp).testTag("roomCode"))
            // The members sit just above the note; a full room scrolls inside its list.
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.Bottom
            ) {
                val count = if (full) stringResource(R.string.group_count_full, present.size) else stringResource(R.string.group_count, present.size)
                Crossfade(count, Modifier.padding(bottom = 6.dp), tween(COLOR_FADE_MS), label = "count") {
                    Text(it, Modifier.testTag("memberCount"), style = Type.Caption)
                }
                // Who joins unfolds into the list and who leaves folds out of it.
                val here = remember { present.map { it.id }.toSet() }
                ListBox(Modifier.weight(1f, fill = false)) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        room.members.forEach { member ->
                            key(member.id) {
                                Unfolding(!member.left, appears = member.id !in here) {
                                    val last = member.id == present.lastOrNull()?.id
                                    MemberRow(member, me = member.id == room.me, host = member.id == room.host, divider = !full || !last)
                                }
                            }
                        }
                        val addBot = onAddBot.takeIf { room.isHost && !full }
                        Unfolding(!full) { ListRow(stringResource(R.string.group_waiting_friends), labelColor = Palette.TextSecondary, divider = addBot != null) }
                        if (addBot != null) {
                            ListRow(
                                stringResource(R.string.group_add_bot), Modifier.testTag("addBot"),
                                divider = false, enabled = !busy, onClick = addBot
                            )
                        }
                    }
                }
            }
        }
    ) {
        Text(stringResource(R.string.group_note, room.roundSeconds), Modifier.padding(bottom = 8.dp), style = Type.Caption)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RoundIconButton(
                ThinIcons.Share, stringResource(R.string.group_share),
                {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, invite)
                    context.startActivity(Intent.createChooser(send, null))
                },
                Modifier.testTag("share")
            )
            // A member who becomes the host sees the start button fade in.
            Crossfade(room.isHost, Modifier.weight(1f), tween(COLOR_FADE_MS), label = "host") { host ->
                if (host) {
                    // Starting builds the group's menus and can take seconds: the button stays disabled meanwhile.
                    val ready = present.size >= 2
                    MetchuButton(
                        stringResource(R.string.group_start, present.size), onStart, Modifier.testTag("startRoom"),
                        enabled = ready, busy = ready && busy
                    )
                } else {
                    MetchuButton(stringResource(R.string.group_host_will_start), {}, Modifier.testTag("hostStarts"), enabled = false)
                }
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
