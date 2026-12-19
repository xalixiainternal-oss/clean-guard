package com.cleanguard.app.ui.screens.tools

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.cleanguard.app.adblock.VpnController
import com.cleanguard.app.data.DeviceStatsRepository
import com.cleanguard.app.data.ScanRepository
import com.cleanguard.app.tools.core.*
import com.cleanguard.app.ui.components.*
import com.cleanguard.app.ui.navigation.Routes
import com.cleanguard.app.ui.theme.LocalNeoColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class HealthViewModel @Inject constructor(stats: DeviceStatsRepository, scan: ScanRepository) : ViewModel() {
    val health = combine(stats.observe(5_000L), scan.result, VpnController.status) { s, r, vpn ->
        HealthScore.compute(
            HealthInput(
                storageFreeFraction = 1f - s.storageUsedFraction,
                junkBytes = r?.deletableBytes,
                ramFreeFraction = 1f - s.ramUsedFraction,
                batteryTempC = s.batteryTempC,
                batteryHealthy = s.batteryHealthy,
                blockerOn = vpn.running,
            ),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

fun HealthFix.route(): String? = when (this) {
    HealthFix.STORAGE -> Routes.LARGE
    HealthFix.JUNK -> Routes.CLEANER
    HealthFix.RAM -> Routes.APPS
    HealthFix.BLOCKER -> Routes.ADBLOCK
    HealthFix.BATTERY -> null
}

@Composable
fun HealthScreen(onBack: () -> Unit, onOpen: (String) -> Unit, vm: HealthViewModel = hiltViewModel()) {
    val health by vm.health.collectAsStateWithLifecycle()
    val c = LocalNeoColors.current
    SubScreen("Skor Kesehatan", "DIHITUNG DARI DATA PERANGKAT", onBack) {
        val h = health
        if (h == null) item(key = "busy") { BusyCard("Menghitung") }
        else {
            item(key = "score") {
                NeoCard(Modifier.fillMaxWidth(), color = c.lime) {
                    Text("${h.score} / 100", style = MaterialTheme.typography.displayMedium)
                    Spacer(Modifier.height(8.dp))
                    NeoProgressBar(h.score / 100f, color = c.green)
                }
            }
            items(h.parts, key = { it.label }) { p ->
                NeoCard(Modifier.fillMaxWidth()) {
                    Text("${p.label.uppercase()} · ${p.points}/${p.max}", style = MaterialTheme.typography.titleSmall)
                    p.advice?.let { advice ->
                        Text(advice, style = MaterialTheme.typography.bodySmall)
                        p.fix.route()?.let { route ->
                            Spacer(Modifier.height(8.dp))
                            NeoButton("Perbaiki", { onOpen(route) }, Modifier.fillMaxWidth(), color = c.yellow)
                        }
                    }
                }
            }
        }
        item(key = "formula") {
            Text(
                "Rumus: penyimpanan 35 poin (penuh bila bebas >= 30%), sampah 20 (0 pada 2 GB; hanya bila sudah dipindai), " +
                    "RAM 15 (penuh bila bebas >= 35%), baterai 20 (penuh <= 35°C, 0 pada 45°C, separuh bila kondisi tidak sehat), " +
                    "pemblokir aktif 10. Skor = poin / maksimum x 100. Ini indikator kasar, bukan diagnosis perangkat.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
