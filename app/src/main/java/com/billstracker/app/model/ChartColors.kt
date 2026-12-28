package com.billstracker.app.model

import kotlin.math.cbrt
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Picks chart colors that can be told apart. Several categories can share a color (custom ones often do),
 * which makes their slices look like one category.
 */
object ChartColors {
    /** Colors closer than this look the same in a thin slice. */
    const val MIN_DISTANCE = 0.075

    /** Stand-ins for categories whose own color is taken. */
    private val spares = listOf(
        0xFF1E88E5, 0xFFF4511E, 0xFFFDD835, 0xFF3949AB, 0xFFD81B60, 0xFF00ACC1, 0xFF6D4C41, 0xFF43A047,
        0xFFCE93D8, 0xFFFFAB91, 0xFF9E9D24, 0xFF90CAF9, 0xFF546E7A, 0xFFC62828, 0xFF8E24AA, 0xFFA5D6A7,
    )

    /**
     * A color for each category, by key. [ranked] is biggest first: the bigger category keeps its own color
     * and a smaller one that looks the same gets a stand-in.
     */
    fun assign(ranked: List<CategoryInfo>): Map<String, Long> {
        val result = mutableMapOf<String, Long>()
        val clashing = mutableListOf<CategoryInfo>()
        ranked.forEach { c ->
            if (result.values.all { distance(it, c.colorHex) >= MIN_DISTANCE }) result[c.key] = c.colorHex else clashing += c
        }
        clashing.forEach { c ->
            fun room(color: Long) = result.values.minOf { distance(it, color) }
            result[c.key] = spares.firstOrNull { room(it) >= MIN_DISTANCE } ?: spares.maxBy { room(it) }
        }
        return result
    }

    /** How different two ARGB colors look (distance in OKLab, where 0 is identical and black to white is 1). */
    fun distance(a: Long, b: Long): Double {
        val x = lab(a)
        val y = lab(b)
        return sqrt((0..2).sumOf { (x[it] - y[it]).pow(2) })
    }

    private fun lab(argb: Long): DoubleArray {
        fun channel(shift: Int): Double {
            val v = ((argb shr shift) and 0xFF) / 255.0
            return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        val r = channel(16)
        val g = channel(8)
        val b = channel(0)
        val l = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
        val m = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
        val s = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
        return doubleArrayOf(
            0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
            1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
            0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s,
        )
    }
}
