package com.billstracker.app.data

import org.junit.rules.ExternalResource

/** The app keeps one database for as long as it runs. Tests share a process, so each needs to start its own. */
class FreshDatabase : ExternalResource() {
    override fun before() = reset()
    override fun after() = reset()

    private fun reset() {
        for (type in listOf(ExpenseRepository::class.java, AppDatabase::class.java)) {
            val field = type.getDeclaredField("instance").apply { isAccessible = true }
            (field.get(null) as? AppDatabase)?.close()
            field.set(null, null)
        }
    }
}
