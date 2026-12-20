package id.kuncimatematika

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings

/**
 * Layanan latar depan yang menunggu layar mati. Saat layar mati, status dikunci dan
 * LockActivity dibuka, sehingga sudah siap begitu layar dinyalakan lagi.
 * ACTION_SCREEN_OFF hanya bisa didaftarkan secara dinamis, karena itu perlu layanan ini.
 */
class LockService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var watching = false
    private var lastRelaunchAt = 0L

    /**
     * Saat mode darurat aktif, awasi aplikasi di layar depan. Selama pengguna berada di
     * dialer atau layar panggilan, ia boleh menelepon. Begitu ia menekan Home/Recents dan
     * aplikasi lain (launcher) menjadi layar depan, layar soal langsung dibuka lagi,
     * sehingga panggilan darurat tidak bisa dipakai sebagai jalan pintas.
     */
    private val emergencyWatch = object : Runnable {
        override fun run() {
            val prefs = Prefs(this@LockService)
            if (!prefs.locked || prefs.emergencyUntil == 0L) {
                watching = false
                return
            }
            if (!Foreground.hasUsageAccess(this@LockService)) {
                Diag.log(this@LockService, "Mode darurat: izin Akses data penggunaan belum ada, pengawas berhenti")
                watching = false
                return
            }
            val now = System.currentTimeMillis()
            val expired = now >= prefs.emergencyUntil
            val fg = Foreground.packageName(this@LockService)
            if (fg == packageName) {
                if (expired) {
                    prefs.emergencyUntil = 0L
                    watching = false
                    return
                }
            } else if (fg != null) {
                val allowed = if (expired) Foreground.isCallUi(fg) else Foreground.allowedDuringEmergency(this@LockService, fg)
                if (!allowed && now - lastRelaunchAt > 800L) {
                    lastRelaunchAt = now
                    Diag.log(this@LockService, "Mode darurat: layar depan $fg, layar soal dibuka lagi")
                    LockActivity.launch(this@LockService, fromBackground = true)
                }
            }
            // Setelah jendela 2 menit habis, tetap awasi dialer sampai pengguna keluar,
            // tetapi berhenti setelah 10 menit agar tidak memeriksa selamanya.
            if (expired && now - prefs.emergencyUntil > 10 * 60 * 1000L) {
                watching = false
                return
            }
            handler.postDelayed(this, if (expired) 800L else 400L)
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != Intent.ACTION_SCREEN_OFF) return
            val prefs = Prefs(context)
            if (!prefs.enabled) return
            // Tanpa izin tampil di atas aplikasi lain, layar soal tidak bisa muncul:
            // jangan kunci (agar tidak macet), tapi beri tahu pengguna.
            if (!checkOverlayPermission()) {
                Diag.log(context, "Layar mati: izin tampil di atas aplikasi lain TIDAK ada, kunci dilewati")
                return
            }
            Diag.log(context, "Layar mati: membuka layar soal")
            prefs.locked = true
            prefs.emergencyUntil = 0L
            prefs.lastAutoAttempt = System.currentTimeMillis()
            LockActivity.launch(context, fromBackground = true)
        }
    }

    override fun onCreate() {
        super.onCreate()
        startInForeground()
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        if (Build.VERSION.SDK_INT >= 33) {
            // Siaran sistem tetap diterima walau NOT_EXPORTED.
            registerReceiver(screenReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(screenReceiver, filter)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_WATCH_EMERGENCY) startEmergencyWatch()
        checkOverlayPermission()
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(emergencyWatch)
        watching = false
        getSystemService(NotificationManager::class.java).cancel(WARN_ID)
        runCatching { unregisterReceiver(screenReceiver) }
        super.onDestroy()
    }

    private fun startEmergencyWatch() {
        if (watching) return
        watching = true
        handler.post(emergencyWatch)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /** Tampilkan peringatan bila izin wajib dicabut; hapus peringatan bila sudah diizinkan lagi. */
    private fun checkOverlayPermission(): Boolean {
        val ok = Settings.canDrawOverlays(this)
        val nm = getSystemService(NotificationManager::class.java)
        if (ok) {
            nm.cancel(WARN_ID)
            return true
        }
        nm.createNotificationChannel(
            NotificationChannel(WARN_CHANNEL, getString(R.string.warn_channel), NotificationManager.IMPORTANCE_HIGH)
        )
        val open = PendingIntent.getActivity(
            this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val text = getString(R.string.warn_text)
        nm.notify(
            WARN_ID,
            Notification.Builder(this, WARN_CHANNEL)
                .setSmallIcon(R.drawable.ic_lock)
                .setContentTitle(getString(R.string.warn_title))
                .setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setContentIntent(open)
                .build()
        )
        return false
    }

    private fun startInForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.channel_name), NotificationManager.IMPORTANCE_MIN)
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_lock)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    companion object {
        private const val CHANNEL = "kunci"
        private const val NOTIF_ID = 1
        private const val WARN_CHANNEL = "peringatan"
        private const val WARN_ID = 2
        private const val ACTION_WATCH_EMERGENCY = "id.kuncimatematika.action.WATCH_EMERGENCY"

        fun start(context: Context) {
            context.startForegroundService(Intent(context, LockService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, LockService::class.java))
        }

        /** Mulai pengawasan layar depan selama mode panggilan darurat. */
        fun watchEmergency(context: Context) {
            runCatching {
                context.startService(
                    Intent(context, LockService::class.java).setAction(ACTION_WATCH_EMERGENCY)
                )
            }
        }
    }
}
