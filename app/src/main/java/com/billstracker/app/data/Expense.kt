package com.billstracker.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.billstracker.app.model.Category
import com.billstracker.app.model.SourceType

@Entity(tableName = "expenses", indices = [Index(value = ["smsHash"], unique = true), Index("timestamp")])
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Double,
    val merchant: String = "",
    val category: String = Category.OTHERS.name,
    val sourceType: String = SourceType.CASH.name,
    /** e.g. "HDFC Bank ••1234". Empty for manual cash entries. */
    val sourceName: String = "",
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    /** Detected from an SMS and not yet reviewed by the user. */
    val pending: Boolean = false,
    /** User said this SMS was not a spend; kept so it is never re-imported. */
    val ignored: Boolean = false,
    val fromSms: Boolean = false,
    val smsHash: String? = null,
    val smsBody: String? = null,
) {
    val categoryEnum: Category get() = Category.of(category)
    val sourceEnum: SourceType get() = SourceType.of(sourceType)
    val title: String get() = merchant.ifBlank { categoryEnum.label }
    val sourceLabel: String get() = sourceName.ifBlank { sourceEnum.label }
}
