package id.kuncimatematika

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/**
 * Pintasan ke halaman pengaturan khusus merek HP (autostart, tampil di layar kunci, dsb.).
 * Nama halaman ini tidak resmi dan berbeda antar versi ROM, jadi setiap pintasan mencoba
 * beberapa kandidat dan selalu jatuh ke halaman "Info aplikasi" bila semuanya gagal.
 */
object OemSettings {

    enum class Brand { XIAOMI, OPPO, VIVO, HUAWEI, SAMSUNG, ASUS, OTHER }

    data class Shortcut(val labelRes: Int, val intents: List<Intent>)

    fun brand(): Brand = when (Build.MANUFACTURER.lowercase()) {
        "xiaomi", "redmi", "poco" -> Brand.XIAOMI
        "oppo", "realme", "oneplus" -> Brand.OPPO
        "vivo", "iqoo" -> Brand.VIVO
        "huawei", "honor" -> Brand.HUAWEI
        "samsung" -> Brand.SAMSUNG
        "asus" -> Brand.ASUS
        else -> Brand.OTHER
    }

    fun brandName(): String = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }

    fun hintRes(): Int = when (brand()) {
        Brand.XIAOMI -> R.string.oem_hint_xiaomi
        Brand.OPPO -> R.string.oem_hint_oppo
        Brand.VIVO -> R.string.oem_hint_vivo
        Brand.HUAWEI -> R.string.oem_hint_huawei
        Brand.SAMSUNG -> R.string.oem_hint_samsung
        Brand.ASUS -> R.string.oem_hint_asus
        Brand.OTHER -> R.string.oem_hint_other
    }

    fun shortcuts(pkg: String): List<Shortcut> {
        fun c(p: String, cls: String) = Intent().setComponent(ComponentName(p, cls))
        val specific = when (brand()) {
            Brand.XIAOMI -> listOf(
                Shortcut(R.string.oem_autostart, listOf(
                    c("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
                )),
                Shortcut(R.string.oem_lockscreen, listOf(
                    Intent("miui.intent.action.APP_PERM_EDITOR")
                        .setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
                        .putExtra("extra_pkgname", pkg),
                    Intent("miui.intent.action.APP_PERM_EDITOR")
                        .setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.AppPermissionsEditorActivity")
                        .putExtra("extra_pkgname", pkg),
                )),
            )
            Brand.OPPO -> listOf(
                Shortcut(R.string.oem_autostart, listOf(
                    c("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
                    c("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
                    c("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
                    c("com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"),
                )),
            )
            Brand.VIVO -> listOf(
                Shortcut(R.string.oem_background, listOf(
                    c("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
                    c("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"),
                )),
            )
            Brand.HUAWEI -> listOf(
                Shortcut(R.string.oem_launch, listOf(
                    c("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
                    c("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
                )),
            )
            Brand.ASUS -> listOf(
                Shortcut(R.string.oem_autostart, listOf(
                    c("com.asus.mobilemanager", "com.asus.mobilemanager.autostart.AutoStartActivity"),
                )),
            )
            Brand.SAMSUNG, Brand.OTHER -> emptyList()
        }
        return specific + Shortcut(R.string.oem_app_info, emptyList())
    }

    /** Coba setiap kandidat; bila tidak ada yang bisa dibuka, buka "Info aplikasi". */
    fun open(activity: Activity, shortcut: Shortcut) {
        for (intent in shortcut.intents) {
            val ok = runCatching { activity.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
            if (ok) return
        }
        openAppInfo(activity)
    }

    fun openAppInfo(activity: Activity) {
        runCatching {
            activity.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${activity.packageName}"))
            )
        }
    }
}
