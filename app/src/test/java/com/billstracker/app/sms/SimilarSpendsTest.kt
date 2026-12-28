package com.billstracker.app.sms

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimilarSpendsTest {

    private fun similar(a: String, b: String): Boolean {
        val ka = SimilarSpends.key(a, null, false, 50.0)
        val kb = SimilarSpends.key(b, null, false, 50.0)
        val result = SimilarSpends.similar(ka, kb)
        assertTrue("must not depend on order", result == SimilarSpends.similar(kb, ka))
        return result
    }

    private fun assertUnknown(k: SimilarSpends.Key) = assertFalse(SimilarSpends.samePayee(k, k))

    private fun fromSms(sender: String, body: String): SimilarSpends.Key {
        val p = SmsParser.parseAny(sender, body)!!
        return SimilarSpends.key(p.merchant, body, p.isCredit, p.amount)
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
        assertUnknown(SimilarSpends.key("Bank debit", null, false, 50.0))
    }

    @Test fun numericUpiIdsMatchOnTheId() {
        val body = "Rs.%s debited from A/c XX1234 on %s to VPA %s (UPI Ref No 634500001111). Not you? Call 18002586161"
        val a = fromSms("VM-HDFCBK", body.format("60.00", "05-12-26", "9876543210@ybl"))
        val b = fromSms("VM-HDFCBK", body.format("85.00", "09-12-26", "9876543210@ybl"))
        val c = fromSms("VM-HDFCBK", body.format("60.00", "05-12-26", "9123456780@ybl"))
        assertTrue(SimilarSpends.similar(a, b))
        assertFalse(SimilarSpends.samePayee(a, c))
    }

    @Test fun ownUpiIdAndSupportEmailAreNotThePayee() {
        assertUnknown(SimilarSpends.key("UPI payment", "Rs 50 debited from your VPA 9876543210@ybl. UPI Ref 1", false, 50.0))
        assertUnknown(SimilarSpends.key("Card payment", "Rs 50 spent on card 1234. Write to help@bank.com", false, 50.0))
        assertUnknown(SimilarSpends.key("UPI received", "Rs 50 credited to your VPA 9876543210@ybl. UPI Ref 1", true, 50.0))
    }

    @Test fun spendAndIncomeAreNeverSimilar() {
        assertFalse(SimilarSpends.similar(SimilarSpends.key("Amazon", null, false, 50.0), SimilarSpends.key("Amazon", null, true, 50.0)))
    }

    @Test fun autoDebitsForInvestments() {
        val a = fromSms("VM-HDFCBK", "UPDATE: INR 5,000.00 debited from HDFC Bank XX1234 on 05-DEC-26. Info: ACH D- INDIAN CLEARING CORP-0000001ABC23. Avl bal:INR 45,000.00")
        val b = fromSms("VM-HDFCBK", "UPDATE: INR 2,000.00 debited from HDFC Bank XX1234 on 05-NOV-26. Info: ACH D- INDIAN CLEARING CORP-0000008XYZ99. Avl bal:INR 25,000.00")
        assertTrue(SimilarSpends.similar(a, b))
        assertTrue(similar("Zerodha Iccl2 Brk", "Zerodha Broking Ltd"))
    }

    @Test fun monthlySalary() {
        assertTrue(similar("Salary NOV 2026", "Salary DEC 2026"))
    }

    @Test fun oldMisreadNameIsReadAgainFromTheSms() {
        val body = "ICICI Bank Acct XX123 debited for Rs 1,000.00 on 05-Dec-26; %s credited. UPI:634512345678. Call 18002662 for dispute."
        val old = SimilarSpends.key("Rs 1", body.format("Groww Invest Tech"), false, 1000.0)
        val other = SimilarSpends.key("Rs 1", body.format("Raju Stores"), false, 1000.0)
        assertTrue(SimilarSpends.similar(old, SimilarSpends.key("Groww Invest Tech", null, false, 1.0)))
        assertFalse(SimilarSpends.similar(old, other))
    }

    @Test fun namelessDebits() {
        fun canara(amount: String, day: String) = fromSms("VM-CANBNK",
            "An amount of INR $amount has been DEBITED to your account XXX123 on $day/12/2026. Total Avail.bal INR 12,000.00.")
        assertTrue("same amount: a repeating payment", SimilarSpends.similar(canara("3,000.00", "05"), canara("3,000.00", "06")))
        assertFalse(SimilarSpends.similar(canara("3,000.00", "05"), canara("450.00", "09")))
        assertTrue("offered, not assumed", SimilarSpends.maybeSimilar(canara("3,000.00", "05"), canara("450.00", "09")))
    }

    @Test fun auBankUpiWithoutAName() {
        fun au(amount: String, day: String, account: String = "9265") = fromSms("AD-AUBANK",
            "Debited INR $amount from A/c X$account on $day-DEC-2026 via UPI Ref 6345000011$day. Bal INR 5,000.00. Not you? Call 18001200 -AU Bank")
        assertTrue(SimilarSpends.similar(au("100.00", "08"), au("100.00", "15")))
        assertTrue(SimilarSpends.maybeSimilar(au("100.00", "08"), au("1,000.00", "28")))
        assertFalse(SimilarSpends.maybeSimilar(au("100.00", "08"), au("1,000.00", "28", account = "1111")))
        // Auto-pay can use a new UPI ID and different words each time, and restored entries have no SMS.
        fun toId(id: String) = fromSms("AD-AUBANK", "Rs.100.00 debited from A/c X9265 on 08-12-26 to VPA $id (UPI Ref No 634500001111)")
        assertTrue(SimilarSpends.similar(toId("9876543210@ybl"), toId("9123456780@ybl")))
        assertFalse(SimilarSpends.samePayee(toId("9876543210@ybl"), toId("9123456780@ybl")))
        assertTrue(SimilarSpends.similar(toId("9876543210@ybl"), au("100.00", "15")))
        assertTrue(SimilarSpends.similar(SimilarSpends.key("UPI payment", null, false, 100.0, "AU Bank ••9265"), au("100.00", "15")))
    }
}
