package id.kuncimatematika

import android.content.Context

/** Semua status aplikasi, disimpan di SharedPreferences agar bertahan saat proses dimatikan. */
class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("kunci", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = sp.getBoolean("enabled", false)
        set(v) = sp.edit().putBoolean("enabled", v).apply()

    var level: Level
        get() = runCatching { Level.valueOf(sp.getString("level", null) ?: "MUDAH") }.getOrDefault(Level.MUDAH)
        set(v) = sp.edit().putString("level", v.name).apply()

    /** Jumlah soal yang harus dijawab benar berturut-turut (1–3). */
    var count: Int
        get() = sp.getInt("count", 1).coerceIn(1, 3)
        set(v) = sp.edit().putInt("count", v.coerceIn(1, 3)).apply()

    /** Mode ketat: layar kunci muncul lagi bila pengguna menekan Home/Recents. */
    var strict: Boolean
        get() = sp.getBoolean("strict", true)
        set(v) = sp.edit().putBoolean("strict", v).apply()

    var locked: Boolean
        get() = sp.getBoolean("locked", false)
        set(v) = sp.edit().putBoolean("locked", v).commit().let { }

    /** Waktu (epoch ms) sampai keypad boleh dipakai lagi setelah 3× salah. */
    var waitUntil: Long
        get() = sp.getLong("waitUntil", 0L)
        set(v) = sp.edit().putLong("waitUntil", v).apply()

    /** Selama jendela darurat, mode ketat tidak memunculkan layar kunci kembali. */
    var emergencyUntil: Long
        get() = sp.getLong("emergencyUntil", 0L)
        set(v) = sp.edit().putLong("emergencyUntil", v).apply()

    /** Waktu percobaan terakhir membuka layar soal dari latar belakang (detik uji otomatis). */
    var lastAutoAttempt: Long
        get() = sp.getLong("lastAutoAttempt", 0L)
        set(v) = sp.edit().putLong("lastAutoAttempt", v).apply()

    /** Waktu layar soal benar-benar terbuka dari latar belakang; dibandingkan dengan percobaan. */
    var lastAutoShown: Long
        get() = sp.getLong("lastAutoShown", 0L)
        set(v) = sp.edit().putLong("lastAutoShown", v).apply()

    /** Langkah manual Xiaomi yang tidak bisa dideteksi aplikasi. */
    fun manualDone(key: String): Boolean = sp.getBoolean("done_$key", false)

    fun setManualDone(key: String, v: Boolean) = sp.edit().putBoolean("done_$key", v).apply()

    var lastUpdateCheck: Long
        get() = sp.getLong("lastUpdateCheck", 0L)
        set(v) = sp.edit().putLong("lastUpdateCheck", v).apply()

    /** JSON rilis yang tersedia, disimpan agar bisa dipasang tanpa jaringan. */
    var availableUpdate: String?
        get() = sp.getString("availableUpdate", null)
        set(v) = sp.edit().putString("availableUpdate", v).apply()

    var updateError: String?
        get() = sp.getString("updateError", null)
        set(v) = sp.edit().putString("updateError", v).apply()

    var opens: Int
        get() = sp.getInt("opens", 0)
        set(v) = sp.edit().putInt("opens", v).apply()

    var right: Int
        get() = sp.getInt("right", 0)
        set(v) = sp.edit().putInt("right", v).apply()

    var wrong: Int
        get() = sp.getInt("wrong", 0)
        set(v) = sp.edit().putInt("wrong", v).apply()
}
