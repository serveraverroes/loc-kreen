package id.kuncimatematika

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Menyalakan kembali layanan setelah HP dinyalakan ulang atau aplikasi diperbarui. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return

        UpdateJobService.schedule(context)
        val prefs = Prefs(context)
        if (action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            // Update baru saja terpasang: data unduhan lama sudah tidak berguna.
            prefs.availableUpdate = null
            prefs.updateError = null
            Updater.cleanDownloads(context)
        }

        if (!prefs.enabled) return
        runCatching { LockService.start(context) }
        if (action == Intent.ACTION_BOOT_COMPLETED) {
            prefs.locked = true
        }
        if (prefs.locked) LockActivity.launch(context)
    }
}
