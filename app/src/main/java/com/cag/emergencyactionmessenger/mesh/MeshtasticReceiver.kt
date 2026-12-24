package com.cag.emergencyactionmessenger.mesh

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.cag.emergencyactionmessenger.data.AppDatabase
import com.cag.emergencyactionmessenger.data.ReceiveChannel
import com.cag.emergencyactionmessenger.data.Repository
import com.cag.emergencyactionmessenger.util.CrashLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.meshtastic.core.model.DataPacket

class MeshtasticReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // subscribeReceiver() registers us in Meshtastic's clientPackages map, which causes
        // explicitBroadcast() to target our class for EVERY broadcast type (NODE_CHANGE,
        // NODEINFO_APP, etc.), bypassing our intent-filter. Drop anything that isn't the
        // specific text-message action we care about.
        if (intent.action != "com.geeksville.mesh.RECEIVED.TEXT_MESSAGE_APP") return

        @Suppress("DEPRECATION")
        val packet = try {
            intent.getParcelableExtra<DataPacket>("com.geeksville.mesh.Payload")
        } catch (e: Exception) {
            CrashLogger.write(context, Thread.currentThread(), e)
            Log.e("MeshtasticReceiver", "DataPacket deserialization failed", e)
            return
        } ?: return

        val rawBody = packet.text ?: return  // only handle TEXT_MESSAGE_APP
        val body = if (EamCompactCodec.isCompact(rawBody)) EamCompactCodec.decode(rawBody) else rawBody
        val sender = packet.from ?: "mesh"

        CoroutineScope(Dispatchers.IO).launch {
            Repository(AppDatabase.get(context).dao())
                .recordIncomingIfEam(sender, body, channel = ReceiveChannel.MESH)
        }
    }
}
