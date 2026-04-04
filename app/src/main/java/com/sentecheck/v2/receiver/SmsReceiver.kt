package com.sentecheck.v2.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.sentecheck.v2.BuildConfig
import com.sentecheck.v2.SenteCheckApp
import com.sentecheck.v2.data.repository.RawSms
import com.sentecheck.v2.notification.TransactionNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger

private const val TAG = "SmsReceiver"

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as SenteCheckApp
                val smsRepo = app.smsRepository
                val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)

                if (messages.isNullOrEmpty()) return@launch

                messages.forEach { smsMessage ->
                    val subscriptionId = intent.getIntExtra("subscription", -1)
                    val rawSms = RawSms(
                        id             = "${smsMessage.originatingAddress}_${smsMessage.timestampMillis}",
                        address        = smsMessage.originatingAddress ?: "",
                        body           = smsMessage.messageBody ?: return@forEach,
                        date           = smsMessage.timestampMillis,
                        subscriptionId = subscriptionId
                    )

                    val inserted = smsRepo.insertSingle(rawSms)
                    if (inserted) {
                        val parsed = com.sentecheck.v2.data.parser.SmsParser.parse(
                            body      = rawSms.body,
                            simSlot   = 0,
                            timestamp = rawSms.date
                        )
                        TransactionNotifier.notifyTransaction(
                            context        = context,
                            parsed         = parsed,
                            notificationId = notificationCounter.incrementAndGet()
                        )
                        if (BuildConfig.DEBUG) Log.d(TAG, "Inserted live SMS: ${rawSms.body.take(60)}")
                    }
                }
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.e(TAG, "SmsReceiver error", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val notificationCounter = AtomicInteger(1000)
    }
}
