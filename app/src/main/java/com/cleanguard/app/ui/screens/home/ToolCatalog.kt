package com.cleanguard.app.ui.screens.home

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Widgets
import com.cleanguard.app.model.ToolEntry
import com.cleanguard.app.ui.navigation.Routes
import com.cleanguard.app.ui.theme.Accent

internal val toolCatalog = listOf(
    ToolEntry("Screenshot & Foto Sampah", Icons.Outlined.PhotoLibrary, Accent.SKY, Routes.JUNK_PHOTOS),
    ToolEntry("Kompres Foto & Video", Icons.Outlined.Compress, Accent.LAVENDER, Routes.COMPRESS),
    ToolEntry("Hapus Metadata Foto", Icons.Outlined.LocationOff, Accent.LIME, Routes.METADATA),
    ToolEntry("Brankas File Terkunci", Icons.Outlined.Lock, Accent.YELLOW, Routes.VAULT),
    ToolEntry("Penjelajah File", Icons.Outlined.FolderOpen, Accent.ORANGE, Routes.EXPLORER),
    ToolEntry("Pencari File Cepat", Icons.Outlined.Search, Accent.MINT, Routes.FINDER),
    ToolEntry("Data Internet per Aplikasi", Icons.Outlined.DataUsage, Accent.SKY, Routes.T_DATA),
    ToolEntry("Audit Izin & Privasi", Icons.Outlined.PrivacyTip, Accent.LAVENDER, Routes.T_AUDIT),
    ToolEntry("Aplikasi Mencurigakan", Icons.Outlined.BugReport, Accent.RED, Routes.T_SUSPICIOUS),
    ToolEntry("Notifikasi Berisik", Icons.Outlined.NotificationsActive, Accent.YELLOW, Routes.T_NOISY),
    ToolEntry("Kesehatan Baterai", Icons.Outlined.BatteryChargingFull, Accent.GREEN, Routes.T_BATTERY),
    ToolEntry("Info Perangkat & Tes Hz", Icons.Outlined.PhoneAndroid, Accent.SKY, Routes.T_DEVICE),
    ToolEntry("Riwayat & Pencapaian", Icons.Outlined.EmojiEvents, Accent.ORANGE, Routes.T_HISTORY),
    ToolEntry("Widget & Backup", Icons.Outlined.Widgets, Accent.MINT, Routes.T_BACKUP),
)
