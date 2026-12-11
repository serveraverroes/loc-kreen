package id.kuncimatematika

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Pemeriksa dan pemasang update.
 *
 * Rilis dibaca dari UPDATE_URL (aset update.json pada rilis GitHub terbaru), APK diunduh,
 * dicocokkan SHA-256-nya, lalu diserahkan ke PackageInstaller. Bila pemasangan senyap tidak
 * diizinkan (kebanyakan ROM), pengguna cukup mengetuk notifikasi untuk menyetujui.
 */
object Updater {

    private const val CHANNEL = "update"
    private const val NOTIF_ID = 3
    private const val MAX_REDIRECTS = 5

    fun installedCode(context: Context): Long = BuildConfig.VERSION_CODE.toLong()

    /** Cek rilis terbaru. Hasilnya disimpan agar bisa dipasang tanpa jaringan. */
    fun check(context: Context): UpdateInfo? {
        val info = UpdateInfo.parse(httpGet(BuildConfig.UPDATE_URL).decodeToString())
        val prefs = Prefs(context)
        prefs.lastUpdateCheck = System.currentTimeMillis()
        return if (info.isNewerThan(installedCode(context))) {
            prefs.availableUpdate = info.toJson()
            info
        } else {
            prefs.availableUpdate = null
            null
        }
    }

    /** Update yang sudah diunduh/diketahui dan masih lebih baru dari versi terpasang. */
    fun available(context: Context): UpdateInfo? {
        val raw = Prefs(context).availableUpdate ?: return null
        val info = runCatching { UpdateInfo.parse(raw) }.getOrNull() ?: return null
        return if (info.isNewerThan(installedCode(context))) info else null
    }

    private fun dir(context: Context): File =
        File(context.filesDir, CHANNEL).apply { mkdirs() }

    fun apkFile(context: Context, info: UpdateInfo): File =
        File(dir(context), "loc-kreen-${info.versionCode}.apk")

    fun isDownloaded(context: Context, info: UpdateInfo): Boolean {
        val f = apkFile(context, info)
        return f.exists() && sha256(f) == info.sha256
    }

    fun download(context: Context, info: UpdateInfo): File {
        val apk = apkFile(context, info)
        if (isDownloaded(context, info)) return apk

        val part = File(apk.path + ".part")
        part.writeBytes(httpGet(info.apkUrl))
        if (sha256(part) != info.sha256) {
            part.delete()
            error("SHA-256 APK tidak cocok (rusak saat diunduh?)")
        }

        // Hanya simpan APK versi ini. Jangan hapus berkas .part yang baru saja ditulis:
        // berkas itu masih harus di-rename menjadi APK final.
        dir(context).listFiles()
            ?.filter { it.name != apk.name && it != part }
            ?.forEach { it.delete() }
        if (!part.renameTo(apk)) error("Gagal menyimpan APK")
        return apk
    }

    fun cleanDownloads(context: Context) {
        dir(context).listFiles()?.forEach { it.delete() }
    }

    /** True bila aplikasi ini installer of record (pembaruan diri sendiri bisa senyap). */
    fun canInstallSilently(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return false
        val source = runCatching {
            context.packageManager.getInstallSourceInfo(context.packageName)
        }.getOrNull() ?: return false
        return source.installingPackageName == context.packageName
    }

    fun install(context: Context, apk: File, interactive: Boolean) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            if (Build.VERSION.SDK_INT >= 31) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0L, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val callback = Intent(context, InstallReceiver::class.java)
                .putExtra(InstallReceiver.EXTRA_INTERACTIVE, interactive)
            val pending = PendingIntent.getBroadcast(
                context,
                id,
                callback,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            session.commit(pending.intentSender)
        }
    }

    fun notifyReady(context: Context, info: UpdateInfo) {
        val title = context.getString(R.string.update_notif_title, info.versionName)
        val text = info.notes.ifBlank { context.getString(R.string.update_notif_text) }
        notify(context, title, text)
    }

    fun notify(context: Context, title: String, text: String) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.update_channel), NotificationManager.IMPORTANCE_HIGH)
        )
        val open = PendingIntent.getActivity(
            context,
            2,
            Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_INSTALL_UPDATE, true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        nm.notify(
            NOTIF_ID,
            Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_lock)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
        )
    }

    fun cancelNotification(context: Context) {
        context.getSystemService(NotificationManager::class.java).cancel(NOTIF_ID)
    }

    private fun httpGet(url: String): ByteArray {
        var current = URL(url)
        var redirects = 0
        while (true) {
            val conn = current.openConnection() as HttpURLConnection
            conn.connectTimeout = 15_000
            conn.readTimeout = 60_000
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("User-Agent", "loc-kreen-updater")
            try {
                val code = conn.responseCode
                if (code in 200..299) return conn.inputStream.use { it.readBytes() }
                if (code == 404) error("Belum ada rilis (404)")
                if (code !in listOf(301, 302, 303, 307, 308)) error("HTTP $code")

                val location = conn.getHeaderField("Location") ?: error("Redirect tanpa Location")
                val next = URL(current, location)
                require(next.protocol == "https") { "Redirect ke non-https ditolak" }
                current = next
                redirects++
                if (redirects >= MAX_REDIRECTS) error("Terlalu banyak redirect")
            } finally {
                conn.disconnect()
            }
        }
    }

    fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
