package com.example.metchu.ui

import androidx.compose.ui.text.font.FontWeight
import com.example.metchu.R
import com.example.metchu.data.model.RoomPick
import com.example.metchu.ui.common.boldened
import com.example.metchu.ui.common.endsInConsonant
import com.example.metchu.ui.common.takesEuro
import com.example.metchu.ui.group.chipRows
import com.example.metchu.ui.group.newestPicks
import com.example.metchu.ui.group.orIntro
import com.example.metchu.ui.main.ProblemButton
import com.example.metchu.ui.main.problemButton
import com.example.metchu.ui.main.unavailableMessage
import com.example.metchu.ui.result.CompassSwitch
import com.example.metchu.ui.result.Framing
import com.example.metchu.ui.result.MapNotices
import com.example.metchu.ui.result.Point
import com.example.metchu.ui.result.framing
import com.example.metchu.ui.result.mapLinks
import com.example.metchu.ui.result.nextTracking
import com.example.metchu.ui.result.pinColor
import com.example.metchu.ui.theme.Palette
import com.naver.maps.map.LocationTrackingMode
import com.naver.maps.map.app.LegalNoticeActivity
import com.naver.maps.map.app.OpenSourceLicenseActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParticleTest {

    @Test
    fun hangulGoesByItsFinalConsonant() {
        assertTrue(endsInConsonant("두레미담"))
        assertTrue(endsInConsonant("학생회관 식당"))
        assertFalse(endsInConsonant("버거"))
        assertFalse(endsInConsonant("카페"))
    }

    @Test
    fun digitsAndLettersGoByHowTheyAreRead() {
        assertTrue(endsInConsonant("301동"))
        assertTrue(endsInConsonant("Building 1"))
        assertFalse(endsInConsonant("Gate 2"))
        assertTrue(endsInConsonant("BHC GRILL"))
        assertFalse(endsInConsonant("CU"))
        assertFalse(endsInConsonant(""))
    }

    @Test
    fun euroFollowsAConsonantButNotRieul() {
        assertTrue(takesEuro("학생회관 식당"))
        assertTrue(takesEuro("301동"))
        assertFalse(takesEuro("버거"))
        assertFalse(takesEuro("서울대입구역 1번 출구"))
        assertFalse(takesEuro("포트폴"))
        assertTrue(takesEuro("Building 3"))
        assertFalse(takesEuro("Gate 1"))
        assertTrue(takesEuro("Room M"))
        assertFalse(takesEuro("BHC GRILL"))
        assertFalse(takesEuro(""))
    }

    @Test
    fun twoRestaurantsGetTheParticleOfTheFirst() {
        assertEquals(R.string.group_intro_two_consonant, orIntro("두레미담"))
        assertEquals(R.string.group_intro_two_vowel, orIntro("버거"))
    }

    @Test
    fun everyMentionOfTheDishIsBold() {
        val text = boldened("그럼 제육볶음이 딱이에요! 제육볶음", "제육볶음")
        val bold = text.spanStyles.filter { it.item.fontWeight == FontWeight.Bold }.map { it.start until it.end }
        assertEquals(listOf(3 until 7, 15 until 19), bold)
    }
}

class GroupStageTest {

    @Test
    fun membersFillTheBottomRowFirstFourToARow() {
        assertEquals(listOf(listOf(0, 1, 2)), chipRows(3))
        assertEquals(listOf(listOf(0, 1, 2, 3)), chipRows(4))
        assertEquals(listOf(listOf(4, 5, 6), listOf(0, 1, 2, 3)), chipRows(7))
    }

    @Test
    fun churiNamesTheLatestFind() {
        fun pick(name: String, batch: Int) = RoomPick(name, "balanced", null, null, emptyList(), emptyList(), 0, false, batch)
        val picks = listOf(pick("a", 0), pick("b", 1), pick("c", 1))
        assertEquals(listOf("b", "c"), newestPicks(picks).map { it.restaurant })
    }
}

class MapTest {

    @Test
    fun settingsOfferTheLegalNoticeAndLicencesNaverAsksForWithoutTheLogosTap() {
        assertEquals(listOf(LegalNoticeActivity::class.java, OpenSourceLicenseActivity::class.java), MapNotices.map { it.second })
    }

