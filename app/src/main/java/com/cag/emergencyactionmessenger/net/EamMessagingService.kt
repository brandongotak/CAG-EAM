package com.cag.emergencyactionmessenger.net

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.cag.emergencyactionmessenger.MainActivity
import com.cag.emergencyactionmessenger.util.CrashLogger
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.runBlocking

/** Receives EAM pushes from the CAG-EAM server and stores them in the inbox. */
class EamMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        runBlocking {
            runCatching { NetChannel.updatePushToken(applicationContext, token) }
                .onFailure { Log.w(TAG, "push token update failed", it) }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        if (message.data["type"] != "eam") return
        // FCM keeps the process alive only while this method runs, so finish the work here.
        val incoming = try {
            runBlocking { NetChannel.handlePush(applicationContext, message.data) }
        } catch (e: Exception) {
            CrashLogger.write(applicationContext, Thread.currentThread(), e)
            emptyList()
        }
        incoming.forEach { notifyIncoming(applicationContext, it) }
    }

    companion object {
        private const val TAG = "EamMessagingService"
        private const val CHANNEL_ID = "eam_incoming"

        fun notifyIncoming(context: Context, eam: NetChannel.Incoming) {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) return

            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Incoming EAMs", NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = "Emergency Action Messages received over the internet channel" }
            )

            val open = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val title = if (eam.eamNumber != null) "EAM #${eam.eamNumber} from ${eam.senderName}"
                        else "EAM from ${eam.senderName}"
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setContentTitle(title)
                .setContentText(if (eam.groupName.isNotBlank()) "Group: ${eam.groupName}" else "Tap to open the inbox")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setAutoCancel(true)
                .setContentIntent(open)
                .build()
            NotificationManagerCompat.from(context)
                .notify((System.nanoTime() and 0x7fffffff).toInt(), notification)
        }
    }
}
