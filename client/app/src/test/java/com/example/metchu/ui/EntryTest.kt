package com.example.metchu.ui

import com.example.metchu.ui.group.DELETE_KEY
import com.example.metchu.ui.group.inviteCode
import com.example.metchu.ui.group.typedCode
import com.example.metchu.ui.start.Entry
import com.example.metchu.ui.start.back
import com.example.metchu.ui.start.roomEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EntryTest {

    @Test
    fun anInvitesKakaoTalkButtonOpensTheJoinScreenWithItsCode() {
        assertEquals("0427", inviteCode("kakao0123abcd://kakaolink?code=0427"))
        assertEquals("0427", inviteCode("kakao0123abcd://kakaolink?from=x&code=0427&to=y"))
        for (link in listOf(null, "kakao0123abcd://kakaolink?code=427", "kakao0123abcd://kakaolink?code=04a7",
                            "kakao0123abcd://other?code=0427", "metchu://join/0427")) {
            assertNull(link, inviteCode(link))
        }
    }

    @Test
    fun aGuestGivesTheirNameBeforeEitherWayIntoARoom() {
        assertEquals(Entry.NAME, roomEntry(Entry.CREATE, guest = true))
        assertEquals(Entry.NAME, roomEntry(Entry.JOIN, guest = true))
        assertEquals(Entry.CREATE, roomEntry(Entry.CREATE, guest = false))
        assertEquals(Entry.JOIN, roomEntry(Entry.JOIN, guest = false))
    }

    @Test
    fun backFromARoomGoesToTheNameForAGuestAndHomeOtherwise() {
        assertEquals(Entry.NAME, Entry.CREATE.back(guest = true))
        assertEquals(Entry.NAME, Entry.JOIN.back(guest = true))
        assertEquals(Entry.HOME, Entry.JOIN.back(guest = false))
        for (entry in listOf(Entry.FILTER, Entry.NAME)) {
            assertEquals(Entry.HOME, entry.back(guest = true))
            assertEquals(Entry.HOME, entry.back(guest = false))
        }
    }
}

class KeypadTest {

    @Test
    fun digitsFillFourPlacesAndDeleteTakesTheLastBack() {
        assertEquals("3", typedCode("", '3'))
        assertEquals("3733", typedCode("373", '3'))
        assertEquals("3733", typedCode("3733", '1'))
        assertEquals("373", typedCode("3733", DELETE_KEY))
        assertEquals("", typedCode("", DELETE_KEY))
    }
}
