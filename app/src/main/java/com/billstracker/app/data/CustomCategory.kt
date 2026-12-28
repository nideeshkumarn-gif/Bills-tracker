package com.billstracker.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.billstracker.app.model.CategoryInfo

/** A category the user created. Expenses refer to it as "c:<id>". */
@Entity(tableName = "custom_categories")
data class CustomCategory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String,
    val colorHex: Long,
    val income: Boolean = false,
    /** Icon made from a picture (see IconImage), or null to show [emoji]. */
    val image: String? = null,
) {
    val key: String get() = CategoryInfo.customKey(id)
    fun toInfo() = CategoryInfo(key, name, emoji, colorHex, income, customId = id, image = image)
}
