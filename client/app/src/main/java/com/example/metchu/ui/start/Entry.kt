package com.example.metchu.ui.start

/**
 * The screens before a session or a room: home, the solo filter, and the two ways into a room,
 * [CREATE] and [JOIN], which a guest reaches through [NAME].
 */
enum class Entry { HOME, FILTER, NAME, CREATE, JOIN }

/** Where a way into a room opens: a [guest] gives their name first. */
fun roomEntry(way: Entry, guest: Boolean): Entry = if (guest) Entry.NAME else way

/** Where Back goes: from a way into a room back to a guest's name, otherwise home. */
fun Entry.back(guest: Boolean): Entry = if (guest && (this == Entry.CREATE || this == Entry.JOIN)) Entry.NAME else Entry.HOME
