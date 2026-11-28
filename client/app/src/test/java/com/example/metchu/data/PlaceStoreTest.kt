package com.example.metchu.data

import com.example.metchu.data.repository.readPlace
import com.example.metchu.data.repository.storedPlace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaceStoreTest {
    @Test
    fun aPlaceReadsBackAsItWasKept() {
        assertEquals(37.46328 to 126.95015, readPlace(storedPlace(37.46328, 126.95015)))
    }

    @Test
    fun anythingElseReadsAsUnknown() {
        assertNull(readPlace(""))
        assertNull(readPlace("37.4"))
        assertNull(readPlace("north,126.9"))
        assertNull(readPlace("1,2,3"))
    }
}
