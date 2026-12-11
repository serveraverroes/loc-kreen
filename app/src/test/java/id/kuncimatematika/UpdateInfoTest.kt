package id.kuncimatematika

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateInfoTest {

    private val sha = "a".repeat(64)
    private fun json(code: Long = 10400, url: String = "https://github.com/x/y/releases/download/v1.4/a.apk", hash: String = sha) =
        """{"versionCode":$code,"versionName":"1.4","apkUrl":"$url","sha256":"$hash","notes":"Perbaikan"}"""

    @Test
    fun parsesValidManifest() {
        val i = UpdateInfo.parse(json())
        assertEquals(10400L, i.versionCode)
        assertEquals("1.4", i.versionName)
        assertEquals("Perbaikan", i.notes)
        assertTrue(i.isNewerThan(10300))
        assertFalse(i.isNewerThan(10400))
    }

    @Test
    fun roundTripsThroughJson() {
        val i = UpdateInfo.parse(json())
        assertEquals(i, UpdateInfo.parse(i.toJson()))
    }

    @Test
    fun uppercaseHashIsNormalised() {
        assertEquals(sha, UpdateInfo.parse(json(hash = "A".repeat(64))).sha256)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsHttp() { UpdateInfo.parse(json(url = "http://evil.example/a.apk")) }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsBadHash() { UpdateInfo.parse(json(hash = "1234")) }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsZeroVersion() { UpdateInfo.parse(json(code = 0)) }

    @Test
    fun versionCodeFormulaMatchesGradle() {
        assertEquals(10300L, UpdateInfo.codeFor("1.3"))
        assertEquals(10400L, UpdateInfo.codeFor("1.4"))
        assertEquals(10402L, UpdateInfo.codeFor("1.4.2"))
        assertEquals(20000L, UpdateInfo.codeFor("2.0"))
        // Urutan selalu benar: 1.9.9 < 1.10 < 2.0
        assertTrue(UpdateInfo.codeFor("1.9.9") < UpdateInfo.codeFor("1.10"))
        assertTrue(UpdateInfo.codeFor("1.10") < UpdateInfo.codeFor("2.0"))
        // Lebih besar dari versionCode lama (1.2 = 3) sehingga 1.3 dikenali sebagai versi baru.
        assertTrue(UpdateInfo.codeFor("1.3") > 3)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsBadVersionName() { UpdateInfo.codeFor("1") }
}
