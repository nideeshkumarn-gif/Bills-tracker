package com.billstracker.app.data

import android.content.Context
import com.billstracker.app.model.Category
import com.billstracker.app.sms.ParsedSpend
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.security.MessageDigest

class ExpenseRepository private constructor(context: Context) {
    private val dao = AppDatabase.get(context).expenses()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val all = dao.observeAll()
    val pending = dao.observePending()
    val customCategories = dao.observeCustomCategories()

    init {
        // Keep the in-memory category list in sync so names and colors show everywhere.
        scope.launch { customCategories.collect { Categories.custom = it } }
    }

    suspend fun get(id: Long) = dao.get(id)
    suspend fun save(e: Expense): Long = if (e.id == 0L) dao.insert(e) else { dao.update(e); e.id }
    suspend fun delete(e: Expense) = dao.delete(e)
    suspend fun allOnce() = dao.allOnce()

    suspend fun ignore(id: Long) {
        val e = dao.get(id) ?: return
        if (e.fromSms) dao.update(e.copy(ignored = true, pending = false)) else dao.delete(e)
    }

    suspend fun confirm(id: Long, note: String? = null) {
        val e = dao.get(id) ?: return
        dao.update(e.copy(pending = false, note = note?.takeIf { it.isNotBlank() } ?: e.note))
    }

    // ---- Custom categories ----

    suspend fun saveCategory(c: CustomCategory): Long {
        val id = if (c.id == 0L) dao.insertCategory(c) else { dao.updateCategory(c); c.id }
        refreshCategories()
        return id
    }

    /** Deletes a custom category; its entries move to Others / Other income. */
    suspend fun deleteCategory(c: CustomCategory) {
        dao.moveCategory(c.key, Category.fallback(c.income).name)
        dao.deleteCategory(c)
        refreshCategories()
    }

    private suspend fun refreshCategories() { Categories.custom = dao.customCategoriesOnce() }

    /** Category key the user used last time for this merchant / payer, else a keyword guess. */
    suspend fun suggestCategory(spend: ParsedSpend): String {
        if (spend.isAtm) return Category.CASH.name
        val last = dao.lastCategoryFor(spend.merchant, spend.isCredit)
        // Ignore a remembered custom category that has since been deleted.
        if (last != null && Categories.of(last, spend.isCredit).key == last) return last
        return spend.suggestedCategory.name
    }

    /**
     * Stores a spend or income from an SMS. Returns the new row id, or -1 if this SMS was already stored.
     * [pending] = true means the user should review it (live alerts always ask).
     */
    suspend fun addFromSms(sender: String, body: String, time: Long, spend: ParsedSpend, pending: Boolean?): Long {
        refreshCategories()
        val category = suggestCategory(spend)
        val e = Expense(
            amount = spend.amount,
            merchant = spend.merchant,
            category = category,
            sourceType = spend.sourceType.name,
            sourceName = spend.sourceName,
            timestamp = time,
            pending = pending ?: (category == Category.fallback(spend.isCredit).name),
            fromSms = true,
            smsHash = hash(body.trim()),
            smsBody = body,
            isIncome = spend.isCredit,
        )
        return dao.insert(e)
    }

    private fun hash(s: String): String =
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    companion object {
        @Volatile private var instance: ExpenseRepository? = null
        fun get(context: Context): ExpenseRepository = instance ?: synchronized(this) {
            instance ?: ExpenseRepository(context.applicationContext).also { instance = it }
        }
    }
}
