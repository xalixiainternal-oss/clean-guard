package com.cleanguard.app.ui.screens.large

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cleanguard.app.data.CleanExecutor
import com.cleanguard.app.data.ScanRepository
import com.cleanguard.app.model.FileEntry
import com.cleanguard.app.risk.RiskEngineProvider
import com.cleanguard.app.risk.Verdict
import com.cleanguard.app.ui.theme.RiskLevel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LargeUiState(
    val loading: Boolean = false,
    val files: List<FileEntry> = emptyList(),
    val selected: Set<String> = emptySet(),
    val loaded: Boolean = false,
    val confirmRisky: Int? = null,
)

@HiltViewModel
class LargeFilesViewModel @Inject constructor(
    private val repo: ScanRepository,
    private val executor: CleanExecutor,
    private val risk: RiskEngineProvider,
) : ViewModel() {
    private val _state = MutableStateFlow(LargeUiState())
    val state: StateFlow<LargeUiState> = _state.asStateFlow()
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events

    fun verdict(f: FileEntry): Verdict = risk.verdictFor(f)

    fun load() {
        if (_state.value.loading || _state.value.loaded) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            val idx = repo.index(false)
            val big = idx.files.filter { it.size >= MIN_BYTES }.sortedByDescending { it.size }.take(300)
            _state.update { it.copy(loading = false, loaded = true, files = big) }
        }
    }

    fun toggle(path: String) = _state.update { it.copy(selected = if (path in it.selected) it.selected - path else it.selected + path) }

    fun requestDelete() {
        val s = _state.value
        if (s.selected.isEmpty()) return
        val risky = s.files.count { it.path in s.selected && risk.verdictFor(it).risk == RiskLevel.BERISIKO }
        _state.update { it.copy(confirmRisky = risky) }
    }

    fun cancelDelete() = _state.update { it.copy(confirmRisky = null) }

    fun confirmDelete() {
        val s = _state.value
        _state.update { it.copy(confirmRisky = null) }
        val items = s.files.filter { it.path in s.selected }.map { risk.itemFor(it) }
        if (items.isEmpty()) return
        viewModelScope.launch {
            val out = executor.clean(items, "manual")
            val gone = out.deletedIds.map { it.removePrefix("file:") }.toSet()
            _state.update { it.copy(files = it.files.filter { f -> f.path !in gone }, selected = it.selected - gone) }
            _events.tryEmit(out.summary())
        }
    }

    companion object { const val MIN_BYTES = 20_000_000L }
}
