package com.cleanguard.app.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import com.cleanguard.app.ui.theme.Accent
import com.cleanguard.app.ui.theme.RiskLevel

/** Data realtime dari perangkat. */
@Immutable
data class DeviceStats(
    val storageTotalBytes: Long,
    val storageFreeBytes: Long,
    val ramTotalBytes: Long,
    val ramAvailBytes: Long,
    val batteryPercent: Int,
    val batteryTempC: Float,
    val charging: Boolean,
    val batteryHealthy: Boolean = true,
) {
    val storageUsedBytes: Long get() = (storageTotalBytes - storageFreeBytes).coerceAtLeast(0)
    val storageUsedFraction: Float
        get() = if (storageTotalBytes > 0) storageUsedBytes.toFloat() / storageTotalBytes else 0f
    val ramUsedBytes: Long get() = (ramTotalBytes - ramAvailBytes).coerceAtLeast(0)
    val ramUsedFraction: Float
        get() = if (ramTotalBytes > 0) ramUsedBytes.toFloat() / ramTotalBytes else 0f
}

// ---- Model tampilan ----

@Immutable
data class RiskSummary(val level: RiskLevel, val description: String, val badge: String)

@Immutable
data class ToolEntry(val title: String, val icon: ImageVector, val accent: Accent, val route: String)
