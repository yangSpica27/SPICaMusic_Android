package me.spica27.spicamusic.ui

import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import org.junit.After
import org.junit.Before
import org.junit.Rule

abstract class ComposeTestHost {
    @get:Rule
    val compose = createEmptyComposeRule()

    protected lateinit var activity: ComponentActivity
        private set

    @Before
    fun launchHost() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        // 部分设备会拦截 startActivitySync，使用测试进程的 shell 启动空白 Activity。
        val component = instrumentation.targetContext.packageName + "/androidx.activity.ComponentActivity"
        val descriptor = instrumentation.uiAutomation.executeShellCommand("am start -W -n $component")
        val result = ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use { it.readText() }
        check("Error" !in result) { result }
        compose.waitUntil(timeoutMillis = 10_000) {
            instrumentation.runOnMainSync {
                ActivityLifecycleMonitorRegistry
                    .getInstance()
                    .getActivitiesInStage(Stage.RESUMED)
                    .filterIsInstance<ComponentActivity>()
                    .firstOrNull()
                    ?.let { activity = it }
            }
            ::activity.isInitialized
        }
    }

    @After
    fun finishHost() {
        if (::activity.isInitialized) compose.runOnUiThread { activity.finish() }
    }
}
