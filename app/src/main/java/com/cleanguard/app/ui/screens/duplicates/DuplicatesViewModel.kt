package com.cleanguard.app.ui.screens.duplicates

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cleanguard.app.data.CleanExecutor
import com.cleanguard.app.data.ScanRepository
import com.cleanguard.app.data.scan.BlurPhoto
import com.cleanguard.app.data.scan.DupGroup
import com.cleanguard.app.data.scan.DuplicateFinder
import com.cleanguard.app.data.scan.PhotoAnalyzer
import com.cleanguard.app.data.scan.SimilarGroup
import com.cleanguard.app.model.FileEntry
import com.cleanguard.app.risk.RiskEngineProvider
import com.cleanguard.app.ui.theme.RiskLevel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class DupUiState(
    val running: Boolean = false,
    val stage: String = "",
    val done: Int = 0,
    val total: Int = 0,
    val finished: Boolean = false,
    val exact: List<DupGroup> = emptyList(),
    val similar: List<SimilarGroup> = emptyList(),
    val blurry: List<BlurPhoto> = emptyList(),
    val selected: Set<String> = emptySet(),
    val tab: Int = 0,
    /** Non-null = dialog konfirmasi tampil; nilainya jumlah item BERISIKO terpilih. */
    val confirmRisky: Int? = null,
) {
    val allFiles: Map<String, FileEntry>
        get() = buildMap {
            exact.forEach { g -> g.files.forEach { put(it.path, it) } }
            similar.forEach { g -> g.files.forEach { put(it.path, it) } }
            blurry.forEach { put(it.file.path, it.file) }
        }
    val selectedBytes: Long get() = allFiles.let { m -> selected.sumOf { m[it]?.size ?: 0L } }
}

@HiltViewModel
class DuplicatesViewModel @Inject constructor(
    private val repo: ScanRepository,
    private val executor: CleanExecutor,
    private val risk: RiskEngineProvider,
) : ViewModel() {
    private val _state = MutableStateFlow(DupUiState())
    val state: StateFlow<DupUiState> = _state.asStateFlow()
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events
    private var job: Job? = null

    fun start(force: Boolean = false) {
        if (job?.isActive == true || (_state.value.finished && !force)) return
        job = viewModelScope.launch {
            _state.value = DupUiState(running = true, stage = "Membaca daftar file")
            val idx = repo.index(force)
            _state.update { it.copy(stage = "Mencari duplikat persis (ukuran, lalu SHA-256)") }
            val exact = DuplicateFinder.findExact(idx) { d, t -> _state.update { s -> s.copy(done = d, total = t) } }
            _state.update {
                it.copy(
                    exact = exact, done = 0, total = 0,
                    selected = exact.flatMap { g -> g.files.drop(1).map { f -> f.path } }.toSet(),
                    stage = "Menganalisis foto mirip dan buram",
                )
            }
            val report = PhotoAnalyzer.analyze(idx) { d, t -> _state.update { s -> s.copy(done = d, total = t) } }
            _state.update {
                it.copy(
                    similar = report.similar, blurry = report.blurry, running = false, finished = true,
                    selected = it.selected + report.similar.flatMap { g -> g.files.drop(1).map { f -> f.path } },
                )
            }
        }
    }

    /** Tidak pernah membiarkan semua salinan dalam satu grup terpilih sekaligus. */
    fun toggle(path: String) {
        val s = _state.value
        if (path !in s.selected) {
            val groups = s.exact.map { g -> g.files.map { it.path } } + s.similar.map { g -> g.files.map { it.path } }
            val wouldEmpty = groups.any { g -> path in g && g.filter { it != path }.all { it in s.selected } }
            if (wouldEmpty) { _events.tryEmit("Sisakan minimal satu salinan di tiap grup."); return }
        }
        _state.update { it.copy(selected = if (path in it.selected) it.selected - path else it.selected + path) }
    }

    fun setTab(t: Int) = _state.update { it.copy(tab = t) }

    fun requestDelete() {
        val s = _state.value
        if (s.selected.isEmpty()) return
        val risky = s.selected.count { p -> s.allFiles[p]?.let { risk.verdictFor(it).risk == RiskLevel.BERISIKO } == true }
        _state.update { it.copy(confirmRisky = risky) }
    }

    fun cancelDelete() = _state.update { it.copy(confirmRisky = null) }

    fun confirmDelete() {
        val s = _state.value
        _state.update { it.copy(confirmRisky = null) }
        val items = s.selected.mapNotNull { s.allFiles[it] }.map { risk.itemFor(it) }
        if (items.isEmpty()) return
        viewModelScope.launch {
            val out = executor.clean(items, "manual")
            val gone = out.deletedIds.map { it.removePrefix("file:") }.toSet()
            _state.update { st ->
                st.copy(
                    exact = st.exact.mapNotNull { g -> shrink(g.files, gone)?.let { f -> g.copy(id = f.first().path, files = f) } },
                    similar = st.similar.mapNotNull { g -> shrink(g.files, gone)?.let { f -> g.copy(id = f.first().path, files = f) } },
                    blurry = st.blurry.filter { it.file.path !in gone },
                    selected = st.selected - gone,
                )
            }
            _events.tryEmit(out.summary())
        }
    }

    private fun shrink(files: List<FileEntry>, gone: Set<String>): List<FileEntry>? =
        files.filter { it.path !in gone }.takeIf { it.size > 1 }
}
