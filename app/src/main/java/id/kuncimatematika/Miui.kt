package id.kuncimatematika

import android.app.Activity
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Process

/**
 * Deteksi dan pintasan khusus MIUI/HyperOS.
 *
 * Nama op AppOps di bawah ini tidak resmi dan bisa berubah antar versi ROM, jadi hasil
 * "tidak diketahui" (null) memang mungkin. Jangan pernah menganggap null sebagai aman.
 */
object Miui {

    const val OP_SHOW_WHEN_LOCKED = 10020
    const val OP_BACKGROUND_START_ACTIVITY = 10021

    fun isXiaomi(): Boolean = OemSettings.brand() == OemSettings.Brand.XIAOMI

    /** true/false bila op terbaca, null bila API internal ini tidak ada di ROM tersebut. */
    fun opAllowed(context: Context, op: Int): Boolean? = runCatching {
        val mgr = context.getSystemService(AppOpsManager::class.java)
        val method = AppOpsManager::class.java.getMethod(
            "checkOpNoThrow",
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            String::class.java
        )
        (method.invoke(mgr, op, Process.myUid(), context.packageName) as Int) == AppOpsManager.MODE_ALLOWED
    }.getOrNull()

    fun openOtherPermissions(activity: Activity) {
        val pkg = activity.packageName
        openFirst(
            activity,
            listOf(
                Intent("miui.intent.action.APP_PERM_EDITOR")
                    .setClassName(
                        "com.miui.securitycenter",
                        "com.miui.permcenter.permissions.PermissionsEditorActivity"
                    )
                    .putExtra("extra_pkgname", pkg),
                Intent("miui.intent.action.APP_PERM_EDITOR")
                    .setClassName(
                        "com.miui.securitycenter",
                        "com.miui.permcenter.permissions.AppPermissionsEditorActivity"
                    )
                    .putExtra("extra_pkgname", pkg),
                Intent("miui.intent.action.APP_PERM_EDITOR").putExtra("extra_pkgname", pkg)
            )
        )
    }

    fun openAutostart(activity: Activity) {
        openFirst(
            activity,
            listOf(
                Intent().setComponent(
                    ComponentName(
                        "com.miui.securitycenter",
                        "com.miui.permcenter.autostart.AutoStartManagementActivity"
                    )
                )
            )
        )
    }

    fun openBatterySaver(activity: Activity) {
        openFirst(
            activity,
            listOf(
                Intent()
                    .setComponent(
                        ComponentName(
                            "com.miui.powerkeeper",
                            "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"
                        )
                    )
                    .putExtra("package_name", activity.packageName)
                    .putExtra("package_label", activity.getString(R.string.app_name))
            )
        )
    }

    private fun openFirst(activity: Activity, intents: List<Intent>) {
        for (intent in intents) {
            val ok = runCatching {
                activity.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.isSuccess
            if (ok) return
        }
        OemSettings.openAppInfo(activity)
    }
}
