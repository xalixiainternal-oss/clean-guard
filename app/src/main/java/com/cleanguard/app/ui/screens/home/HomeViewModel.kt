package com.cleanguard.app.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cleanguard.app.data.CleanExecutor
import com.cleanguard.app.data.DeviceStatsRepository
import com.cleanguard.app.data.ScanRepository
import com.cleanguard.app.model.ScanResult
import com.cleanguard.app.model.DeviceStats
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    repo: DeviceStatsRepository,
    scanRepo: ScanRepository,
    private val executor: CleanExecutor,
) : ViewModel() {
    /** Hasil scan terakhir (null bila belum pernah dipindai). */
    val scan: StateFlow<ScanResult?> = scanRepo.result

    /** Realtime; polling berhenti 5 detik setelah layar tidak terlihat. */
    val stats: StateFlow<DeviceStats?> = repo.observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** "Bersihkan yang Aman Saja" dari Beranda: hanya item AMAN dari scan terakhir. */
    fun cleanSafe(onDone: (String) -> Unit) {
        viewModelScope.launch {
            val out = executor.cleanAllSafe("manual")
            onDone(if (out.deletedIds.isEmpty() && out.failed == 0) "Tidak ada item AMAN untuk dibersihkan." else out.summary())
        }
    }
}
