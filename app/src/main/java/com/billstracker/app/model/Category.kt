package com.billstracker.app.model

/**
 * Built-in categories. Colors are ARGB longs so this file stays free of Android/Compose types.
 * [income] categories are used for money coming in (salary, refunds, transfers received).
 */
enum class Category(val label: String, val emoji: String, val colorHex: Long, val income: Boolean = false) {
    FOOD("Food & Dining", "🍔", 0xFFFF7043),
    GROCERIES("Groceries", "🛒", 0xFF66BB6A),
    SHOPPING("Shopping", "🛍️", 0xFFAB47BC),
    TRANSPORT("Transport", "🚕", 0xFF29B6F6),
    FUEL("Fuel", "⛽", 0xFFFFA726),
    BILLS("Bills & Utilities", "💡", 0xFFFBC02D),
    RENT("Rent & Home", "🏠", 0xFF8D6E63),
    ENTERTAINMENT("Entertainment", "🎬", 0xFFEC407A),
    HEALTH("Health & Fitness", "💊", 0xFF26A69A),
    EDUCATION("Education", "📚", 0xFF5C6BC0),
    TRAVEL("Travel", "✈️", 0xFF42A5F5),
    EMI("EMI & Loans", "🏦", 0xFF78909C),
    INVESTMENTS("Investments", "📈", 0xFF9CCC65),
    PERSONAL_CARE("Personal care", "💇", 0xFFF06292),
    GIFTS("Gifts & Donations", "🎁", 0xFFEF5350),
    TRANSFERS("Transfers", "🔁", 0xFF7E57C2),
    /** Money moved to another account of the user. Not a spend, so left out of totals. */
    OWN_TRANSFER("Own account transfer", "🔄", 0xFF90A4AE),
    CASH("Cash & ATM", "💵", 0xFF4DB6AC),
    OTHERS("Others", "📦", 0xFF9E9E9E),

    // Income
    SALARY("Salary", "💼", 0xFF2E7D32, income = true),
    RECEIVED("Money received", "📥", 0xFF00897B, income = true),
    REFUNDS("Refunds & Cashback", "↩️", 0xFF43A047, income = true),
    INTEREST("Interest & Dividends", "🪙", 0xFF7CB342, income = true),
    /** The receiving side of [OWN_TRANSFER]. */
    OWN_TRANSFER_IN("Own account transfer", "🔄", 0xFF90A4AE, income = true),
    OTHER_INCOME("Other income", "💰", 0xFF8BC34A, income = true);

    companion object {
        fun of(name: String?): Category = entries.firstOrNull { it.name == name } ?: OTHERS
        fun builtIn(income: Boolean): List<Category> = entries.filter { it.income == income }
        fun ownTransfer(income: Boolean): Category = if (income) OWN_TRANSFER_IN else OWN_TRANSFER
        fun isOwnTransfer(key: String): Boolean = key == OWN_TRANSFER.name || key == OWN_TRANSFER_IN.name
        fun fallback(income: Boolean): Category = if (income) OTHER_INCOME else OTHERS
    }
}

/**
 * A category as shown in the app: either a built-in [Category] or one the user created.
 * [key] is what gets stored on each expense: the enum name for built-ins, "c:<id>" for custom ones.
 */
data class CategoryInfo(
    val key: String,
    val label: String,
    val emoji: String,
    val colorHex: Long,
    val income: Boolean,
    val customId: Long? = null,
    /** Icon made from a picture (see IconImage). Shown instead of [emoji] when set. */
    val image: String? = null,
) {
    val isCustom: Boolean get() = customId != null

    /** For small tiles: "Food" for "Food & Dining". Names the user chose are kept whole. */
    val shortLabel: String
        get() = when {
            Category.entries.none { it.name == key && it.label == label } -> label
            Category.isOwnTransfer(key) -> "Own account"
            else -> label.substringBefore(" &").substringBefore(" ")
        }

    companion object {
        const val CUSTOM_PREFIX = "c:"
        fun from(c: Category) = CategoryInfo(c.name, c.label, c.emoji, c.colorHex, c.income)
        fun customKey(id: Long) = "$CUSTOM_PREFIX$id"
    }
}
