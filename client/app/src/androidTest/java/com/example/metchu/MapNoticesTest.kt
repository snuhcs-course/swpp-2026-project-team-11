package com.example.metchu

import android.app.Instrumentation
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.metchu.data.model.Engine
import com.example.metchu.ui.result.plainOptions
import com.example.metchu.ui.settings.SettingsScreen
import com.naver.maps.map.NaverMapOptions
import com.naver.maps.map.app.LegalNoticeActivity
import com.naver.maps.map.app.OpenSourceLicenseActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** NAVER's logo takes no tap, so Settings opens the SDK's legal notice and licences instead. */
@RunWith(AndroidJUnit4::class)
class MapNoticesTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theMapsLogoTakesNoTap() {
        assertFalse(plainOptions(NaverMapOptions()).isLogoClickEnabled)
    }

    @Test
    fun theSettingsRowsOpenTheSdksLegalNoticeAndLicences() {
        compose.setContent {
            SettingsScreen(null, emptyList(), Engine.DECISION_TREE, onAccount = {}, onPage = {}, onBack = {})
        }
        for (screen in listOf(LegalNoticeActivity::class.java, OpenSourceLicenseActivity::class.java)) {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val opened = instrumentation.addMonitor(screen.name, Instrumentation.ActivityResult(0, null), true)
            compose.onNodeWithTag(screen.simpleName).performScrollTo().performClick()
            compose.waitForIdle()
            assertEquals(1, opened.hits)
            instrumentation.removeMonitor(opened)
        }
    }
}
