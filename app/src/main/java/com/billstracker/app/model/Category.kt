package com.billstracker.app.model

/** Spend categories. Colors are ARGB longs so this file stays free of Android/Compose types. */
enum class Category(val label: String, val emoji: String, val colorHex: Long) {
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
    CASH("Cash & ATM", "💵", 0xFF4DB6AC),
    OTHERS("Others", "📦", 0xFF9E9E9E);

    companion object {
        fun of(name: String?): Category = entries.firstOrNull { it.name == name } ?: OTHERS
    }
}
