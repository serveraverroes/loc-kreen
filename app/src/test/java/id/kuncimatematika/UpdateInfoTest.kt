package id.kuncimatematika

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateInfoTest {

    private val sha = "a".repeat(64)
    private val valid = """
        {
          "versionCode": 10400,
          "versionName": "1.4",
          "apkUrl": "https://github.com/serveraverroes/loc-kreen/releases/download/v1.4/loc-kreen-1.4.apk",
          "sha256": "$sha",
          "notes": "Perbaikan kecil"
        }
    """.trimIndent()

    @Test
    fun parseReadsAllFields() {
        val info = UpdateInfo.parse(valid)
        assertEquals(10400L, info.versionCode)
        assertEquals("1.4", info.versionName)
        assertEquals(sha, info.sha256)
        assertEquals("Perbaikan kecil", info.notes)
    }

    @Test
    fun parseAcceptsUppercaseSha() {
        val text = valid.replace(sha, sha.uppercase())
        assertEquals(sha, UpdateInfo.parse(text).sha256)
    }

    @Test
    fun parseDefaultsMissingNotes() {
        val o = JSONObject(valid)
        o.remove("notes")
        assertEquals("", UpdateInfo.parse(o.toString()).notes)
    }

    @Test
    fun parseRejectsNonHttpsUrl() {
        val text = valid.replace("https://", "http://")
        assertTrue(runCatching { UpdateInfo.parse(text) }.isFailure)
    }

    @Test
    fun parseRejectsInvalidSha() {
        val text = valid.replace(sha, "xyz")
        assertTrue(runCatching { UpdateInfo.parse(text) }.isFailure)
    }

    @Test
    fun parseRejectsNonPositiveVersionCode() {
        val text = valid.replace("10400", "0")
        assertTrue(runCatching { UpdateInfo.parse(text) }.isFailure)
    }

    @Test
    fun codeForMatchesBuildNumbering() {
        assertEquals(10300L, UpdateInfo.codeFor("1.3"))
        assertEquals(10400L, UpdateInfo.codeFor("1.4"))
        assertEquals(10402L, UpdateInfo.codeFor("1.4.2"))
        assertEquals(99999L, UpdateInfo.codeFor("9.99.99"))
    }

    @Test
    fun codeForRejectsBadFormat() {
        listOf("1", "1.2.3.4", "1.x", "1.100", "-1.2").forEach {
            assertTrue("harus ditolak: $it", runCatching { UpdateInfo.codeFor(it) }.isFailure)
        }
    }

    @Test
    fun newerOnlyWhenCodeIsGreater() {
        val info = UpdateInfo.parse(valid)
        assertTrue(info.isNewerThan(10300))
        assertFalse(info.isNewerThan(10400))
        assertFalse(info.isNewerThan(10500))
    }

    @Test
    fun jsonRoundTripKeepsValues() {
        val info = UpdateInfo.parse(valid)
        assertEquals(info, UpdateInfo.parse(info.toJson()))
    }
}
