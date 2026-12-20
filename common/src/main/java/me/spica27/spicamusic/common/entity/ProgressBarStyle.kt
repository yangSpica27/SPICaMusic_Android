package me.spica27.spicamusic.common.entity

import androidx.compose.runtime.Immutable

/**
 * 播放器进度条样式。
 */
@Immutable
sealed class ProgressBarStyle(
    val value: String,
    val name: String,
) {
    object DynamicWaveform : ProgressBarStyle(
        "dynamic_waveform",
        "动态波形",
    )

    object TimeDomainWaveform : ProgressBarStyle(
        "time_domain_waveform",
        "时域波形",
    )

    object Material2 : ProgressBarStyle(
        "material_2",
        "Material 2",
    )

    override fun toString(): String = name

    companion object {
        fun fromString(value: String): ProgressBarStyle =
            when (value) {
                DynamicWaveform.value -> DynamicWaveform
                TimeDomainWaveform.value -> TimeDomainWaveform
                // 将旧版辉光粒子选项映射到替代样式
                Material2.value, "glow_particles" -> Material2
                else -> TimeDomainWaveform
            }

        val presets: List<ProgressBarStyle>
            get() = listOf(DynamicWaveform, TimeDomainWaveform, Material2)
    }
}
