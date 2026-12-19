package com.cleanguard.app.ui.screens.cleaner

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cleanguard.app.data.CleanExecutor
import com.cleanguard.app.data.ScanRepository
import com.cleanguard.app.data.SettingsStore
import com.cleanguard.app.data.db.CleanLog
import com.cleanguard.app.data.db.CleanLogDao
import com.cleanguard.app.data.quarantine.QuarantineRepository
import com.cleanguard.app.model.CleanCategory
import com.cleanguard.app.model.ItemAction
import com.cleanguard.app.ui.theme.RiskLevel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class CleanerUiState(
    val categories: List<CleanCategory> = emptyList(),
    val selected: Set<String> = emptySet(),
    val scanning: Boolean = false,
    val scannedFiles: Int = 0,
    val hasResult: Boolean = false,
    val quarantineSafe: Boolean = true,
) {
    val foundBytes: Long get() = categories.flatMap { it.items }.filter { it.action != ItemAction.OPEN_APP_SETTINGS }.sumOf { it.sizeBytes }
    private val chosen get() = categories.flatMap { it.items }.filter { it.id in selected && it.deletableNow }
    val selectedBytes: Long get() = chosen.sumOf { it.sizeBytes }
    val selectedCount: Int get() = chosen.size
    val selectedRiskyCount: Int get() = chosen.count { it.risk == RiskLevel.BERISIKO }
    val selectedHasSafeOnlyPermanent: Boolean get() = !quarantineSafe && chosen.any { it.risk == RiskLevel.AMAN }
}

@HiltViewModel
class CleanerViewModel @Inject constructor(
    private val repo: ScanRepository,
    private val executor: CleanExecutor,
    settings: SettingsStore,
    quarantineRepo: QuarantineRepository,
    logDao: CleanLogDao,
) : ViewModel() {
    private val selected = MutableStateFlow<Set<String>>(emptySet())
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events

    val state: StateFlow<CleanerUiState> =
        combine(repo.result, selected, repo.scanning, repo.scannedFiles, settings.quarantineSafe) { r, sel, scanning, n, qs ->
            CleanerUiState(r?.categories.orEmpty(), sel, scanning, n, r != null, qs)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CleanerUiState())

    val lastClean: StateFlow<CleanLog?> = logDao.observeLast().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** (jumlah item, ukuran) isi Karantina. */
    val quarantineInfo: StateFlow<Pair<Int, Long>> = quarantineRepo.entries
        .map { list -> list.size to list.sumOf { it.sizeBytes } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0 to 0L)

    fun scan() {
        if (repo.scanning.value) return
        viewModelScope.launch {
            val r = repo.scanJunk(force = true)
            selected.value = r.categories.flatMap { it.items }.filter { it.autoSelectable }.map { it.id }.toSet()
        }
    }

    fun toggleItem(id: String) = selected.update { if (id in it) it - id else it + id }

    /** Pilih-semua per kategori mengabaikan item BERISIKO (merah dipilih satu per satu). */
    fun toggleCategory(categoryId: String) {
        val ids = state.value.categories.firstOrNull { it.id == categoryId }?.items?.filter { it.bulkSelectable }?.map { it.id } ?: return
        selected.update { s -> if (ids.all { it in s }) s - ids.toSet() else s + ids }
    }

    fun cleanSelected() {
        val st = state.value
        val items = st.categories.flatMap { it.items }.filter { it.id in st.selected && it.deletableNow }
        if (items.isEmpty()) return
        viewModelScope.launch {
            val out = executor.clean(items, "manual")
            selected.update { it - out.deletedIds }
            _events.tryEmit(out.summary())
        }
    }

    /** Sekali tap: hanya item AMAN dari scan terakhir. */
    fun cleanSafeOnly() {
        viewModelScope.launch {
            val out = executor.cleanAllSafe("manual")
            selected.update { it - out.deletedIds }
            _events.tryEmit(if (out.deletedIds.isEmpty() && out.failed == 0) "Tidak ada item AMAN untuk dibersihkan." else out.summary())
        }
    }
}
