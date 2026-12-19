package com.cleanguard.app

import com.cleanguard.app.risk.FileContext
import com.cleanguard.app.risk.RuleEngine
import com.cleanguard.app.risk.RuleJson
import com.cleanguard.app.ui.theme.RiskLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Menguji aturan yang BENAR-BENAR dikirim di app/src/main/assets/risk_rules.json. */
class RuleEngineTest {
    private val json = File("src/main/assets/risk_rules.json").readText()
    private val engine = RuleJson.parse(json)
    private val root = "/storage/emulated/0"

    private fun ctx(path: String, kind: String = "file", apk: Boolean? = null, age: Int = 0, owner: String? = RuleEngine.ownerOf(path), isDir: Boolean = false, uninstalled: Boolean? = null) =
        engine.evaluate(FileContext(path, ageDays = age, kind = kind, owner = owner, apkInstalled = apk, isDir = isDir, ownerUninstalled = uninstalled))

    @Test fun everyRuleHasReasonImpactAndUniqueId() {
        assertTrue(engine.rules.isNotEmpty())
        assertEquals(engine.rules.size, engine.rules.map { it.id }.toSet().size)
        engine.rules.forEach {
            assertTrue("alasan kosong: ${it.id}", it.reason.isNotBlank())
            assertTrue("dampak kosong: ${it.id}", it.impact.isNotBlank())
        }
    }

    @Test fun databasesAndConfigAreRisky() {
        assertEquals(RiskLevel.BERISIKO, ctx("$root/Android/data/com.app/files/app.db").risk)
        assertEquals(RiskLevel.BERISIKO, ctx("$root/Android/data/com.app/databases/x").risk)
        assertEquals(RiskLevel.BERISIKO, ctx("$root/Android/media/com.app/settings.json").risk)
        assertEquals(RiskLevel.BERISIKO, ctx("$root/WhatsApp/Backups/msgstore.db.crypt14").risk)
        assertEquals(RiskLevel.BERISIKO, ctx("$root/Documents/wallet.keystore").risk)
        assertEquals(RiskLevel.BERISIKO, ctx("$root/Documents/my password list.txt").risk)
    }

    @Test fun dangerBeatsSafeWhenBothMatch() {
        // .tmp biasanya AMAN, tetapi di folder databases harus tetap BERISIKO
        assertEquals(RiskLevel.BERISIKO, ctx("$root/Android/data/com.app/databases/journal.tmp").risk)
        // file di folder cache aplikasi yang ternyata database: BERISIKO
        assertEquals(RiskLevel.BERISIKO, ctx("$root/Android/data/com.app/cache/state.db").risk)
    }

    @Test fun junkIsSafe() {
        assertEquals(RiskLevel.AMAN, ctx("$root/Download/file.crdownload").risk)
        assertEquals(RiskLevel.AMAN, ctx("$root/Documents/~\$draft.docx").risk)
        assertEquals(RiskLevel.AMAN, ctx("$root/Documents/old.log").risk)
        assertEquals(RiskLevel.AMAN, ctx("$root/DCIM/.thumbnails/123.jpg").risk)
        assertEquals(RiskLevel.AMAN, ctx("$root/DCIM/.thumbdata3-1967290299").risk)
        assertEquals(RiskLevel.AMAN, ctx("$root/Android/data/com.app/cache/img.png").risk)
        assertEquals(RiskLevel.AMAN, ctx("$root/Documents/empty", kind = "emptydir", isDir = true).risk)
        assertEquals(RiskLevel.AMAN, ctx("com.some.app", kind = "appcache").risk)
    }

    @Test fun specificSafeRuleBeatsGenericUserMediaRule() {
        // thumbnail .jpg: cocok "foto pribadi" (umum) dan "thumbnail" (spesifik) -> AMAN
        assertEquals(RiskLevel.AMAN, ctx("$root/DCIM/.thumbnails/1.jpg").risk)
    }

    @Test fun userContentIsCareful() {
        assertEquals(RiskLevel.HATI_HATI, ctx("$root/DCIM/Camera/IMG_1.jpg").risk)
        assertEquals(RiskLevel.HATI_HATI, ctx("$root/Movies/clip.mp4").risk)
        assertEquals(RiskLevel.HATI_HATI, ctx("$root/Documents/laporan.pdf").risk)
        assertEquals(RiskLevel.HATI_HATI, ctx("$root/Download/data.zip").risk)
    }

    @Test fun apkDependsOnInstallState() {
        assertEquals(RiskLevel.AMAN, ctx("$root/Download/a.apk", apk = true).risk)
        assertEquals(RiskLevel.HATI_HATI, ctx("$root/Download/a.apk", apk = false).risk)
    }

    @Test fun leftoverAndSocialKinds() {
        assertEquals(RiskLevel.HATI_HATI, ctx("$root/com.gone.app", kind = "leftover", isDir = true, uninstalled = true).risk)
        assertEquals(RiskLevel.AMAN, ctx("/WhatsApp/Media/.Statuses/a.mp4", kind = "social-status", owner = "com.whatsapp").risk)
        assertEquals(RiskLevel.HATI_HATI, ctx("/WhatsApp/Media/Sent/a.jpg", kind = "social-sent", owner = "com.whatsapp").risk)
        assertEquals(RiskLevel.HATI_HATI, ctx("/x/a.opus", kind = "social-voice", owner = "com.whatsapp").risk)
        assertEquals(RiskLevel.HATI_HATI, ctx("/x/a.jpg", kind = "social-old", owner = "org.telegram.messenger").risk)
    }

    @Test fun unknownFallsBackToCareful() {
        val v = ctx("$root/Misc/file.xyz")
        assertEquals(RiskLevel.HATI_HATI, v.risk)
        assertEquals("default", v.ruleId)
    }

    @Test fun ownerDetection() {
        assertEquals("com.foo", RuleEngine.ownerOf("$root/Android/data/com.foo/files/a"))
        assertEquals("com.foo", RuleEngine.ownerOf("$root/Android/media/com.foo/x"))
        assertEquals("com.foo.bar", RuleEngine.ownerOf("$root/com.foo.bar/x"))
        assertEquals(null, RuleEngine.ownerOf("$root/DCIM/a.jpg"))
    }

    @Test fun ageAndSizeConditions() {
        val e = RuleJson.parse(
            """{"default":{"risk":"HATI_HATI","reason":"r","impact":"i"},"rules":[
               {"id":"old","risk":"AMAN","reason":"r","impact":"i","ext":["bak"],"minAgeDays":30,"minSizeBytes":100}]}"""
        )
        assertEquals(RiskLevel.AMAN, e.evaluate(FileContext("/a.bak", sizeBytes = 100, ageDays = 30)).risk)
        assertEquals(RiskLevel.HATI_HATI, e.evaluate(FileContext("/a.bak", sizeBytes = 100, ageDays = 29)).risk)
        assertEquals(RiskLevel.HATI_HATI, e.evaluate(FileContext("/a.bak", sizeBytes = 99, ageDays = 90)).risk)
    }

    @Test fun invalidJsonThrows() {
        var failed = false
        try { RuleJson.parse("{ not json") } catch (_: Exception) { failed = true }
        assertTrue(failed)
        assertNotNull(RuleEngine.SAFE_FALLBACK)
    }
}
