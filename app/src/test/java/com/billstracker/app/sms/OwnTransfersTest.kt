package com.billstracker.app.sms

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnTransfersTest {
    private fun out(ref: String, account: String = "9265") =
        "Debited INR 5,000.00 from A/c X$account on 08-DEC-2026 via UPI Ref $ref. Bal INR 5,000.00. Not you? Call 18001200 -AU Bank"
    private fun into(ref: String, account: String = "1234") =
        "Rs.5000.00 credited to A/c XX$account on 08-12-26 by VPA nidheesh@okaxis (UPI Ref No $ref). -HDFC Bank"

    @Test fun sameReferenceInTwoAccounts() {
        assertTrue(OwnTransfers.sameTransfer(out("634511112222"), into("634511112222")))
        assertTrue(OwnTransfers.sameTransfer(into("634511112222"), out("634511112222")))
    }

    @Test fun paymentsThatOnlyLookAlike() {
        assertFalse("another payment", OwnTransfers.sameTransfer(out("634511112222"), into("634511113333")))
        assertFalse("reversal to the same account", OwnTransfers.sameTransfer(out("634511112222"), into("634511112222", "9265")))
        assertFalse("same account, shorter number", OwnTransfers.sameTransfer(out("634511112222"), into("634511112222", "265")))
        assertFalse("both going out", OwnTransfers.sameTransfer(out("634511112222"), out("634511112222", "1234")))
    }

    @Test fun helplineNumberIsNotAReference() {
        val help = " SMS BLOCKUPI to 919951860002"
        assertFalse(OwnTransfers.sameTransfer(out("634511112222") + help, into("634511113333") + help))
    }
}
