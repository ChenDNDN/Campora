package com.campus.assistant.benchmark.tests

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PageMotionBenchmark {
    @get:Rule val benchmark=MacrobenchmarkRule()

    @Test fun settingsRoundTrip()=benchmark.measureRepeated(
        packageName="com.campus.assistant.benchmark",
        metrics=listOf(FrameTimingMetric()),
        compilationMode=CompilationMode.None(),
        iterations=5,
        setupBlock={ pressHome();startActivityAndWait() }
    ) {
        repeat(3) {
            val menu=checkNotNull(device.wait(Until.findObject(By.desc("展开快捷操作")),5000))
            menu.click()
            checkNotNull(device.wait(Until.findObject(By.text("设置")),5000)).click()
            checkNotNull(device.wait(Until.findObject(By.text("搜索设置")),5000))
            device.waitForIdle()
            checkNotNull(device.wait(Until.findObject(By.desc("返回")),5000)).click()
            checkNotNull(device.wait(Until.findObject(By.desc("展开快捷操作")),5000))
            device.waitForIdle()
            check(!device.hasObject(By.text("扫一扫"))) { "Stale popup reopened on return" }
        }
    }
}
