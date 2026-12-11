package id.kuncimatematika

import org.json.JSONObject

/**
 * Isi update.json yang diterbitkan workflow Release:
 * {"versionCode":10400,"versionName":"1.4","apkUrl":"https://…/loc-kreen-1.4.apk","sha256":"…","notes":"…"}
 */
data class UpdateInfo(
    val versionCode: Long,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val notes: String,
) {
    fun isNewerThan(installedCode: Long) = versionCode > installedCode

    fun toJson(): String = JSONObject()
        .put("versionCode", versionCode)
        .put("versionName", versionName)
        .put("apkUrl", apkUrl)
        .put("sha256", sha256)
        .put("notes", notes)
        .toString()

    companion object {
        private val SHA256 = Regex("^[0-9a-f]{64}$")

        /** Menolak isi yang tidak lengkap atau mencurigakan: hanya https dan hash SHA-256 yang sah. */
        fun parse(text: String): UpdateInfo {
            val o = JSONObject(text)
            val info = UpdateInfo(
                versionCode = o.getLong("versionCode"),
                versionName = o.getString("versionName"),
                apkUrl = o.getString("apkUrl"),
                sha256 = o.getString("sha256").lowercase(),
                notes = o.optString("notes", ""),
            )
            require(info.versionCode > 0) { "versionCode tidak sah" }
            require(info.apkUrl.startsWith("https://")) { "apkUrl harus https" }
            require(SHA256.matches(info.sha256)) { "sha256 tidak sah" }
            return info
        }

        /** Rumus yang sama dengan app/build.gradle.kts: 1.4 → 10400, 1.4.2 → 10402. */
        fun codeFor(versionName: String): Long {
            val p = versionName.split(".").map { it.toLong() }
            require(p.size in 2..3 && p.all { it in 0..99 }) { "format versi: 1.4 atau 1.4.2" }
            return p[0] * 10000 + p[1] * 100 + p.getOrElse(2) { 0 }
        }
    }
}
