package id.kuncimatematika

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.format.DateFormat
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

/** Layar pengaturan. Hanya bisa dibuka saat tidak terkunci. */
class MainActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var swEnabled: Switch
    private lateinit var swStrict: Switch
    private lateinit var tvOverlay: TextView
    private lateinit var btnOverlay: Button
    private lateinit var tvNotif: TextView
    private lateinit var btnNotif: Button
    private lateinit var tvStats: TextView
    private lateinit var tvBattery: TextView
    private lateinit var btnBattery: Button
    private lateinit var tvUsage: TextView
    private lateinit var btnUsage: Button
    private lateinit var tvWarn: TextView
    private lateinit var tvSelfTest: TextView
    private lateinit var tvVersion: TextView
    private lateinit var tvUpdate: TextView
    private lateinit var btnUpdate: Button
    private lateinit var tvInstallPerm: TextView
    private lateinit var btnInstallPerm: Button

    /** Langkah Xiaomi: status dibaca ulang setiap kali layar ini tampil. */
    private enum class St { OK, MISSING, UNKNOWN, MANUAL }
    private class Step(val status: TextView, val check: () -> St)
    private val xiaomiSteps = mutableListOf<Step>()

    private var updateBusy = false

    private val levelIds = mapOf(Level.MUDAH to R.id.lvl_mudah, Level.SEDANG to R.id.lvl_sedang, Level.SULIT to R.id.lvl_sulit)
    private val countIds = mapOf(1 to R.id.cnt_1, 2 to R.id.cnt_2, 3 to R.id.cnt_3)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        setContentView(R.layout.activity_main)

        swEnabled = findViewById(R.id.sw_enabled)
        swStrict = findViewById(R.id.sw_strict)
        tvOverlay = findViewById(R.id.tv_overlay)
        btnOverlay = findViewById(R.id.btn_overlay)
        tvNotif = findViewById(R.id.tv_notif)
        btnNotif = findViewById(R.id.btn_notif)
        tvStats = findViewById(R.id.tv_stats)
        tvBattery = findViewById(R.id.tv_battery)
        btnBattery = findViewById(R.id.btn_battery)
        tvUsage = findViewById(R.id.tv_usage)
        btnUsage = findViewById(R.id.btn_usage)
        tvWarn = findViewById(R.id.tv_warn)
        tvSelfTest = findViewById(R.id.tv_selftest)
        tvVersion = findViewById(R.id.tv_version)
        findViewById<View>(R.id.btn_diag_copy).setOnClickListener { copyDiag() }
        findViewById<View>(R.id.btn_diag_clear).setOnClickListener { Diag.clear(this); refreshDiag() }
        tvUpdate = findViewById(R.id.tv_update)
        btnUpdate = findViewById(R.id.btn_update)
        tvInstallPerm = findViewById(R.id.tv_install_perm)
        btnInstallPerm = findViewById(R.id.btn_install_perm)

        btnBattery.setOnClickListener { requestIgnoreBattery() }
        btnUsage.setOnClickListener { openUsageSettings() }
        btnUpdate.setOnClickListener { onUpdateButton() }
        btnInstallPerm.setOnClickListener { openInstallPermission() }
        findViewById<Button>(R.id.btn_remove_old).setOnClickListener {
            runCatching { startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:$OLD_PACKAGE"))) }
        }
        if (Miui.isXiaomi()) buildXiaomiSection() else buildOemSection()

        findViewById<RadioGroup>(R.id.grp_level).apply {
            check(levelIds.getValue(prefs.level))
            setOnCheckedChangeListener { _, id ->
                levelIds.entries.firstOrNull { it.value == id }?.let { prefs.level = it.key }
            }
        }
        findViewById<RadioGroup>(R.id.grp_count).apply {
            check(countIds.getValue(prefs.count))
            setOnCheckedChangeListener { _, id ->
                countIds.entries.firstOrNull { it.value == id }?.let { prefs.count = it.key }
            }
        }

        swStrict.isChecked = prefs.strict
        swStrict.setOnCheckedChangeListener { _, on -> prefs.strict = on }

        swEnabled.setOnCheckedChangeListener { _, on ->
            if (on && !Settings.canDrawOverlays(this)) {
                swEnabled.isChecked = false
                openOverlaySettings()
                return@setOnCheckedChangeListener
            }
            prefs.enabled = on
            if (on) LockService.start(this) else LockService.stop(this)
        }

        btnOverlay.setOnClickListener { openOverlaySettings() }
        btnNotif.setOnClickListener { requestNotif() }
        findViewById<Button>(R.id.btn_try).setOnClickListener {
            prefs.locked = true
            LockActivity.launch(this)
        }

        UpdateJobService.schedule(this)
        requestNotif()
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_INSTALL_UPDATE, false) == true) {
            intent.removeExtra(EXTRA_INSTALL_UPDATE)
            if (!prefs.locked) startInstall()
        }
    }

    override fun onResume() {
        super.onResume()
        // Notifikasi mengarah ke sini: jangan biarkan jadi jalan pintas saat terkunci.
        if (prefs.locked) {
            LockActivity.launch(this)
            return
        }
        refresh()
        refreshDiag()
        if (System.currentTimeMillis() - prefs.lastUpdateCheck > CHECK_EVERY_MS) checkUpdate(manual = false)
    }

    private fun diagText(): String {
        val miui = if (Miui.isXiaomi()) " | lock-screen=${Miui.opAllowed(this, Miui.OP_SHOW_WHEN_LOCKED)} bg-start=${Miui.opAllowed(this, Miui.OP_BACKGROUND_START_ACTIVITY)}" else ""
        val perms = "overlay=${Settings.canDrawOverlays(this)} usage=${Foreground.hasUsageAccess(this)} aktif=${prefs.enabled} ketat=${prefs.strict}$miui"
        return Diag.header() + "\n" + perms + "\n" + Diag.read(this).ifBlank { getString(R.string.diag_empty) }
    }

    private fun refreshDiag() {
        // Tampilkan 40 baris terakhir; salinan berisi semuanya.
        val t = diagText().lines()
        findViewById<TextView>(R.id.tv_diag).text = (t.take(2) + t.drop(2).takeLast(40)).joinToString("\n").trimEnd()
    }

    private fun copyDiag() {
        val cm = getSystemService(ClipboardManager::class.java)
        cm.setPrimaryClip(ClipData.newPlainText("loc kreen log", diagText()))
        Toast.makeText(this, R.string.diag_copied, Toast.LENGTH_SHORT).show()
    }

    private fun refresh() {
        val overlay = Settings.canDrawOverlays(this)
        // Kunci tetap "aktif" saat izin dicabut supaya peringatannya terlihat;
        // begitu izin diberikan lagi, kunci langsung bekerja kembali.
        if (prefs.enabled) LockService.start(this)
        swEnabled.isChecked = prefs.enabled
        tvWarn.visibility = if (prefs.enabled && !overlay) View.VISIBLE else View.GONE

        tvOverlay.setText(if (overlay) R.string.perm_granted else R.string.perm_missing)
        btnOverlay.isEnabled = !overlay

        val notif = Build.VERSION.SDK_INT < 33 ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        tvNotif.setText(if (notif) R.string.perm_granted else R.string.perm_optional)
        btnNotif.isEnabled = !notif

        val battery = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
        tvBattery.setText(if (battery) R.string.perm_granted else R.string.perm_recommended)
        btnBattery.isEnabled = !battery

        val usage = Foreground.hasUsageAccess(this)
        tvUsage.setText(if (usage) R.string.perm_granted else R.string.perm_usage_missing)
        btnUsage.isEnabled = !usage

        findViewById<View>(R.id.old_section).visibility = if (oldVersionInstalled()) View.VISIBLE else View.GONE
        xiaomiSteps.forEach { showStatus(it.status, it.check()) }
        refreshSelfTest()
        refreshUpdate()

        val total = prefs.right + prefs.wrong
        val acc = if (total > 0) "${prefs.right * 100 / total}%" else "–"
        tvStats.text = getString(R.string.stats_fmt, prefs.opens, acc)
    }

    // ---------- Uji mandiri ----------

    private fun refreshSelfTest() {
        val attempt = prefs.lastAutoAttempt
        val shown = prefs.lastAutoShown
        val (text, color) = when {
            !prefs.enabled -> getString(R.string.selftest_off) to R.color.page_soft
            attempt == 0L -> getString(R.string.selftest_never) to R.color.page_soft
            shown >= attempt -> getString(R.string.selftest_ok, time(shown)) to R.color.good_ink
            System.currentTimeMillis() - attempt < 10_000 -> getString(R.string.selftest_wait) to R.color.page_soft
            else -> getString(R.string.selftest_fail, time(attempt)) to R.color.warn_ink
        }
        tvSelfTest.text = text
        tvSelfTest.setTextColor(getColor(color))
    }

    private fun oldVersionInstalled(): Boolean =
        packageName != OLD_PACKAGE &&
            runCatching { packageManager.getPackageInfo(OLD_PACKAGE, 0) }.isSuccess

    private fun time(ms: Long): String = DateFormat.format("d MMM, HH:mm", ms).toString()

    // ---------- Xiaomi / POCO ----------

    private fun buildXiaomiSection() {
        findViewById<View>(R.id.oem_section).visibility = View.GONE
        findViewById<View>(R.id.xiaomi_section).visibility = View.VISIBLE
        val box = findViewById<LinearLayout>(R.id.xiaomi_steps)

        fun row(n: Int, title: Int, detail: Int, check: (() -> Boolean?)?, manualKey: String?, action: Int?, onAction: (() -> Unit)?) {
            val wrap = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(10), 0, dp(10))
            }
            wrap.addView(TextView(this).apply {
                text = getString(R.string.step_fmt, n, getString(title))
                setTextColor(getColor(R.color.page_ink))
                textSize = 16f
                setTypeface(typeface, Typeface.BOLD)
            })
            wrap.addView(TextView(this).apply {
                setText(detail)
                setTextColor(getColor(R.color.page_soft))
                textSize = 13f
            })
            val line = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
            }
            val status = TextView(this).apply { textSize = 14f }
            line.addView(status, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            if (action != null && onAction != null) {
                line.addView(Button(this).apply {
                    setText(action)
                    isAllCaps = false
                    setOnClickListener { onAction() }
                })
            }
            wrap.addView(line)

            val checker: () -> St = when {
                check != null -> { { when (check()) { true -> St.OK; false -> St.MISSING; null -> St.UNKNOWN } } }
                manualKey != null -> {
                    val cb = CheckBox(this).apply {
                        setText(R.string.step_manual_done)
                        isChecked = prefs.manualDone(manualKey)
                        setOnCheckedChangeListener { _, on -> prefs.setManualDone(manualKey, on); refresh() }
                    }
                    wrap.addView(cb)
                    val manual: () -> St = { if (prefs.manualDone(manualKey)) St.OK else St.MANUAL }
                    manual
                }
                else -> { { St.UNKNOWN } }
            }
            xiaomiSteps += Step(status, checker)
            box.addView(wrap)
        }

        row(1, R.string.x1_title, R.string.x1_detail, { Settings.canDrawOverlays(this) }, null,
            R.string.open_settings) { openOverlaySettings() }
        row(2, R.string.x2_title, R.string.x2_detail, { Miui.opAllowed(this, Miui.OP_SHOW_WHEN_LOCKED) }, null,
            R.string.open_settings) { Miui.openOtherPermissions(this) }
        row(3, R.string.x3_title, R.string.x3_detail, { Miui.opAllowed(this, Miui.OP_BACKGROUND_START_ACTIVITY) }, null,
            R.string.open_settings) { Miui.openOtherPermissions(this) }
        row(4, R.string.x4_title, R.string.x4_detail, null, "autostart",
            R.string.open_settings) { Miui.openAutostart(this) }
        row(5, R.string.x5_title, R.string.x5_detail, null, "battery",
            R.string.open_settings) { Miui.openBatterySaver(this) }
        row(6, R.string.x6_title, R.string.x6_detail, null, "recents", null, null)
        row(7, R.string.x7_title, R.string.x7_detail, { Foreground.hasUsageAccess(this) }, null,
            R.string.open_settings) { openUsageSettings() }
    }

    private fun showStatus(tv: TextView, st: St) {
        val (text, color) = when (st) {
            St.OK -> R.string.status_ok to R.color.good_ink
            St.MISSING -> R.string.status_missing to R.color.warn_ink
            St.UNKNOWN -> R.string.status_unknown to R.color.amber_ink
            St.MANUAL -> R.string.status_manual to R.color.page_soft
        }
        tv.setText(text)
        tv.setTextColor(getColor(color))
    }

    private fun buildOemSection() {
        findViewById<TextView>(R.id.tv_oem_title).text = getString(R.string.oem_title, OemSettings.brandName())
        findViewById<TextView>(R.id.tv_oem_hint).setText(OemSettings.hintRes())
        val box = findViewById<LinearLayout>(R.id.oem_buttons)
        for (sc in OemSettings.shortcuts(packageName)) {
            val b = Button(this).apply {
                setText(sc.labelRes)
                isAllCaps = false
                setOnClickListener { OemSettings.open(this@MainActivity, sc) }
            }
            box.addView(b, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
    }

    // ---------- Update ----------

    private fun refreshUpdate() {
        tvVersion.text = getString(R.string.update_version, BuildConfig.VERSION_NAME)

        val canInstall = packageManager.canRequestPackageInstalls()
        tvInstallPerm.setText(if (canInstall) R.string.perm_granted else R.string.perm_install_missing)
        btnInstallPerm.isEnabled = !canInstall

        if (updateBusy) return
        val info = Updater.available(this)
        val err = prefs.updateError
        when {
            info != null -> {
                tvUpdate.text = getString(R.string.update_available, info.versionName) +
                    (if (info.notes.isNotBlank()) "\n" + info.notes else "")
                btnUpdate.text = getString(R.string.update_install, info.versionName)
            }
            err != null -> {
                tvUpdate.text = getString(R.string.update_error, err)
                btnUpdate.setText(R.string.update_check)
            }
            prefs.lastUpdateCheck > 0 -> {
                tvUpdate.text = getString(R.string.update_latest, time(prefs.lastUpdateCheck))
                btnUpdate.setText(R.string.update_check)
            }
            else -> {
                tvUpdate.setText(R.string.update_never)
                btnUpdate.setText(R.string.update_check)
            }
        }
        btnUpdate.isEnabled = true
    }

    private fun onUpdateButton() {
        if (Updater.available(this) != null) startInstall() else checkUpdate(manual = true)
    }

    private fun setBusy(text: Int) {
        updateBusy = true
        tvUpdate.setText(text)
        btnUpdate.isEnabled = false
    }

    private fun done() {
        updateBusy = false
        if (!isFinishing && !isDestroyed) refresh()
    }

    private fun checkUpdate(manual: Boolean) {
        if (updateBusy) return
        if (manual) setBusy(R.string.update_checking)
        Thread {
            try {
                Updater.check(this)
                prefs.updateError = null
            } catch (e: Exception) {
                // Pengecekan otomatis yang gagal (mis. tanpa internet) tidak perlu mengganggu.
                if (manual) prefs.updateError = e.message ?: e.javaClass.simpleName
            }
            runOnUiThread { done() }
        }.start()
    }

    private fun startInstall() {
        val info = Updater.available(this) ?: return
        if (!packageManager.canRequestPackageInstalls()) {
            tvUpdate.setText(R.string.update_need_perm)
            openInstallPermission()
            return
        }
        setBusy(R.string.update_downloading)
        Thread {
            try {
                val apk = Updater.download(this, info)
                prefs.updateError = null
                runOnUiThread { tvUpdate.setText(R.string.update_installing) }
                Updater.install(this, apk, interactive = true)
            } catch (e: Exception) {
                prefs.updateError = e.message ?: e.javaClass.simpleName
            }
            runOnUiThread { done() }
        }.start()
    }

    private fun openInstallPermission() {
        runCatching {
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
        }.onFailure { OemSettings.openAppInfo(this) }
    }

    // ---------- Izin umum ----------

    /** Pop-up resmi Android untuk mengecualikan aplikasi dari optimasi baterai. */
    private fun requestIgnoreBattery() {
        val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
        if (runCatching { startActivity(direct) }.isFailure) {
            runCatching { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                .onFailure { OemSettings.openAppInfo(this) }
        }
    }

    private fun openOverlaySettings() {
        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
    }

    private fun openUsageSettings() {
        runCatching { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
            .onFailure { OemSettings.openAppInfo(this) }
    }

    private fun requestNotif() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        refresh()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_INSTALL_UPDATE = "installUpdate"

        /** ID aplikasi versi 1.0–1.2, ditandatangani kunci sementara yang berbeda. */
        private const val OLD_PACKAGE = "id.kuncimatematika"
        private const val CHECK_EVERY_MS = 6L * 60 * 60 * 1000
    }
}
