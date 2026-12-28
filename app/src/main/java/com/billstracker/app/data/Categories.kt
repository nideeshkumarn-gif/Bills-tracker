package com.billstracker.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.billstracker.app.model.Category
import com.billstracker.app.model.CategoryInfo

/**
 * In-memory list of all categories (built-in + the user's own), kept in sync with the database
 * by [ExpenseRepository]. Backed by Compose state so screens update when a category changes.
 */
object Categories {
    var custom: List<CustomCategory> by mutableStateOf(emptyList())
        internal set

    /** The user's changes to built-in categories, by key. */
    var edits: Map<String, BuiltInEdit> by mutableStateOf(emptyMap())
        internal set

    /**
     * Looks up a stored category key. A removed built-in gives the category that took over its entries.
     * Unknown or deleted keys fall back to Others / Other income.
     */
    fun of(key: String?, income: Boolean = false): CategoryInfo =
        find(edits[key]?.movedTo ?: key) ?: builtIn(Category.fallback(income))

    /** Categories to pick from: built-ins first, then the user's own. */
    fun forPicker(income: Boolean): List<CategoryInfo> =
        Category.builtIn(income).filter { edits[it.name]?.movedTo == null }.map(::builtIn) +
            custom.filter { it.income == income }.map { it.toInfo() }

    /** Built-in categories the user removed, which can be brought back. */
    fun removed(income: Boolean): List<CategoryInfo> =
        Category.builtIn(income).filter { edits[it.name]?.movedTo != null }.map(::builtIn)

    /**
     * Others / Other income catch whatever has no category, and matched transfers are filed as own account transfers.
     * These can be changed but not removed.
     */
    fun canRemove(c: CategoryInfo): Boolean = !ExpenseRepository.isFallback(c.key) && !Category.isOwnTransfer(c.key)

    private fun find(key: String?): CategoryInfo? {
        if (key == null) return null
        Category.entries.firstOrNull { it.name == key }?.let { return builtIn(it) }
        return custom.firstOrNull { it.key == key }?.toInfo()
    }

    private fun builtIn(c: Category): CategoryInfo = CategoryInfo.from(c).let { edits[c.name]?.applyTo(it) ?: it }
}
