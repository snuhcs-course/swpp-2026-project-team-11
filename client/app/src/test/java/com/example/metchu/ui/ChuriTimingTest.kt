package com.example.metchu.ui

import com.example.metchu.ui.common.ChuriTiming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ChuriTimingTest {

    @Test
    fun blinksComeEveryTwoAndAHalfToFiveSecondsSometimesTwice() {
        val random = Random(7)
        repeat(1_000) { assertTrue(ChuriTiming.blinkGap(random) in 2_500L until 5_000L) }
        val counts = List(1_000) { ChuriTiming.blinks(random) }
        assertEquals(setOf(1, 2), counts.toSet())
        assertTrue(counts.count { it == 2 } < counts.count { it == 1 })
    }

    @Test
    fun theHeadTiltsLessOftenThanTheEyesBlink() {
        val random = Random(7)
        repeat(1_000) { assertTrue(ChuriTiming.tiltGap(random) in 6_000L until 10_000L) }
    }
}
