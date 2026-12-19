package com.cleanguard.app.tools

import com.cleanguard.app.tools.core.*
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.crypto.KeyGenerator

class ToolsLogicTest {
    private val good = HealthInput(0.5f, 0, 0.5f, 30f, true, true)

    @Test fun perfectAndUnknownJunk() {
        assertEquals(100, HealthScore.compute(good).score)
        assertEquals(100, HealthScore.compute(good.copy(junkBytes = null)).score)
    }

    @Test fun penaltiesGiveAdvice() {
        val r = HealthScore.compute(good.copy(storageFreeFraction = 0f, blockerOn = false))
        assertEquals(55, r.score)
        assertEquals(listOf(HealthFix.STORAGE, HealthFix.BLOCKER), r.parts.filter { it.advice != null }.map { it.fix })
    }

    @Test fun zipSlipRejected() {
        for (bad in listOf("../x", "a/../../x", "/etc/passwd", "a\\..\\b", "C:/x", "", "."))
            assertNull(bad, ZipGuard.safeSegments(bad))
        assertEquals(listOf("a", "b.txt"), ZipGuard.safeSegments("a/./b.txt"))
    }

    @Test fun savingsAndPhotoKind() {
        assertEquals(Savings(75, 75), savings(100, 25))
        assertEquals(-50, savings(100, 150).percent)
        assertEquals(PhotoKind.SCREENSHOT, classifyPhoto("/s/Pictures/Screenshots/a.png"))
        assertEquals(PhotoKind.FORWARDED, classifyPhoto("/s/x/IMG-20250101-WA0003.jpg"))
        assertEquals(PhotoKind.OTHER, classifyPhoto("/s/DCIM/IMG_1.jpg"))
    }

    private val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    private fun seal(data: ByteArray) = ByteArrayOutputStream().also { VaultCrypto.encrypt(key, ByteArrayInputStream(data), it) }.toByteArray()
    private fun open(data: ByteArray) = ByteArrayOutputStream().also { VaultCrypto.decrypt(key, ByteArrayInputStream(data), it) }.toByteArray()

    @Test fun vaultRoundTrip() {
        for (size in listOf(0, 1, 1 shl 20, (2 shl 20) + 7)) {
            val data = ByteArray(size) { (it * 31).toByte() }
            assertArrayEquals(data, open(seal(data)))
        }
    }

    @Test fun vaultDetectsTamperingAndTruncation() {
        val sealed = seal(ByteArray((1 shl 20) + 100))
        val flipped = sealed.copyOf().also { it[100] = (it[100] + 1).toByte() }
        assertThrows(Exception::class.java) { open(flipped) }
        assertThrows(Exception::class.java) { open(sealed.copyOf(sealed.size - 120)) }
    }
}
