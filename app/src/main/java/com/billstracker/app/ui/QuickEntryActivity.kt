package com.billstracker.app.ui

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.billstracker.app.data.Expense
import com.billstracker.app.data.ExpenseRepository
import com.billstracker.app.notify.SpendNotifier
import com.billstracker.app.settings.SettingsStore
import com.billstracker.app.ui.screens.ExpenseEditorSheet
import com.billstracker.app.ui.theme.BillsTheme
import kotlinx.coroutines.launch

/**
 * A bottom sheet that opens over whatever app is on screen, so a spend can be
 * categorised in one or two taps. Opened from the spend notification or the
 * "Add expense" launcher shortcut.
 */
class QuickEntryActivity : ComponentActivity() {
    private val repo by lazy { ExpenseRepository.get(this) }
    private var expense by mutableStateOf<Expense?>(null)
    private var loaded by mutableStateOf(false)
    private var generation by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        load(intent)
        setContent {
            val settings by SettingsStore.get(this).state.collectAsStateWithLifecycle()
            BillsTheme(settings) {
                if (loaded) key(generation) {
                    val e = expense
                    ExpenseEditorSheet(
                        initial = e,
                        onSave = { saved, similar ->
                            lifecycleScope.launch {
                                repo.save(saved)
                                if (saved.id != 0L) SpendNotifier.cancel(this@QuickEntryActivity, saved.id)
                                val filed = repo.fileSimilar(similar, saved.category)
                                filed.forEach { SpendNotifier.cancel(this@QuickEntryActivity, it.id) }
                                val msg = if (filed.isEmpty()) "Saved" else "Saved, plus ${filed.size} similar"
                                Toast.makeText(this@QuickEntryActivity, msg, Toast.LENGTH_SHORT).show()
                                finish()
                            }
                        },
                        onDismiss = { finish() },
                        onIgnore = e?.let { ex ->
                            {
                                lifecycleScope.launch {
                                    repo.ignore(ex.id); SpendNotifier.cancel(this@QuickEntryActivity, ex.id); finish()
                                }
                                Unit
                            }
                        },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        load(intent)
    }

    private fun load(intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ID, -1)
        if (id <= 0) { expense = null; loaded = true; generation++; return }
        lifecycleScope.launch {
            expense = repo.get(id)
            loaded = true
            generation++
        }
    }

    companion object {
        const val EXTRA_ID = "expense_id"
    }
}
