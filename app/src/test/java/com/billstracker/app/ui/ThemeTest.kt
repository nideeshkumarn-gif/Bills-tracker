package com.billstracker.app.ui

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.billstracker.app.settings.Palette
import com.billstracker.app.settings.Settings
import com.billstracker.app.settings.ThemeMode
import com.billstracker.app.ui.theme.BillsTheme
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ThemeTest {
    /** Screens without a Surface, such as the PIN screens, draw plain text straight on the background. */
    @Test fun plainTextIsReadableOnTheBackground() {
        for (mode in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) for (palette in Palette.entries) for (dynamic in listOf(false, true)) {
            var text = Color.Unspecified
            var background = Color.Unspecified
            Robolectric.buildActivity(ComponentActivity::class.java).setup().get().setContent {
                BillsTheme(Settings(themeMode = mode, palette = palette, dynamicColor = dynamic)) {
                    text = LocalContentColor.current
                    background = MaterialTheme.colorScheme.background
                }
            }
            shadowOf(Looper.getMainLooper()).idle()
            val contrast = contrast(text, background)
            assertTrue("$mode $palette dynamic=$dynamic: contrast $contrast", contrast >= 7f)
        }
    }

    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }
}
