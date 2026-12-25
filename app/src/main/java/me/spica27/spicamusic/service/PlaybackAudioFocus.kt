package me.spica27.spicamusic.service

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import java.io.IOException

/** 播放器以自动焦点管理启动，首次读取超时或失败时先沿用当前策略。 */
internal class PlaybackAudioFocus(
    private val setHandleAudioFocus: (Boolean) -> Unit,
) {
    private val ready = CompletableDeferred<Unit>()
    val isReady: Boolean get() = ready.isCompleted

    suspend fun awaitReady() {
        if (withTimeoutOrNull(1_000L) { ready.await() } == null) {
            ready.complete(Unit)
        }
    }

    suspend fun observe(allowConcurrentPlayback: Flow<Boolean>) {
        allowConcurrentPlayback
            .retryWhen { error, attempt ->
                if (error !is IOException) return@retryWhen false
                Timber.w(error, "读取同时播放设置失败，稍后重试")
                ready.complete(Unit)
                delay((attempt + 1).coerceAtMost(30) * 1_000L)
                true
            }.collect { allow ->
                setHandleAudioFocus(!allow)
                ready.complete(Unit)
            }
    }
}
