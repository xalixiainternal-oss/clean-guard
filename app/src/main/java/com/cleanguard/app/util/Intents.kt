package com.cleanguard.app.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Alamat repo GitHub diisi saat build lewat gradle.properties: cleanguard.repo=https://github.com/USER/CleanGuard
 * Bila kosong, menu pembaruan dan kontak disembunyikan (lihat README).
 */
object AppLinks {
    private val repo: String get() = com.cleanguard.app.BuildConfig.REPO_URL.trimEnd('/')
    val configured: Boolean get() = repo.startsWith("https://")
    val releases: String get() = "$repo/releases"
    val issues: String get() = "$repo/issues"
}

fun Context.openUrl(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
    }
}

fun Context.shareText(text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
