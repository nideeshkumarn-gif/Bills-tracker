package com.billstracker.app.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.billstracker.app.R
import com.billstracker.app.data.Expense
import com.billstracker.app.ui.QuickEntryActivity
import com.billstracker.app.util.IconImage
import com.billstracker.app.util.Money

object SpendNotifier {
    const val CHANNEL = "spends"
    const val KEY_NOTE = "note"

    fun createChannel(context: Context) {
        val ch = NotificationChannel(CHANNEL, "New spends", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Pops up when a bank, card or UPI SMS shows money spent or received"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    fun show(context: Context, e: Expense) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            android.os.Build.VERSION.SDK_INT >= 33
        ) return

        val id = e.id.toInt()
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        val open = PendingIntent.getActivity(
            context, id * 10,
            Intent(context, QuickEntryActivity::class.java)
                .putExtra(QuickEntryActivity.EXTRA_ID, e.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
            flags,
        )

        fun action(act: String, req: Int, mutable: Boolean = false) = PendingIntent.getBroadcast(
            context, id * 10 + req,
            Intent(context, NotificationActionReceiver::class.java).setAction(act).putExtra(QuickEntryActivity.EXTRA_ID, e.id),
            if (mutable) PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE else flags,
        )

        val noteInput = RemoteInput.Builder(KEY_NOTE).setLabel("What was it for?").build()
        val noteAction = NotificationCompat.Action.Builder(R.drawable.ic_note, "Add note", action(NotificationActionReceiver.ACTION_NOTE, 1, mutable = true))
            .addRemoteInput(noteInput)
            .setAllowGeneratedReplies(false)
            .build()

        val cat = e.categoryInfo
        val title = if (e.isIncome) "${Money.format(e.amount)} received · ${e.sourceLabel}"
        else "${Money.format(e.amount)} spent · ${e.sourceLabel}"
        // Text can't hold a picture icon, so that goes beside it instead.
        val icon = cat.image?.let { IconImage.decode(it) }
        val filedAs = if (icon != null) cat.label else "${cat.emoji} ${cat.label}"
        val text = if (e.isIncome) "From ${e.title} → $filedAs. Tap to change or add a note."
        else "${e.title} → $filedAs. Tap to change or add a note."

        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_rupee)
            .setLargeIcon(icon)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open)
            .addAction(noteAction)
            .addAction(R.drawable.ic_check, "Save as ${cat.label}", action(NotificationActionReceiver.ACTION_CONFIRM, 2))
            .addAction(R.drawable.ic_close, if (e.isIncome) "Not income" else "Not a spend", action(NotificationActionReceiver.ACTION_IGNORE, 3))
            .build()

        try {
            NotificationManagerCompat.from(context).notify(id, n)
        } catch (_: SecurityException) { }
    }

    fun cancel(context: Context, id: Long) = NotificationManagerCompat.from(context).cancel(id.toInt())
}
