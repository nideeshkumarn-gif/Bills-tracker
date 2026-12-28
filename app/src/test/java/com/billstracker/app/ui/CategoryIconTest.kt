package com.billstracker.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.billstracker.app.R
import com.billstracker.app.model.CategoryInfo
import com.billstracker.app.ui.components.CategoryDialog
import com.billstracker.app.ui.components.CropIconDialog
import com.billstracker.app.util.CropFrame
import com.billstracker.app.util.IconImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h850dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CategoryIconTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** Left half red, right half blue, transparent strip along the top. */
    private fun sample(width: Int = 2000, height: Int = 1000): Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
            val c = Canvas(it)
            c.drawRect(0f, height / 4f, width / 2f, height.toFloat(), Paint().apply { color = Color.RED })
            c.drawRect(width / 2f, height / 4f, width.toFloat(), height.toFloat(), Paint().apply { color = Color.BLUE })
        }

    @Test fun pictureBecomesASmallIcon() {
        val file = File(context.cacheDir, "pick.png")
        file.outputStream().use { sample().compress(Bitmap.CompressFormat.PNG, 100, it) }
        val loaded = IconImage.load(context, Uri.fromFile(file))!!
        assertEquals("large photos are scaled down", 1280 to 640, loaded.width to loaded.height)

        val text = IconImage.encode(loaded, CropFrame.cover(loaded.width, loaded.height))
        assertTrue("small enough to keep in the database: ${text.length}", text.length < 40_000)
        val icon = IconImage.decode(text)!!
        assertEquals(192 to 192, icon.width to icon.height)
        assertTrue(Color.red(icon.getPixel(40, 150)) > 200)
        assertTrue(Color.blue(icon.getPixel(150, 150)) > 200)
        assertEquals("transparent parts stay transparent", 0, Color.alpha(icon.getPixel(96, 10)))
    }

    @Test fun unreadableFilesAreRefused() {
        val file = File(context.cacheDir, "notes.txt").apply { writeText("not a picture") }
        assertNull(IconImage.load(context, Uri.fromFile(file)))
        assertNull(IconImage.decode("not base64 !!"))
    }

    @Test fun choosingAnIconReplacesThePicture() {
        val picture = sample(300, 300).let { IconImage.encode(it, CropFrame.cover(300, 300)) }
        var saved: CategoryInfo? = null
        val screen = DialogScreen {
            CategoryDialog(CategoryInfo("c:3", "Chai", "🏷️", 0xFF26A69A, income = false, customId = 3, image = picture), income = false, lockType = true,
                onSave = { saved = it }, onDismiss = {})
        }
        screen.click("Save")
        assertEquals("saving without touching the icon keeps it", picture, saved?.image)

        screen.click("More icons")
        screen.type("Or type any emoji", "🫖")
        screen.click("Use typed")
        screen.click("Save")
        assertEquals("🫖" to null, saved?.let { it.emoji to it.image })
    }

    @Test fun drawnIconsCanBeUsed() {
        listOf(R.drawable.icon_wifi, R.drawable.icon_router, R.drawable.icon_ethernet).forEach { drawing ->
            val icon = IconImage.decode(IconImage.encodeDrawing(context, drawing))!!
            assertEquals("nothing drawn at the very edge", 0, Color.alpha(icon.getPixel(4, 4)))
            val drawn = (0 until 192 step 8).sumOf { x -> (0 until 192 step 8).count { y -> Color.alpha(icon.getPixel(x, y)) > 200 } }
            assertTrue("only $drawn of 576 points drawn", drawn > 30)
        }
    }

    @Test fun cropDialogReturnsTheFrame() {
        var done: CropFrame? = null
        DialogScreen { CropIconDialog(sample(), androidx.compose.ui.graphics.Color.Green, { done = it }, {}) }.click("Use image")
        assertEquals(CropFrame.cover(2000, 1000), done)
    }
}
