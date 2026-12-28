package com.billstracker.app.sms

/**
 * Recognises the two SMS of one transfer between the user's own accounts: one says the money left, the other that it
 * arrived. Deliberately strict, because a match is left out of the totals.
 * Pure Kotlin so it can be unit tested on the JVM.
 */
object OwnTransfers {
    /** UPI and IMPS give both sides the same 12-digit reference. Mobile numbers written with 91 are not references. */
    private val reference = Regex("""(?<!\d)(?!91[6-9]\d{9}(?!\d))\d{12}(?!\d)""")

    /** True if both SMS carry the same reference but are for different accounts. Same account means a reversal. */
    fun sameTransfer(a: String, b: String): Boolean {
        val refs = references(a)
        if (refs.isEmpty() || references(b).none { it in refs }) return false
        val x = SmsParser.parseAny(null, a) ?: return false
        val y = SmsParser.parseAny(null, b) ?: return false
        if (x.isCredit == y.isCredit) return false
        val from = x.last4 ?: return false
        val to = y.last4 ?: return false
        // Some SMS show only three digits of the account.
        return !from.endsWith(to) && !to.endsWith(from)
    }

    private fun references(body: String): Set<String> = reference.findAll(body).map { it.value }.toSet()
}
