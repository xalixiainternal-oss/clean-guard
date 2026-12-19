package com.cleanguard.app.ui.screens.adblock

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cleanguard.app.adblock.*
import com.cleanguard.app.adblock.core.*
import com.cleanguard.app.data.db.DnsStatDao
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class AppItem(val pkg: String, val label: String)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AdBlockViewModel @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val settings: AdBlockSettings,
    private val lists: BlocklistRepository,
    private val recorder: StatsRecorder,
    val log: DnsLog,
    dao: DnsStatDao,
) : ViewModel() {
    val config = settings.config
    val status = VpnController.status
    val counts = lists.counts

    val stats: StateFlow<StatSummary> = flow { while (true) { emit(LocalDate.now().toEpochDay()); delay(60_000) } }
        .distinctUntilChanged()
        .flatMapLatest { dao.observeDay(it) }
        .map { rows -> summarize(rows.map { StatRow(it.day, it.hour, it.pkg, it.category, it.blocked) }) }
        .map { s -> s.copy(perApp = s.perApp.take(5).map { (p, n) -> label(p) to n }) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), summarize(emptyList()))

    private val _apps = MutableStateFlow<List<AppItem>?>(null)
    val apps = _apps.asStateFlow()
    private val _updating = MutableStateFlow(false)
    val updating = _updating.asStateFlow()

    init { viewModelScope.launch { lists.load() } }

    private fun label(pkg: String): String = runCatching {
        ctx.packageManager.getApplicationInfo(pkg, 0).loadLabel(ctx.packageManager).toString()
    }.getOrDefault(pkg)

    fun loadApps() {
        if (_apps.value != null) return
        viewModelScope.launch(Dispatchers.IO) {
            val pm = ctx.packageManager
            _apps.value = pm.getInstalledApplications(0)
                .filter { it.packageName != ctx.packageName && pm.checkPermission(Manifest.permission.INTERNET, it.packageName) == PackageManager.PERMISSION_GRANTED }
                .map { AppItem(it.packageName, it.loadLabel(pm).toString()) }
                .sortedBy { it.label.lowercase() }
        }
    }

    fun stop() = VpnController.stop(ctx)

    fun change(f: (AdConfig) -> AdConfig) = settings.change(f)

    fun toggleApp(pkg: String) = change { it.copy(apps = if (pkg in it.apps) it.apps - pkg else it.apps + pkg) }
    fun allow(domain: String) = change { it.copy(whitelist = it.whitelist + domain, custom = it.custom - domain) }
    fun block(domain: String) = change { it.copy(custom = it.custom + domain, whitelist = it.whitelist - domain) }

    fun togglePack(c: Category) {
        change { it.copy(packs = if (c in it.packs) it.packs - c else it.packs + c) }
        viewModelScope.launch { lists.load() }
    }

    fun update(onDone: (String) -> Unit) {
        if (_updating.value) return
        _updating.value = true
        viewModelScope.launch {
            try { onDone(lists.update()) } finally { _updating.value = false }
        }
    }

    fun setAutoUpdate(on: Boolean) {
        change { it.copy(autoUpdate = on) }
        ListUpdateWorker.schedule(ctx, on)
    }

    fun clearData() {
        log.clear()
        viewModelScope.launch(Dispatchers.IO) { recorder.clear() }
    }
}
