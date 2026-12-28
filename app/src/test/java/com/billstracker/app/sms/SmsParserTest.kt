package com.billstracker.app.sms

import com.billstracker.app.model.Category
import com.billstracker.app.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SmsParserTest {

    private fun spend(sender: String, body: String): ParsedSpend =
        assertNotNull("Expected a spend for: $body", SmsParser.parse(sender, body)).let { SmsParser.parse(sender, body)!! }

    @Test fun hdfcUpiSent() {
        val p = spend("VM-HDFCBK", "Sent Rs.250.00\nFrom HDFC Bank A/C *1234\nTo SWIGGY\nOn 05/12/26\nRef 634512345678\nNot You?\nCall 18002586161/SMS BLOCK UPI to 7308080808")
        assertEquals(250.0, p.amount, 0.001)
        assertEquals("HDFC Bank", p.bank)
        assertEquals("1234", p.last4)
        assertEquals("Swiggy", p.merchant)
        assertEquals(Category.FOOD, p.suggestedCategory)
    }

    @Test fun sbiUpiDebit() {
        val p = spend("AD-SBIUPI", "Dear UPI user A/C X4321 debited by 150.0 on date 05Dec26 trf to ZEPTO MARKETPLACE Refno 634599887766. If not u? call 1800111109. -SBI")
        assertEquals(150.0, p.amount, 0.001)
        assertEquals("SBI", p.bank)
        assertEquals("4321", p.last4)
        assertEquals(SourceType.UPI, p.sourceType)
        assertEquals("Zepto Marketplace", p.merchant)
        assertEquals(Category.GROCERIES, p.suggestedCategory)
    }

    @Test fun iciciCreditCard() {
        val p = spend("JD-ICICIT", "INR 1,299.00 spent using ICICI Bank Card XX9876 on 05-Dec-26 on AMAZON. Avl Limit: INR 1,48,701.00. If not you, call 1800 2662/SMS BLOCK 9876 to 9215676766")
        assertEquals(1299.0, p.amount, 0.001)
        assertEquals("ICICI Bank", p.bank)
        assertEquals(SourceType.CREDIT_CARD, p.sourceType)
        assertEquals("9876", p.last4)
        assertEquals("Amazon", p.merchant)
        assertEquals(Category.SHOPPING, p.suggestedCategory)
    }

    @Test fun hdfcCreditCardAt() {
        val p = spend("VK-HDFCBK", "Spent Rs.540 On HDFC Bank Card 5566 At UBER INDIA On 2026-12-05:20:11:09 Not You? To Block+Reissue Call 18002323232/SMS BLOCK CC 5566 to 7308080808")
        assertEquals(540.0, p.amount, 0.001)
        assertEquals(SourceType.CREDIT_CARD, p.sourceType)
        assertEquals("5566", p.last4)
        assertEquals("Uber India", p.merchant)
        assertEquals(Category.TRANSPORT, p.suggestedCategory)
    }

    @Test fun axisUpiPath() {
        val p = spend("AX-AXISBK", "INR 420.00 debited\nA/c no. XX7788\n05-12-26, 13:45:10\nUPI/P2M/634512312312/ZOMATO LTD\nNot you? SMS BLOCKUPI Cust ID to 919951860002\nAxis Bank")
        assertEquals(420.0, p.amount, 0.001)
        assertEquals("Axis Bank", p.bank)
        assertEquals("7788", p.last4)
        assertEquals("Zomato Ltd", p.merchant)
        assertEquals(Category.FOOD, p.suggestedCategory)
    }

    @Test fun kotakVpa() {
        val p = spend("BP-KOTAKB", "Sent Rs.99.00 from Kotak Bank AC X1122 to netflix.upi@icici on 05-12-26.UPI Ref 634511223344. Not you, https://kotak.com/KBANKT/Fraud")
        assertEquals(99.0, p.amount, 0.001)
        assertEquals("Kotak Bank", p.bank)
        assertEquals("Netflix", p.merchant)
        assertEquals(Category.ENTERTAINMENT, p.suggestedCategory)
    }

    @Test fun sbiDebitCardPos() {
        val p = spend("VM-SBIINB", "Rs 2,340.50 spent on your SBI Debit Card ending 4455 at RELIANCE FRESH on 05/12/26. Avl Bal Rs 12,000.00")
        assertEquals(2340.50, p.amount, 0.001)
        assertEquals(SourceType.DEBIT_CARD, p.sourceType)
        assertEquals("4455", p.last4)
        assertEquals("Reliance Fresh", p.merchant)
        assertEquals(Category.GROCERIES, p.suggestedCategory)
    }

    @Test fun atmWithdrawal() {
        val p = spend("VM-HDFCBK", "Rs.2000 withdrawn at ATM S1AW0123 from A/c XX1234 on 05-12-26. Avl bal: Rs.10,500.00")
        assertEquals(2000.0, p.amount, 0.001)
        assertEquals(Category.CASH, p.suggestedCategory)
    }

    @Test fun balanceBeforeAmountIsSkipped() {
        val p = spend("VM-ICICIB", "Avl Bal Rs 9,000.00. Your A/c XX1111 is debited with INR 300.00 for IRCTC on 05-Dec-26.")
        assertEquals(300.0, p.amount, 0.001)
        assertEquals(Category.TRAVEL, p.suggestedCategory)
    }

    @Test fun genericUpiNumericVpaFallsBack() {
        val p = spend("VM-HDFCBK", "Rs.60.00 debited from A/c XX1234 on 05-12-26 to VPA 9876543210@ybl (UPI Ref No 634500001111). Not you? Call 18002586161")
        assertEquals(60.0, p.amount, 0.001)
        assertEquals("UPI payment", p.merchant)
    }

    @Test fun spendParserIgnoresCredits() {
        assertNull(SmsParser.parse("VM-HDFCBK", "Rs.5000.00 credited to A/c XX1234 on 05-12-26 by VPA friend@okaxis (UPI Ref No 634500001111)."))
        assertNull(SmsParser.parseAny("VM-ICICIB", "Payment of Rs 15,000 received towards your ICICI Bank Credit Card XX9876. Thank you."))
    }

    private fun income(sender: String, body: String): ParsedSpend {
        val p = assertNotNull("Expected income for: $body", SmsParser.parseAny(sender, body)).let { SmsParser.parseAny(sender, body)!! }
        assertEquals(true, p.isCredit)
        return p
    }

    @Test fun upiCreditFromVpa() {
        val p = income("VM-HDFCBK", "Rs.5000.00 credited to A/c XX1234 on 05-12-26 by VPA friend@okaxis (UPI Ref No 634500001111).")
        assertEquals(5000.0, p.amount, 0.001)
        assertEquals("Friend", p.merchant)
        assertEquals("HDFC Bank", p.bank)
        assertEquals(Category.RECEIVED, p.suggestedCategory)
    }

    @Test fun sbiCreditFromPerson() {
        val p = income("AD-SBIINB", "Dear SBI User, your A/c X1234-credited by Rs.500 on 05Dec26 transfer from JOHN DOE Ref No 634511112222 -SBI")
        assertEquals(500.0, p.amount, 0.001)
        assertEquals("John DOE", p.merchant)
    }

    @Test fun neftCreditShowsPayer() {
        val p = income("VM-HDFCBK", "Update! INR 50,000.00 deposited in HDFC Bank A/c XX1234 on 01-DEC-26 for NEFT Cr-CITI0000001-ACME TECHNOLOGIES PVT LTD-NIDHEESH-CITIN26123456.Avl bal INR 1,00,000.00.")
        assertEquals(50000.0, p.amount, 0.001)
        assertEquals("Acme Technologies Pvt Ltd", p.merchant)
    }

    @Test fun salaryCredit() {
        val p = income("JD-AXISBK", "INR 25,000.00 credited to A/c no. XX5678 on 01-12-26 at 10:15:22 IST. Info- SALARY DEC 2026. Avl Bal- INR 40,000.00 - Axis Bank")
        assertEquals(25000.0, p.amount, 0.001)
        assertEquals(Category.SALARY, p.suggestedCategory)
    }

    @Test fun refundIsIncome() {
        val p = income("VM-HDFCBK", "Refund of Rs 499.00 for your purchase at AMAZON has been credited to your HDFC Bank Credit Card XX9999")
        assertEquals(499.0, p.amount, 0.001)
        assertEquals("Amazon", p.merchant)
        assertEquals(Category.REFUNDS, p.suggestedCategory)
    }

    @Test fun debitAndCreditToOtherIsSpend() {
        val p = SmsParser.parseAny("VM-HDFCBK", "Rs.500 debited from A/c XX1234 and credited to VPA shop@ybl (UPI Ref 123)")!!
        assertEquals(false, p.isCredit)
    }

    @Test fun repaymentReachingALoanIsNotIncome() {
        for (body in listOf(
            "Rs.12,500.00 credited to your Loan A/c XX4321 on 05-12-26. Thank you. -HDFC Bank",
            "INR 12,500.00 has been credited to your Home Loan Account No 000123454321 on 05-DEC-26. -ICICI Bank",
            "Dear Customer, your loan account XX4321 has been credited with Rs 12,500.00 on 05-12-26. -SBI",
            "EMI of Rs 12,500 received in your personal loan a/c XX4321 on 05/12/26. -Axis Bank",
        )) assertNull(body, SmsParser.parseAny("VM-HDFCBK", body))
    }

    @Test fun loanDebitIsASpendAndLoanPaidOutIsIncome() {
        val emi = spend("VM-HDFCBK", "Rs.12,500.00 debited from A/c XX1234 on 05-12-26 and credited to loan a/c XX4321. -HDFC Bank")
        assertEquals(12500.0, emi.amount, 0.001)
        income("VM-HDFCBK", "Rs.2,00,000.00 credited to your A/c XX1234 on 05-12-26 from loan account XX4321. -HDFC Bank")
        income("VM-HDFCBK", "Rs.2,00,000.00 credited to your A/c XX1234 on 05-12-26 towards loan account XX4321 disbursement. -HDFC Bank")
    }

    @Test fun ignoresCreditPromosAndFutureCredits() {
        assertNull(SmsParser.parseAny("AD-LOANAP", "Get Rs 5,00,000 credited to your bank account instantly! Apply now"))
        assertNull(SmsParser.parseAny("VM-HDFCBK", "Rs 1000 will be credited to your A/c XX1234 by 10-12-26"))
    }

    @Test fun ignoresOtpsAndReminders() {
        assertNull(SmsParser.parse("VM-HDFCBK", "OTP for txn of Rs 500.00 at AMAZON on HDFC Bank card 1234 is 123456. Valid for 10 mins."))
        assertNull(SmsParser.parse("VM-SBICRD", "Your SBI Card statement for Nov is ready. Total Amt Due Rs 12,345. Min Amt Due Rs 620. Due date 22-Dec-26."))
        assertNull(SmsParser.parse("VM-HDFCBK", "Rs 1500 will be debited from your A/c XX1234 on 10-12-26 towards Netflix e-mandate."))
        assertNull(SmsParser.parse("AD-PAYTMB", "Ravi has requested money Rs 200 from you on Paytm UPI. Pay now."))
        assertNull(SmsParser.parse("JM-AMAZON", "Your Amazon order has shipped!"))
        assertNull(SmsParser.parse("VM-HDFCBK", "Txn of Rs 300 at SWIGGY on HDFC Bank Card 1234 has been declined."))
    }

    @Test fun walletPayment() {
        val p = spend("AD-PAYTMB", "Paid Rs.45 to Chai Point from Paytm Wallet. Ref: 1234567890")
        assertEquals(45.0, p.amount, 0.001)
        assertEquals(SourceType.WALLET, p.sourceType)
        assertEquals("Chai Point", p.merchant)
        assertEquals(Category.FOOD, p.suggestedCategory)
    }

    @Test fun categoryGuesserDoesNotMatchInsideWords() {
        assertEquals(Category.OTHERS, CategoryGuesser.guess("Current Traders"))
        assertEquals(Category.RENT, CategoryGuesser.guess("House rent"))
    }
}
