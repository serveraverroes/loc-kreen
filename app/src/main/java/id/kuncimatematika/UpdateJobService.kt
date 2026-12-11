package id.kuncimatematika

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import java.io.File

/**
 * Pemeriksa update harian. Memakai JobScheduler supaya tetap berjalan setelah reboot dan
 * tidak membangunkan HP. Bila pemasangan senyap tidak diizinkan, pengguna diberi notifikasi.
 */
class UpdateJobService : JobService() {

    @Volatile
    private var worker: Thread? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val thread = Thread {
            runInBackground(applicationContext)
            jobFinished(params, false)
        }
        worker = thread
        thread.start()
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        worker?.interrupt()
        return true
    }

    companion object {
        private const val JOB_ID = 42
        private const val DAY_MS = 24L * 60 * 60 * 1000

        fun schedule(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
            if (scheduler.getPendingJob(JOB_ID) != null) return
            val job = JobInfo.Builder(JOB_ID, ComponentName(context, UpdateJobService::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(DAY_MS)
                .setPersisted(true)
                .build()
            runCatching { scheduler.schedule(job) }
        }

        fun runInBackground(context: Context) {
            val prefs = Prefs(context)
            try {
                val info = Updater.check(context) ?: return
                val apk: File = Updater.download(context, info)
                prefs.updateError = null
                if (context.packageManager.canRequestPackageInstalls() && Updater.canInstallSilently(context)) {
                    Updater.install(context, apk, interactive = false)
                } else {
                    Updater.notifyReady(context, info)
                }
            } catch (e: Exception) {
                prefs.updateError = e.message ?: e.javaClass.simpleName
            }
        }
    }
}
