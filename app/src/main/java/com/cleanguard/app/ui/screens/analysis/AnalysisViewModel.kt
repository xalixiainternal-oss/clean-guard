package com.cleanguard.app.ui.screens.analysis

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cleanguard.app.data.DeviceStatsRepository
import com.cleanguard.app.data.ScanRepository
import com.cleanguard.app.data.scan.AppInventory
import com.cleanguard.app.data.scan.FileKind
import com.cleanguard.app.model.AppInfo
import com.cleanguard.app.model.DeviceStats
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class AnalysisUi(
    val loading: Boolean = false,
    val kinds: List<Pair<FileKind, Long>> = emptyList(),
    val apps: List<AppInfo> = emptyList(),
)

@HiltViewModel
class AnalysisViewModel @Inject constructor(
    private val repo: ScanRepository,
    private val inventory: AppInventory,
    stats: DeviceStatsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(AnalysisUi())
    val state: StateFlow<AnalysisUi> = _state.asStateFlow()
    val device: StateFlow<DeviceStats?> = stats.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun hasUsage() = inventory.hasUsageAccess()

    fun load(hasFiles: Boolean, hasUsage: Boolean) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            if (hasFiles) {
                val idx = repo.index(false)
                val sums = HashMap<FileKind, Long>()
                for (f in idx.files) sums.merge(FileKind.of(f.ext), f.size, Long::plus)
                _state.update { s -> s.copy(kinds = sums.entries.sortedByDescending { it.value }.map { it.key to it.value }) }
            }
            if (hasUsage) {
                val apps = inventory.load(force = true).filter { it.sizeKnown }.sortedByDescending { it.totalBytes }.take(10)
                _state.update { it.copy(apps = apps) }
            }
            _state.update { it.copy(loading = false) }
        }
    }
}
