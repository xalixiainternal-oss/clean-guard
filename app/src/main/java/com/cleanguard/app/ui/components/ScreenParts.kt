package com.cleanguard.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cleanguard.app.ui.motion.LocalMotion
import com.cleanguard.app.ui.motion.MotionSetting
import com.cleanguard.app.ui.theme.LocalNeoColors
import com.cleanguard.app.util.formatBytes

/** Kerangka layar turunan: top bar + daftar, memakai komponen neobrutalism yang sama. */
@Composable
fun SubScreen(
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
    content: LazyListScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        NeoTopBar(title, subtitle = subtitle, onBack = onBack)
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
}

@Composable
fun BusyCard(text: String, detail: String? = null, modifier: Modifier = Modifier) {
    val c = LocalNeoColors.current
    val t = rememberInfiniteTransition(label = "busy")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Reverse), label = "busyP")
    NeoCard(modifier.fillMaxWidth(), color = c.sky) {
        Text(text.uppercase(), style = MaterialTheme.typography.titleMedium)
        if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(10.dp))
        NeoProgressBar(if (LocalMotion.current == MotionSetting.OFF) 0.5f else p, color = c.surface, height = 16.dp)
    }
}

@Composable
fun QuarantineActionCard(selectedCount: Int, selectedBytes: Long, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalNeoColors.current
    NeoCard(modifier.fillMaxWidth(), color = c.lavender) {
        Text("$selectedCount DIPILIH · ${formatBytes(selectedBytes)}", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(
            "Dipindah ke Karantina dan bisa dipulihkan 7 hari. Ruang baru benar-benar bebas setelah 7 hari atau saat karantina dikosongkan.",
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(10.dp))
        NeoButton("Pindah ke karantina", onClick, Modifier.fillMaxWidth(), color = c.surface, enabled = selectedCount > 0)
    }
}
