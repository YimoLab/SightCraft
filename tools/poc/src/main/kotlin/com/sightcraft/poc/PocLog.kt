package com.sightcraft.poc

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** PoC 事件日志：落盘到应用私有目录 `files/poc_heartbeat.log`，灭屏 / 重连 adb 后仍可读取（PoC-4）。 */
object PocLog {
    private const val TAG = "SightCraftPoc"
    private const val FILE_NAME = "poc_heartbeat.log"
    private val format = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)

    fun logFile(context: Context): File = File(context.filesDir, FILE_NAME)

    @Synchronized
    fun append(context: Context, line: String) {
        Log.i(TAG, line)
        runCatching {
            logFile(context).appendText("${format.format(Date())} $line\n")
        }.onFailure { Log.w(TAG, "write poc log failed", it) }
    }

    fun read(context: Context): String =
        runCatching { logFile(context).takeIf { it.exists() }?.readText().orEmpty() }.getOrDefault("")

    fun clear(context: Context) {
        runCatching { logFile(context).delete() }
    }
}
