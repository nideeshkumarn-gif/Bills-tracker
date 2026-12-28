package com.billstracker.app.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.billstracker.app.data.ExpenseRepository
import com.billstracker.app.notify.SpendNotifier
import com.billstracker.app.settings.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Listens for incoming SMS, detects spends and pops a quick-entry notification. */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        if (!SettingsStore.get(context).current.smsAlerts) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (messages.isEmpty()) return

        // Long SMS arrive in parts; join them per sender.
        val bySender = messages.groupBy { it.displayOriginatingAddress ?: it.originatingAddress ?: "" }
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = ExpenseRepository.get(context)
                for ((sender, parts) in bySender) {
                    val body = parts.joinToString("") { it.displayMessageBody ?: it.messageBody ?: "" }
                    val time = parts.first().timestampMillis.takeIf { it > 0 } ?: System.currentTimeMillis()
                    val spend = SmsParser.parseAny(sender, body) ?: continue
                    val id = repo.addFromSms(sender, body, time, spend, pending = true) { SpendNotifier.cancel(context, it) }
                    if (id > 0) repo.get(id)?.let { SpendNotifier.show(context, it) }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
