package com.example.metchu.ui.group

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.metchu.R
import com.example.metchu.ui.theme.MetchuColors
import com.example.metchu.ui.theme.MetchuType

/** Asks before leaving a room whose questions have started: nobody can come back into it. */
@Composable
fun LeaveRoomDialog(onLeave: () -> Unit, onStay: () -> Unit) {
    AlertDialog(
        onDismissRequest = onStay,
        confirmButton = {
            TextButton(onLeave, Modifier.testTag("leaveConfirm")) {
                Text(stringResource(R.string.group_leave_confirm), style = MetchuType.Button, color = MetchuColors.Primary)
            }
        },
        dismissButton = {
            TextButton(onStay) {
                Text(stringResource(R.string.group_leave_stay), style = MetchuType.Button, color = MetchuColors.Grey600)
            }
        },
        title = { Text(stringResource(R.string.group_leave_title), style = MetchuType.Item) },
        text = { Text(stringResource(R.string.group_leave_body), style = MetchuType.Body) },
        shape = RoundedCornerShape(20.dp),
        containerColor = Color.White
    )
}
