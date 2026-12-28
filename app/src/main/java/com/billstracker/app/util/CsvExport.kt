package com.billstracker.app.util

import java.text.SimpleDateFormat
import java.util.Locale

/**
 * The file made by Settings → Export, and reading it back for Restore.
 * Free of Android types so it can be unit tested on the JVM.
 */
object CsvExport {
    const val HEADER = "Date,Type,Amount,Category,Paid to / From,Account,Note"

    data class Row(
        val timestamp: Long,
        val income: Boolean,
        val amount: Double,
        val category: String,
        val merchant: String,
        val account: String,
        val note: String,
    )

    /** [unreadable] counts lines that were skipped because the date, type or amount made no sense. */
    data class Parsed(val rows: List<Row>, val unreadable: Int)

    fun line(r: Row): String = listOf(
        Dates.iso(r.timestamp), if (r.income) "Income" else "Expense", "%.2f".format(Locale.US, r.amount),
        r.category, r.merchant, r.account, r.note,
    ).joinToString(",") { quote(it) }

    /** Returns null when [text] is not a Bills Tracker export. */
    fun parse(text: String): Parsed? {
        val records = records(text.removePrefix("\uFEFF"))
        if (records.firstOrNull()?.map { it.trim() } != HEADER.split(',')) return null
        val lines = records.drop(1).filter { r -> r.any { it.isNotBlank() } }
        val rows = lines.mapNotNull(::row)
        return Parsed(rows, unreadable = lines.size - rows.size)
    }

    private fun row(f: List<String>): Row? {
        if (f.size != 7) return null
        val time = runCatching { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).parse(f[0])?.time }.getOrNull() ?: return null
        val income = when (f[1]) { "Income" -> true; "Expense" -> false; else -> return null }
        val amount = f[2].toDoubleOrNull()?.takeIf { it > 0 } ?: return null
        return Row(time, income, amount, f[3], f[4], f[5], f[6])
    }

    private fun quote(s: String) =
        if (s.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + s.replace("\"", "\"\"") + "\"" else s

    private fun records(text: String): List<List<String>> {
        val out = mutableListOf<List<String>>()
        var fields = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0
        fun endField() { fields.add(field.toString()); field.clear() }
        fun endRecord() { endField(); out.add(fields); fields = mutableListOf() }
        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '"' && text.getOrNull(i + 1) == '"' -> { field.append('"'); i++ }
                c == '"' && (quoted || field.isEmpty()) -> quoted = !quoted
                quoted -> field.append(c)
                c == ',' -> endField()
                c == '\n' -> endRecord()
                c == '\r' && text.getOrNull(i + 1) == '\n' -> Unit
                else -> field.append(c)
            }
            i++
        }
        if (field.isNotEmpty() || fields.isNotEmpty()) endRecord()
        return out
    }
}
