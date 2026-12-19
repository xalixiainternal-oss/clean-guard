package com.cleanguard.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.cleanguard.app.ui.theme.LocalNeoColors

@Composable
fun NeoDialog(
    onDismissRequest: () -> Unit,
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    dismissText: String? = "Batal",
    confirmEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalNeoColors.current
    Dialog(onDismissRequest = onDismissRequest) {
        Box(Modifier.padding(end = 4.dp, bottom = 4.dp)) {
            NeoCard(Modifier.fillMaxWidth()) {
                Text(title.uppercase(), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                content()
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (dismissText != null) {
                        NeoButton(dismissText, onDismissRequest, Modifier.weight(1f), color = c.surface)
                    }
                    NeoButton(confirmText, onConfirm, Modifier.weight(1f), color = c.mint, enabled = confirmEnabled)
                }
            }
        }
    }
}

@Composable
fun NeoSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    val c = LocalNeoColors.current
    SnackbarHost(hostState, modifier) { data ->
        Box(Modifier.padding(start = 16.dp, end = 20.dp, top = 8.dp, bottom = 12.dp)) {
            NeoCard(Modifier.fillMaxWidth(), color = c.yellow) {
                Text(data.visuals.message, style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}
