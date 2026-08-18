package com.rinplayer.app.util

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * 轻量诊断日志：把关键事件与异常写入内部文件，供真机调试定位。
 * 与 logcat 不同，它可在应用内直接查看/导出，无需 adb。
 */
object DiagLog {

    private const val MAX_FILE_BYTES = 1 shl 20 // 1MB
    private const val KEEP_FILES = 3

    @Volatile
    private var dir: File? = null

    private val io = Executors.newSingleThreadExecutor { r ->
        Thread(r, "diag-log").apply { isDaemon = true }
    }

    fun init(context: Context) {
        if (dir != null) return
        val d = File(context.filesDir, "diag_logs")
        if (!d.exists()) d.mkdirs()
        dir = d
    }

    fun d(tag: String, message: String) = write(tag, "D", message)

    fun w(tag: String, message: String) = write(tag, "W", message)

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        val sw = StringWriter()
        if (throwable != null) {
            throwable.printStackTrace(PrintWriter(sw))
        }
        write(tag, "E", "$message\n$sw")
    }

    private fun write(tag: String, level: String, message: String) {
        val d = dir ?: return
        val ts = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
        val line = "$ts [$level] [$tag] $message\n"
        io.execute {
            try {
                val file = File(d, "diag.log")
                val existed = file.exists()
                file.appendText(line)
                if (file.length() > MAX_FILE_BYTES) {
                    rotate()
                }
                if (!existed) {
                    // 记录启动
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun rotate() {
        val d = dir ?: return
        // diag.log -> diag.1.log -> diag.2.log
        val files = (2 downTo 1).map { File(d, "diag.$it.log") }
        files.forEach { it.delete() }
        File(d, "diag.1.log").let { target ->
            val src = File(d, "diag.log")
            if (src.exists()) src.copyTo(target, overwrite = true)
        }
        File(d, "diag.log").delete()
    }

    /** 返回按时间倒序的全部日志文本。 */
    fun readAll(context: Context): String {
        val d = dir ?: return "(diag not initialized)"
        val sb = StringBuilder()
        // 主文件 + 轮转文件
        val parts = listOf(File(d, "diag.2.log"), File(d, "diag.1.log"), File(d, "diag.log"))
        parts.forEach { f ->
            if (f.exists()) {
                runCatching { sb.append(f.readText()) }
            }
        }
        return sb.toString().ifBlank { "(no diag logs yet)" }
    }

    /** 崩溃日志文本。 */
    fun readCrashes(context: Context): String {
        val crashDir = File(context.filesDir, "crash_logs")
        val files = crashDir.listFiles()?.sortedByDescending { it.lastModified() } ?: return "(no crashes)"
        return files.take(5).joinToString("\n\n===== FILE =====\n\n") { runCatching { it.readText() }.getOrDefault("") }
    }

    /** 导出日志到用户选择的 URI。 */
    fun export(context: Context, dest: android.net.Uri, content: String): Boolean {
        return runCatching {
            context.contentResolver.openOutputStream(dest)?.use { out ->
                out.write(content.toByteArray())
            } ?: return false
            true
        }.getOrDefault(false)
    }
}

/** 崩溃处理器：记录到 crash_logs。 */
object CrashLogExporter {
    fun init(context: Context) {
        val dir = File(context.filesDir, "crash_logs")
        if (!dir.exists()) dir.mkdirs()
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val file = File(dir, "crash_$ts.txt")
                file.writeText(
                    "Time: $ts\nThread: ${thread.name}\n" +
                        "Exception: ${throwable}\n$sw"
                )
            } catch (_: Exception) {
            }
            prev?.uncaughtException(thread, throwable)
        }
    }
}