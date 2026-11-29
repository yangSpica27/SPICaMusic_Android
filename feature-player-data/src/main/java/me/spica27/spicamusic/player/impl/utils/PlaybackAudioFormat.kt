package me.spica27.spicamusic.player.impl.utils

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.extractor.FlacStreamMetadata
import me.spica27.spicamusic.common.entity.AudioSourceFormat
import me.spica27.spicamusic.common.entity.audioCodecFromMimeType

internal fun MediaItem.audioSourceFormat(): AudioSourceFormat {
    val extras = mediaMetadata.extras
    val mimeType = localConfiguration?.mimeType ?: extras?.getString("mimeType")
    return AudioSourceFormat(
        codec = audioCodecFromMimeType(mimeType),
        sampleRate = extras?.getInt("sampleRate")?.coerceAtLeast(0) ?: 0,
        bitDepth = extras?.getInt("digit")?.coerceAtLeast(0) ?: 0,
        channels = extras?.getInt("channels")?.coerceAtLeast(0) ?: 0,
        bitRate = extras?.getInt("bitRate")?.coerceAtLeast(0) ?: 0,
    )
}

internal fun Tracks.selectedAudioFormat(): Format? {
    val group = groups.firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.isSelected } ?: return null
    val trackIndex = (0 until group.length).firstOrNull(group::isTrackSelected) ?: return null
    return group.getTrackFormat(trackIndex)
}

@UnstableApi
internal fun Format.audioSourceFormat(fallback: AudioSourceFormat): AudioSourceFormat {
    val mimeType = sampleMimeType ?: return fallback
    val codec = audioCodecFromMimeType(mimeType)
    val sourceCodec = if (codec == "PCM" && (fallback.codec == "WAV" || fallback.codec == "AIFF")) fallback.codec else codec
    // 容器可以装入不同编码的音轨，只在编码相同时补充曲库规格。
    val matchingSource = fallback.takeIf { sourceCodec.isNotEmpty() && sourceCodec == it.codec }
    return AudioSourceFormat(
        codec = sourceCodec,
        sampleRate = sampleRate.takeIf { it > 0 } ?: matchingSource?.sampleRate ?: 0,
        bitDepth = sourceBitDepth().takeIf { it > 0 } ?: matchingSource?.bitDepth ?: 0,
        channels = channelCount.takeIf { it > 0 } ?: matchingSource?.channels ?: 0,
        bitRate = bitrate.takeIf { it > 0 } ?: matchingSource?.bitRate ?: 0,
    )
}

@UnstableApi
private fun Format.sourceBitDepth(): Int {
    val config = initializationData.firstOrNull()
    // FLAC STREAMINFO 在四字节标记和四字节块头之后，可保留非整字节位深。
    if (sampleMimeType == MimeTypes.AUDIO_FLAC && config != null && config.size >= 42 &&
        String(config, 0, 4, Charsets.US_ASCII) == "fLaC" && (config[4].toInt() and 0x7f) == 0
    ) {
        return FlacStreamMetadata(config, 8).bitsPerSample
    }
    // Media3 的 ALAC 初始化数据去掉了 atom 头，位深位于配置结构的第 6 字节。
    if (sampleMimeType == MimeTypes.AUDIO_ALAC && config != null && config.size >= 24) {
        val bitDepth = config[5].toInt() and 0xff
        if (bitDepth in 1..32) return bitDepth
    }
    return if (Util.isEncodingLinearPcm(pcmEncoding)) Util.getPcmFrameSize(pcmEncoding, 1) * 8 else 0
}
