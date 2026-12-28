package com.billstracker.app.sms

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimilarSpendsTest {

    private fun similar(a: String, b: String): Boolean {
        val ka = SimilarSpends.key(a, null, false)
        val kb = SimilarSpends.key(b, null, false)
        val result = SimilarSpends.similar(ka, kb)
        assertTrue("must not depend on order", result == SimilarSpends.similar(kb, ka))
        return result
    }

    private fun fromSms(sender: String, body: String): SimilarSpends.Key {
        val p = SmsParser.parseAny(sender, body)!!
        return SimilarSpends.key(p.merchant, body, p.isCredit)
    }

    @Test fun sameShopWrittenDifferently() {
        assertTrue(similar("Zomato", "ZOMATO LTD"))
        assertTrue(similar("Uber India", "Uber"))
        assertTrue(similar("Raju Stores", "raju stores 4521"))
        assertTrue(similar("Big Basket", "Bigbasket"))
        assertTrue(similar("Domino's Pizza", "Dominos Pizza"))
        assertTrue(similar("ATM withdrawal", "ATM withdrawal"))
    }

    @Test fun knownBrandWithExtraWords() {
        assertTrue(similar("Uber", "Uber Trip Bangalore"))
        assertFalse(similar("Swiggy", "Swiggy Instamart"))
        assertFalse(similar("Amazon", "Amazon Prime Video"))
    }

    @Test fun namesCutOffByTheBank() {
        assertTrue(similar("Zepto Marketpla", "Zepto Marketplace"))
        assertFalse(similar("Sri Lakshmi", "Sri Lakshmi Textiles"))
    }

    @Test fun differentPeopleAndShops() {
        assertFalse(similar("Rahul Sharma", "Rahul Verma"))
        assertFalse(similar("Rahul", "Rahul Sharma"))
        assertFalse(similar("Reliance Fresh", "Reliance Digital"))
    }

    @Test fun unknownPayeesAreNeverSimilarByName() {
        assertFalse(similar("UPI payment", "UPI payment"))
        assertFalse(similar("Card payment", "Card payment"))
        assertFalse(similar("", ""))
        assertFalse(SimilarSpends.key("Bank debit", null, false).usable)
    }

    @Test fun numericUpiIdsMatchOnTheId() {
        val body = "Rs.%s debited from A/c XX1234 on %s to VPA %s (UPI Ref No 634500001111). Not you? Call 18002586161"
        val a = fromSms("VM-HDFCBK", body.format("60.00", "05-12-26", "9876543210@ybl"))
        val b = fromSms("VM-HDFCBK", body.format("85.00", "09-12-26", "9876543210@ybl"))
        val c = fromSms("VM-HDFCBK", body.format("60.00", "05-12-26", "9123456780@ybl"))
        assertTrue(SimilarSpends.similar(a, b))
        assertFalse(SimilarSpends.similar(a, c))
    }

    @Test fun ownUpiIdAndSupportEmailAreNotThePayee() {
        assertFalse(SimilarSpends.key("UPI payment", "Rs 50 debited from your VPA 9876543210@ybl. UPI Ref 1", false).usable)
        assertFalse(SimilarSpends.key("Card payment", "Rs 50 spent on card 1234. Write to help@bank.com", false).usable)
        assertFalse(SimilarSpends.key("UPI received", "Rs 50 credited to your VPA 9876543210@ybl. UPI Ref 1", true).usable)
    }

    @Test fun spendAndIncomeAreNeverSimilar() {
        assertFalse(SimilarSpends.similar(SimilarSpends.key("Amazon", null, false), SimilarSpends.key("Amazon", null, true)))
    }
}
