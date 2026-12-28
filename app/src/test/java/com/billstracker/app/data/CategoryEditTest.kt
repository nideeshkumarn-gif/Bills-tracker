package com.billstracker.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.billstracker.app.model.Category
import com.billstracker.app.model.CategoryInfo
import com.billstracker.app.sms.SmsParser
import com.billstracker.app.util.CsvExport
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Has an Android version to itself, because the database is shared by all tests that run on the same one. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class CategoryEditTest {
    private val food = Category.FOOD.name
    private val others = Category.OTHERS.name

    @Test fun editRemoveAndBringBack() = runBlocking {
        val repo = ExpenseRepository.get(ApplicationProvider.getApplicationContext<Context>())
        var time = 1_796_000_000_000L
        suspend fun swiggy(ref: Int, pending: Boolean? = true): Expense {
            time += 3_600_000
            val body = "Sent Rs.250.00 From AU Bank A/C *9265 To SWIGGY On 05/12/26 Ref $ref"
            return repo.get(repo.addFromSms("AD-AUBANK", body, time, SmsParser.parseAny("AD-AUBANK", body)!!, pending))!!
        }
        fun labels() = Categories.forPicker(false).map { it.label }

        // Renaming a built-in keeps its key, so entries and automatic filing follow.
        val first = swiggy(1)
        assertEquals(food, first.category)
        assertEquals(food, repo.saveCategory(Categories.of(food).copy(label = "Eating out", emoji = "🍛", colorHex = 0xFF29B6F6)))
        assertEquals("Eating out" to "🍛", first.categoryInfo.let { it.label to it.emoji })
        assertEquals("Eating out", swiggy(2).categoryInfo.label)
        assertFalse("Food & Dining" in labels())

        // Removing it moves the entries, and new SMS follow them.
        val snacks = repo.saveCategory(CategoryInfo("", "Snacks", "🍿", 0xFFEC407A, income = false))
        assertEquals(2, repo.countIn(Categories.of(food)))
        repo.removeCategory(Categories.of(food), snacks)
        assertEquals(listOf(snacks, snacks), repo.allOnce().map { it.category })
        assertFalse("Eating out" in labels())
        assertEquals(listOf("Eating out"), Categories.removed(false).map { it.label })
        assertEquals(snacks, swiggy(3).category)
        assertEquals("an old copy of an entry still shows a real category", "Snacks", first.categoryInfo.label)

        // Removing the category that took over sends everything on, and nothing is lost.
        repo.removeCategory(Categories.of(snacks), others)
        assertEquals(List(3) { others }, repo.allOnce().map { it.category })
        assertEquals(others, Categories.of(food).key)
        val next = swiggy(4, pending = null)
        assertEquals("a spend with no category left asks for one", others to true, next.category to next.pending)

        // Bringing it back keeps its new name and catches new SMS again.
        repo.bringBack(Categories.removed(false).single())
        assertTrue("Eating out" in labels())
        assertEquals(food, swiggy(5).category)
        assertEquals(5, repo.allOnce().size)

        // Restoring an export follows renames and removals made before or after it.
        repo.saveCategory(Categories.of(Category.SHOPPING.name).copy(label = "Clothes"))
        repo.removeCategory(Categories.of(Category.FUEL.name), Category.TRANSPORT.name)
        fun row(minute: Int, category: String) = CsvExport.Row(1_796_000_040_000L + minute * 60_000, false, 100.0 + minute, category, "Shop $minute", "UPI", "")
        repo.restore(listOf(row(1, "Clothes"), row(2, "Shopping"), row(3, "Fuel"), row(4, "Pets"), row(5, "pets"), row(6, "")))
        val filed = repo.allOnce().filter { it.merchant.startsWith("Shop") }.sortedBy { it.timestamp }.map { it.categoryInfo.label }
        assertEquals(listOf("Clothes", "Clothes", "Transport", "Pets", "Pets", "Others"), filed)
        assertEquals(1, Categories.custom.count { it.name.equals("Pets", ignoreCase = true) })
    }

    @Test fun someCannotBeRemoved() {
        assertFalse(Categories.canRemove(Categories.of(Category.OWN_TRANSFER.name)))
        assertFalse(Categories.canRemove(Categories.of(others)))
        assertFalse(Categories.canRemove(Categories.of(Category.OTHER_INCOME.name)))
        assertTrue(Categories.canRemove(Categories.of(food)))
    }
}
