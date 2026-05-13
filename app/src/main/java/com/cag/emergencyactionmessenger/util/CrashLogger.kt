package com.cag.emergencyactionmessenger.util

import android.content.Context
import android.os.Build
import com.cag.emergencyactionmessenger.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CrashLogger {
    private const val MAX_LOGS = 15
    private const val DIR_NAME = "crash_logs"
    private val DATE_FMT = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US)

    fun init(context: Context) {
        val appCtx = context.applicationContext
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { write(appCtx, thread, throwable) }
            prev?.uncaughtException(thread, throwable)
        }
    }

    fun write(context: Context, thread: Thread, throwable: Throwable) {
        val dir = logDir(context)
        val stamp = DATE_FMT.format(Date())
        val sw = StringWriter(); throwable.printStackTrace(PrintWriter(sw))
        File(dir, "crash_$stamp.txt").writeText(buildString {
            appendLine("CAG-EAM Crash Report")
            appendLine("=".repeat(60))
            appendLine("Time:     $stamp")
            appendLine("Version:  ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Android:  ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Device:   ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Thread:   ${thread.name}")
            appendLine()
            appendLine("Stack Trace:")
            appendLine(sw.toString())
        })
        // Trim to MAX_LOGS most recent
        dir.listFiles()
            ?.sortedByDescending { it.lastModified() }
            ?.drop(MAX_LOGS)
            ?.forEach { it.delete() }
    }

    fun getLogs(context: Context): List<File> =
        logDir(context).listFiles()
            ?.filter { it.name.startsWith("crash_") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()

    fun clearLogs(context: Context) =
        logDir(context).listFiles()?.forEach { it.delete() }

    /** Write a non-fatal diagnostic entry — shows up in crash_logs/ just like a crash. */
    fun info(context: Context, tag: String, message: String) =
        write(context, Thread.currentThread(), RuntimeException("[$tag] $message"))

    private fun logDir(context: Context): File {
        // Prefer external app-specific storage so logs are reachable from a file manager
        // (/sdcard/Android/data/<pkg>/files/crash_logs/) even without opening the app.
        // Falls back to internal filesDir if external storage is unavailable.
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        return File(base, DIR_NAME).also { it.mkdirs() }
    }
}
