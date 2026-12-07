package com.billstracker.app.sms

import android.content.Context
import android.provider.Telephony
import com.billstracker.app.data.ExpenseRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Scans recent SMS in the inbox for spends and income. Needs READ_SMS. Returns how many new entries were added. */
object InboxImporter {
    suspend fun import(context: Context, days: Int = 30): Int = withContext(Dispatchers.IO) {
        val repo = ExpenseRepository.get(context)
        val since = System.currentTimeMillis() - days * 24L * 60 * 60 * 1000
        var added = 0
        context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE),
            "${Telephony.Sms.DATE} > ?",
            arrayOf(since.toString()),
            "${Telephony.Sms.DATE} ASC",
        )?.use { c ->
            while (c.moveToNext()) {
                val sender = c.getString(0) ?: ""
                val body = c.getString(1) ?: continue
                val date = c.getLong(2)
                val spend = SmsParser.parseAny(sender, body) ?: continue
                // Past spends: auto-confirm when the category is known, otherwise leave for review.
                if (repo.addFromSms(sender, body, date, spend, pending = null) > 0) added++
            }
        }
        added
    }
}
