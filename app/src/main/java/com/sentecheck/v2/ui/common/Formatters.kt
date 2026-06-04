package com.sentecheck.v2.ui.common

import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.absoluteValue

object Formatters {

    private val EAT = ZoneId.of("Africa/Kampala")
    private val timeFormatter   = DateTimeFormatter.ofPattern("h:mm a")
    private val dayTimeFormatter = DateTimeFormatter.ofPattern("EEEE, h:mm a")
    private val shortDateFormatter = DateTimeFormatter.ofPattern("d MMM, h:mm a")
    private val fullDateFormatter  = DateTimeFormatter.ofPattern("d MMM yyyy")
    private val monthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")

    fun formatAmount(amount: Long): String =
        "UGX %,d".format(amount.absoluteValue)

    fun formatCompact(amount: Long): String {
        val abs = amount.absoluteValue
        return when {
            abs >= 1_000_000 -> "UGX ${"%.1f".format(abs / 1_000_000.0)}M"
            abs >= 1_000     -> "UGX ${"%.0f".format(abs / 1_000.0)}K"
            else             -> formatAmount(abs)
        }
    }

    fun formatDate(epochMs: Long): String {
        val now = Instant.now().atZone(EAT).toLocalDate()
        val txn = Instant.ofEpochMilli(epochMs).atZone(EAT)
        val txnDate = txn.toLocalDate()
        return when {
            txnDate == now                        -> "Today, ${txn.format(timeFormatter)}"
            txnDate == now.minusDays(1)           -> "Yesterday, ${txn.format(timeFormatter)}"
            txnDate.isAfter(now.minusDays(7))     -> txn.format(dayTimeFormatter)
            txn.year == now.year                  -> txn.format(shortDateFormatter)
            else                                  -> txn.format(fullDateFormatter)
        }
    }

    fun monthLabel(monthKey: String): String {
        val parts = monthKey.split("-")
        if (parts.size < 2) return monthKey
        val y = parts[0].toIntOrNull() ?: return monthKey
        val m = parts[1].toIntOrNull() ?: return monthKey
        return runCatching { YearMonth.of(y, m).format(monthYearFormatter) }.getOrDefault(monthKey)
    }

    fun currentMonthKey(): String {
        val now = Instant.now().atZone(EAT)
        return "${now.year}-${now.monthValue.toString().padStart(2, '0')}"
    }
}
