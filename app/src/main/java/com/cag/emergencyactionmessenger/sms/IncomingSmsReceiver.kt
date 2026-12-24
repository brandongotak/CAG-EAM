package com.cag.emergencyactionmessenger.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.cag.emergencyactionmessenger.data.AppDatabase
import com.cag.emergencyactionmessenger.data.Repository
import com.cag.emergencyactionmessenger.util.ContactImporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class IncomingSmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isEmpty()) {
            Log.w("CAG-EAM", "SMS_RECEIVED fired but no messages in intent")
            return
        }

        val sender = messages.first().originatingAddress ?: run {
            Log.w("CAG-EAM", "SMS_RECEIVED: could not read sender address")
            return
        }
        val body = messages.joinToString(separator = "") { it.messageBody ?: "" }

        Log.i("CAG-EAM", "SMS received from $sender — preview: ${body.take(40)}")

        if (!body.trimStart().startsWith("CAG-EAM", ignoreCase = true)) {
            Log.d("CAG-EAM", "Not a CAG-EAM message, ignoring")
            return
        }

        Log.i("CAG-EAM", "CAG-EAM message detected, saving to DB")
        CoroutineScope(Dispatchers.IO).launch {
            val phoneName = ContactImporter.lookupName(context, sender)
            val saved = Repository(AppDatabase.get(context).dao()).recordIncomingIfEam(sender, body, phoneName)
            Log.i("CAG-EAM", if (saved) "Saved incoming EAM from $sender" else "EAM from $sender already saved")
        }
    }
}
