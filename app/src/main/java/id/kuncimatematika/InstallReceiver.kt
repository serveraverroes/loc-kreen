package id.kuncimatematika

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller

/**
 * Hasil pemasangan dari PackageInstaller. Bila ROM meminta persetujuan pengguna, dialog
 * sistem dibuka di sini; bila berhasil, notifikasi update dihapus.
 */
class InstallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val interactive = intent.getBooleanExtra(EXTRA_INTERACTIVE, false)

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val prompt = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                if (interactive && prompt != null) {
                    runCatching {
                        context.startActivity(prompt.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                } else {
                    Updater.available(context)?.let { Updater.notifyReady(context, it) }
                }
            }

            PackageInstaller.STATUS_SUCCESS -> Updater.cancelNotification(context)

            // Pengguna sendiri yang membatalkan dialog: jangan ditampilkan sebagai error.
            PackageInstaller.STATUS_FAILURE_ABORTED -> Unit

            else -> {
                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "status $status"
                Prefs(context).updateError = message
                Updater.notify(context, context.getString(R.string.update_failed_title), message)
            }
        }
    }

    companion object {
        const val EXTRA_INTERACTIVE = "interactive"
    }
}
