package com.billstracker.app.ui

import com.billstracker.app.model.Category
import com.billstracker.app.model.CategoryInfo
import com.billstracker.app.ui.components.CategoryDialog
import com.billstracker.app.ui.components.RemoveCategoryDialog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h850dp-xhdpi")
class CategoryDialogTest {
    private val food = CategoryInfo.from(Category.FOOD)

    @Test fun builtInCanBeRenamedButNotToATakenName() {
        var saved: CategoryInfo? = null
        val screen = DialogScreen { CategoryDialog(food, income = false, lockType = true, onSave = { saved = it }, onDismiss = {}) }
        screen.type("Name", "groceries")
        assertTrue("Save is off for a taken name", runCatching { screen.click("Save") }.isFailure)
        assertNull(saved)
        screen.type("Name", "Eating out")
        screen.click("Save")
        assertEquals(food.copy(label = "Eating out"), saved)
    }

    @Test fun removedEntriesGoToOthersUnlessChosen() {
        var target: String? = null
        val screen = DialogScreen { RemoveCategoryDialog(food, count = 3, onRemove = { target = it }, onDismiss = {}) }
        screen.click("Remove")
        assertEquals(Category.OTHERS.name, target)
        screen.click("Groceries")
        screen.click("Remove")
        assertEquals(Category.GROCERIES.name, target)
    }
}
