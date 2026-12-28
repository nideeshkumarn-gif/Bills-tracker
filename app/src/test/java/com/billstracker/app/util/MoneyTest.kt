package com.billstracker.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyTest {
    @Test fun smallSharesAreNotShownAsZero() {
        assertEquals("<1%", Money.percent(0.0004))
        assertEquals("1%", Money.percent(0.01))
        assertEquals("40%", Money.percent(0.4021))
        assertEquals("0%", Money.percent(0.0))
    }

    /** Commas are left out: Android groups digits the Indian way, but the Java used for tests does not. */
    @Test fun headlineAmountsHaveNoPaise() = assertEquals("₹123457", Money.whole(123456.78).replace(",", ""))
}
