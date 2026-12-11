package id.kuncimatematika

import org.json.JSONObject

/** Isi berkas update.json pada rilis GitHub. Hanya URL https dan SHA-256 yang sah diterima. */
data class UpdateInfo(
    val versionCode: Long,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val notes: String
) {
    fun isNewerThan(installedCode: Long): Boolean = versionCode > installedCode

    fun toJson(): String = JSONObject()
        .put("versionCode", versionCode)
        .put("versionName", versionName)
        .put("apkUrl", apkUrl)
        .put("sha256", sha256)
        .put("notes", notes)
        .toString()

    companion object {
        private val SHA256 = Regex("^[0-9a-f]{64}$")

        fun parse(text: String): UpdateInfo {
            val o = JSONObject(text)
            val info = UpdateInfo(
                versionCode = o.getLong("versionCode"),
                versionName = o.getString("versionName"),
                apkUrl = o.getString("apkUrl"),
                sha256 = o.getString("sha256").lowercase(),
                notes = o.optString("notes", "")
            )
            require(info.versionCode > 0) { "versionCode tidak sah" }
            require(info.apkUrl.startsWith("https://")) { "apkUrl harus https" }
            require(SHA256.matches(info.sha256)) { "sha256 tidak sah" }
            return info
        }

        /** "1.4" → 10400, "1.4.2" → 10402. Bagian versi 0–99. */
        fun codeFor(versionName: String): Long {
            val parts = versionName.split(".")
            require(parts.size in 2..3) { "format versi: 1.4 atau 1.4.2" }
            val nums = parts.map { it.toLongOrNull() ?: throw IllegalArgumentException("format versi: 1.4 atau 1.4.2") }
            require(nums.all { it in 0L..99L }) { "format versi: 1.4 atau 1.4.2" }
            return nums[0] * 10_000 + nums[1] * 100 + (nums.getOrNull(2) ?: 0)
        }
    }
}
