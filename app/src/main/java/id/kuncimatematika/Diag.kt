package id.kuncimatematika

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Log diagnostik di HP pengguna: peristiwa layar soal (dibuka, tertutup jendela lain, ditutup)
 * dan crash. Ditampilkan di layar pengaturan dengan tombol "Salin log", supaya masalah di
 * MIUI/HyperOS bisa dilacak tanpa komputer. Tidak berisi data pribadi.
 */
object Diag {
    private const val MAX_LINES = 300
    private val fmt = SimpleDateFormat("dd/MM HH:mm:ss", Locale.US)

    private fun file(context: Context) = File(context.applicationContext.filesDir, "diag.log")

    @Synchronized
    fun log(context: Context, msg: String) {
        runCatching {
            val f = file(context)
            val lines = if (f.exists()) f.readLines() else emptyList()
            val keep = (lines + "${fmt.format(Date())} $msg").takeLast(MAX_LINES)
            f.writeText(keep.joinToString("\n", postfix = "\n"))
        }
    }

    fun read(context: Context): String =
        runCatching { file(context).takeIf { it.exists() }?.readText() }.getOrNull().orEmpty()

    fun clear(context: Context) {
        runCatching { file(context).delete() }
    }

    /** Ringkasan perangkat untuk disalin bersama log. */
    fun header(): String =
        "loc kreen ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) | " +
            "${Build.MANUFACTURER} ${Build.MODEL} | Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) | " +
            "ROM ${Build.DISPLAY}"

    /** Catat crash ke log sebelum proses mati, lalu teruskan ke penangan bawaan Android. */
    fun installCrashHandler(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            val sw = StringWriter()
            e.printStackTrace(PrintWriter(sw))
            log(app, "CRASH di ${thread.name}: ${sw.toString().take(2500)}")
            previous?.uncaughtException(thread, e)
        }
    }
}
