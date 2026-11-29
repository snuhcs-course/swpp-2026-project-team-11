package com.example.metchu.ui.group

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.metchu.R
import com.example.metchu.data.model.Allergen
import com.example.metchu.data.model.RoomMember

/** "No eggs, peanuts" or "No allergies", for the member list. */
@Composable
fun allergyText(member: RoomMember): String {
    val names = member.allergies.mapNotNull { id -> Allergen.entries.firstOrNull { it.id == id } }.map { stringResource(it.label) }
    return if (names.isEmpty()) stringResource(R.string.group_no_allergies)
    else stringResource(R.string.group_without, names.joinToString(", "))
}
