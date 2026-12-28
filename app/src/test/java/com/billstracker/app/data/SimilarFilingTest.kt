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
class SimilarFilingTest {
    @get:Rule val database = FreshDatabase()

    private val inv = Category.INVESTMENTS.name
    private val others = Category.OTHERS.name

    @Test fun categorisingOneFilesTheRest() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = ExpenseRepository.get(context)
        var time = 1_796_000_000_000L
        suspend fun sms(body: String, pending: Boolean? = null): Expense {
            time += 3_600_000
            val id = repo.addFromSms("AD-AUBANK", body, time, SmsParser.parseAny("AD-AUBANK", body)!!, pending)
            return repo.get(id)!!
        }
        fun nameless(amount: Int, ref: Int) = "Debited INR $amount.00 from A/c X9265 on 08-DEC-2026 via UPI Ref $ref. Bal INR 5,000.00 -AU Bank"
        fun shop(name: String, ref: Int) = "Sent Rs.250.00 From AU Bank A/C *9265 To $name On 05/12/26 Ref $ref"

        // Nobody named: same amount is on by default, other amounts are only offered.
        val first = sms(nameless(100, 634500001))
        val sameAmount = sms(nameless(100, 634500002))
        val otherAmount = sms(nameless(900, 634500003))
        assertTrue(first.pending)
        val found = repo.similarTo(first)
        assertEquals(listOf(sameAmount.id), found.sure.map { it.id })
        assertEquals(listOf(otherAmount.id), found.maybe.map { it.id })
        repo.save(first.copy(category = inv, pending = false))
        val filed = repo.fileSimilar(found.sure, inv)
        assertEquals(inv to false, repo.get(sameAmount.id)!!.let { it.category to it.pending })
        repo.undoSimilar(filed, inv)
        assertEquals(others to true, repo.get(sameAmount.id)!!.let { it.category to it.pending })

        // The next one is suggested but still asks, because the payee is unknown.
        assertEquals(inv to true, sms(nameless(100, 634500004)).let { it.category to it.pending })

        // Once two like it are filed the same way, the next ones no longer ask.
        repo.fileSimilar(repo.similarTo(first).sure, inv)
        assertEquals(inv to false, sms(nameless(100, 634500005), pending = true).let { it.category to it.pending })

        // Correcting an entry that was already filed also corrects the others filed the same way.
        val a = sms(shop("RAJU TRADERS", 1)).also { repo.save(it.copy(pending = false)) }
        val b = sms(shop("RAJU TRADERS", 2)).also { repo.save(it.copy(pending = false)) }
        assertEquals(listOf(b.id), repo.similarTo(repo.get(a.id)!!).sure.map { it.id })
        repo.save(a.copy(category = inv, pending = false))
        repo.fileSimilar(repo.similarTo(a).sure, inv)
        assertEquals(inv, repo.get(b.id)!!.category)

        // A known payee is filed by itself from then on, even for a live alert.
        assertEquals(inv to false, sms(shop("RAJU TRADERS", 3), pending = true).let { it.category to it.pending })
        assertTrue(sms(shop("KUMAR AND SONS", 4), pending = true).pending)

        // Entries from older versions: misread names are fixed, and known payees are filed.
        val old = Expense(amount = 250.0, merchant = "Rs 1", pending = true, fromSms = true, smsHash = "x", isIncome = false,
            smsBody = "ICICI Bank Acct XX123 debited for Rs 1,000.00 on 05-Dec-26; GROWW credited. UPI:634512345678.")
        val waiting = Expense(amount = 250.0, merchant = "Raju Traders", pending = true, fromSms = true, smsHash = "y", smsBody = shop("RAJU TRADERS", 5))
        val oldId = repo.save(old)
        val waitingId = repo.save(waiting)
        repo.catchUp()
        assertEquals("Groww" to inv, repo.get(oldId)!!.let { it.merchant to it.category })
        assertEquals(inv, repo.get(waitingId)!!.category)
        assertFalse(repo.get(waitingId)!!.pending)
    }
}
