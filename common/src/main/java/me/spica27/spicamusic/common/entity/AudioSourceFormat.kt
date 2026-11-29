package me.spica27.spicamusic.common.entity

import kotlinx.serialization.Serializable

/** 播放时的源音频规格。0 表示未识别到对应参数。 */
@Serializable
data class AudioSourceFormat(
    val codec: String = "",
    val sampleRate: Int = 0,
    val bitDepth: Int = 0,
    val channels: Int = 0,
    val bitRate: Int = 0,
)

/** 只识别指向明确编码的 MIME，M4A 等容器留给播放器的音轨信息。 */
fun audioCodecFromMimeType(mimeType: String?): String =
    when (mimeType?.lowercase()) {
        "audio/mpeg", "audio/mp3", "audio/x-mp3" -> "MP3"
        "audio/mp4a-latm", "audio/aac", "audio/aac-adts", "audio/x-aac" -> "AAC"
        "audio/flac", "audio/x-flac" -> "FLAC"
        "audio/alac", "audio/x-alac" -> "ALAC"
        "audio/opus" -> "Opus"
        "audio/vorbis" -> "Vorbis"
        "audio/wav", "audio/wave", "audio/x-wav" -> "WAV"
        "audio/aiff", "audio/x-aiff" -> "AIFF"
        "audio/raw" -> "PCM"
        "audio/ape", "audio/x-ape" -> "APE"
        "audio/ac3" -> "AC-3"
        "audio/eac3", "audio/eac3-joc" -> "E-AC-3"
        "audio/true-hd" -> "TrueHD"
        "audio/vnd.dts", "audio/vnd.dts.hd" -> "DTS"
        else -> ""
    }
