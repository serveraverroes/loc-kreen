package id.kuncimatematika

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Menyalakan kembali layanan setelah HP dinyalakan ulang atau aplikasi diperbarui. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return
        UpdateJobService.schedule(context)
        val prefs = Prefs(context)
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            // Update terpasang: hapus info update lama.
            prefs.availableUpdate = null
            prefs.updateError = null
            Updater.cleanDownloads(context)
        }
        if (!prefs.enabled) return
        runCatching { LockService.start(context) }
        // Setelah restart HP, atau bila update terpasang saat HP terkunci, tampilkan soal lagi.
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) prefs.locked = true
        if (prefs.locked) LockActivity.launch(context)
    }
}
