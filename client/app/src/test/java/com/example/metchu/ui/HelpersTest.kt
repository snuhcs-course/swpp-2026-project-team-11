package com.example.metchu.ui

import android.content.ActivityNotFoundException
import com.example.metchu.Fixtures
import com.example.metchu.R
import com.example.metchu.data.model.Offer
import com.example.metchu.data.repository.Area
import com.example.metchu.data.repository.Price
import com.example.metchu.ui.question.phaseText
import com.example.metchu.ui.question.progressFill
import com.example.metchu.ui.result.Point
import com.example.metchu.ui.result.cafeteriaList
import com.example.metchu.ui.result.directionsLinks
import com.example.metchu.ui.result.openFirst
import com.example.metchu.ui.start.CampusAddressPoint
import com.example.metchu.ui.start.Meal
import com.example.metchu.ui.start.homeCenter
import com.example.metchu.ui.start.startBlocker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressTest {

    @Test
    fun theBarFillsFastFirstAndNeverReachesTheEndBeforeADish() {
        assertEquals(0f, progressFill(0, null), 0f)
        assertEquals(0.28f, progressFill(1, null), 0.001f)
        assertTrue(progressFill(2, null) - progressFill(1, null) < progressFill(1, null))
        assertEquals(0.95f, progressFill(40, null), 0f)
    }

    @Test
    fun aQuestionCapKeepsTheBarAtLeastAtTheAnsweredShare() {
        // The curve alone would show 28 % after one answer; the cap says half done.
        assertEquals(0.5f, progressFill(1, 2), 0f)
        assertEquals(0.95f, progressFill(10, 10), 0f)
    }

    @Test
    fun thePhaseFollowsTheFill() {
        assertEquals(R.string.phase_start, phaseText(0.1f))
        assertEquals(R.string.phase_narrowing, phaseText(0.5f))
        assertEquals(R.string.phase_almost, phaseText(0.9f))
    }
}

class MealTest {

    @Test
    fun theStartScreenPicksTheNextMealByTheHour() {
        assertEquals(Meal.BREAKFAST, Meal.at(7))
        assertEquals(Meal.LUNCH, Meal.at(10))
        assertEquals(Meal.LUNCH, Meal.at(14))
        assertEquals(Meal.DINNER, Meal.at(15))
        assertEquals(Meal.DINNER, Meal.at(23))
    }

    @Test
    fun mealCodesAreTheServers() {
        assertEquals(listOf("BR", "LU", "DN"), Meal.entries.map { it.code })
        assertEquals(Meal.DINNER, Meal.of("DN"))
        assertEquals(null, Meal.of(null))
    }
}

class CafeteriasTest {

    private val food = Fixtures.state("recommendation").step.food!!
    private val hall = Offer("220동식당", "LU", 5900, 37.46451, 126.95424)
    private val unlocated = Offer("기숙사식당", "LU", null, null, null)

    @Test
    fun cafeteriasKeepTheServersOrderAndAnUnlocatedOneHasNoPoint() {
        val list = cafeteriaList(food.copy(offers = listOf(unlocated, hall)))
        assertEquals(listOf(listOf(unlocated), listOf(hall)), list.map { it.offers })
        assertEquals(listOf(null, Point(37.46451, 126.95424)), list.map { it.point })
    }

    @Test
    fun aRestaurantServingSeveralMealsIsOneItemHoldingEach() {
        val dinner = hall.copy(meal = "DN", price = 6500)
        val list = cafeteriaList(food.copy(offers = listOf(hall, dinner, hall)))
        assertEquals(listOf(listOf(hall, dinner)), list.map { it.offers })
        assertEquals(setOf("LU", "DN"), list.single().meals)
    }

    @Test
    fun aRestaurantSellingSeveralVariantsIsOneItemInTheServersOrder() {
        val cheese = hall.copy(menuName = "치즈피자")
        val pepperoni = hall.copy(menuName = "페퍼로니피자", price = 7000)
        val list = cafeteriaList(food.copy(offers = listOf(cheese, unlocated, pepperoni)))
        assertEquals(listOf(hall.restaurant, unlocated.restaurant), list.map { it.restaurant })
        assertEquals(listOf(cheese, pepperoni), list.first().offers)
    }

    @Test
    fun aRestaurantsAddressComesFromAnyOfItsOffers() {
        val list = cafeteriaList(food.copy(offers = listOf(hall.copy(menuName = "A"), hall.copy(menuName = "B", address = "관악로 1"))))
        assertEquals("관악로 1", list.single().address)
    }
}

class AreaTest {

    @Test
    fun areaIdsAreTheServers() {
        assertEquals(listOf("campus", "snu_station", "nakseongdae"), Area.entries.map { it.id })
    }

    @Test
    fun theHomeMapOpensOnThePhonesLastFixWhenAllowedElseOnTheCampusAddress() {
        val phone = Point(37.4769, 126.9637)
        assertEquals(phone, homeCenter(allowed = true, last = phone))
        assertEquals(Point(37.459882, 126.951905), homeCenter(allowed = true, last = null))
        assertEquals(CampusAddressPoint, homeCenter(allowed = false, last = phone))
        assertEquals(CampusAddressPoint, homeCenter(allowed = false, last = null))
    }
}

class StartBlockerTest {

    @Test
    fun startWaitsForAnAreaThenAPriceRange() {
        val areas = setOf(Area.CAMPUS)
        val prices = setOf(Price.MID)
        assertEquals(R.string.start_pick_area, startBlocker(emptySet(), emptySet()))
        assertEquals(R.string.start_pick_area, startBlocker(emptySet(), prices))
        assertEquals(R.string.start_pick_price, startBlocker(areas, emptySet()))
        assertNull(startBlocker(areas, prices))
    }
}

class DirectionsTest {

    @Test
    fun directionsAreOpenedOnlyWhenAnAppTakesALink() {
        val tried = mutableListOf<String>()
        assertTrue(openFirst(listOf("nmap://a", "https://b")) { tried += it; if (it == "nmap://a") throw ActivityNotFoundException() })
        assertEquals(listOf("nmap://a", "https://b"), tried)
        assertFalse(openFirst(listOf("nmap://a", "https://b")) { throw ActivityNotFoundException() })
    }

    @Test
    fun naverMapIsTriedFirstThenKakaoMapsWebLinkWithOnlyTheDestination() {
        val links = directionsLinks("학생회관식당 2층", Point(37.4592, 126.9504), "com.example.metchu")
        val name = "%ED%95%99%EC%83%9D%ED%9A%8C%EA%B4%80%EC%8B%9D%EB%8B%B9%202%EC%B8%B5"
        assertEquals(
            listOf(
                "nmap://route/walk?dlat=37.4592&dlng=126.9504&dname=$name&appname=com.example.metchu",
                "https://map.kakao.com/link/to/$name,37.4592,126.9504"
            ),
            links
        )
    }
}
