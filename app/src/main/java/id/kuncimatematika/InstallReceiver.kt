package id.kuncimatematika

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller

/** Menerima hasil PackageInstaller. Saat sukses, proses aplikasi diganti dan BootReceiver menyalakan kunci lagi. */
class InstallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val interactive = intent.getBooleanExtra(EXTRA_INTERACTIVE, false)
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                if (interactive && confirm != null) {
                    runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                } else {
                    Updater.available(context)?.let { Updater.notifyReady(context, it) }
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Updater.cancelNotification(context)
            PackageInstaller.STATUS_FAILURE_ABORTED -> Unit // pengguna menekan Batal
            else -> {
                val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "status $status"
                Prefs(context).updateError = msg
                Updater.notify(context, context.getString(R.string.update_failed_title), msg)
            }
        }
    }

    companion object {
        const val EXTRA_INTERACTIVE = "interactive"
    }
}
