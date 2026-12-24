package com.cag.emergencyactionmessenger.sms

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.cag.emergencyactionmessenger.data.AppDatabase
import com.cag.emergencyactionmessenger.data.ReceiveChannel
import com.cag.emergencyactionmessenger.data.Repository
import com.cag.emergencyactionmessenger.util.ContactImporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Captures EAMs that arrive as RCS or MMS. Android delivers only plain SMS to other apps
 * (see [IncomingSmsReceiver]); RCS chats, such as texts from an iPhone, and MMS stay inside the
 * messaging app. They still post a notification, so this reads the text from it.
 *
 * Only notifications from known messaging apps are saved from, and only text containing a
 * CAG-EAM header is kept. The user turns this on in Android's notification access settings.
 * What it sees is written to [CaptureLog] for diagnosis on the phone.
 */
class EamNotificationListener : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onListenerConnected() {
        CaptureLog.add(this, "Capture connected")
        // Pick up EAMs whose notifications were posted while the listener was not running.
        runCatching { activeNotifications }.getOrNull()?.forEach { handle(it) }
    }

    override fun onListenerDisconnected() {
        CaptureLog.add(this, "Capture disconnected by Android")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = handle(sbn)

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun handle(sbn: StatusBarNotification) {
        val pkg = sbn.packageName
        if (pkg == packageName) return
        val notification = sbn.notification ?: return
        val texts = runCatching { allTexts(notification) }.getOrElse {
            CaptureLog.add(this, "$pkg: could not read notification (${it.javaClass.simpleName})")
            return
        }
        val mentionsEam = texts.any { it.contains(MARKER, ignoreCase = true) }

        if (pkg !in MESSAGING_APPS) {
            if (mentionsEam) CaptureLog.add(this, "Ignored EAM in $pkg: not a supported messaging app")
            return
        }
        if (!mentionsEam) return

        val found = runCatching { extractEams(notification) }.getOrElse {
            CaptureLog.add(this, "$pkg: could not read EAM (${it.javaClass.simpleName})")
            return
        }
        if (found.isEmpty()) {
            val preview = texts.first { it.contains(MARKER, ignoreCase = true) }.take(40).replace("\n", "⏎")
            CaptureLog.add(this, "$pkg: EAM text seen but not usable: \"$preview\"")
            return
        }
        scope.launch {
            val repo = Repository(AppDatabase.get(applicationContext).dao())
            found.forEach { eam ->
                // The messaging app may show only a number: try the phone's contacts for a name.
                val name = ContactImporter.lookupName(applicationContext, eam.senderName ?: eam.senderAddress)
                    ?: ContactImporter.lookupName(applicationContext, eam.senderAddress)
                    ?: eam.senderName
                val saved = repo.recordIncomingIfEam(
                    eam.senderAddress, eam.body, name, Repository.NOTIFICATION_DEDUP_WINDOW_MS, ReceiveChannel.RCS
                )
                val what = eam.body.lineSequence().first().trim()
                CaptureLog.add(
                    applicationContext,
                    if (saved) "Saved $what from ${eam.senderName ?: eam.senderAddress}"
                    else "$what already saved, skipped"
                )
                Log.i(TAG, "Notification EAM from $pkg saved=$saved")
            }
        }
    }

    private data class CapturedEam(val senderAddress: String, val senderName: String?, val body: String)

    private fun extractEams(notification: Notification): List<CapturedEam> {
        val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
        if (style != null) {
            val cutoff = System.currentTimeMillis() - Repository.NOTIFICATION_DEDUP_WINDOW_MS
            val userKey = style.user.key
            val fromStyle = style.messages.mapNotNull { message ->
                // No person means the message was written on this phone.
                val person = message.person ?: return@mapNotNull null
                if (userKey != null && person.key == userKey) return@mapNotNull null
                // Older messages could fall outside the duplicate check, so leave them alone.
                if (message.timestamp in 1 until cutoff) return@mapNotNull null
                val body = eamBody(message.text?.toString() ?: return@mapNotNull null) ?: return@mapNotNull null
                val name = person.name?.toString()
                val address = person.uri?.let(::addressFromUri) ?: name ?: "Unknown"
                CapturedEam(address, name, body)
            }
            if (fromStyle.isNotEmpty()) return fromStyle
        }
        // No usable MessagingStyle: the title is the sender, the text is the message.
        val extras = notification.extras ?: return emptyList()
        val text = listOfNotNull(
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT),
            extras.getCharSequence(Notification.EXTRA_TEXT)
        ).map { it.toString() }.firstNotNullOfOrNull(::eamBody) ?: return emptyList()
        val title = (extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
            ?: extras.getCharSequence(Notification.EXTRA_TITLE))?.toString()
        return listOf(CapturedEam(title ?: "Unknown", title, text))
    }

    /** Every piece of text in a notification, for spotting an EAM. */
    private fun allTexts(notification: Notification): List<String> {
        val out = mutableListOf<String>()
        NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
            ?.messages?.mapNotNullTo(out) { it.text?.toString() }
        notification.extras?.let { extras ->
            listOf(Notification.EXTRA_TEXT, Notification.EXTRA_BIG_TEXT, Notification.EXTRA_SUB_TEXT)
                .mapNotNullTo(out) { extras.getCharSequence(it)?.toString() }
            extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.mapTo(out) { it.toString() }
        }
        return out
    }

    /**
     * The EAM in [text], starting at its CAG-EAM header, or null. Anything before the header
     * must be invisible or punctuation (a zero-width or formatting character some apps add),
     * never words, so ordinary chat that merely mentions CAG-EAM is not saved.
     */
    private fun eamBody(text: String): String? {
        val start = text.indexOf(MARKER, ignoreCase = true)
        if (start < 0) return null
        if (text.substring(0, start).any { it.isLetterOrDigit() }) return null
        return text.substring(start)
    }

    /** `tel:+15551234567` → `+15551234567`; contact URIs and others give null. */
    private fun addressFromUri(uri: String): String? =
        uri.takeIf { it.startsWith("tel:", ignoreCase = true) }?.substring(4)?.takeIf { it.isNotBlank() }

    companion object {
        private const val TAG = "CAG-EAM"
        private const val MARKER = "CAG-EAM"

        /** Google Messages, Samsung Messages and the AOSP messaging apps. */
        val MESSAGING_APPS = setOf(
            "com.google.android.apps.messaging",
            "com.samsung.android.messaging",
            "com.android.messaging",
            "com.android.mms",
        )

        fun isEnabled(context: Context): Boolean =
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

        fun componentName(context: Context) = ComponentName(context, EamNotificationListener::class.java)
    }
}
