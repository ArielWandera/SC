package com.sentecheck.v2.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.sentecheck.v2.MainActivity
import com.sentecheck.v2.R
import com.sentecheck.v2.data.parser.ParsedTransaction
import com.sentecheck.v2.ui.common.Formatters

object TransactionNotifier {

    private const val CHANNEL_TRANSACTIONS = "transactions"
    private const val CHANNEL_ALERTS       = "alerts"
    private const val GROUP_KEY            = "com.sentecheck.v2.TRANSACTIONS"
    private const val SUMMARY_ID           = 0

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)

        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_TRANSACTIONS,
                "New transactions",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shown when a new MoMo transaction is detected"
            }
        )

        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ALERTS,
                "Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Security and permission alerts"
            }
        )
    }

    fun notifyTransaction(context: Context, parsed: ParsedTransaction, notificationId: Int) {
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context, notificationId, tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val direction = if (parsed.amount > 0 &&
            parsed.type.name in listOf("RECEIVED", "LOAN_RECEIVED")) "from" else "to"
        val counterparty = parsed.merchantRaw ?: parsed.personName ?: parsed.type.name
        val amountLabel = Formatters.formatAmount(parsed.amount)

        val notification = NotificationCompat.Builder(context, CHANNEL_TRANSACTIONS)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("UGX $amountLabel recorded")
            .setContentText("$direction $counterparty")
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setGroup(GROUP_KEY)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            updateSummary(context)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS not granted — silently skip
        }
    }

    private fun updateSummary(context: Context) {
        val summary = NotificationCompat.Builder(context, CHANNEL_TRANSACTIONS)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("SenteCheck")
            .setContentText("New transactions recorded")
            .setGroup(GROUP_KEY)
            .setGroupSummary(true)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(SUMMARY_ID, summary)
        } catch (_: SecurityException) { }
    }
}
