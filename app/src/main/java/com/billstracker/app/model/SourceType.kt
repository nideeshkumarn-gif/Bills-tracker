package com.billstracker.app.model

/** Where the money came from. */
enum class SourceType(val label: String, val emoji: String) {
    UPI("UPI", "⚡"),
    BANK_ACCOUNT("Bank account", "🏦"),
    DEBIT_CARD("Debit card", "💳"),
    CREDIT_CARD("Credit card", "💳"),
    WALLET("Wallet", "👛"),
    CASH("Cash", "💵");

    companion object {
        fun of(name: String?): SourceType = entries.firstOrNull { it.name == name } ?: CASH
    }
}
