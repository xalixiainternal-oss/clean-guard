package com.cleanguard.app.ui.screens.apps

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cleanguard.app.data.scan.AppInventory
import com.cleanguard.app.model.AppInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class AppsUi(val loading: Boolean = false, val apps: List<AppInfo> = emptyList(), val selected: Set<String> = emptySet(), val tab: Int = 0)

@HiltViewModel
class AppsViewModel @Inject constructor(private val inventory: AppInventory) : ViewModel() {
    private val _state = MutableStateFlow(AppsUi())
    val state: StateFlow<AppsUi> = _state.asStateFlow()
    private val queue = kotlin.collections.ArrayDeque<String>()
    private val _requests = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val uninstallRequests: SharedFlow<String> = _requests

    fun hasUsage() = inventory.hasUsageAccess()

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            val apps = inventory.load(force = true)
            _state.update { it.copy(loading = false, apps = apps, selected = it.selected.filter { p -> apps.any { a -> a.pkg == p } }.toSet()) }
        }
    }

    fun setTab(t: Int) = _state.update { it.copy(tab = t) }
    fun toggle(pkg: String) = _state.update { it.copy(selected = if (pkg in it.selected) it.selected - pkg else it.selected + pkg) }

    /** Copot massal: satu per satu lewat dialog sistem Android (pengguna menyetujui tiap aplikasi). */
    fun startUninstall() {
        queue.clear()
        queue.addAll(_state.value.selected)
        next()
    }

    fun onUninstallResult() = next()

    private fun next() {
        val p = queue.removeFirstOrNull()
        if (p == null) load() else _requests.tryEmit(p)
    }
}
