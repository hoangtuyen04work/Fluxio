package com.example.fluxio

import android.graphics.Bitmap
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.fluxio.ui.model.TransferReport
import com.example.fluxio.ui.model.TransferStatusUi
import java.io.File
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Only invoked by the disposable emulator runner. Never opens the user's server or documents. */
@RunWith(AndroidJUnit4::class)
class ExperimentScreenTest {
    private val runner = InstrumentationRegistry.getInstrumentation()
    private val args = InstrumentationRegistry.getArguments()
    private val optimized = BuildConfig.FLAVOR == "optimized"

    private fun waitFor(label: String, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 2400000L
        while (!condition()) {
            check(SystemClock.elapsedRealtime() < deadline) { "Timed out at $label" }
            SystemClock.sleep(150)
        }
    }

    private fun tap(label: String) {
        fun find(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
            if (node.text?.toString() == label || node.contentDescription?.toString() == label) return node
            for (index in 0 until node.childCount) {
                val child = node.getChild(index) ?: continue
                find(child)?.let { return it }
            }
            return null
        }
        waitFor(label) {
            val root = runner.uiAutomation.rootInActiveWindow ?: return@waitFor false
            if (root.packageName != runner.targetContext.packageName) return@waitFor false
            var node = find(root)
            while (node != null && !node.isClickable) node = node.parent
            node?.isEnabled == true && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }
    }

    private fun screenshot(name: String) {
        val image = checkNotNull(runner.uiAutomation.takeScreenshot())
        try {
            File(runner.targetContext.getExternalFilesDir(null), "bq-$name.png").outputStream().use {
                check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally { image.recycle() }
    }

    @Test fun exerciseLab() {
        assumeTrue(args.getString("bq_lab") == "isolated")
        check(BuildConfig.BUILD_TYPE == "benchmark" && android.os.Build.HARDWARE in setOf("ranchu", "goldfish"))
        val pause = args.getString("bq_case") == "resume"
        val fault = !pause && args.getString("bq_case") != "clean"
        val size = args.getString("bq_size")?.toInt() ?: 36
        val preset = args.getString("bq_preset") ?: if (optimized) "FULL" else "REFERENCE"
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var model: TransferViewModel
            scenario.onActivity { model = ViewModelProvider(it)[TransferViewModel::class.java] }
            tap("Thực nghiệm Android · ${model.uploadMode.label}")
            waitFor("entry") { model.lab }
            scenario.onActivity {
                check(model.recoverable == null)
                model.configureExperiment(preset)
                model.selectSample(size)
                if (model.simulate503 != fault) model.toggleFault()
                assertEquals(preset, model.preset)
            }
            SystemClock.sleep(800)
            screenshot("controls")
            tap("Chạy thử $size MiB")
            waitFor("first ACK") {
                check(!model.isError) { model.status }
                model.uploadProgress.value.confirmedParts >= 2
            }
            screenshot("running")
            if (pause) {
                check(optimized && UploadService.active != null)
                tap("Tạm dừng")
                waitFor("pause") { !model.busy && model.recoverable != null }
                assertEquals(TransferStatusUi.PAUSED, model.transferHistory.first().status)
                SystemClock.sleep(600)
                screenshot("paused")
                tap("Tiếp tục")
                waitFor("resume") { model.busy && model.uploadProgress.value.reusedBytes > 0L }
                val run = checkNotNull(UploadService.active)
                scenario.moveToState(Lifecycle.State.CREATED)
                val before = run.progress.value.confirmed
                waitFor("background ACK") { run.progress.value.confirmed > before || run.result.isCompleted }
                assertTrue(run.progress.value.confirmed > before)
                scenario.moveToState(Lifecycle.State.RESUMED)
                scenario.recreate()
                scenario.onActivity { assertSame(model, ViewModelProvider(it)[TransferViewModel::class.java]) }
            }
            waitFor("completion") { !model.busy && model.activeTransfer == null }
            val completed = model.transferHistory.first()
            assertEquals(completed.message, TransferStatusUi.COMPLETED, completed.status)
            assertNull(model.recoverable)
            val report = checkNotNull(completed.report)
            val stats = report.progress
            val count = size / model.sampleSizes.getValue(size)
            assertEquals(count, stats.confirmedParts)
            assertEquals("#".repeat(count), stats.partMap)
            assertEquals(size * 1048576L, stats.confirmed)
            assertEquals(if (model.policy.direct) 0L else stats.confirmed, stats.staged)
            assertEquals(if (model.policy.checkpointOnAckOnly) 0L else size * 4L, stats.progressWrites)
            assertTrue(stats.peakWorkers in 1..model.policy.workers)
            if (pause) {
                assertTrue(stats.reusedBytes > 0)
                assertEquals(stats.confirmed, stats.reusedBytes + stats.attempted)
            } else if (fault) {
                assertEquals(1, stats.retries)
                if (model.policy.networkAware) assertTrue(stats.retryWaitMs in 500..749)
                else assertEquals(5000L, stats.retryWaitMs)
            } else {
                assertEquals(0, stats.retries)
                assertEquals(stats.confirmed, stats.attempted)
            }
            SystemClock.sleep(600)
            screenshot("result")
            val path = File(runner.targetContext.getExternalFilesDir(null), "bq-lab.csv")
            path.writeText(TransferReport.HEADER + "\n" + model.transferHistory.reversed().joinToString("\n") {
                checkNotNull(it.report).csvRow(it)
            } + "\n")
            runner.sendStatus(2, Bundle().apply {
                putString("stream", "\nBQ_LAB," + report.csvRow(completed) + "\n")
            })
        }
    }
}
