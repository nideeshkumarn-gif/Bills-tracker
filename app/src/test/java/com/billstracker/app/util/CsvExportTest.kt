package com.billstracker.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CsvExportTest {
    private val minute = 1_796_000_040_000L

    private fun row(merchant: String = "Swiggy", note: String = "") =
        CsvExport.Row(minute, false, 250.5, "Food & Dining", merchant, "HDFC Bank ••1234", note)

    @Test fun readsBackWhatItWrites() {
        val rows = listOf(
            row(),
            row(merchant = "A, B \"and\" Co", note = "two\nlines"),
            row(note = "ends in a quote\"").copy(income = true, category = "Salary"),
        )
        val text = CsvExport.HEADER + "\n" + rows.joinToString("") { CsvExport.line(it) + "\n" }
        assertEquals(CsvExport.Parsed(rows, 0), CsvExport.parse(text))
        assertEquals("survives a spreadsheet's line endings and BOM", 1,
            CsvExport.parse("\uFEFF" + CsvExport.HEADER + "\r\n" + CsvExport.line(row()) + "\r\n")!!.rows.size)
    }

    @Test fun countsUnreadableLines() {
        val text = CsvExport.HEADER + "\n" + CsvExport.line(row()) + "\nnonsense\n2026-12-05 10:00,Expense,abc,Food,x,y,z\n\n"
        val parsed = CsvExport.parse(text)!!
        assertEquals(1, parsed.rows.size)
        assertEquals(2, parsed.unreadable)
    }

    @Test fun rejectsOtherFiles() {
        assertNull(CsvExport.parse(""))
        assertNull(CsvExport.parse("Name,Phone\nA,1\n"))
    }
}
