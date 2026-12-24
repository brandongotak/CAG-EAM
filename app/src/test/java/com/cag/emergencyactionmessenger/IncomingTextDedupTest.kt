package com.cag.emergencyactionmessenger

import com.cag.emergencyactionmessenger.data.AppDao
import com.cag.emergencyactionmessenger.data.ContactEntity
import com.cag.emergencyactionmessenger.data.ReceiveChannel
import com.cag.emergencyactionmessenger.data.ReceivedMessageEntity
import com.cag.emergencyactionmessenger.data.Repository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

/** One EAM can reach the app by SMS and by a messaging-app notification: store it once. */
class IncomingTextDedupTest {
    private val stored = mutableListOf<ReceivedMessageEntity>()
    private val contacts = listOf(ContactEntity(id = 1, displayName = "Alpha", phoneNumber = "+1 (555) 123-4567"))

    private val repo = Repository(
        Proxy.newProxyInstance(AppDao::class.java.classLoader, arrayOf(AppDao::class.java)) { _, method, args ->
            when {
                method.name == "insertReceivedMessage" -> { stored += args!![0] as ReceivedMessageEntity; stored.size.toLong() }
                method.name == "receivedBodiesSince" -> stored.filter { it.timestampMillis >= args!![0] as Long }.map { it.body }
                method.name == "allContactsOnce" -> contacts
                Flow::class.java.isAssignableFrom(method.returnType) -> emptyFlow<Any>()
                else -> throw UnsupportedOperationException(method.name)
            }
        } as AppDao
    )

    private val eam = "CAG-EAM #7\nCallsign: ALPHA\n1. Location: 34.1, -84.2\n2. Group: 3\n"

    @Test
    fun smsThenNotificationCopyIsStoredOnce() = runBlocking {
        assertTrue(repo.recordIncomingIfEam("+15551234567", eam))
        // The notification copy lost the trailing newline and uses CRLF: still the same EAM.
        val copy = eam.trimEnd().replace("\n", "\r\n")
        assertFalse(repo.recordIncomingIfEam("Alpha", copy, "Alpha", Repository.NOTIFICATION_DEDUP_WINDOW_MS))
        assertEquals(1, stored.size)
        assertEquals("Alpha", stored[0].senderName)
    }

    @Test
    fun notificationSenderNameIsMatchedToContact() = runBlocking {
        assertTrue(repo.recordIncomingIfEam("alpha", eam, "alpha", Repository.NOTIFICATION_DEDUP_WINDOW_MS, ReceiveChannel.RCS))
        assertEquals(ReceiveChannel.RCS, stored.single().receiveChannel)
        assertEquals("Alpha", stored.single().senderName)
        assertEquals(7L, stored.single().eamNumber)
    }

    @Test
    fun differentEamsAndNonEamsAreHandledSeparately() = runBlocking {
        assertTrue(repo.recordIncomingIfEam("+15550000000", eam))
        assertTrue(repo.recordIncomingIfEam("+15550000000", eam.replace("#7", "#8")))
        assertFalse(repo.recordIncomingIfEam("+15550000000", "hello"))
        assertEquals(2, stored.size)
        assertEquals("+15550000000", stored[0].senderName)
        assertEquals(ReceiveChannel.SMS, stored[0].receiveChannel)
    }
}
