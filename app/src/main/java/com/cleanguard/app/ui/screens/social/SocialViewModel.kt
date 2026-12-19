package com.cleanguard.app.ui.screens.social

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cleanguard.app.data.CleanExecutor
import com.cleanguard.app.data.SettingsStore
import com.cleanguard.app.data.scan.SocialApp
import com.cleanguard.app.data.scan.SocialScanner
import com.cleanguard.app.model.CleanCategory
import com.cleanguard.app.risk.RiskEngineProvider
import com.cleanguard.app.ui.theme.RiskLevel
import com.cleanguard.app.util.formatBytes
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class SocialUi(
    val hasTree: Map<SocialApp, Boolean>,
    val scanning: SocialApp? = null,
    val cats: Map<SocialApp, List<CleanCategory>> = emptyMap(),
    val selected: Set<String> = emptySet(),
) {
    private val chosen get() = cats.values.flatten().flatMap { it.items }.filter { it.id in selected && it.deletableNow }
    val selectedBytes: Long get() = chosen.sumOf { it.sizeBytes }
    val selectedCount: Int get() = chosen.size
    val selectedRiskyCount: Int get() = chosen.count { it.risk == RiskLevel.BERISIKO }
    val selectedAmanCount: Int get() = chosen.count { it.risk == RiskLevel.AMAN }
}

@HiltViewModel
class SocialViewModel @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val settings: SettingsStore,
    private val executor: CleanExecutor,
    private val risk: RiskEngineProvider,
) : ViewModel() {
    private val scanner by lazy { SocialScanner(ctx, risk.engine) }
    val quarantineSafe: StateFlow<Boolean> = settings.quarantineSafe
    private val _state = MutableStateFlow(SocialUi(SocialApp.entries.associateWith { settings.socialTree(it.key) != null }))
    val state: StateFlow<SocialUi> = _state.asStateFlow()
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events

    fun onPicked(app: SocialApp, uri: Uri) {
        try {
            ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        } catch (_: Exception) {
        }
        settings.setSocialTree(app.key, uri.toString())
        _state.update { it.copy(hasTree = it.hasTree + (app to true)) }
        scan(app)
    }

    fun scan(app: SocialApp) {
        val tree = settings.socialTree(app.key)?.let { Uri.parse(it) } ?: return
        viewModelScope.launch {
            _state.update { it.copy(scanning = app) }
            try {
                val cats = scanner.scan(app, tree).map { it.copy(id = "${app.key}-${it.id}") }
                _state.update { s ->
                    s.copy(
                        cats = s.cats + (app to cats),
                        selected = s.selected + cats.flatMap { it.items }.filter { it.autoSelectable }.map { it.id },
                    )
                }
                if (cats.isEmpty()) _events.tryEmit("Tidak ada yang ditemukan di folder ${app.title} yang dipilih.")
            } catch (e: Exception) {
                settings.setSocialTree(app.key, null)
                _state.update { it.copy(hasTree = it.hasTree + (app to false)) }
                _events.tryEmit("Folder tidak bisa dibaca lagi. Pilih ulang folder ${app.title}.")
            } finally {
                _state.update { it.copy(scanning = null) }
            }
        }
    }

    fun toggleItem(id: String) = _state.update { it.copy(selected = if (id in it.selected) it.selected - id else it.selected + id) }

    fun toggleCategory(catId: String) {
        val ids = _state.value.cats.values.flatten().firstOrNull { it.id == catId }?.items?.filter { it.bulkSelectable }?.map { it.id } ?: return
        _state.update { s -> s.copy(selected = if (ids.all { it in s.selected }) s.selected - ids.toSet() else s.selected + ids) }
    }

    fun cleanSelected() {
        val items = _state.value.cats.values.flatten().flatMap { it.items }.filter { it.id in _state.value.selected && it.deletableNow }
        if (items.isEmpty()) return
        viewModelScope.launch {
            val out = executor.clean(items, "manual")
            _state.update { s ->
                s.copy(
                    cats = s.cats.mapValues { (_, cs) -> cs.map { c -> c.copy(items = c.items.filter { it.id !in out.deletedIds }) }.filter { it.items.isNotEmpty() } },
                    selected = s.selected - out.deletedIds,
                )
            }
            _events.tryEmit(out.summary())
        }
    }
}
