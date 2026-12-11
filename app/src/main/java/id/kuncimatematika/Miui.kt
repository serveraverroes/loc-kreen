package id.kuncimatematika

import android.app.Activity
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Process

/**
 * Izin khusus MIUI/HyperOS (Xiaomi, Redmi, POCO) yang tidak ada di Android biasa.
 * Statusnya dibaca lewat AppOps dengan kode op milik MIUI. Ini API tidak resmi:
 * bila tidak bisa dibaca, hasilnya null ("tidak diketahui"), tidak pernah dianggap aman.
 */
object Miui {
    /** "Tampilkan di layar Kunci". */
    const val OP_SHOW_WHEN_LOCKED = 10020

    /** "Tampilkan jendela pop-up saat berjalan di latar belakang". */
    const val OP_BACKGROUND_START_ACTIVITY = 10021

    fun isXiaomi(): Boolean = OemSettings.brand() == OemSettings.Brand.XIAOMI

    /** true = diizinkan, false = ditolak, null = tidak bisa dibaca. */
    fun opAllowed(context: Context, op: Int): Boolean? = runCatching {
        val aom = context.getSystemService(AppOpsManager::class.java)
        val m = AppOpsManager::class.java.getMethod(
            "checkOpNoThrow", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, String::class.java
        )
        val mode = m.invoke(aom, op, Process.myUid(), context.packageName) as Int
        mode == AppOpsManager.MODE_ALLOWED
    }.getOrNull()

    /** Halaman "Izin lainnya" milik MIUI untuk aplikasi ini (berisi langkah 2 dan 3). */
    fun openOtherPermissions(activity: Activity) {
        val pkg = activity.packageName
        val candidates = listOf(
            Intent("miui.intent.action.APP_PERM_EDITOR")
                .setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
                .putExtra("extra_pkgname", pkg),
            Intent("miui.intent.action.APP_PERM_EDITOR")
                .setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.AppPermissionsEditorActivity")
                .putExtra("extra_pkgname", pkg),
            Intent("miui.intent.action.APP_PERM_EDITOR").putExtra("extra_pkgname", pkg),
        )
        openFirst(activity, candidates)
    }

    fun openAutostart(activity: Activity) = openFirst(
        activity,
        listOf(
            Intent().setComponent(
                ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")
            )
        )
    )

    /** Penghemat baterai MIUI untuk aplikasi ini (pilih "Tidak ada batasan"). */
    fun openBatterySaver(activity: Activity) = openFirst(
        activity,
        listOf(
            Intent().setComponent(
                ComponentName("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity")
            )
                .putExtra("package_name", activity.packageName)
                .putExtra("package_label", activity.getString(R.string.app_name)),
        )
    )

    private fun openFirst(activity: Activity, intents: List<Intent>) {
        for (i in intents) {
            if (runCatching { activity.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
        }
        OemSettings.openAppInfo(activity)
    }
}
