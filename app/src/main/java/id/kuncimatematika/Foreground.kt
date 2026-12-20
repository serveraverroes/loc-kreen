package id.kuncimatematika

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process

/**
 * Membaca paket aplikasi yang sedang tampil di layar depan lewat UsageStats.
 *
 * Dipakai hanya saat mode darurat untuk memastikan Menu Home/Recents dari dialer tidak
 * membuka aplikasi lain. Butuh izin "Akses data penggunaan" yang diberikan pengguna.
 */
object Foreground {

    /** Paket dialer, telepon, dan layar panggilan dari berbagai merek. */
    private val CALL_PACKAGES = setOf(
        "com.android.dialer",
        "com.google.android.dialer",
        "com.android.contacts",
        "com.miui.dialer",
        "com.samsung.android.dialer",
        "com.coloros.contacts",
        "com.oplus.contacts",
        "com.vivo.contacts",
        "com.huawei.contacts",
        "com.hihonor.contacts",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.incallui",
        "com.miui.incallui",
        "com.android.emergency"
    )

    fun hasUsageAccess(context: Context): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java) ?: return false
        return runCatching {
            ops.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            ) == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(false)
    }

    /** Paket paling depan, atau null bila izin belum diberikan / peristiwa tidak terbaca. */
    fun packageName(context: Context): String? {
        if (!hasUsageAccess(context)) return null
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return null
        val end = System.currentTimeMillis()
        val start = end - 10 * 60 * 1000L

        val events = usm.queryEvents(start, end) ?: return null
        val event = UsageEvents.Event()
        var bestTime = 0L
        var best: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            // ACTIVITY_RESUMED dan MOVE_TO_FOREGROUND sama-sama bernilai 1.
            if (event.eventType == 1) {
                val pkg = event.packageName
                if (!pkg.isNullOrEmpty() && event.timeStamp >= bestTime) {
                    bestTime = event.timeStamp
                    best = pkg
                }
            }
        }
        if (best != null) return best

        // Cadangan bila log peristiwa kosong: pakai aplikasi dengan pemakaian terakhir.
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end) ?: return null
        return stats.maxByOrNull { it.lastTimeUsed }?.packageName
    }

    /** Layar dialer, panggilan, atau dialog sistem yang sah selama mode darurat. */
    fun isCallUi(pkg: String): Boolean = pkg in CALL_PACKAGES || pkg == "android"

    fun allowedDuringEmergency(context: Context, pkg: String): Boolean =
        pkg == context.packageName || isCallUi(pkg)
}
