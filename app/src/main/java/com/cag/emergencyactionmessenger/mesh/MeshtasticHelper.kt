package com.cag.emergencyactionmessenger.mesh

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.Parcel
import android.util.Log
import com.cag.emergencyactionmessenger.util.CrashLogger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.meshtastic.core.model.DataPacket

object MeshtasticHelper {
    private const val TAG = "MeshtasticHelper"
    private const val MESHTASTIC_PACKAGE = "com.geeksville.mesh"
    private const val MESH_SERVICE_ACTION = "com.geeksville.mesh.Service"
    private const val MESH_SERVICE_CLASS  = "org.meshtastic.core.service.MeshService"

    // Transaction codes — 1-based position in IMeshService.aidl declaration order
    private const val TXN_SUBSCRIBE_RECEIVER = IBinder.FIRST_CALL_TRANSACTION + 0  // 1
    private const val TXN_GET_PACKET_ID      = IBinder.FIRST_CALL_TRANSACTION + 5  // 6
    private const val TXN_SEND               = IBinder.FIRST_CALL_TRANSACTION + 6  // 7
    private const val TXN_CONNECTION_STATE   = IBinder.FIRST_CALL_TRANSACTION + 34 // 35

    private var rawBinder: IBinder? = null
    private var actualDescriptor: String? = null
    private var bindingAttempted = false
    private var appContext: Context? = null

    var lastError: String? = null
        private set

    /** The radio connection string from Meshtastic ("CONNECTED", "DISCONNECTED", "DEVICE_SLEEP") */
    val radioState = MutableStateFlow("UNKNOWN")

    enum class MeshState { UNAVAILABLE, BINDING, CONNECTED }
    private val _state = MutableStateFlow(MeshState.UNAVAILABLE)
    val state: StateFlow<MeshState> = _state

    fun isMeshtasticInstalled(context: Context): Boolean = try {
        context.packageManager.getPackageInfo(MESHTASTIC_PACKAGE, 0); true
    } catch (_: PackageManager.NameNotFoundException) { false }

    fun bind(context: Context) {
        if (bindingAttempted) return
        if (!isMeshtasticInstalled(context)) { _state.value = MeshState.UNAVAILABLE; return }
        appContext = context.applicationContext
        bindingAttempted = true

        val explicit = Intent().apply { component = ComponentName(MESHTASTIC_PACKAGE, MESH_SERVICE_CLASS) }
        val bound = try { context.bindService(explicit, serviceConnection, Context.BIND_AUTO_CREATE) }
                    catch (_: Exception) { false }
        if (bound) { _state.value = MeshState.BINDING; return }

        val implicit = Intent(MESH_SERVICE_ACTION).apply { setPackage(MESHTASTIC_PACKAGE) }
        val bound2 = try { context.bindService(implicit, serviceConnection, Context.BIND_AUTO_CREATE) }
                     catch (_: Exception) { false }
        _state.value = if (bound2) MeshState.BINDING else MeshState.UNAVAILABLE
        if (!bound2) bindingAttempted = false
    }

    fun rebind(context: Context) { unbind(context); bind(context) }

    fun unbind(context: Context) {
        if (bindingAttempted) try { context.unbindService(serviceConnection) } catch (_: Exception) {}
        rawBinder = null; actualDescriptor = null; bindingAttempted = false
        appContext = null; radioState.value = "UNKNOWN"
        _state.value = MeshState.UNAVAILABLE
    }

    // Real-world tested single-packet ceiling for Meshtastic text messages — measured lower
    // than the nominal ~237-byte LoRa MTU once protobuf/header overhead is accounted for.
    private const val MAX_MESH_BYTES = 200

    /** Truncates to at most [maxBytes], backing off so the cut never lands mid UTF-8 character. */
    private fun truncateUtf8(bytes: ByteArray, maxBytes: Int): ByteArray {
        if (bytes.size <= maxBytes) return bytes
        var end = maxBytes
        while (end > 0 && (bytes[end].toInt() and 0xC0) == 0x80) end--
        return bytes.copyOf(end)
    }

