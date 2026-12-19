package com.cleanguard.app.data.scan

import com.cleanguard.app.ui.theme.Accent

enum class FileKind(val label: String, val accent: Accent, val exts: Set<String>) {
    GAMBAR("Gambar", Accent.SKY, setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "heif", "bmp")),
    VIDEO("Video", Accent.LAVENDER, setOf("mp4", "mkv", "mov", "avi", "3gp", "webm", "m4v")),
    AUDIO("Audio", Accent.MINT, setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus", "amr")),
    DOKUMEN("Dokumen", Accent.YELLOW, setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "epub", "csv", "odt")),
    APLIKASI("Aplikasi (APK)", Accent.ORANGE, setOf("apk", "xapk", "apks")),
    ARSIP("Arsip", Accent.LIME, setOf("zip", "rar", "7z", "tar", "gz")),
    LAINNYA("Lainnya", Accent.INDIGO, emptySet());

    companion object {
        fun of(ext: String): FileKind = entries.firstOrNull { ext in it.exts } ?: LAINNYA
    }
}
