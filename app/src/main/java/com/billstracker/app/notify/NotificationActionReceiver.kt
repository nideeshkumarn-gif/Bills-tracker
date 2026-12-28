package com.billstracker.app.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.app.RemoteInput
import com.billstracker.app.data.ExpenseRepository
import com.billstracker.app.ui.QuickEntryActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Handles "Add note", "Save as …" and "Not a spend" straight from the notification. */
class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(QuickEntryActivity.EXTRA_ID, -1)
        if (id <= 0) return
        val note = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(SpendNotifier.KEY_NOTE)?.toString()
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = ExpenseRepository.get(context)
                val msg = when (intent.action) {
                    ACTION_NOTE, ACTION_CONFIRM -> {
                        val similar = repo.confirm(id, note)
                        similar.forEach { SpendNotifier.cancel(context, it.id) }
                        if (similar.isEmpty()) "Saved" else "Saved, plus ${similar.size} similar"
                    }
                    ACTION_IGNORE -> { repo.ignore(id); "Removed" }
                    else -> null
                }
                SpendNotifier.cancel(context, id)
                if (msg != null) withContext(Dispatchers.Main) { Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_NOTE = "com.billstracker.app.NOTE"
        const val ACTION_CONFIRM = "com.billstracker.app.CONFIRM"
        const val ACTION_IGNORE = "com.billstracker.app.IGNORE"
    }
}