    fun send(body: String, channelIndex: Int = 0): Boolean {
        val binder = rawBinder ?: run { lastError = "Not connected"; return false }
        val descriptor = actualDescriptor ?: run { lastError = "No descriptor"; return false }

        // Truncate to fit LoRa MTU — oversized messages are silently dropped by Meshtastic
        val bodyBytes = body.toByteArray(Charsets.UTF_8)
        val payload = if (bodyBytes.size > MAX_MESH_BYTES) {
            val truncated = truncateUtf8(bodyBytes, MAX_MESH_BYTES)
            lastError = "EAM truncated: ${bodyBytes.size}b → ${truncated.size}b for LoRa MTU"
            Log.w(TAG, "EAM truncated from ${bodyBytes.size} to ${truncated.size} bytes")
            String(truncated, Charsets.UTF_8)
        } else body

        // Get a server-assigned packet ID before sending — required for proper queueing
        val packetId = fetchPacketId(binder, descriptor)
        Log.d(TAG, "send() packetId=$packetId ch=$channelIndex bytes=${payload.toByteArray().size}")

        val packet = DataPacket(
            to       = DataPacket.ID_BROADCAST,
            from     = DataPacket.ID_LOCAL,
            bytes    = payload.toByteArray(Charsets.UTF_8),
            dataType = DataPacket.TYPE_TEXT_MESSAGE,
            channel  = channelIndex,
            id       = packetId
        )

        val data  = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(descriptor)
            data.writeInt(1)
            packet.writeToParcel(data, 0)
            binder.transact(TXN_SEND, data, reply, 0)
            val exOk = try { reply.readException(); true } catch (_: Exception) { false }
            val replyFlag = if (exOk) reply.readInt() else -1
            val assignedId = if (exOk && replyFlag != 0) {
                runCatching { DataPacket.CREATOR.createFromParcel(reply).id }
                    .onFailure { Log.w(TAG, "reply parse failed (format mismatch, message still sent)", it) }
                    .getOrDefault(-1)
            } else -2
            lastError = null
            Log.d(TAG, "send() OK exOk=$exOk replyFlag=$replyFlag assignedId=$assignedId")
            true
        } catch (e: Exception) {
            lastError = "${e.javaClass.simpleName}: ${e.message}"
            Log.e(TAG, "send() failed descriptor=$descriptor txn=$TXN_SEND", e)
            appContext?.let { CrashLogger.write(it, Thread.currentThread(), e) }
            false
        } finally { data.recycle(); reply.recycle() }
    }

    private fun fetchPacketId(binder: IBinder, descriptor: String): Int {
        val data  = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(descriptor)
            binder.transact(TXN_GET_PACKET_ID, data, reply, 0)
            try { reply.readException() } catch (_: Exception) {}
            reply.readInt()
        } catch (e: Exception) {
            Log.w(TAG, "getPacketId() failed", e)
            0
        } finally { data.recycle(); reply.recycle() }
    }

    /** Polls Meshtastic's connectionState() — call after onServiceConnected to check radio status. */
    private fun refreshRadioState(binder: IBinder, descriptor: String) {
        val data  = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(descriptor)
            binder.transact(TXN_CONNECTION_STATE, data, reply, 0)
            try {
                reply.readException()
                radioState.value = reply.readString() ?: "UNKNOWN"
            } catch (_: Exception) {
                radioState.value = "UNKNOWN"
            }
            Log.d(TAG, "Radio state: ${radioState.value}")
        } catch (e: Exception) {
            Log.w(TAG, "connectionState() failed", e)
            appContext?.let { CrashLogger.write(it, Thread.currentThread(), e) }
        } finally { data.recycle(); reply.recycle() }
    }

    /**
     * Register our manifest-declared BroadcastReceiver with Meshtastic.
     * Required per the AIDL docs: "only required for manifest declared receivers."
     */
    private fun subscribeReceiver(context: Context, binder: IBinder, descriptor: String) {
        val data  = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(descriptor)
            data.writeString(context.packageName)
            data.writeString("${context.packageName}.mesh.MeshtasticReceiver")
            binder.transact(TXN_SUBSCRIBE_RECEIVER, data, reply, 0)
            reply.readException()
            Log.d(TAG, "subscribeReceiver() OK")
        } catch (e: Exception) {
            Log.w(TAG, "subscribeReceiver() failed", e)
            appContext?.let { CrashLogger.write(it, Thread.currentThread(), e) }
        } finally { data.recycle(); reply.recycle() }
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            rawBinder = binder
            actualDescriptor = try { binder.interfaceDescriptor }
                               catch (e: Exception) { Log.w(TAG, "getDescriptor failed", e); null }
            Log.d(TAG, "Meshtastic bound. descriptor=$actualDescriptor")

            val ctx = appContext ?: return
            val desc = actualDescriptor ?: return
            subscribeReceiver(ctx, binder, desc)
            refreshRadioState(binder, desc)

            _state.value = MeshState.CONNECTED
        }
        override fun onServiceDisconnected(name: ComponentName) {
            rawBinder = null; actualDescriptor = null
            radioState.value = "UNKNOWN"
            _state.value = MeshState.BINDING
        }
    }
}
