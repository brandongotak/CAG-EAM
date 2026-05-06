package com.cag.emergencyactionmessenger.mesh

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.cag.emergencyactionmessenger.data.AppDatabase
import com.cag.emergencyactionmessenger.data.Repository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.meshtastic.core.model.DataPacket

class MeshtasticReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Extra key from MeshtasticIntent.EXTRA_PAYLOAD
        @Suppress("DEPRECATION")
        val packet = intent.getParcelableExtra<DataPacket>("com.geeksville.mesh.Payload") ?: return
        val body = packet.text ?: return  // only handle TEXT_MESSAGE_APP
        val sender = packet.from ?: "mesh"

        CoroutineScope(Dispatchers.IO).launch {
            Repository(AppDatabase.get(context).dao()).recordIncomingIfEam(sender, body)
        }
    }
}
