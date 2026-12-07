package com.billstracker.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.billstracker.app.model.Category
import com.billstracker.app.model.CategoryInfo

/**
 * In-memory list of all categories (built-in + the user's own), kept in sync with the database
 * by [ExpenseRepository]. Backed by Compose state so screens update when a category is added.
 */
object Categories {
    var custom: List<CustomCategory> by mutableStateOf(emptyList())
        internal set

    private val builtIn: Map<String, CategoryInfo> = Category.entries.associate { it.name to CategoryInfo.from(it) }

    /** Looks up a stored category key. Unknown or deleted keys fall back to Others / Other income. */
    fun of(key: String?, income: Boolean = false): CategoryInfo {
        if (key != null) {
            builtIn[key]?.let { return it }
            if (key.startsWith(CategoryInfo.CUSTOM_PREFIX)) {
                val id = key.removePrefix(CategoryInfo.CUSTOM_PREFIX).toLongOrNull()
                custom.firstOrNull { it.id == id }?.let { return it.toInfo() }
            }
        }
        return CategoryInfo.from(Category.fallback(income))
    }

    /** Categories to pick from: built-ins first, then the user's own. */
    fun forPicker(income: Boolean): List<CategoryInfo> =
        Category.builtIn(income).map { CategoryInfo.from(it) } + custom.filter { it.income == income }.map { it.toInfo() }
}