    @Test
    fun theMapCentresOnOneSpotAndBoxesSeveral() {
        val a = Point(37.46, 126.95)
        val b = Point(37.48, 126.94)
        assertNull(framing(emptyList()))
        assertEquals(Framing.Around(a), framing(listOf(a, a)))
        assertEquals(Framing.Span(Point(37.46, 126.94), Point(37.48, 126.95)), framing(listOf(a, b, a)))
    }

    @Test
    fun theChosenRestaurantsPinIsYellowAndTheOthersGrey() {
        assertEquals(Palette.Accent, pinColor(true))
        assertEquals(Palette.LineStrong, pinColor(false))
    }

    @Test
    fun theLocationButtonFollowsThenFacesThenStops() {
        assertEquals(LocationTrackingMode.Follow, nextTracking(LocationTrackingMode.None))
        assertEquals(LocationTrackingMode.Follow, nextTracking(LocationTrackingMode.NoFollow))
        assertEquals(LocationTrackingMode.Face, nextTracking(LocationTrackingMode.Follow))
        assertEquals(LocationTrackingMode.NoFollow, nextTracking(LocationTrackingMode.Face))
    }

    @Test
    fun aPlaceOpensInNaverMapThenAnyMapAppThenKakaoMapOnTheWeb() {
        val links = mapLinks("학생회관 식당", Point(37.46, 126.95), "com.example.metchu")
        assertTrue(links[0].startsWith("nmap://place?lat=37.46&lng=126.95&name=%ED%95%99"))
        assertTrue(links[0].endsWith("&appname=com.example.metchu"))
        assertTrue(links[1].startsWith("geo:37.46,126.95?q=37.46,126.95("))
        assertTrue(links[2].startsWith("https://map.kakao.com/link/map/"))
    }
}

class ProblemsTest {

    @Test
    fun aLostConnectionOrAServerErrorOffersToTryAgain() {
        assertEquals(ProblemButton.RETRY, problemButton(R.string.error_no_server))
        assertEquals(ProblemButton.RETRY, problemButton(R.string.error_server))
    }

    @Test
    fun aSessionOrRoomThatIsGoneGoesHome() {
        listOf(R.string.error_session_lost, R.string.error_engine_unavailable, R.string.error_area_llm, R.string.group_error_gone)
            .forEach { assertEquals(ProblemButton.HOME, problemButton(it)) }
    }

    @Test
    fun aWrongCodeGoesBackToTheCodeAndNoRestaurantBackToTheLobby() {
        listOf(
            R.string.group_error_not_found, R.string.group_error_started, R.string.group_error_full,
            R.string.group_error_attempts, R.string.group_error_unavailable, R.string.error_session_settings
        ).forEach { assertEquals(ProblemButton.BACK, problemButton(it)) }
    }

    @Test
    fun becomingTheHostIsOnlyANotice() {
        assertEquals(null, problemButton(R.string.group_now_host))
    }

    @Test
    fun nothingToRecommendSaysWhyInThisOrder() {
        assertEquals(R.string.unavailable_exhausted, unavailableMessage("exhausted", priced = true, hasAllergies = true))
        assertEquals(R.string.unavailable_no_priced_menu, unavailableMessage("empty_candidates", priced = true, hasAllergies = true))
        assertEquals(R.string.unavailable_no_safe_menu, unavailableMessage("empty_candidates", priced = false, hasAllergies = true))
        assertEquals(R.string.unavailable_no_menu, unavailableMessage("empty_candidates", priced = false, hasAllergies = false))
    }
}

class CompassSwitchTest {

    private val calls = mutableListOf<String>()
    private val switch = CompassSwitch(start = { calls += "start" }, stop = { calls += "stop" })

    @Test
    fun theCompassListensOnlyWhileWantedAndActive() {
        switch.wanted = true
        assertEquals(emptyList<String>(), calls)
        switch.active = true
        switch.wanted = false
        assertEquals(listOf("start", "stop"), calls)
    }

    @Test
    fun aFaceMapThatStopsAndStartsListensAgain() {
        switch.wanted = true
        switch.active = true
        switch.active = false
        switch.active = true
        assertEquals(listOf("start", "stop", "start"), calls)
        assertEquals(true, switch.wanted)
    }
}
