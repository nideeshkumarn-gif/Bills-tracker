package com.billstracker.app
import android.graphics.*
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Surface
import com.billstracker.app.settings.*
import com.billstracker.app.ui.screens.*
import com.billstracker.app.ui.theme.BillsTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.*
import org.robolectric.shadows.ShadowDialog
import java.io.File
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h1000dp-xhdpi")
class TempShots {
    private fun save(v: View, name: String) {
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b).apply { drawColor(Color.GRAY) })
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
    @Test fun shots() {
        val s = Settings(themeMode = ThemeMode.DARK)
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        a.setContent { BillsTheme(s) { Surface { SettingsScreen(s, PaddingValues(), true, true, true, {}, {}, {}, {}, {}, {}) } } }
        idle(); save(a.window.decorView, "settings")
        val d = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        d.setContent { BillsTheme(s) { ReminderTimeDialog(21 * 60, {}, {}) } }
        idle(); save(ShadowDialog.getLatestDialog().window!!.decorView, "dialog")
    }
}
