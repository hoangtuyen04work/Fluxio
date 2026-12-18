package com.example.fluxio.macrobenchmark

import androidx.benchmark.macro.*
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test

private const val TARGET = "com.example.fluxio.optimized"
private const val TIMEOUT = 20_000L
private const val ENTRY = "Thực nghiệm Android · Optimized"

private fun MacrobenchmarkScope.openLab() {
    val entry = checkNotNull(device.wait(Until.findObject(By.text(ENTRY)), TIMEOUT))
    check(entry.isEnabled)
    entry.click()
    val ready = checkNotNull(device.wait(Until.findObject(By.textStartsWith("Chạy thử ")), TIMEOUT))
    check(ready.isEnabled && !ready.visibleBounds.isEmpty)
    device.waitForIdle()
}

class FluxioProfile {
    @get:Rule val profile = BaselineProfileRule()

    @Test fun collect() = profile.collect(
        packageName = TARGET,
        filterPredicate = { it.substringAfter('L').startsWith("com/example/fluxio/") }
    ) {
        pressHome()
        startActivityAndWait()
        openLab()
    }
}

@OptIn(ExperimentalMetricApi::class)
class FluxioBenchmark {
    @get:Rule val benchmark = MacrobenchmarkRule()

    @Test fun coldNone() = measure(false, false)
    @Test fun coldProfile() = measure(true, false)
    @Test fun labNone() = measure(false, true)
    @Test fun labProfile() = measure(true, true)

    private fun measure(withProfile: Boolean, lab: Boolean) {
        val count = InstrumentationRegistry.getArguments().getString("iterations", "10").toInt()
        benchmark.measureRepeated(
            packageName = TARGET,
            metrics = if (lab) listOf(TraceSectionMetric("FluxioLabReady", TraceSectionMetric.Mode.First))
                      else listOf(StartupTimingMetric()),
            compilationMode = if (withProfile) CompilationMode.Partial(
                baselineProfileMode = BaselineProfileMode.Require, warmupIterations = 0
            ) else CompilationMode.None(),
            startupMode = if (lab) null else StartupMode.COLD,
            iterations = count,
            setupBlock = {
                pressHome()
                if (lab) {
                    killProcess()
                    startActivityAndWait()
                    check(device.wait(Until.hasObject(By.text(ENTRY)), TIMEOUT))
                    device.waitForIdle()
                }
            }
        ) {
            if (lab) openLab() else startActivityAndWait()
        }
    }
}
