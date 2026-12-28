package com.billstracker.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.billstracker.app.model.Category
import com.billstracker.app.sms.SmsParser
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class OwnTransferFilingTest {
    @get:Rule val database = FreshDatabase()

    private val out = Category.OWN_TRANSFER.name
    private val into = Category.OWN_TRANSFER_IN.name

    @Test fun ownTransfersLeaveTheTotals() = runBlocking {
        val repo = ExpenseRepository.get(ApplicationProvider.getApplicationContext<Context>())
        var time = 1_796_000_000_000L
        val cleared = mutableListOf<Long>()
        suspend fun sms(sender: String, body: String): Expense {
            time += 60_000
            return repo.get(repo.addFromSms(sender, body, time, SmsParser.parseAny(sender, body)!!, pending = true) { cleared += it })!!
        }
        suspend fun debit(amount: Int, ref: String) =
            sms("AD-AUBANK", "Debited INR $amount.00 from A/c X9265 on 08-DEC-2026 via UPI Ref $ref. Bal INR 5,000.00 -AU Bank")
        suspend fun credit(amount: Int, ref: String, from: String = "9876543210@ybl") =
            sms("VM-HDFCBK", "Rs.$amount.00 credited to A/c XX1234 on 08-12-26 by VPA $from (UPI Ref No $ref).")

        // Counted until the SMS for the other side arrives. Then both sides leave the totals without a review.
        val a = debit(5000, "634500000001")
        assertTrue(a.pending && a.countsInTotals)
        val b = credit(5000, "634500000001")
        assertEquals(listOf(a.id), cleared)
        assertEquals(out to false, repo.get(a.id)!!.let { it.category to it.pending })
        assertEquals(into to false, b.let { it.category to it.pending })
        assertFalse(repo.get(a.id)!!.countsInTotals || b.countsInTotals)

        // The UPI ID it came from is known to be the user's own from now on.
        assertFalse(credit(300, "634500000009").countsInTotals)

        // Same amount but another payment: still counted.
        assertTrue(debit(700, "634500000002").countsInTotals)
        assertTrue(credit(700, "634500000003", "ravi@ybl").countsInTotals)

        // Nameless payments are only ever suggested as own transfers, and count until confirmed.
        for (ref in listOf("634500000004", "634500000005", "634500000006")) {
            val e = debit(900, ref)
            assertTrue(e.pending && e.countsInTotals)
            repo.save(e.copy(category = out, pending = false))
            assertFalse(repo.get(e.id)!!.countsInTotals)
        }

        // Money sent to other people stays in Transfers and counts.
        assertTrue(Expense(amount = 1.0, category = Category.TRANSFERS.name).countsInTotals)

        // A category the user chose for one side wins.
        val rent = debit(8000, "634500000007")
        repo.save(rent.copy(category = Category.RENT.name, pending = false))
        assertTrue(credit(8000, "634500000007", "landlord@ybl").countsInTotals)
        assertEquals(Category.RENT.name, repo.get(rent.id)!!.category)

        // Entries saved by older versions are paired up once, including ones filed under Transfers.
        fun old(body: String, hash: String, category: Category) = Expense(amount = 6000.0, category = category.name,
            isIncome = category.income, fromSms = true, smsHash = hash, smsBody = body, timestamp = time)
        val oldOut = repo.save(old("Debited INR 6,000.00 from A/c X9265 on 08-DEC-2026 via UPI Ref 634500000008. -AU Bank", "x", Category.TRANSFERS))
        val oldIn = repo.save(old("Rs.6000.00 credited to A/c XX1234 on 08-12-26 by VPA 9876543210@ybl (UPI Ref No 634500000008).", "y", Category.RECEIVED))
        val oldLoan = repo.save(old("Rs.6000.00 credited to your Loan A/c XX4321 on 08-12-26. -HDFC Bank", "z", Category.RECEIVED))
        repo.catchUp()
        assertTrue("a loan repayment is no income", repo.get(oldLoan)!!.ignored)
        assertEquals(out to into, repo.get(oldOut)!!.category to repo.get(oldIn)!!.category)
    }
}
