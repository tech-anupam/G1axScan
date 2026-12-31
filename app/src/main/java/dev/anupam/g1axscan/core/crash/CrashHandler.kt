package dev.anupam.g1axscan.core.crash

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

object CrashHandler {
    private const val FILE_NAME = "last_crash.txt"
    private const val PREFS_NAME = "g1axscan_crash_guard"
    private const val KEY_LAST_TS = "last_crash_ts"

    fun install(context: Context) {
        val appContext = context.applicationContext
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val now = System.currentTimeMillis()
            val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val prev = prefs.getLong(KEY_LAST_TS, 0L)
            val report = formatReport(thread.name, throwable)
            runCatching {
                File(appContext.filesDir, FILE_NAME).writeText(report, Charsets.UTF_8)
            }
            if (now - prev > 3000L) {
                prefs.edit().putLong(KEY_LAST_TS, now).apply()
                runCatching {
                    val intent = Intent(appContext, CrashActivity::class.java).apply {
                        putExtra(CrashActivity.EXTRA_REPORT, report)
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TASK or
                                Intent.FLAG_ACTIVITY_NO_ANIMATION
                        )
                    }
                    appContext.startActivity(intent)
                }
                Process.killProcess(Process.myPid())
                exitProcess(10)
            } else {
                defaultHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    fun readLastCrash(context: Context): String? {
        val file = File(context.filesDir, FILE_NAME)
        return if (file.exists()) runCatching { file.readText(Charsets.UTF_8) }.getOrNull() else null
    }

    fun clearLastCrash(context: Context) {
        runCatching { File(context.filesDir, FILE_NAME).delete() }
    }

    private fun formatReport(threadName: String, throwable: Throwable): String {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH).format(Date())
        return buildString {
            appendLine("G1axScan Crash Report")
            appendLine("Time: $time")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Thread: $threadName")
            appendLine("Error: ${throwable.javaClass.simpleName}: ${throwable.message.orEmpty()}")
            appendLine()
            append(sw.toString().take(8000))
        }
    }
}
