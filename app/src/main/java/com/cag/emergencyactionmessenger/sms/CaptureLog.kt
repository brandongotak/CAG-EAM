package com.cag.emergencyactionmessenger.sms

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * A short on-phone log of what RCS & MMS capture saw, shown in Settings, so capture problems
 * can be diagnosed without a computer. Holds only the newest [MAX_LINES] lines, and never the
 * text of ordinary (non-EAM) messages.
 */
object CaptureLog {
    private const val PREFS = "capture_log"
    private const val KEY = "lines"
    private const val MAX_LINES = 20

    @Synchronized
    fun add(context: Context, line: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val time = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(Date())
        val lines = (listOf("$time  $line") + read(context)).take(MAX_LINES)
        prefs.edit().putString(KEY, lines.joinToString("\n")).apply()
    }

    fun read(context: Context): List<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            ?.split("\n")?.filter { it.isNotBlank() }.orEmpty()

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply()
    }
}
