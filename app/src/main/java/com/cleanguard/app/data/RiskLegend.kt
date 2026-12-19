package com.cleanguard.app.data

import com.cleanguard.app.model.RiskSummary
import com.cleanguard.app.ui.theme.RiskLevel

/** Teks penjelasan level risiko (statis). */
object RiskLegend {
    val risks = listOf(
        RiskSummary(RiskLevel.AMAN, "Cache, file sementara, thumbnail.", "BERSIH"),
        RiskSummary(RiskLevel.HATI_HATI, "Foto, video, dokumen, unduhan.", "MUNGKIN DIPAKAI"),
        RiskSummary(RiskLevel.BERISIKO, "Database & data akun aplikasi.", "BERBAHAYA / JANGAN DIHAPUS"),
    )
}
