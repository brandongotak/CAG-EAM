package com.cag.emergencyactionmessenger.net

import android.content.Context
import android.content.SharedPreferences
import com.cag.emergencyactionmessenger.BuildConfig
import com.cag.emergencyactionmessenger.data.AppDatabase
import com.cag.emergencyactionmessenger.data.Repository
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume

/**
 * Internet channel: app-to-app EAM delivery through the CAG-EAM server
 * (Cloudflare Worker) with FCM push. Works alongside SMS and Meshtastic.
 */
object NetChannel {

    data class NetGroup(val id: Long, val name: String)

    data class State(
        val deviceId: Long? = null,
        val deviceName: String = "",
        val groups: List<NetGroup> = emptyList(),
        val activeGroupId: Long? = null
    ) {
        val registered: Boolean get() = deviceId != null
        /** Group that "Send via Internet" posts to. */
        val activeGroup: NetGroup? get() = groups.firstOrNull { it.id == activeGroupId } ?: groups.firstOrNull()
    }

    data class SendResult(val recipients: Int, val pushSent: Int, val pushFailed: Int)

    data class Incoming(val senderName: String, val eamNumber: Long?, val groupName: String)

    class ApiException(val code: Int, message: String) : Exception(message)

    private const val PREFS = "cag_net"
    private const val KEY_DEVICE_ID = "device_id"
    private const val KEY_DEVICE_NAME = "device_name"
    private const val KEY_TOKEN = "token"
    private const val KEY_GROUPS = "groups"
    private const val KEY_ACTIVE_GROUP = "active_group"
    private const val KEY_PUSH_TOKEN = "push_token"
    private const val KEY_SEEN = "seen_ids"
    private const val MAX_SEEN = 200

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val syncMutex = Mutex()
    @Volatile private var loaded = false

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Loads saved registration into [state]. Safe to call repeatedly. */
    fun load(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            publish(context)
            loaded = true
        }
    }

    private fun publish(context: Context) {
        val p = prefs(context)
        val groups = runCatching {
            val arr = JSONArray(p.getString(KEY_GROUPS, "[]"))
            (0 until arr.length()).map { arr.getJSONObject(it).let { g -> NetGroup(g.getLong("id"), g.getString("name")) } }
        }.getOrDefault(emptyList())
        _state.value = State(
            deviceId = p.getLong(KEY_DEVICE_ID, -1).takeIf { it >= 0 },
            deviceName = p.getString(KEY_DEVICE_NAME, "") ?: "",
            groups = groups,
            activeGroupId = p.getLong(KEY_ACTIVE_GROUP, -1).takeIf { it >= 0 }
        )
    }

    private fun saveGroups(context: Context, groups: List<NetGroup>) {
        val arr = JSONArray()
        groups.forEach { arr.put(JSONObject().put("id", it.id).put("name", it.name)) }
        prefs(context).edit().putString(KEY_GROUPS, arr.toString()).apply()
    }

    private fun token(context: Context): String? = prefs(context).getString(KEY_TOKEN, null)

    private fun clearRegistration(context: Context) {
        prefs(context).edit().clear().apply()
        publish(context)
    }

    // ───────────────────────────── HTTP ─────────────────────────────

    private fun request(method: String, path: String, token: String?, body: JSONObject? = null): JSONObject {
        val conn = URL(BuildConfig.NET_BASE_URL + path).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.setRequestProperty("Accept", "application/json")
            if (token != null) conn.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            val json = runCatching { JSONObject(text) }.getOrDefault(JSONObject())
            if (code !in 200..299) throw ApiException(code, json.optString("error", "Server error $code"))
            return json
        } finally {
            conn.disconnect()
        }
    }

    /** Authenticated request. A 401 means this device was revoked, so local registration is dropped. */
    private fun authed(context: Context, method: String, path: String, body: JSONObject? = null): JSONObject {
        val t = token(context) ?: throw ApiException(401, "Not joined to an internet group.")
        try {
            return request(method, path, t, body)
        } catch (e: ApiException) {
            if (e.code == 401) clearRegistration(context)
            throw e
        }
    }

    private suspend fun fcmToken(): String? = withTimeoutOrNull(10_000) {
        suspendCancellableCoroutine { cont ->
            try {
                FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                    if (cont.isActive) cont.resume(if (task.isSuccessful) task.result else null)
                }
            } catch (e: Exception) {
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    // ───────────────────────── Membership ─────────────────────────

    /** Joins a group by invite code, registering this device first if needed. Returns the group name. */
    suspend fun join(context: Context, inviteCode: String, name: String): String = withContext(Dispatchers.IO) {
        load(context)
        val p = prefs(context)
        val groupJson: JSONObject
        if (token(context) == null) {
            val pushToken = fcmToken()
            val res = request(
                "POST", "/register", null,
                JSONObject().put("inviteCode", inviteCode).put("name", name)
                    .put("platform", "android").put("pushToken", pushToken ?: "")
            )
            p.edit()
                .putLong(KEY_DEVICE_ID, res.getLong("deviceId"))
                .putString(KEY_DEVICE_NAME, name)
                .putString(KEY_TOKEN, res.getString("token"))
                .putString(KEY_PUSH_TOKEN, pushToken)
                .apply()
            groupJson = res.getJSONObject("group")
        } else {
            groupJson = authed(context, "POST", "/groups/join", JSONObject().put("inviteCode", inviteCode))
                .getJSONObject("group")
        }
        val group = NetGroup(groupJson.getLong("groupId"), groupJson.getString("name"))
        publish(context)
        val groups = _state.value.groups.filter { it.id != group.id } + group
        saveGroups(context, groups)
        if (_state.value.activeGroupId == null) p.edit().putLong(KEY_ACTIVE_GROUP, group.id).apply()
        publish(context)
        runCatching { sync(context) }   // pull the group's recent EAMs
        group.name
    }

    suspend fun leave(context: Context, groupId: Long) = withContext(Dispatchers.IO) {
        load(context)
        authed(context, "DELETE", "/groups/$groupId/membership")
        saveGroups(context, _state.value.groups.filter { it.id != groupId })
        val p = prefs(context)
        if (p.getLong(KEY_ACTIVE_GROUP, -1) == groupId) p.edit().remove(KEY_ACTIVE_GROUP).apply()
        publish(context)
    }

    /** Fetches a joined group's invite code so it can be shared, e.g. as a QR code. */
    suspend fun inviteCode(context: Context, groupId: Long): String = withContext(Dispatchers.IO) {
        load(context)
        authed(context, "GET", "/groups/$groupId/invite").getString("inviteCode")
    }

    private const val QR_PREFIX = "CAGEAM-INVITE:"

    /** Text encoded in an invite QR code. The iOS app must use the same format. */
    fun inviteQrText(inviteCode: String): String = QR_PREFIX + inviteCode

    /** Extracts an invite code from scanned QR text; also accepts a bare code. Null if it is neither. */
    fun parseInviteQr(scanned: String): String? {
        val text = scanned.trim()
        val code = (if (text.startsWith(QR_PREFIX, ignoreCase = true)) text.substring(QR_PREFIX.length) else text)
            .trim().uppercase()
        return code.takeIf { it.length in 6..32 && it.all { c -> c.isLetterOrDigit() } }
    }

    fun setActiveGroup(context: Context, groupId: Long) {
        prefs(context).edit().putLong(KEY_ACTIVE_GROUP, groupId).apply()
        publish(context)
    }

    /** Called when FCM issues a new token, and on app start to repair a missed update. */
    suspend fun updatePushToken(context: Context, newToken: String? = null) = withContext(Dispatchers.IO) {
        load(context)
        if (token(context) == null) return@withContext
        val current = newToken ?: fcmToken() ?: return@withContext
        val p = prefs(context)
        if (current == p.getString(KEY_PUSH_TOKEN, null)) return@withContext
        authed(context, "PUT", "/device", JSONObject().put("pushToken", current))
        p.edit().putString(KEY_PUSH_TOKEN, current).apply()
    }

    // ───────────────────────────── Send ─────────────────────────────

    suspend fun send(context: Context, groupId: Long, body: String, eamNumber: Long): SendResult =
        withContext(Dispatchers.IO) {
            load(context)
            val res = authed(
                context, "POST", "/groups/$groupId/messages",
                JSONObject().put("body", body).put("eamNumber", eamNumber)
            )
            val push = res.optJSONObject("push") ?: JSONObject()
            SendResult(res.optInt("recipients"), push.optInt("sent"), push.optInt("failed"))
        }

    // ──────────────────────────── Receive ────────────────────────────

    private fun seenIds(p: SharedPreferences): List<Long> =
        (p.getString(KEY_SEEN, "") ?: "").split(',').mapNotNull { it.toLongOrNull() }

    private fun markSeen(p: SharedPreferences, id: Long) {
        val ids = (seenIds(p) + id).distinct().takeLast(MAX_SEEN)
        p.edit().putString(KEY_SEEN, ids.joinToString(",")).apply()
    }

    /**
     * Fetches EAMs this device has not stored yet from every joined group and saves them
     * to the inbox. Returns the newly stored messages.
     */
    suspend fun sync(context: Context): List<Incoming> = withContext(Dispatchers.IO) {
        load(context)
        if (token(context) == null) return@withContext emptyList()
        syncMutex.withLock {
            val p = prefs(context)
            val myId = _state.value.deviceId
            val repo = Repository(AppDatabase.get(context).dao())
            val stored = mutableListOf<Incoming>()
            for (group in _state.value.groups) {
                while (true) {
                    val since = p.getLong("last_id_${group.id}", 0)
                    val messages = authed(context, "GET", "/groups/${group.id}/messages?since=$since")
                        .getJSONArray("messages")
                    if (messages.length() == 0) break
                    var last = since
                    for (i in 0 until messages.length()) {
                        val m = messages.getJSONObject(i)
                        val id = m.getLong("messageId")
                        last = maxOf(last, id)
                        val senderId = m.getLong("senderId")
                        if (senderId == myId || id in seenIds(p)) continue
                        val senderName = m.optString("senderName", "Unknown")
                        val saved = repo.recordIncomingNet(
                            senderId, senderName, m.getString("body"), m.optLong("createdAt", System.currentTimeMillis())
                        )
                        if (saved) {
                            stored += Incoming(senderName, if (m.isNull("eamNumber")) null else m.getLong("eamNumber"), group.name)
                            runCatching {
                                authed(context, "POST", "/messages/$id/receipts", JSONObject().put("status", "delivered"))
                            }
                        }
                    }
                    p.edit().putLong("last_id_${group.id}", last).apply()
                    if (messages.length() < 100) break
                }
            }
            stored
        }
    }

    /**
     * Handles an FCM data push. Normally a sync picks the message up; if the server cannot
     * be reached, the copy carried inside the push itself is stored instead.
     */
    suspend fun handlePush(context: Context, data: Map<String, String>): List<Incoming> {
        load(context)
        try {
            return sync(context)
        } catch (e: Exception) {
            val body = data["body"] ?: return emptyList()
            val id = data["messageId"]?.toLongOrNull() ?: return emptyList()
            val senderId = data["senderId"]?.toLongOrNull() ?: return emptyList()
            return withContext(Dispatchers.IO) {
                syncMutex.withLock {
                    val p = prefs(context)
                    if (senderId == _state.value.deviceId || id in seenIds(p)) return@withLock emptyList()
                    val senderName = data["senderName"] ?: "Unknown"
                    val saved = Repository(AppDatabase.get(context).dao()).recordIncomingNet(
                        senderId, senderName, body, data["createdAt"]?.toLongOrNull() ?: System.currentTimeMillis()
                    )
                    markSeen(p, id)
                    if (!saved) return@withLock emptyList()
                    val groupName = _state.value.groups
                        .firstOrNull { it.id == data["groupId"]?.toLongOrNull() }?.name ?: ""
                    listOf(Incoming(senderName, data["eamNumber"]?.toLongOrNull(), groupName))
                }
            }
        }
    }
}
