package com.billstracker.app.data

import android.content.Context
import com.billstracker.app.model.Category
import com.billstracker.app.sms.ParsedSpend
import java.security.MessageDigest

class ExpenseRepository private constructor(context: Context) {
    private val dao = AppDatabase.get(context).expenses()

    val all = dao.observeAll()
    val pending = dao.observePending()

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

    /** Category the user used last time for this merchant, else a keyword guess. */
    suspend fun suggestCategory(spend: ParsedSpend): Category =
        if (spend.isAtm) Category.CASH
        else dao.lastCategoryFor(spend.merchant)?.let { Category.of(it) } ?: spend.suggestedCategory

    /**
     * Stores a spend from an SMS. Returns the new row id, or -1 if this SMS was already stored.
     * [pending] = true means the user should review it (live alerts always ask).
     */
    suspend fun addFromSms(sender: String, body: String, time: Long, spend: ParsedSpend, pending: Boolean?): Long {
        val category = suggestCategory(spend)
        val e = Expense(
            amount = spend.amount,
            merchant = spend.merchant,
            category = category.name,
            sourceType = spend.sourceType.name,
            sourceName = spend.sourceName,
            timestamp = time,
            pending = pending ?: (category == Category.OTHERS),
            fromSms = true,
            smsHash = hash(body.trim()),
            smsBody = body,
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
