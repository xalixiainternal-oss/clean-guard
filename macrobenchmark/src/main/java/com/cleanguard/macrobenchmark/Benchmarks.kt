package com.cleanguard.macrobenchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import org.junit.Rule
import org.junit.Test

private const val PACKAGE = "com.cleanguard.app"

/** Ukur: ./gradlew -Pbenchmark :macrobenchmark:connectedBenchmarkAndroidTest (perangkat nyata, bukan emulator). */
class StartupAndScrollBenchmark {
    @get:Rule val rule = MacrobenchmarkRule()

    @Test fun startupCold() = rule.measureRepeated(
        packageName = PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.COLD,
        compilationMode = CompilationMode.Partial(),
    ) {
        pressHome()
        startActivityAndWait()
    }

    /** Lihat frameDurationCpuMs P90/P99: targetnya di bawah 8,3 ms untuk layar 120 Hz. */
    @Test fun scrollHome() = rule.measureRepeated(
        packageName = PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        compilationMode = CompilationMode.Partial(),
    ) {
        startActivityAndWait()
        val list = device.findObject(By.scrollable(true))
        list?.setGestureMargin(device.displayWidth / 5)
        repeat(3) { list?.fling(Direction.DOWN); device.waitForIdle(); list?.fling(Direction.UP); device.waitForIdle() }
    }
}

/** Membuat profil hasil ukur: ./gradlew -Pbenchmark :macrobenchmark:connectedBenchmarkAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=...GenerateProfile */
class GenerateProfile {
    @get:Rule val rule = BaselineProfileRule()

    @Test fun generate() = rule.collect(packageName = PACKAGE) {
        pressHome()
        startActivityAndWait()
        device.findObject(By.scrollable(true))?.let { it.fling(Direction.DOWN); device.waitForIdle() }
    }
}
