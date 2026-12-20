package me.spica27.spicamusic.common.entity

import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressBarStyleTest {
    @Test
    fun savedPresetsRoundTrip() {
        ProgressBarStyle.presets.forEach { style ->
            assertEquals(style, ProgressBarStyle.fromString(style.value))
        }
    }

    @Test
    fun legacyGlowParticlesSelectsMaterial2() {
        assertEquals(ProgressBarStyle.Material2, ProgressBarStyle.fromString("glow_particles"))
    }
}
