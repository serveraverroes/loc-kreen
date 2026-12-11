package id.kuncimatematika

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context

/** Cek update sekali sehari bila ada internet. Diatur ulang setelah HP restart. */
class UpdateJobService : JobService() {

    @Volatile private var worker: Thread? = null

    override fun onStartJob(params: JobParameters): Boolean {
        worker = Thread {
            runInBackground(applicationContext)
            jobFinished(params, false)
        }.apply { start() }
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
            val js = context.getSystemService(JobScheduler::class.java)
            if (js.getPendingJob(JOB_ID) != null) return
            val job = JobInfo.Builder(JOB_ID, ComponentName(context, UpdateJobService::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(DAY_MS)
                .setPersisted(true)
                .build()
            runCatching { js.schedule(job) }
        }

        /** Cek → unduh → pasang diam-diam bila boleh, selain itu beri notifikasi. */
        fun runInBackground(context: Context) {
            val prefs = Prefs(context)
            try {
                val info = Updater.check(context) ?: return
                val apk = Updater.download(context, info)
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
