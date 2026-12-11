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
import android.os.IBinder
import android.provider.Settings

/**
 * Layanan latar depan yang menunggu layar mati. Saat layar mati, status dikunci dan
 * LockActivity dibuka, sehingga sudah siap begitu layar dinyalakan lagi.
 * ACTION_SCREEN_OFF hanya bisa didaftarkan secara dinamis, karena itu perlu layanan ini.
 */
class LockService : Service() {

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
        checkOverlayPermission()
        return START_STICKY
    }

    override fun onDestroy() {
        getSystemService(NotificationManager::class.java).cancel(WARN_ID)
        runCatching { unregisterReceiver(screenReceiver) }
        super.onDestroy()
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

        fun start(context: Context) {
            context.startForegroundService(Intent(context, LockService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, LockService::class.java))
        }
    }
}
