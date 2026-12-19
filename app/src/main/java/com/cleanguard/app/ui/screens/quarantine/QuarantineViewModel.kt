package com.cleanguard.app.ui.screens.quarantine

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cleanguard.app.data.SettingsStore
import com.cleanguard.app.data.db.QuarantineEntry
import com.cleanguard.app.data.quarantine.QuarantineRepository
import com.cleanguard.app.util.formatBytes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class QuarantineViewModel @Inject constructor(
    private val repo: QuarantineRepository,
    private val settings: SettingsStore,
) : ViewModel() {
    val entries: StateFlow<List<QuarantineEntry>> = repo.entries.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val quarantineSafe: StateFlow<Boolean> = settings.quarantineSafe
    private val _selected = MutableStateFlow<Set<Long>>(emptySet())
    val selected: StateFlow<Set<Long>> = _selected.asStateFlow()
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events

    init { viewModelScope.launch { repo.purgeExpired() } }

    fun toggle(id: Long) = _selected.update { if (id in it) it - id else it + id }
    fun selectAll() = _selected.update { s -> val all = entries.value.map { it.id }.toSet(); if (s.containsAll(all)) emptySet() else all }
    fun setQuarantineSafe(v: Boolean) = settings.setQuarantineSafe(v)

    fun restoreSelected() {
        val ids = _selected.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val r = repo.restore(ids)
            _selected.value = emptySet()
            _events.tryEmit("${r.restored} item dipulihkan." + if (r.failed > 0) " ${r.failed} gagal (cek izin akses file atau folder asal)." else "")
        }
    }

    fun deleteSelectedNow() {
        val ids = _selected.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val (n, bytes) = repo.deleteNow(ids)
            _selected.value = emptySet()
            _events.tryEmit("$n item dihapus permanen (${formatBytes(bytes)} bebas).")
        }
    }
}
