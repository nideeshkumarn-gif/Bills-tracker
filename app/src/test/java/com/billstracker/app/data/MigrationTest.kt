package com.billstracker.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MigrationTest {
    @get:Rule val database = FreshDatabase()

    /** Updating the app must keep the spends and categories already on the phone. */
    @Test fun updateFromVersion2KeepsEverything() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.openOrCreateDatabase("bills.db", Context.MODE_PRIVATE, null).use { db ->
            db.execSQL(
                "CREATE TABLE `expenses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `amount` REAL NOT NULL, " +
                    "`merchant` TEXT NOT NULL, `category` TEXT NOT NULL, `sourceType` TEXT NOT NULL, `sourceName` TEXT NOT NULL, " +
                    "`note` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `pending` INTEGER NOT NULL, `ignored` INTEGER NOT NULL, " +
                    "`fromSms` INTEGER NOT NULL, `smsHash` TEXT, `smsBody` TEXT, `isIncome` INTEGER NOT NULL DEFAULT 0)"
            )
            db.execSQL("CREATE UNIQUE INDEX `index_expenses_smsHash` ON `expenses` (`smsHash`)")
            db.execSQL("CREATE INDEX `index_expenses_timestamp` ON `expenses` (`timestamp`)")
            db.execSQL(
                "CREATE TABLE `custom_categories` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                    "`emoji` TEXT NOT NULL, `colorHex` INTEGER NOT NULL, `income` INTEGER NOT NULL)"
            )
            db.execSQL("INSERT INTO custom_categories VALUES (7, 'Pets', '🐶', 4293870640, 0)")
            db.execSQL("INSERT INTO expenses VALUES (1, 250.5, 'Pet shop', 'c:7', 'UPI', '', 'food', 1796000040000, 0, 0, 0, NULL, NULL, 0)")
            db.version = 2
        }
        val dao = AppDatabase.get(context).expenses()
        val pets = CustomCategory(7, "Pets", "🐶", 4293870640, false, image = null)
        assertEquals(listOf(pets), dao.customCategoriesOnce())
        assertEquals("c:7" to "food", dao.allOnce().single().let { it.category to it.note })

        dao.updateCategory(pets.copy(image = "picture"))
        assertEquals("picture", dao.customCategoriesOnce().single().image)
        assertEquals(emptyList<BuiltInEdit>(), dao.builtInEditsOnce())
    }
}
