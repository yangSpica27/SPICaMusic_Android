package me.spica27.spicamusic.player.impl.utils

import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import me.spica27.spicamusic.common.entity.AudioSourceFormat
import me.spica27.spicamusic.common.entity.audioCodecFromMimeType
import org.junit.Assert.assertEquals
import org.junit.Test

@UnstableApi
class PlaybackAudioFormatTest {
    @Test
    fun flacUsesStreamInfoWhenLibraryHasNoBitDepth() {
        val streamInfo = ByteArray(42)
        "fLaC".toByteArray(Charsets.US_ASCII).copyInto(streamInfo)
        streamInfo[7] = 34
        // 96 kHz、双声道和 24 bit 在 STREAMINFO 中连续编码。
        streamInfo[18] = (96_000 shr 12).toByte()
        streamInfo[19] = (96_000 shr 4).toByte()
        streamInfo[20] = 3
        streamInfo[21] = (7 shl 4).toByte()
        val track =
            Format.Builder()
                .setSampleMimeType(MimeTypes.AUDIO_FLAC)
                .setSampleRate(96_000)
                .setChannelCount(2)
                .setInitializationData(listOf(streamInfo))
                .build()

        assertEquals(AudioSourceFormat("FLAC", 96_000, 24, 2), track.audioSourceFormat(AudioSourceFormat()))
    }

    @Test
    fun m4aOnlyGetsClassifiedWhenTrackCodecIsKnown() {
        val config = ByteArray(24).apply { this[5] = 20 }
        val track =
            Format.Builder()
                .setSampleMimeType(MimeTypes.AUDIO_ALAC)
                .setSampleRate(48_000)
                .setInitializationData(listOf(config))
                .build()

        assertEquals("", audioCodecFromMimeType("audio/mp4"))
        assertEquals(AudioSourceFormat("ALAC", 48_000, 20), track.audioSourceFormat(AudioSourceFormat()))
    }

    @Test
    fun compressedWaveTrackDoesNotInheritTheContainersLosslessFormat() {
        val track =
            Format.Builder()
                .setSampleMimeType(MimeTypes.AUDIO_ALAW)
                .setSampleRate(8_000)
                .setChannelCount(1)
                .build()
        val container = AudioSourceFormat("WAV", 44_100, 16, 2)

        assertEquals(AudioSourceFormat(sampleRate = 8_000, channels = 1), track.audioSourceFormat(container))
    }
}
