package com.cleanguard.app.data.scan

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.cleanguard.app.model.CleanCategory
import com.cleanguard.app.model.CleanItem
import com.cleanguard.app.model.ItemAction
import com.cleanguard.app.risk.FileContext
import com.cleanguard.app.risk.RuleEngine
import com.cleanguard.app.ui.theme.Accent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

enum class SocialApp(val key: String, val title: String, val hint: String, val pkg: String) {
    WHATSAPP("whatsapp", "WhatsApp", "Android/media/com.whatsapp/WhatsApp/Media", "com.whatsapp"),
    TELEGRAM("telegram", "Telegram", "Android/media/org.telegram.messenger/Telegram", "org.telegram.messenger"),
}

/**
 * Memindai folder yang DIPILIH pengguna lewat SAF (OpenDocumentTree). Tidak ada akses di luar folder itu.
 * Database dan backup chat tidak pernah ditampilkan.
 */
class SocialScanner(private val ctx: Context, private val engine: RuleEngine) {
    private val day = 24L * 60 * 60 * 1000

    suspend fun scan(app: SocialApp, tree: Uri): List<CleanCategory> = withContext(Dispatchers.IO) {
        val status = ArrayList<CleanItem>()
        val sent = ArrayList<CleanItem>()
        val voice = ArrayList<CleanItem>()
        val old = ArrayList<CleanItem>()
        val now = System.currentTimeMillis()

        walk(tree, DocumentsContract.getTreeDocumentId(tree), emptyList()) { segs, docId, parentId, mime, name, size, modified ->
            val s = segs.map { it.lowercase() }
            val uri = DocumentsContract.buildDocumentUriUsingTree(tree, docId).toString()
            val age = now - modified
            val kind = when {
                s.any { it == ".statuses" } -> "social-status"
                s.any { it == "sent" } -> "social-sent"
                s.any { it.contains("voice notes") } && age > 90 * day -> "social-voice"
                s.any { it == "databases" || it == "backups" } -> null
                app == SocialApp.WHATSAPP && s.any { it.startsWith("whatsapp ") } && age > 180 * day -> "social-old"
                app == SocialApp.TELEGRAM && s.any { it.startsWith("telegram ") } && age > 90 * day -> "social-old"
                else -> null
            }
            if (kind != null) {
                val fake = "/" + (segs + name).joinToString("/")
                val v = engine.evaluate(FileContext(path = fake, sizeBytes = size, ageDays = (age / day).toInt(), kind = kind, owner = app.pkg))
                val ci = CleanItem("doc:$uri", name, size, v.risk, v.reason, v.impact, ItemAction.DELETE_DOCUMENT, uri, modified, "$tree|$parentId|$mime")
                when (kind) {
                    "social-status" -> status += ci
                    "social-sent" -> sent += ci
                    "social-voice" -> voice += ci
                    else -> old += ci
                }
            }
        }
        fun cap(l: List<CleanItem>) = l.sortedByDescending { it.sizeBytes }.take(500)
        listOf(
            CleanCategory("soc-status", "Status Tersimpan", "Aman dihapus", Accent.LIME, cap(status)),
            CleanCategory("soc-sent", "Media Terkirim", "Hati-hati: mungkin salinan satu-satunya", Accent.YELLOW, cap(sent)),
            CleanCategory("soc-voice", "Voice Note Lama", "Lebih dari 90 hari", Accent.LAVENDER, cap(voice)),
            CleanCategory("soc-old", "Media Diterima Lama", "Foto, video, dokumen lama", Accent.SKY, cap(old)),
        ).filter { it.items.isNotEmpty() }
    }

    private suspend fun walk(
        tree: Uri,
        rootDocId: String,
        rootSegs: List<String>,
        onFile: (segs: List<String>, docId: String, parentId: String, mime: String, name: String, size: Long, modified: Long) -> Unit,
    ) {
        val stack = kotlin.collections.ArrayDeque<Pair<String, List<String>>>()
        stack.add(rootDocId to rootSegs)
        val cols = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        var visited = 0
        while (stack.isNotEmpty()) {
            val (docId, segs) = stack.removeLast()
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
            val dirs = ArrayList<Pair<String, List<String>>>()
            ctx.contentResolver.query(children, cols, null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0)
                    val name = c.getString(1) ?: continue
                    val mime = c.getString(2)
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) dirs += id to (segs + name)
                    else onFile(segs, id, docId, mime ?: "application/octet-stream", name, if (c.isNull(3)) 0L else c.getLong(3), if (c.isNull(4)) 0L else c.getLong(4))
                }
            }
            stack.addAll(dirs)
            if (++visited % 50 == 0) kotlinx.coroutines.currentCoroutineContext().ensureActive()
        }
    }
}
