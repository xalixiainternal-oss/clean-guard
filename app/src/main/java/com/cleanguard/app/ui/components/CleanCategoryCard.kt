package com.cleanguard.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cleanguard.app.model.CleanCategory
import com.cleanguard.app.model.CleanItem
import com.cleanguard.app.model.ItemAction
import com.cleanguard.app.ui.theme.LocalNeoColors
import com.cleanguard.app.ui.theme.RiskLevel
import com.cleanguard.app.util.formatBytes

private const val MAX_SHOWN = 30

/** Kartu kategori hasil scan: centang kategori, expand untuk item + label risiko + alasan + dampak. */
@Composable
fun CleanCategoryCard(
    cat: CleanCategory,
    selected: Set<String>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleCategory: () -> Unit,
    onToggleItem: (String) -> Unit,
    onItemAction: (CleanItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalNeoColors.current
    val selectable = cat.items.filter { it.bulkSelectable }
    val allOn = selectable.isNotEmpty() && selectable.all { it.id in selected }
    NeoCard(modifier.fillMaxWidth(), color = c.accent(cat.accent), onClick = onToggleExpand) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selectable.isNotEmpty()) {
                NeoCheckbox(allOn, { onToggleCategory() }, color = c.surface, contentDescription = "Pilih semua item aman di ${cat.name}")
            } else {
                Box(Modifier.size(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(cat.name.uppercase(), style = MaterialTheme.typography.titleMedium)
                Text(cat.description, style = MaterialTheme.typography.bodySmall)
            }
            Text(formatBytes(cat.sizeBytes), style = MaterialTheme.typography.titleMedium)
        }
        if (expanded) {
            cat.items.take(MAX_SHOWN).forEach { item ->
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(2.dp).background(c.ink))
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.Top) {
                    when {
                        item.action == ItemAction.OPEN_APP_SETTINGS -> Box(Modifier.size(12.dp))
                        else -> NeoCheckbox(
                            item.id in selected, { onToggleItem(item.id) },
                            color = if (item.risk == RiskLevel.BERISIKO) c.red else c.surface,
                            contentDescription = "Pilih ${item.name}",
                        )
                    }
                    Column(Modifier.weight(1f).padding(top = 6.dp)) {
                        Text(item.name, style = MaterialTheme.typography.titleSmall)
                        Text("Alasan: ${item.reason}", style = MaterialTheme.typography.bodySmall)
                        Text("Dampak: ${item.impact}", style = MaterialTheme.typography.bodySmall)
                        if (item.risk == RiskLevel.BERISIKO) Text("Dipilih manual, butuh konfirmasi dua langkah.", style = MaterialTheme.typography.labelSmall)
                    }
                    Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(top = 6.dp)) {
                        Text(formatBytes(item.sizeBytes), style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(4.dp))
                        NeoBadge(item.risk.label, c.risk(item.risk))
                        if (item.action == ItemAction.OPEN_APP_SETTINGS) {
                            Spacer(Modifier.height(6.dp))
                            NeoChip("BUKA", c.surface, onClick = { onItemAction(item) })
                        }
                    }
                }
            }
            if (cat.items.size > MAX_SHOWN) {
                Spacer(Modifier.height(8.dp))
                Text("+ ${cat.items.size - MAX_SHOWN} item lain (hanya yang terbesar ditampilkan)", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
