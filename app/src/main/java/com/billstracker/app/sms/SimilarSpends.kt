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
        /** Words of the payee's name. Empty when the SMS named nobody. */
        internal val tokens: List<String>,
        internal val payeeId: String?,
        internal val income: Boolean,
        /** The SMS wording without amounts, dates and references. Null without an SMS. */
        internal val wording: String?,
        internal val account: String?,
        internal val paise: Long,
    ) {
        /** Whether the SMS identifies who was paid. Without that a match is a guess and needs the user's eye. */
        val named: Boolean get() = tokens.isNotEmpty() || payeeId != null
    }

    /** Names [SmsParser] falls back to when the SMS has no payee. Two of these need not be related. */
    private val unknownPayee = setOf(
        "upi payment", "card payment", "wallet payment", "bank debit", "upi received", "bank credit", "refund",
    )

    /** Words that vary between SMS for the same shop. */
    private val noise = setOf("pvt", "private", "ltd", "limited", "llp", "inc", "india", "com", "co", "in", "www", "online", "payments",
        "ach", "nach", "neft", "imps", "upi", "mandate")
    private val months = Regex("(?:jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec|january|february|march|april|june|july|august|september|october|november|december)")

    private val separators = Regex("[^\\p{L}\\p{M}\\p{N}]+")

    /** A UPI ID that is not part of an email address. */
    private val upiId = Regex("""(?i)(?<![a-z0-9.\-_])[a-z0-9.\-_]+@[a-z0-9]+(?![a-z0-9]|\.[a-z])""")

    fun key(merchant: String, smsBody: String?, income: Boolean, amount: Double): Key {
        // The SMS beats the stored name, which may have been edited or read by an older version of the parser.
        val parsed = smsBody?.let { SmsParser.parseAny(null, it) }
        val name = (parsed?.merchant ?: merchant).trim().lowercase()
        val tokens = if (name in unknownPayee) emptyList() else {
            val words = name.replace("'", "").split(separators).filter { it.isNotEmpty() }
            // Drop references and company suffixes: "Zomato Ltd 4521" is "zomato", "Salary Dec 2026" is "salary".
            val kept = words.filter { w -> w !in noise && w.any(Char::isLetter) && w.count(Char::isDigit) < 3 }
            kept.filterNot(months::matches).ifEmpty { kept }
        }
        return Key(tokens, smsBody?.let { payeeId(it, income) }, income, smsBody?.let(::wording), parsed?.last4, Math.round(amount * 100))
    }

    private fun wording(body: String): String =
        body.lowercase().split(Regex("\\s+")).filter { w -> w.none(Char::isDigit) }
            .flatMap { it.split(separators) }.filter { it.isNotEmpty() }.joinToString(" ")

    fun similar(a: Key, b: Key): Boolean {
        if (a.income != b.income) return false
        if (a.payeeId != null && a.payeeId == b.payeeId) return true
        // Nobody named: the same amount in the same words is often a repeating payment, such as a SIP.
        if (!a.named && !b.named) return a.wording != null && a.wording == b.wording && a.account == b.account && a.paise == b.paise
        if (a.tokens.isEmpty() || b.tokens.isEmpty()) return false
        val nameA = a.tokens.joinToString("")
        val nameB = b.tokens.joinToString("")
        if (nameA == nameB) return true
        val (short, long) = if (nameA.length < nameB.length) a.tokens to b.tokens else b.tokens to a.tokens
        return isCutOff(short, long) || isSameBrand(short, long)
    }

    /** Neither SMS names the payee, but both are from the same account. Too weak to act on without asking. */
    fun maybeSimilar(a: Key, b: Key): Boolean =
        a.income == b.income && a.tokens.isEmpty() && b.tokens.isEmpty() &&
            a.account != null && a.account == b.account && !similar(a, b)

    /** Banks cut long names: "Zepto Marketpla" is "Zepto Marketplace", but "Sri Lakshmi" is not "Sri Lakshmi Textiles". */
    private fun isCutOff(short: List<String>, long: List<String>): Boolean =
        short.size == long.size && short.size >= 2 &&
            short.dropLast(1) == long.dropLast(1) &&
            short.last().length >= 4 && long.last().startsWith(short.last()) &&
            short.sumOf { it.length } >= 12

    /**
     * "Uber" and "Uber Trip", or "Zerodha Broking" and "Zerodha Iccl", but not "Swiggy" and "Swiggy Instamart",
     * which are different kinds of spend.
     */
    private fun isSameBrand(a: List<String>, b: List<String>): Boolean {
        val shared = a.zip(b).takeWhile { (x, y) -> x == y }.map { it.first }
        if (shared.isEmpty() || shared.first().length < 3) return false
        val brand = CategoryGuesser.guess(shared.joinToString(" "))
        if (brand == Category.OTHERS) return false
        return listOf(a, b).all { name ->
            val rest = CategoryGuesser.guess(name.drop(shared.size).joinToString(" "))
            CategoryGuesser.guess(name.joinToString(" ")) == brand && (rest == Category.OTHERS || rest == brand)
        }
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
