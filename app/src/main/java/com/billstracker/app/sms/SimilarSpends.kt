package com.billstracker.app.sms

import com.billstracker.app.model.Category

/**
 * Decides whether two SMS entries are the same kind of spend, i.e. paid to the same shop, app or person.
 * Deliberately cautious: a wrong match files a spend under the wrong category.
 * Pure Kotlin so it can be unit tested on the JVM.
 */
object SimilarSpends {

    /** What an entry is compared on. Build it once per entry when comparing against many. */
    class Key internal constructor(
        internal val tokens: List<String>,
        internal val payeeId: String?,
        internal val income: Boolean,
    ) {
        /** False when the SMS didn't say who was paid, so nothing can safely be matched to it. */
        val usable: Boolean get() = tokens.isNotEmpty() || payeeId != null
    }

    /** Names [SmsParser] falls back to when the SMS has no payee. Two of these need not be related. */
    private val unknownPayee = setOf(
        "upi payment", "card payment", "wallet payment", "bank debit", "upi received", "bank credit", "refund",
    )

    /** Words that vary between SMS for the same shop. */
    private val noise = setOf("pvt", "private", "ltd", "limited", "llp", "inc", "india", "com", "co", "in", "www", "online", "payments")

    private val separators = Regex("[^\\p{L}\\p{M}\\p{N}]+")

    /** A UPI ID that is not part of an email address. */
    private val upiId = Regex("""(?i)(?<![a-z0-9.\-_])[a-z0-9.\-_]+@[a-z0-9]+(?![a-z0-9]|\.[a-z])""")

    fun key(merchant: String, smsBody: String?, income: Boolean): Key {
        val name = merchant.trim().lowercase()
        val tokens = if (name in unknownPayee) emptyList() else {
            val words = name.replace("'", "").split(separators).filter { it.isNotEmpty() }
            // Drop branch / order numbers and company suffixes: "Zomato Ltd 4521" is "zomato".
            words.filter { w -> w !in noise && w.any(Char::isLetter) }
        }
        return Key(tokens, smsBody?.let { payeeId(it, income) }, income)
    }

    fun similar(a: Key, b: Key): Boolean {
        if (a.income != b.income) return false
        if (a.payeeId != null && a.payeeId == b.payeeId) return true
        if (a.tokens.isEmpty() || b.tokens.isEmpty()) return false
        val nameA = a.tokens.joinToString("")
        val nameB = b.tokens.joinToString("")
        if (nameA == nameB) return true
        val (short, long) = if (nameA.length < nameB.length) a.tokens to b.tokens else b.tokens to a.tokens
        return isCutOff(short, long) || isSameBrand(short, long)
    }

    /** Banks cut long names: "Zepto Marketpla" is "Zepto Marketplace", but "Sri Lakshmi" is not "Sri Lakshmi Textiles". */
    private fun isCutOff(short: List<String>, long: List<String>): Boolean =
        short.size == long.size && short.size >= 2 &&
            short.dropLast(1) == long.dropLast(1) &&
            short.last().length >= 4 && long.last().startsWith(short.last()) &&
            short.sumOf { it.length } >= 12

    /** "Uber" and "Uber Trip", but not "Swiggy" and "Swiggy Instamart", which are different kinds of spend. */
    private fun isSameBrand(short: List<String>, long: List<String>): Boolean {
        if (long.size <= short.size || long.take(short.size) != short) return false
        val brand = CategoryGuesser.guess(short.joinToString(" "))
        if (brand == Category.OTHERS) return false
        val rest = CategoryGuesser.guess(long.drop(short.size).joinToString(" "))
        return CategoryGuesser.guess(long.joinToString(" ")) == brand && (rest == Category.OTHERS || rest == brand)
    }

    /** The other side's UPI ID, or null when it is missing or could be the user's own. */
    private fun payeeId(body: String, income: Boolean): String? {
        if ('@' !in body) return null
        val match = upiId.findAll(body).distinctBy { it.value.lowercase() }.singleOrNull() ?: return null
        val before = body.substring(maxOf(0, match.range.first - 25), match.range.first)
        val own = if (income) ownWhenReceiving else ownWhenPaying
        return match.value.lowercase().takeUnless { own.containsMatchIn(before) }
    }

    private val ownWhenPaying = Regex("""(?i)\b(?:from|your)\s+(?:your\s+)?(?:(?:upi|vpa|id|upi id)\s*:?\s*)*$""")
    private val ownWhenReceiving = Regex("""(?i)\b(?:to|in|your)\s+(?:your\s+)?(?:(?:upi|vpa|id|upi id)\s*:?\s*)*$""")
}
