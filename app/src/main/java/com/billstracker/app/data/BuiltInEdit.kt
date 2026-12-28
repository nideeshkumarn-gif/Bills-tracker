package com.billstracker.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.billstracker.app.model.CategoryInfo

/** What the user changed about a built-in category. [key] is the name of the Category enum entry. */
@Entity(tableName = "built_in_edits")
data class BuiltInEdit(
    @PrimaryKey val key: String,
    val name: String,
    val emoji: String,
    val colorHex: Long,
    val image: String? = null,
    /** Set when the category was removed: the key of the category that took over its entries, now and in future. */
    val movedTo: String? = null,
) {
    fun applyTo(c: CategoryInfo) = c.copy(label = name, emoji = emoji, colorHex = colorHex, image = image)

    companion object {
        fun from(c: CategoryInfo, movedTo: String? = null) = BuiltInEdit(c.key, c.label, c.emoji, c.colorHex, c.image, movedTo)
    }
}
