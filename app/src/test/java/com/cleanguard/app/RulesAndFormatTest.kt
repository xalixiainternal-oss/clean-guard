package com.cleanguard.app

import com.cleanguard.app.model.FileEntry
import com.cleanguard.app.risk.RiskRules
import com.cleanguard.app.util.formatBytes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesAndFormatTest {
    private fun f(path: String) = FileEntry(path, 1, 0)

    @Test fun tempAndLogDetection() {
        assertTrue(RiskRules.isTemp(f("/sdcard/Download/x.crdownload")))
        assertTrue(RiskRules.isTemp(f("/sdcard/Docs/~\$draft.docx")))
        assertFalse(RiskRules.isTemp(f("/sdcard/DCIM/IMG_1.jpg")))
        assertTrue(RiskRules.isLog(f("/sdcard/app/debug.LOG")))
    }

    @Test fun thumbnailDetection() {
        assertTrue(RiskRules.isThumb(f("/sdcard/DCIM/.thumbnails/1.jpg")))
        assertTrue(RiskRules.isThumb(f("/sdcard/DCIM/.thumbdata3-123")))
        assertFalse(RiskRules.isThumb(f("/sdcard/DCIM/photo.jpg")))
    }

    @Test fun packageLikeNames() {
        assertTrue(RiskRules.looksLikePackage("com.example.app"))
        assertFalse(RiskRules.looksLikePackage("Download"))
        assertFalse(RiskRules.looksLikePackage("My.Folder"))
    }

    @Test fun fileEntryExt() {
        assertEquals("jpg", f("/a/b/Photo.JPG").ext)
        assertEquals("", f("/a/b/noext").ext)
    }

    @Test fun bytesFormat() {
        assertEquals("999 B", formatBytes(999))
        assertEquals("5 MB", formatBytes(5_000_000))
        assertEquals("1,50 GB", formatBytes(1_500_000_000))
    }
}
