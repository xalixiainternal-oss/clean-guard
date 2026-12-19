package com.cleanguard.app.work

import android.content.Context
import android.os.Environment
import android.os.StatFs
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.cleanguard.app.util.formatBytes

class StorageWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val fs = StatFs(Environment.getDataDirectory().path)
        val free = fs.availableBytes
        val total = fs.totalBytes
        provideContent { Body(free, total) }
    }

    @Composable
    private fun Body(free: Long, total: Long) {
        val ink = ColorProvider(Color(0xFF111111))
        Column(GlanceModifier.fillMaxSize().background(Color(0xFF38B6FF)).padding(12.dp)) {
            Text("PENYIMPANAN", style = TextStyle(color = ink, fontSize = 12.sp, fontWeight = FontWeight.Bold))
            Text("${formatBytes(free)} bebas", style = TextStyle(color = ink, fontSize = 20.sp, fontWeight = FontWeight.Bold))
            Text("dari ${formatBytes(total)}", style = TextStyle(color = ink, fontSize = 12.sp))
            Spacer(GlanceModifier.height(8.dp))
            Text(
                "BERSIHKAN AMAN",
                GlanceModifier.fillMaxWidth().background(Color(0xFFFFC72C)).padding(14.dp).clickable(actionRunCallback<CleanSafeAction>()),
                style = TextStyle(color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold),
            )
        }
    }
}

/** Memakai AutoCleanWorker: hanya item AMAN, lewat CleanExecutor. */
class CleanSafeAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        WorkManager.getInstance(context)
            .enqueueUniqueWork("widget_clean", ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<AutoCleanWorker>().build())
    }
}

class StorageWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StorageWidget()
}
