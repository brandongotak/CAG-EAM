package com.cag.emergencyactionmessenger.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.cag.emergencyactionmessenger.data.AppDatabase
import com.cag.emergencyactionmessenger.data.Repository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class IncomingSmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isEmpty()) return
        val sender = messages.first().originatingAddress ?: return
        val body = messages.joinToString(separator = "") { it.messageBody ?: "" }
        if (!body.trimStart().startsWith("CAG-EAM", ignoreCase = true)) return

        Log.i("CAG-EAM", "Inbound EAM-like SMS from $sender")
        CoroutineScope(Dispatchers.IO).launch {
            Repository(AppDatabase.get(context).dao()).recordIncomingIfEam(sender, body)
        }
    }
}
