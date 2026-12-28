package com.billstracker.app.data

import android.content.Context
import androidx.room.withTransaction
import com.billstracker.app.model.Category
import com.billstracker.app.model.CategoryInfo
import com.billstracker.app.model.SourceType
import com.billstracker.app.sms.OwnTransfers
import com.billstracker.app.sms.ParsedSpend
import com.billstracker.app.sms.SimilarSpends
import com.billstracker.app.sms.SmsParser
import com.billstracker.app.util.CsvExport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

class ExpenseRepository private constructor(context: Context) {
    private val db = AppDatabase.get(context)
    private val dao = db.expenses()
    private val prefs = context.getSharedPreferences("data", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val all = dao.observeAll()
    val pending = dao.observePending()

    init {
        // Keep the in-memory category list in sync so names and colors show everywhere.
        scope.launch { dao.observeCustomCategories().collect { Categories.custom = it } }
        scope.launch { dao.observeBuiltInEdits().collect { edits -> Categories.edits = edits.associateBy { it.key } } }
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
        // A notification can't show what else would change, so only follow a payee that is known.
        val key = e.similarityKey()
        val similar = if (e.pending && !isFallback(e.category)) {
            similarTo(e).sure.filter { it.needsFiling(e.category) && SimilarSpends.samePayee(key, it.similarityKey()) }
        } else emptyList()
        dao.update(e.copy(pending = false, note = note?.takeIf { it.isNotBlank() } ?: e.note))
        return fileSimilar(similar, e.category)
    }

    // ---- Similar spends ----

    /** [sure]: same payee. [maybe]: no payee named, but the same account. */
    data class Similar(val sure: List<Expense> = emptyList(), val maybe: List<Expense> = emptyList())

    /**
     * Entries that could follow a new category for [e]: those still to review, uncategorised, or filed in the same
     * category as [e] is now. Similar entries the user filed somewhere else are left out.
     */
    suspend fun similarTo(e: Expense): Similar = withContext(Dispatchers.Default) {
        val key = e.similarityKey()
        // The category may have been removed, and its entries moved, since [e] was read.
        val category = Categories.of(e.category, e.isIncome).key
        val candidates = dao.allOnce().filter {
            it.id != e.id && it.isIncome == e.isIncome && (it.pending || isFallback(it.category) || it.category == category)
        }
        val (sure, rest) = candidates.partition { SimilarSpends.similar(key, it.similarityKey()) }
        Similar(sure, rest.filter { SimilarSpends.maybeSimilar(key, it.similarityKey()) })
    }

    /** Files [similar] under [category]. Returns those actually changed, as they were before, for [undoSimilar]. */
    suspend fun fileSimilar(similar: List<Expense>, category: String): List<Expense> =
        similar.filter { dao.refile(it.id, it.category, it.pending, category, pending = false) > 0 }

    /** Puts entries changed by [fileSimilar] back as they were. */
    suspend fun undoSimilar(filed: List<Expense>, category: String) =
        filed.forEach { dao.refile(it.id, category, false, it.category, it.pending) }

    private fun Expense.similarityKey() = similarityKey(merchant, smsBody, isIncome, amount, sourceName)

    // Reading an SMS is slow enough to matter when comparing hundreds of them.
    private val keys = ConcurrentHashMap<String, SimilarSpends.Key>()
    private fun similarityKey(merchant: String, smsBody: String?, income: Boolean, amount: Double, sourceName: String): SimilarSpends.Key =
        keys.getOrPut("$income|$amount|$sourceName|$merchant|$smsBody") { SimilarSpends.key(merchant, smsBody, income, amount, sourceName) }

    /** [certain] means new entries can be filed under [category] without asking. */
    private class Learned(val category: String, val certain: Boolean)

    /**
     * The category last used for similar entries, or null if there is none or it says nothing. Certain for a known
     * payee. A nameless payment also needs two earlier ones with its amount and account, all filed the same way.
     */
    private suspend fun learned(key: SimilarSpends.Key, income: Boolean): Learned? {
        val matches = dao.recentlyFiled(income).filterNot { isFallback(it.category) }
            .map { it.category to similarityKey(it.merchant, it.smsBody, income, it.amount, it.sourceName) }
            .filter { SimilarSpends.similar(key, it.second) }
            // Ignore remembered categories that have since been removed.
            .filter { Categories.of(it.first, income).key == it.first }
        matches.firstOrNull { SimilarSpends.samePayee(key, it.second) }?.let { return Learned(it.first, certain = true) }
        val latest = matches.firstOrNull() ?: return null
        // A nameless payment is never left out of the totals without asking.
        return Learned(latest.first, certain = !Category.isOwnTransfer(latest.first) && matches.size >= 2 && matches.all { it.first == latest.first })
    }

    /** Reads saved SMS ahead of time, so that similar entries show at once when the editor opens. */
    suspend fun warmUp() = withContext(Dispatchers.Default) { dao.allOnce().forEach { it.similarityKey() } }

    /**
     * Applies better SMS reading and similar-spend matching to entries saved by older versions. Runs once per [CATCH_UP].
     * Names are only replaced where the old parser had misread or missed them.
     */
    suspend fun catchUp() = withContext(Dispatchers.Default) {
        if (prefs.getInt("catchUp", 0) >= CATCH_UP) return@withContext
        refreshCategories()
        db.withTransaction {
            for (e in dao.allOnce()) {
                // Older versions took a repayment reaching a loan account for income. Kept as ignored, like "Not income".
                if (e.isIncome && e.smsBody?.let(SmsParser::isLoanRepayment) == true) {
                    dao.update(e.copy(ignored = true, pending = false))
                    continue
                }
                val spend = e.smsBody?.let { SmsParser.parseAny(null, it) } ?: continue
                if (spend.isCredit != e.isIncome || spend.merchant == e.merchant || !SmsParser.isMisread(e.merchant)) continue
                val guess = spend.suggestedCategory.name
                // ACH used to mean a loan. A clearing house for mutual funds is never one.
                val wasAchGuess = e.category == Category.EMI.name && guess == Category.INVESTMENTS.name
                val category = if (wasAchGuess || (e.pending && isFallback(e.category))) Categories.of(guess, e.isIncome).key else e.category
                dao.update(e.copy(merchant = spend.merchant, category = category))
            }
            for (e in dao.allOnce().filter { it.pending }) {
                val learned = learned(e.similarityKey(), e.isIncome) ?: continue
                dao.refile(e.id, e.category, true, learned.category, pending = !learned.certain)
            }
            for (e in dao.allOnce().filter { !it.isIncome }) fileOwnTransfer(e)
        }
        prefs.edit().putInt("catchUp", CATCH_UP).apply()
    }

    // ---- Transfers between the user's own accounts ----

    /**
     * If the SMS for the other side of [e] is here too, the money only moved between the user's accounts: files both
     * sides as an own account transfer. Leaves both alone if either was put in some other category.
     * Returns the other side, or null if nothing was found.
     */
    private suspend fun fileOwnTransfer(e: Expense): Expense? {
        val body = e.smsBody ?: return null
        if (!e.mayBeOwnTransfer()) return null
        val other = dao.withAmount(e.amount, !e.isIncome, e.timestamp - TRANSFER_WINDOW, e.timestamp + TRANSFER_WINDOW)
            .firstOrNull { it.mayBeOwnTransfer() && OwnTransfers.sameTransfer(body, it.smsBody!!) } ?: return null
        for (side in listOf(e, other)) {
            dao.refile(side.id, side.category, side.pending, Category.ownTransfer(side.isIncome).name, pending = false)
        }
        return other
    }

    private fun Expense.mayBeOwnTransfer() = pending || isFallback(category) || Category.isOwnTransfer(category) ||
        category == Category.RECEIVED.name || category == Category.TRANSFERS.name

    // ---- Categories ----

    /** Adds [c] when its key is empty, otherwise changes the existing one. Returns its key. */
    suspend fun saveCategory(c: CategoryInfo): String {
        val key = if (c.key.isEmpty() || c.isCustom) {
            val own = CustomCategory(c.customId ?: 0, c.label, c.emoji, c.colorHex, c.income, c.image)
            if (own.id == 0L) CategoryInfo.customKey(dao.insertCategory(own)) else { dao.updateCategory(own); own.key }
        } else {
            dao.saveBuiltInEdit(BuiltInEdit.from(c))
            c.key
        }
        refreshCategories()
        return key
    }

    suspend fun countIn(c: CategoryInfo): Int = dao.countInCategory(c.key)

    /**
     * Removes a category. Its entries move to the category with key [moveTo]; none are deleted.
     * For a built-in, SMS that would have been filed there go to [moveTo] from now on.
     */
    suspend fun removeCategory(c: CategoryInfo, moveTo: String) {
        require(Categories.canRemove(c) && moveTo != c.key) { "Can't move ${c.key} to $moveTo" }
        db.withTransaction {
            dao.moveCategory(c.key, moveTo)
            dao.redirectRemoved(c.key, moveTo)
            if (c.customId != null) dao.deleteCategory(c.customId) else dao.saveBuiltInEdit(BuiltInEdit.from(c, movedTo = moveTo))
        }
        refreshCategories()
    }

    /** Makes a removed built-in category available again. Entries that were moved stay where they are. */
    suspend fun bringBack(c: CategoryInfo) {
        dao.bringBack(c.key)
        refreshCategories()
    }

    private suspend fun refreshCategories() {
        Categories.custom = dao.customCategoriesOnce()
        Categories.edits = dao.builtInEditsOnce().associateBy { it.key }
    }

    /**
     * Stores a spend or income from an SMS. Returns the new row id, or -1 if this SMS was already stored.
     * [pending] = true means the user should review it, unless they already categorised the same payee before.
     * Null (importing old SMS) also accepts a category guessed from the name.
     * [onOwnTransfer] gets the id of an earlier entry that turned out to be the other side of the same transfer.
     */
    suspend fun addFromSms(sender: String, body: String, time: Long, spend: ParsedSpend, pending: Boolean?, onOwnTransfer: (Long) -> Unit = {}): Long {
        if (pending == null && attachToExisting(body, time, spend)) return -1
        refreshCategories()
        val key = similarityKey(spend.merchant, body, spend.isCredit, spend.amount, spend.sourceName)
        val learned = withContext(Dispatchers.Default) { learned(key, spend.isCredit) }
        val category = learned?.category ?: Categories.of(spend.suggestedCategory.name, spend.isCredit).key
        val e = Expense(
            amount = spend.amount,
            merchant = spend.merchant,
            category = category,
            sourceType = spend.sourceType.name,
            sourceName = spend.sourceName,
            timestamp = time,
            // An uncertain match only suggests the category and lets the user decide.
            pending = if (learned != null) !learned.certain else pending ?: isFallback(category),
            fromSms = true,
            smsHash = hash(body.trim()),
            smsBody = body,
            isIncome = spend.isCredit,
        )
        // In one transaction, because both SMS of a transfer can arrive at the same moment.
        val (id, other) = db.withTransaction {
            val id = dao.insert(e)
            id to if (id > 0) fileOwnTransfer(e.copy(id = id)) else null
        }
        other?.let { onOwnTransfer(it.id) }
        return id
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
        refreshCategories()
        val changed = db.withTransaction {
            val existing = dao.allOnce().groupBy { matchKey(it.timestamp, it.isIncome, it.amount) }
                .mapValues { it.value.toMutableList() }
            val current = listOf(false, true).associateWith { Categories.forPicker(it) }
            val added = mutableMapOf<Pair<Boolean, String>, String>()
            var count = 0
            for (r in rows) {
                val name = r.category.trim()
                val category = when {
                    name.isEmpty() -> Category.fallback(r.income).name
                    else -> current.getValue(r.income).firstOrNull { it.label.equals(name, ignoreCase = true) }?.key
                        // The file may be older than a rename or removal of a built-in category.
                        ?: Category.builtIn(r.income).firstOrNull { it.label == name }?.let { Categories.of(it.name, r.income).key }
                        ?: added.getOrPut(r.income to name.lowercase()) {
                            // The export has only the name; the emoji and colour can be changed in Settings.
                            CategoryInfo.customKey(dao.insertCategory(CustomCategory(name = name, emoji = "🏷️", colorHex = 0xFF78909C, income = r.income)))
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
        private const val CATCH_UP = 3
        /** The two SMS of one transfer can be this far apart. */
        private const val TRANSFER_WINDOW = 3 * 24 * 60 * MINUTE

        /** Whether a similar entry would change if it were filed under [category]. */
        fun Expense.needsFiling(category: String) = pending || this.category != category

        /** Others / Other income: means "not categorised", so it is never spread to similar spends by default. */
        fun isFallback(category: String) =
            category == Category.fallback(false).name || category == Category.fallback(true).name

        @Volatile private var instance: ExpenseRepository? = null
        fun get(context: Context): ExpenseRepository = instance ?: synchronized(this) {
            instance ?: ExpenseRepository(context.applicationContext).also { instance = it }
        }
    }
}
