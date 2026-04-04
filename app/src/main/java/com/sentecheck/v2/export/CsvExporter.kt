package com.sentecheck.v2.export

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.FileProvider
import com.sentecheck.v2.BuildConfig
import com.sentecheck.v2.data.db.AppDatabase
import com.sentecheck.v2.ui.common.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileWriter

private const val TAG = "CsvExporter"

object CsvExporter {

    /**
     * Writes all transactions to a CSV in app-private external storage and
     * returns a share Intent. Returns null if export fails.
     */
    suspend fun exportAndGetShareIntent(
        context: Context,
        database: AppDatabase
    ): Intent? = withContext(Dispatchers.IO) {
        try {
            val exportDir = File(context.getExternalFilesDir("exports"), "")
            exportDir.mkdirs()
            val file = File(exportDir, "sentecheck_export.csv")

            FileWriter(file).use { writer ->
                // Header
                writer.appendLine(
                    "id,date,type,amount,merchant,person,sim_slot," +
                    "is_internal_transfer,month_key,note"
                )

                // Fetch all non-deleted transactions ordered by timestamp
                val transactions = database.transactionDao().getAllForExport()
                val merchantDao  = database.merchantDao()
                val personDao    = database.personDao()

                transactions.forEach { txn ->
                    val merchantName = txn.merchantId?.let { merchantDao.getById(it)?.displayName } ?: ""
                    val personName   = txn.personId?.let { personDao.getById(it)?.name } ?: ""
                    val dateLabel    = Formatters.formatDate(txn.timestamp)

                    writer.appendLine(
                        listOf(
                            txn.id,
                            dateLabel.escapeCsv(),
                            txn.type,
                            txn.amount,
                            merchantName.escapeCsv(),
                            personName.escapeCsv(),
                            txn.simSlot,
                            txn.isInternalTransfer,
                            txn.monthKey,
                            (txn.note ?: "").escapeCsv()
                        ).joinToString(",")
                    )
                }
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "CSV export failed", e)
            null
        }
    }

    private fun String.escapeCsv(): String {
        return if (contains(',') || contains('"') || contains('\n')) {
            "\"${replace("\"", "\"\"")}\""
        } else this
    }
}
