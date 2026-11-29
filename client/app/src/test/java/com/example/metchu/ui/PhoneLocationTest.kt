package com.example.metchu.ui

import android.location.LocationListener
import android.os.Bundle
import com.example.metchu.ui.result.fixListener
import org.junit.Assert.assertNotEquals
import org.junit.Test

class PhoneLocationTest {
    @Test
    fun theListenerAnswersTheProviderCallbacksOfOlderAndroids() {
        val listener = fixListener {}.javaClass
        listOf(
            listener.getMethod("onProviderEnabled", String::class.java),
            listener.getMethod("onProviderDisabled", String::class.java),
            listener.getMethod("onStatusChanged", String::class.java, Int::class.javaPrimitiveType, Bundle::class.java)
        ).forEach { assertNotEquals(it.name, LocationListener::class.java, it.declaringClass) }
    }
}
