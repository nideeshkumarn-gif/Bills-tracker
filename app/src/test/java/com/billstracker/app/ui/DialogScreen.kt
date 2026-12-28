package com.billstracker.app.ui

import android.app.Dialog
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog
import java.time.Duration

/**
 * Shows Compose dialogs and presses their buttons. Used instead of createComposeRule, which waits forever
 * for a dialog with a text field to settle under Robolectric.
 */
class DialogScreen(content: @Composable () -> Unit) {
    init {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().get().setContent(content = content)
        settle()
    }

    /** The dialog on top. */
    val dialog: Dialog get() = ShadowDialog.getShownDialogs().last { it.isShowing }

    fun click(text: String) {
        node(text, SemanticsActions.OnClick).config[SemanticsActions.OnClick].action!!.invoke()
        settle()
    }

    fun type(label: String, text: String) {
        node(label, SemanticsActions.SetText).config[SemanticsActions.SetText].action!!.invoke(AnnotatedString(text))
        settle()
    }

    private fun node(text: String, action: androidx.compose.ui.semantics.SemanticsPropertyKey<*>): SemanticsNode {
        val nodes = roots(dialog.window!!.decorView).flatMap { it.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true) }
        return nodes.firstOrNull { n ->
            // A greyed-out button still offers its action here, though a finger could not press it.
            action in n.config && SemanticsProperties.Disabled !in n.config && n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == text }
        } ?: error("No \"$text\" in ${nodes.mapNotNull { it.config.getOrNull(SemanticsProperties.Text) }}")
    }

    private fun roots(view: View): List<RootForTest> =
        listOfNotNull(view as? RootForTest) +
            ((view as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { roots(g.getChildAt(it)) } } ?: emptyList())

    private fun settle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
}
