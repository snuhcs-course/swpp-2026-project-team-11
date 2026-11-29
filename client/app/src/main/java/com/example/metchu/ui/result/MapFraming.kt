package com.example.metchu.ui.result

/** How the map frames its places: around the one spot they all share, or the box holding them all. */
sealed interface Framing {
    data class Around(val point: Point) : Framing

    data class Span(val southWest: Point, val northEast: Point) : Framing
}

/** The framing of [points], or null for none. */
fun framing(points: List<Point>): Framing? = when (points.toSet().size) {
    0 -> null
    1 -> Framing.Around(points.first())
    else -> Framing.Span(Point(points.minOf { it.lat }, points.minOf { it.lng }), Point(points.maxOf { it.lat }, points.maxOf { it.lng }))
}
