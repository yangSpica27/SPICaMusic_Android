package me.spica27.spicamusic.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun startup() = rule.collect(packageName = "me.spica27.spicamusic") {
        startActivityAndWait()

        // Compose 将歌曲列表的测试标签直接暴露为资源 ID。
        val songListSelector = By.res("song_list")
        device.wait(Until.hasObject(songListSelector), 5_000)
        val songList = device.findObject(songListSelector)
            ?: device.findObject(By.scrollable(true))
        songList?.let {
            it.setGestureMargin(device.displayWidth / 5)
            it.fling(Direction.DOWN)
            it.fling(Direction.DOWN)
            it.fling(Direction.UP)
        }
    }
}
