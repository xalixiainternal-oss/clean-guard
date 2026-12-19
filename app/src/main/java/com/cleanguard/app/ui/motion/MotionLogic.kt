package com.cleanguard.app.ui.motion

/** Logika murni (tanpa Android) untuk pengaturan animasi, tema, dan pemilihan mode layar. */

enum class MotionSetting(val label: String) { FULL("Penuh"), SAVER("Hemat"), OFF("Mati") }

enum class ThemeSetting(val label: String) { SYSTEM("Ikuti sistem"), LIGHT("Terang"), DARK("Gelap") }

/** "Remove animations" / skala durasi animator 0 di sistem selalu menang atas pilihan pengguna. */
fun resolveMotion(setting: MotionSetting, systemAnimatorScale: Float): MotionSetting =
    if (systemAnimatorScale == 0f) MotionSetting.OFF else setting

data class ModeInfo(val id: Int, val width: Int, val height: Int, val refreshRate: Float)

/** Mode dengan refresh rate tertinggi pada resolusi yang sedang dipakai; tidak ada angka 120 yang ditanam. */
fun pickHighestRefreshMode(modes: List<ModeInfo>, currentWidth: Int, currentHeight: Int): ModeInfo? =
    modes.filter { it.width == currentWidth && it.height == currentHeight }.maxByOrNull { it.refreshRate }

/** Kontras WCAG 2.x antara dua warna sRGB (komponen 0..1). */
fun contrastRatio(a: Triple<Float, Float, Float>, b: Triple<Float, Float, Float>): Float {
    fun lin(c: Float) = if (c <= 0.03928f) c / 12.92f else Math.pow(((c + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
    fun lum(t: Triple<Float, Float, Float>) = 0.2126f * lin(t.first) + 0.7152f * lin(t.second) + 0.0722f * lin(t.third)
    val x = lum(a)
    val y = lum(b)
    return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
}
