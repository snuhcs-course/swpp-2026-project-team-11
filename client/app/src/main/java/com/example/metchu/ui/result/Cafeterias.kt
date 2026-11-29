package com.example.metchu.ui.result

import com.example.metchu.data.model.Food
import com.example.metchu.data.model.Offer

/** A place on the map, in degrees. */
data class Point(val lat: Double, val lng: Double)

/**
 * One restaurant serving the dish: each meal and sales menu it sells the dish at (times and
 * prices can differ), in the server's order.
 */
data class Cafeteria(val offers: List<Offer>) {
    val restaurant: String get() = offers.first().restaurant
    val point: Point? get() = offers.first().let { if (it.lat != null && it.lng != null) Point(it.lat, it.lng) else null }
    val address: String? get() = offers.firstNotNullOfOrNull { it.address }
    val meals: Set<String> get() = offers.mapTo(mutableSetOf()) { it.meal }
}

/**
 * The restaurants serving [food], one item each in the server's order, holding each of its
 * meals and sales menus once. The session already holds only the picked area.
 */
fun cafeteriaList(food: Food): List<Cafeteria> =
    food.offers.distinctBy { Triple(it.restaurant, it.meal, it.menuName) }.groupBy { it.restaurant }.values.map(::Cafeteria)
