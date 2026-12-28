package com.billstracker.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.billstracker.app.data.CustomCategory
import com.billstracker.app.data.Expense
import com.billstracker.app.data.ExpenseRepository
import com.billstracker.app.notify.SpendNotifier
import com.billstracker.app.sms.InboxImporter
import com.billstracker.app.util.CsvExport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = ExpenseRepository.get(app)

    val expenses: StateFlow<List<Expense>?> =
        repo.all.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init { viewModelScope.launch { runCatching { repo.catchUp(); repo.warmUp() } } }

    /** Saves [e] and files [similar] under the same category. [onFiled] gets the similar ones that changed, if any. */
    fun save(e: Expense, similar: List<Expense> = emptyList(), onFiled: (List<Expense>) -> Unit = {}) = viewModelScope.launch {
        repo.save(e)
        if (e.id != 0L) SpendNotifier.cancel(getApplication(), e.id)
        val filed = repo.fileSimilar(similar, e.category)
        filed.forEach { SpendNotifier.cancel(getApplication(), it.id) }
        if (filed.isNotEmpty()) onFiled(filed)
    }

    fun undoSimilar(filed: List<Expense>, category: String) = viewModelScope.launch { repo.undoSimilar(filed, category) }

    val customCategories: StateFlow<List<CustomCategory>> =
        repo.customCategories.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun saveCategory(c: CustomCategory) = viewModelScope.launch { repo.saveCategory(c) }
    fun deleteCategory(c: CustomCategory) = viewModelScope.launch { repo.deleteCategory(c) }

    fun delete(e: Expense) = viewModelScope.launch { repo.delete(e); SpendNotifier.cancel(getApplication(), e.id) }

    fun ignore(e: Expense) = viewModelScope.launch { repo.ignore(e.id); SpendNotifier.cancel(getApplication(), e.id) }

    fun importInbox(onDone: (Int) -> Unit) = viewModelScope.launch {
        val n = runCatching { InboxImporter.import(getApplication()) }.getOrDefault(0)
        onDone(n)
    }

    fun exportCsv(uri: Uri, onDone: (Boolean) -> Unit) = viewModelScope.launch {
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                val rows = repo.allOnce()
                getApplication<Application>().contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { w ->
                    w.write(CsvExport.HEADER + "\n")
                    rows.forEach { e ->
                        w.write(CsvExport.line(CsvExport.Row(e.timestamp, e.isIncome, e.amount, e.categoryInfo.label, e.merchant, e.sourceLabel, e.note)))
                        w.write("\n")
                    }
                } ?: error("no stream")
            }.isSuccess
        }
        onDone(ok)
    }

    /** Reads back a file made by [exportCsv] and reports the outcome in words. */
    fun restoreCsv(uri: Uri, onDone: (String) -> Unit) = viewModelScope.launch {
        val msg = withContext(Dispatchers.IO) {
            runCatching {
                val text = getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("no stream")
                val parsed = CsvExport.parse(text) ?: return@runCatching "That isn't a Bills Tracker export"
                val n = repo.restore(parsed.rows)
                "Restored $n entries" + if (parsed.unreadable > 0) ", ${parsed.unreadable} lines couldn't be read" else ""
            }.getOrDefault("Restore failed")
        }
        onDone(msg)
    }
}
