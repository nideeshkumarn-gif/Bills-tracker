package com.billstracker.app.ui

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.billstracker.app.data.*
import com.billstracker.app.model.*
import com.billstracker.app.settings.*
import com.billstracker.app.ui.components.*
import com.billstracker.app.ui.screens.*
import com.billstracker.app.ui.theme.BillsTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.File
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], qualifiers = "w400dp-h850dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ShotsTest {
    private fun shot(name: String, dark: Boolean, dialog: Boolean, content: @Composable () -> Unit) {
        val a: Activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get().also {
            (it as ComponentActivity).setContent {
                BillsTheme(Settings(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT)) { Surface { content() } }
            }
        }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        val v = if (dialog) ShadowDialog.getShownDialogs().last { it.isShowing }.window!!.decorView else a.window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b))
        File("build/shots").mkdirs()
        File("build/shots/$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun shots() {
        val food = CategoryInfo.from(Category.FOOD)
        Categories.edits = mapOf("FOOD" to BuiltInEdit.from(food.copy(label = "Eating out", emoji = "🍛")),
            "FUEL" to BuiltInEdit.from(CategoryInfo.from(Category.FUEL), "TRANSPORT"))
        for (d in listOf(false, true)) {
            val s = if (d) "dark" else "light"
            shot("list-$s", d, false) { CategoriesScreen(PaddingValues(0.dp)) {} }
            shot("edit-$s", d, true) { CategoryDialog(food, false, false, {}, {}, {}) }
            shot("remove-$s", d, true) { RemoveCategoryDialog(food, 12, {}, {}) }
            shot("entry-$s", d, false) { ExpenseEditor(null, { _, _ -> }, null, null) }
        }
    }
}
