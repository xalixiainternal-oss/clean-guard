package com.cleanguard.app.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.cleanguard.app.model.FileEntry
import com.cleanguard.app.ui.motion.staggerIn
import com.cleanguard.app.ui.motion.swipeToAct
import com.cleanguard.app.ui.theme.LocalNeoColors
import com.cleanguard.app.ui.theme.NeoTokens
import com.cleanguard.app.util.formatBytes
import com.cleanguard.app.util.formatDate
import com.cleanguard.app.util.relPath
import java.io.File

private val IMG = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")

@Composable
fun FileRow(
    file: FileEntry,
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    extra: String? = null,
    index: Int = 0,
) {
    val c = LocalNeoColors.current
    Row(modifier.fillMaxWidth().staggerIn(index).swipeToAct(onSwipeRight = onToggle), verticalAlignment = Alignment.CenterVertically) {
        NeoCheckbox(checked, { onToggle() }, color = c.surface, contentDescription = "Pilih ${file.name}")
        if (file.ext in IMG) {
            val shape = RoundedCornerShape(6.dp)
            AsyncImage(
                model = File(file.path),
                contentDescription = file.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.padding(end = 8.dp).size(52.dp).clip(shape).border(2.dp, c.ink, shape),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(file.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(relPath(file.path), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                formatDate(file.modified) + (extra?.let { " · $it" } ?: ""),
                style = MaterialTheme.typography.labelSmall,
            )
        }
        Text(formatBytes(file.size), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
    }
}
