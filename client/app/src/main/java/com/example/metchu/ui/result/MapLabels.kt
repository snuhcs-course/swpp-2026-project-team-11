package com.example.metchu.ui.result

import kotlin.math.abs

/** A pin's name label on screen, in pixels: centred on its place. */
data class LabelBox(val x: Float, val y: Float, val width: Float, val height: Float)

/**
 * Whether any two labels would overlap. Then the map names only the chosen restaurant and
 * shows the others as dots, until the user zooms in far enough for every name to fit.
 */
fun labelsOverlap(labels: List<LabelBox>): Boolean = labels.indices.any { i ->
    (i + 1 until labels.size).any { j ->
        val a = labels[i]
        val b = labels[j]
        abs(a.x - b.x) < (a.width + b.width) / 2 && abs(a.y - b.y) < (a.height + b.height) / 2
    }
}
