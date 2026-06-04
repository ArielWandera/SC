package com.sentecheck.v2.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sentecheck.v2.SenteCheckApp
import com.sentecheck.v2.notification.DigestNotifier
import com.sentecheck.v2.ui.common.Formatters
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

class DigestWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val app   = applicationContext as SenteCheckApp
        val db    = app.database
        val prefs = app.securePrefs

        // ── Loan due alerts ──────────────────────────────────────────────────────
        val now       = System.currentTimeMillis()
        val threeDays = now + 3 * 24 * 60 * 60 * 1000L
        val dueLoans  = db.loanDao().getLoansDueBetween(now, threeDays)
        dueLoans.forEach { loan ->
            val daysUntilDue = ceil(
                (loan.dueDate!! - now).toDouble() / (24 * 60 * 60 * 1000)
            ).toInt().coerceAtLeast(0)
            val totalPaid    = db.loanDao().totalPaidForLoan(loan.id) ?: 0L
            val outstanding  = (loan.principal - totalPaid).coerceAtLeast(0L)
            if (outstanding > 0) {
                DigestNotifier.notifyLoanDue(
                    applicationContext, loan.id, loan.label, daysUntilDue, outstanding
                )
            }
        }

        // ── Monthly spending threshold alert ─────────────────────────────────────
        val limit = prefs.monthlySpendingLimit
        if (limit > 0) {
            val currentMonth = Formatters.currentMonthKey()
            if (prefs.lastSpendingAlertMonth != currentMonth) {
                val spent = db.transactionDao().sumOutForMonth(currentMonth) ?: 0L
                val pct   = (spent.toDouble() / limit * 100).toInt()
                if (pct >= 80) {
                    DigestNotifier.notifySpendingAlert(applicationContext, pct, spent, limit)
                    prefs.lastSpendingAlertMonth = currentMonth
                }
            }
        }

        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "digest_notifications"

        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<DigestWorker>(24, TimeUnit.HOURS, 1, TimeUnit.HOURS)
                    .build()
            )
        }
    }
}
