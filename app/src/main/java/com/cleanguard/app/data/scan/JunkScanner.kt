package com.cleanguard.app.data.scan

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.cleanguard.app.model.CleanCategory
import com.cleanguard.app.model.CleanItem
import com.cleanguard.app.model.FileEntry
import com.cleanguard.app.model.ItemAction
import com.cleanguard.app.risk.FileContext
import com.cleanguard.app.risk.RiskRules
import com.cleanguard.app.risk.RuleEngine
import com.cleanguard.app.risk.RiskEngineProvider
import com.cleanguard.app.ui.theme.Accent
import java.io.File

class JunkScanner(private val ctx: Context, private val engine: RuleEngine) {
    private val pm: PackageManager = ctx.packageManager
    private val now = System.currentTimeMillis()

    fun scan(index: StorageIndex, appCache: List<CleanItem>): List<CleanCategory> {
        val root = StorageIndexer.root()
        val rootPath = root.absolutePath
        val temp = ArrayList<CleanItem>()
        val logs = ArrayList<CleanItem>()
        val thumbs = ArrayList<CleanItem>()
        val apks = ArrayList<CleanItem>()
        val topSizes = HashMap<String, Long>()

        for (e in index.files) {
            when {
                RiskRules.isThumb(e) -> thumbs += fileItem("thumb", e)
                RiskRules.isTemp(e) -> temp += fileItem("temp", e)
                RiskRules.isLog(e) -> logs += fileItem("log", e)
                e.ext == "apk" && apks.size < 150 -> apks += apkItem(e)
            }
            val rel = e.path.removePrefix("$rootPath/")
            if (rel.contains('/')) {
                val top = rel.substringBefore('/')
                if (RiskRules.looksLikePackage(top)) topSizes.merge(top, e.size, Long::plus)
            }
        }

        val empty = index.emptyDirs.take(500).map {
            val v = engine.evaluate(FileContext(path = it, isDir = true, kind = "emptydir"))
            CleanItem("empty:$it", it.substringAfterLast('/'), 0L, v.risk, v.reason, v.impact, ItemAction.DELETE_FILE, it)
        }

        val leftover = ArrayList<CleanItem>()
        for ((name, size) in topSizes) {
            if (!isInstalled(name)) leftover += leftoverItem(File(root, name), size)
        }
        for (sub in listOf("Android/data", "Android/obb", "Android/media")) {
            File(root, sub).listFiles()?.forEach { dir ->
                if (dir.isDirectory && RiskRules.looksLikePackage(dir.name) && !isInstalled(dir.name)) {
                    leftover += leftoverItem(dir, dirSize(dir))
                }
            }
        }

        fun cap(l: List<CleanItem>) = l.sortedByDescending { it.sizeBytes }.take(500)
        return listOf(
            CleanCategory("cache", "Cache Aplikasi", "Cache per aplikasi (dibuka lewat pengaturan sistem)", Accent.SKY, cap(appCache)),
            CleanCategory("temp", "Berkas Sementara", "File .tmp, .part, .crdownload", Accent.LIME, cap(temp)),
            CleanCategory("thumb", "Cache Thumbnail", "Gambar mini galeri", Accent.LAVENDER, cap(thumbs)),
            CleanCategory("log", "Log", "File .log lama", Accent.ORANGE, cap(logs)),
            CleanCategory("apk", "APK Sisa Instalasi", "Installer di penyimpanan", Accent.YELLOW, cap(apks)),
            CleanCategory("empty", "Folder Kosong", "Folder tanpa isi", Accent.MINT, empty),
            CleanCategory("leftover", "Sisa Aplikasi Terhapus", "Folder milik aplikasi yang sudah di-uninstall", Accent.SKY, cap(leftover)),
        ).filter { it.items.isNotEmpty() }
    }

    private fun fileItem(prefix: String, e: FileEntry, apkInstalled: Boolean? = null): CleanItem {
        val v = engine.evaluate(FileContext(path = e.path, sizeBytes = e.size, ageDays = RiskEngineProvider.ageDays(e.modified, now), apkInstalled = apkInstalled))
        return CleanItem("$prefix:${e.path}", e.name, e.size, v.risk, v.reason, v.impact, ItemAction.DELETE_FILE, e.path, e.modified)
    }

    private fun apkItem(e: FileEntry): CleanItem = fileItem("apk", e, apkInstalledState(e.path))

    /** true bila versi yang terpasang >= versi APK; false bila belum terpasang atau lebih lama. */
    @Suppress("DEPRECATION")
    private fun apkInstalledState(path: String): Boolean {
        val info = try { pm.getPackageArchiveInfo(path, 0) } catch (_: Exception) { null } ?: return false
        val apkVersion = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
        return try {
            val inst = pm.getPackageInfo(info.packageName, 0)
            val instVersion = if (Build.VERSION.SDK_INT >= 28) inst.longVersionCode else inst.versionCode.toLong()
            instVersion >= apkVersion
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    private fun leftoverItem(dir: File, size: Long): CleanItem {
        val v = engine.evaluate(FileContext(path = dir.absolutePath, sizeBytes = size, isDir = true, kind = "leftover", ownerUninstalled = true))
        return CleanItem("leftover:${dir.absolutePath}", dir.name, size, v.risk, v.reason, v.impact, ItemAction.DELETE_FILE, dir.absolutePath, dir.lastModified())
    }

    private fun isInstalled(pkg: String): Boolean = try {
        pm.getPackageInfo(pkg, 0); true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    private fun dirSize(dir: File): Long {
        var total = 0L
        val stack = kotlin.collections.ArrayDeque<File>()
        stack.add(dir)
        while (stack.isNotEmpty()) {
            val d = stack.removeLast()
            d.listFiles()?.forEach { if (it.isDirectory) stack.add(it) else total += it.length() }
        }
        return total
    }
}
