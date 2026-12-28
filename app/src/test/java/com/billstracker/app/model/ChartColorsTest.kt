package com.billstracker.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartColorsTest {
    private fun custom(id: Long, color: Long) = CategoryInfo("c:$id", "Custom $id", "🏷️", color, income = false, customId = id)

    @Test fun categoriesSharingAColorGetDifferentOnes() {
        val blueGrey = 0xFF78909C
        val ranked = Category.entries.filter { !it.income && it != Category.TRAVEL && it != Category.EDUCATION && it != Category.GIFTS }
            .map { CategoryInfo.from(it) } + custom(1, blueGrey) + custom(2, blueGrey)
        val colors = ChartColors.assign(ranked)
        assertEquals(ranked.map { it.key }.toSet(), colors.keys)
        val used = colors.entries.toList()
        for (i in used.indices) for (j in 0 until i) {
            val d = ChartColors.distance(used[i].value, used[j].value)
            assertTrue("${used[i].key} and ${used[j].key} look alike ($d)", d >= ChartColors.MIN_DISTANCE)
        }
    }

    @Test fun theBiggestCategoryKeepsItsColor() {
        val colors = ChartColors.assign(listOf(custom(1, 0xFF26A69A), CategoryInfo.from(Category.HEALTH)))
        assertEquals(0xFF26A69A, colors["c:1"])
        assertTrue(colors["HEALTH"] != 0xFF26A69A)
    }

    @Test fun moreCategoriesThanColorsStillWorks() {
        assertEquals(60, ChartColors.assign((1L..60L).map { custom(it, 0xFF78909C) }).size)
    }
}
