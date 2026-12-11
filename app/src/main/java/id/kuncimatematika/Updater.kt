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
 * Auto-update dari GitHub Releases.
 * 1. check(): baca update.json rilis terbaru.
 * 2. download(): unduh APK dan cocokkan SHA-256.
 * 3. install(): pasang lewat PackageInstaller. Android sendiri menolak APK yang
 *    ditandatangani kunci lain, jadi hanya rilis resmi yang bisa memperbarui aplikasi.
 * Semua fungsi jaringan bersifat blocking: panggil dari thread latar.
 */
object Updater {

    private const val CHANNEL = "update"
    private const val NOTIF_ID = 3

    @Suppress("UNUSED_PARAMETER")
    fun installedCode(context: Context): Long = BuildConfig.VERSION_CODE.toLong()

    fun check(context: Context): UpdateInfo? {
        val text = httpGet(BuildConfig.UPDATE_URL).decodeToString()
        val info = UpdateInfo.parse(text)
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

    fun available(context: Context): UpdateInfo? =
        Prefs(context).availableUpdate?.let { runCatching { UpdateInfo.parse(it) }.getOrNull() }
            ?.takeIf { it.isNewerThan(installedCode(context)) }

    private fun dir(context: Context) = File(context.filesDir, "update").apply { mkdirs() }

    fun apkFile(context: Context, info: UpdateInfo) = File(dir(context), "loc-kreen-${info.versionCode}.apk")

    fun isDownloaded(context: Context, info: UpdateInfo): Boolean {
        val f = apkFile(context, info)
        return f.exists() && sha256(f) == info.sha256
    }

    fun download(context: Context, info: UpdateInfo): File {
        val target = apkFile(context, info)
        if (isDownloaded(context, info)) return target
        val tmp = File(target.path + ".part")
        tmp.writeBytes(httpGet(info.apkUrl))
        val actual = sha256(tmp)
        if (actual != info.sha256) {
            tmp.delete()
            error("SHA-256 APK tidak cocok (rusak saat diunduh?)")
        }
        // Buang unduhan lama, tapi JANGAN hapus berkas .part yang baru ditulis:
        // berkas itu masih harus di-rename menjadi APK final (bug di 1.3).
        dir(context).listFiles()?.filter { it != target && it != tmp }?.forEach { it.delete() }
        if (!tmp.renameTo(target)) error("Gagal menyimpan APK")
        return target
    }

    fun cleanDownloads(context: Context) {
        dir(context).listFiles()?.forEach { it.delete() }
    }

    /** Boleh memasang tanpa konfirmasi? Hanya Android 12+ dan bila loc kreen sendiri pemasang terakhirnya. */
    fun canInstallSilently(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return false
        val src = runCatching { context.packageManager.getInstallSourceInfo(context.packageName) }.getOrNull()
        return src?.installingPackageName == context.packageName
    }

    /**
     * Mulai pemasangan. interactive=true bila dipicu pengguna (layar konfirmasi Android langsung dibuka);
     * false dari latar: bila Android tetap minta konfirmasi, yang muncul notifikasi.
     */
    fun install(context: Context, apk: File, interactive: Boolean) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        if (Build.VERSION.SDK_INT >= 31) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val status = Intent(context, InstallReceiver::class.java)
                .putExtra(InstallReceiver.EXTRA_INTERACTIVE, interactive)
            val pi = PendingIntent.getBroadcast(
                context, id, status, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            session.commit(pi.intentSender)
        }
    }

    fun notifyReady(context: Context, info: UpdateInfo) {
        notify(
            context,
            context.getString(R.string.update_notif_title, info.versionName),
            info.notes.ifBlank { context.getString(R.string.update_notif_text) },
        )
    }

    fun notify(context: Context, title: String, text: String) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.update_channel), NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = PendingIntent.getActivity(
            context, 2,
            Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_INSTALL_UPDATE, true),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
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
        repeat(5) {
            val c = current.openConnection() as HttpURLConnection
            c.connectTimeout = 15_000
            c.readTimeout = 60_000
            c.instanceFollowRedirects = false
            c.setRequestProperty("User-Agent", "loc-kreen-updater")
            try {
                when (val code = c.responseCode) {
                    in 200..299 -> return c.inputStream.use { it.readBytes() }
                    301, 302, 303, 307, 308 -> {
                        val next = URL(current, c.getHeaderField("Location") ?: error("Redirect tanpa Location"))
                        require(next.protocol == "https") { "Redirect ke non-https ditolak" }
                        current = next
                    }
                    404 -> error("Belum ada rilis (404)")
                    else -> error("HTTP $code")
                }
            } finally {
                c.disconnect()
            }
        }
        error("Terlalu banyak redirect")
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
