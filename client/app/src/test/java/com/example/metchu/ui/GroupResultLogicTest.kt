package com.example.metchu.ui

import com.example.metchu.Fixtures
import com.example.metchu.data.model.RoomState
import com.example.metchu.ui.group.dishesMeFirst
import com.example.metchu.ui.group.priceAt
import com.example.metchu.ui.group.restaurantMenu
import com.example.metchu.ui.main.Screen
import com.example.metchu.ui.main.roomScreenOf
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which room screen is up, and what an open restaurant of the group result lists. */
class GroupResultLogicTest {

    private val done = Fixtures.room("room_done").copy(decided = null)
    @Test
    fun theRestaurantsWaitForChuri() {
        assertEquals(Screen.GROUP_QUESTION, roomScreenOf(done, revealed = false, announced = false))
        assertEquals(Screen.GROUP_RESULT, roomScreenOf(done, revealed = true, announced = false))
        assertEquals(Screen.GROUP_QUESTION, roomScreenOf(done.copy(status = RoomState.ASKING), revealed = true, announced = false))
        assertEquals(Screen.LOBBY, roomScreenOf(done.copy(status = RoomState.LOBBY), revealed = true, announced = false))
    }

    @Test
    fun everyPhoneHearsTheDecisionOnceThenSeesIt() {
        val decided = done.copy(decided = 1)
        assertEquals(Screen.GROUP_DECIDED, roomScreenOf(decided, revealed = true, announced = false))
        assertEquals(Screen.GROUP_RESULT, roomScreenOf(decided, revealed = true, announced = true))
    }

    @Test
    fun aRoomThatFoundNothingSaysSo() {
        assertEquals(Screen.GROUP_NONE, roomScreenOf(done.copy(picks = emptyList()), revealed = true, announced = false))
        assertEquals(Screen.GROUP_NONE, roomScreenOf(done.copy(picks = null), revealed = false, announced = false))
    }

    @Test
    fun anOpenRestaurantListsMyDishFirstAtItsOwnPrice() {
        val pick = done.picks!!.first()
        val dishes = dishesMeFirst(done.copy(me = 1), pick)
        assertEquals(listOf(1, 0), dishes.map { it.second.id })
        assertEquals(5500, priceAt(dishes.first().first, pick))
        assertEquals(null, priceAt(dishes.first().first, pick.copy(lat = 0.0)))
    }

    @Test
    fun allMenusListsTheSuggestedDishesOnceThenTheOthers() {
        val pick = done.picks!!.first()
        val twice = pick.copy(menus = pick.menus + pick.menus.first().copy(memberId = 2))
        val menu = restaurantMenu(twice)
        assertEquals(pick.menus.map { it.food.foodId } + pick.others.map { it.foodId }, menu.map { it.foodId })
        assertEquals(6900, menu.first().price)
    }
}
