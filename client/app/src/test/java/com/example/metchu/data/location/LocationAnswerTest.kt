package com.example.metchu.data.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationAnswerTest {

    @Test
    fun allowedIsGrantedWhateverCameBefore() {
        assertEquals(LocationAnswer.GRANTED, locationAnswer(granted = true, rationaleBefore = true, rationaleAfter = false, refusedBefore = true))
    }

    @Test
    fun aFirstRefusalOrADialogClosedUnansweredCanBeAskedAgain() {
        assertEquals(LocationAnswer.DENIED, locationAnswer(granted = false, rationaleBefore = false, rationaleAfter = true, refusedBefore = false))
        assertEquals(LocationAnswer.DENIED, locationAnswer(granted = false, rationaleBefore = false, rationaleAfter = false, refusedBefore = false))
    }

    @Test
    fun noRationaleAfterAnEarlierRefusalIsBlocked() {
        assertEquals(LocationAnswer.BLOCKED, locationAnswer(granted = false, rationaleBefore = true, rationaleAfter = false, refusedBefore = true))
        assertEquals(LocationAnswer.BLOCKED, locationAnswer(granted = false, rationaleBefore = false, rationaleAfter = false, refusedBefore = true))
    }

    @Test
    fun onlyAndroid13AndLaterLetTheAppGiveUpLocation() {
        assertFalse(canGiveUpPermissions(32))
        assertTrue(canGiveUpPermissions(33))
        assertTrue(canGiveUpPermissions(36))
    }

    @Test
    fun theLastAnswerIsReadBackByNameAndNeverAskedIsNull() {
        for (answer in LocationAnswer.entries) assertEquals(answer, storedLocationAnswer(answer.name))
        assertNull(storedLocationAnswer(null))
        assertNull(storedLocationAnswer("SOMETHING_ELSE"))
    }
}
