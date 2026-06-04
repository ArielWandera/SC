package com.sentecheck.v2.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.sentecheck.v2.MainActivity
import com.sentecheck.v2.R
import com.sentecheck.v2.ui.common.Formatters

object DigestNotifier {

    private const val CHANNEL_DIGEST = "digest"
    private const val ID_LOAN_BASE   = 9000  // loan notifications start here (ID = 9000 + loanId)
    private const val ID_SPENDING    = 8000

    fun createEngagementChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_DIGEST,
                "Reminders & alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Loan due dates and spending alerts" }
        )
    }

    fun notifyLoanDue(context: Context, loanId: Long, label: String, daysUntilDue: Int, outstanding: Long) {
        val title = when (daysUntilDue) {
            0    -> "Loan due today"
            1    -> "Loan due tomorrow"
            else -> "Loan due in $daysUntilDue days"
        }
        val body = "$label — ${Formatters.formatAmount(outstanding)} outstanding"
        post(context, (ID_LOAN_BASE + loanId).toInt(), title, body)
    }

    fun notifySpendingAlert(context: Context, pct: Int, spent: Long, limit: Long) {
        post(
            context, ID_SPENDING,
            title = "Spending alert — $pct% of limit",
            body  = "${Formatters.formatAmount(spent)} spent · limit ${Formatters.formatAmount(limit)}"
        )
    }

    private fun post(context: Context, id: Int, title: String, body: String) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pi = PendingIntent.getActivity(
            context, id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_DIGEST)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS not granted — silently skip
        }
    }
}
