package com.billstracker.app.data

import android.content.Context
import androidx.room.withTransaction
import com.billstracker.app.model.Category
import com.billstracker.app.model.CategoryInfo
import com.billstracker.app.model.SourceType
import com.billstracker.app.sms.ParsedSpend
import com.billstracker.app.sms.SimilarSpends
import com.billstracker.app.util.CsvExport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.MessageDigest

class ExpenseRepository private constructor(context: Context) {
    private val db = AppDatabase.get(context)
    private val dao = db.expenses()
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

    /** Accepts the suggested category. Returns the similar spends that were filed along with it. */
    suspend fun confirm(id: Long, note: String? = null): List<Expense> {
        val e = dao.get(id) ?: return emptyList()
        val similar = if (e.pending && !isFallback(e.category)) similarPending(e) else emptyList()
        dao.update(e.copy(pending = false, note = note?.takeIf { it.isNotBlank() } ?: e.note))
        return fileSimilar(similar, e.category)
    }

    // ---- Similar spends ----

    /** Other entries still to review that were paid to the same shop, app or person as [e]. */
    suspend fun similarPending(e: Expense): List<Expense> = withContext(Dispatchers.Default) {
        val key = e.similarityKey()
        if (!key.usable) emptyList()
        else dao.pendingOnce(e.isIncome).filter { it.id != e.id && SimilarSpends.similar(key, it.similarityKey()) }
    }

    /** Files [similar] under [category]. Returns those actually changed, as they were before, for [undoSimilar]. */
    suspend fun fileSimilar(similar: List<Expense>, category: String): List<Expense> =
        similar.filter { dao.fileIfPending(it.id, category) > 0 }

    /** Puts entries filed by [fileSimilar] back in the review list. */
    suspend fun undoSimilar(filed: List<Expense>, category: String) =
        filed.forEach { dao.unfile(it.id, applied = category, previous = it.category) }

    private fun Expense.similarityKey() = SimilarSpends.key(merchant, smsBody, isIncome)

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

    /** Category key used last time for this or a similar merchant / payer, else a keyword guess. */
    private suspend fun suggestCategory(spend: ParsedSpend, body: String): String = withContext(Dispatchers.Default) {
        if (spend.isAtm) return@withContext Category.CASH.name
        val key = SimilarSpends.key(spend.merchant, body, spend.isCredit)
        val last = if (!key.usable) null else dao.recentlyFiled(spend.isCredit)
            .firstOrNull { SimilarSpends.similar(key, SimilarSpends.key(it.merchant, it.smsBody, spend.isCredit)) }?.category
        // Ignore a remembered custom category that has since been deleted.
        if (last != null && Categories.of(last, spend.isCredit).key == last) return@withContext last
        spend.suggestedCategory.name
    }

    /**
     * Stores a spend or income from an SMS. Returns the new row id, or -1 if this SMS was already stored.
     * [pending] = true means the user should review it (live alerts always ask).
     */
    suspend fun addFromSms(sender: String, body: String, time: Long, spend: ParsedSpend, pending: Boolean?): Long {
        if (pending == null && attachToExisting(body, time, spend)) return -1
        refreshCategories()
        val category = suggestCategory(spend, body)
        val e = Expense(
            amount = spend.amount,
            merchant = spend.merchant,
            category = category,
            sourceType = spend.sourceType.name,
            sourceName = spend.sourceName,
            timestamp = time,
            pending = pending ?: isFallback(category),
            fromSms = true,
            smsHash = hash(body.trim()),
            smsBody = body,
            isIncome = spend.isCredit,
        )
        return dao.insert(e)
    }

    /** When importing old SMS after a restore, connect the SMS to its restored entry instead of adding it twice. */
    private suspend fun attachToExisting(body: String, time: Long, spend: ParsedSpend): Boolean {
        val hash = hash(body.trim())
        if (dao.countBySms(hash) > 0) return true
        val minute = time - time % MINUTE
        val e = dao.findWithoutSms(spend.amount, spend.isCredit, minute, minute + MINUTE - 1) ?: return false
        dao.update(e.copy(
            sourceType = spend.sourceType.name, sourceName = spend.sourceName, timestamp = time,
            fromSms = true, smsHash = hash, smsBody = body,
        ))
        return true
    }

    // ---- Restore ----

    /**
     * Adds everything in an exported file. An entry already here (same amount in the same minute, for example from an
     * SMS import) is updated from the file instead of being added again. Returns how many entries were added or updated.
     */
    suspend fun restore(rows: List<CsvExport.Row>): Int {
        val changed = db.withTransaction {
            val existing = dao.allOnce().groupBy { matchKey(it.timestamp, it.isIncome, it.amount) }
                .mapValues { it.value.toMutableList() }
            var custom = dao.customCategoriesOnce()
            var count = 0
            for (r in rows) {
                val builtIn = Category.builtIn(r.income).firstOrNull { it.label == r.category }
                val category = builtIn?.name ?: run {
                    val own = custom.firstOrNull { it.income == r.income && it.name.equals(r.category, ignoreCase = true) }
                    if (own != null) own.key
                    else if (r.category.isBlank()) Category.fallback(r.income).name
                    else {
                        // The export has only the name; the emoji and colour can be changed in Settings.
                        val c = CustomCategory(name = r.category, emoji = "🏷️", colorHex = 0xFF78909C, income = r.income)
                        val id = dao.insertCategory(c)
                        custom = custom + c.copy(id = id)
                        CategoryInfo.customKey(id)
                    }
                }
                val unfiled = isFallback(category)
                val match = existing[matchKey(r.timestamp, r.income, r.amount)]?.removeFirstOrNull()
                if (match != null) {
                    if (unfiled && r.note.isBlank()) continue
                    dao.update(match.copy(
                        category = if (unfiled) match.category else category,
                        pending = match.pending && unfiled,
                        merchant = r.merchant, note = r.note,
                    ))
                } else {
                    val source = SourceType.entries.firstOrNull { it.label == r.account }
                    dao.insert(Expense(
                        amount = r.amount, merchant = r.merchant, category = category,
                        sourceType = (source ?: SourceType.BANK_ACCOUNT).name,
                        sourceName = if (source == null) r.account else "",
                        note = r.note, timestamp = r.timestamp, pending = unfiled, isIncome = r.income,
                    ))
                }
                count++
            }
            count
        }
        refreshCategories()
        return changed
    }

    private fun matchKey(time: Long, income: Boolean, amount: Double) =
        Triple(time / MINUTE, income, Math.round(amount * 100))

    private fun hash(s: String): String =
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    companion object {
        private const val MINUTE = 60_000L

        /** Others / Other income: means "not categorised", so it is never spread to similar spends by default. */
        fun isFallback(category: String) =
            category == Category.fallback(false).name || category == Category.fallback(true).name

        @Volatile private var instance: ExpenseRepository? = null
        fun get(context: Context): ExpenseRepository = instance ?: synchronized(this) {
            instance ?: ExpenseRepository(context.applicationContext).also { instance = it }
        }
    }
}
