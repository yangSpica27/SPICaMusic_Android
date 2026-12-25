package me.spica27.spicamusic.feature.settings.domain

import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.flow.Flow
import me.spica27.spicamusic.core.preferences.PreferencesManager

class SettingsUseCases(
    private val preferencesManager: PreferencesManager,
) {
    object Keys {
        val DARK_MODE = PreferencesManager.Keys.DARK_MODE
        val LIQUID_GLASS_ENABLED = PreferencesManager.Keys.LIQUID_GLASS_ENABLED
        val BOTTOM_BAR_LAYOUT = PreferencesManager.Keys.BOTTOM_BAR_LAYOUT
        val THEME_COLOR_STYLE = PreferencesManager.Keys.THEME_COLOR_STYLE
        val KEEP_SCREEN_ON = PreferencesManager.Keys.KEEP_SCREEN_ON
        val ALLOW_CONCURRENT_PLAYBACK = PreferencesManager.Keys.ALLOW_CONCURRENT_PLAYBACK
        val DYNAMIC_SPECTRUM_BACKGROUND = PreferencesManager.Keys.DYNAMIC_SPECTRUM_BACKGROUND
        val DYNAMIC_COVER_TYPE = PreferencesManager.Keys.DYNAMIC_COVER_TYPE
        val PROGRESS_BAR_STYLE = PreferencesManager.Keys.PROGRESS_BAR_STYLE
        val MUSIC_SONG_SORT_ID = PreferencesManager.Keys.MUSIC_SONG_SORT_ID
        val MUSIC_ALBUM_SORT_ID = PreferencesManager.Keys.MUSIC_ALBUM_SORT_ID
        val MUSIC_ARTIST_SORT_ID = PreferencesManager.Keys.MUSIC_ARTIST_SORT_ID
        val EQ_ENABLED = PreferencesManager.Keys.EQ_ENABLED
        val EQ_BANDS = PreferencesManager.Keys.EQ_BANDS
        val LOUDNESS_NORMALIZATION_ENABLED = PreferencesManager.Keys.LOUDNESS_NORMALIZATION_ENABLED
        val LOUDNESS_TARGET_LUFS = PreferencesManager.Keys.LOUDNESS_TARGET_LUFS
        val SCAN_LAST_COMPLETED_AT = PreferencesManager.Keys.SCAN_LAST_COMPLETED_AT
    }

    fun getBoolean(
        key: Preferences.Key<Boolean>,
        defaultValue: Boolean = false,
    ): Flow<Boolean> = preferencesManager.getBoolean(key, defaultValue)

    suspend fun setBoolean(
        key: Preferences.Key<Boolean>,
        value: Boolean,
    ) {
        preferencesManager.setBoolean(key, value)
    }

    fun getString(
        key: Preferences.Key<String>,
        defaultValue: String = "",
    ): Flow<String> = preferencesManager.getString(key, defaultValue)

    suspend fun setString(
        key: Preferences.Key<String>,
        value: String,
    ) {
        preferencesManager.setString(key, value)
    }

    fun getFloat(
        key: Preferences.Key<String>,
        defaultValue: Float = 0f,
    ): Flow<Float> = preferencesManager.getFloat(key, defaultValue)

    suspend fun setFloat(
        key: Preferences.Key<String>,
        value: Float,
    ) {
        preferencesManager.setFloat(key, value)
    }

    fun getFloatList(
        key: Preferences.Key<String>,
        defaultValue: List<Float> = emptyList(),
    ): Flow<List<Float>> = preferencesManager.getFloatList(key, defaultValue)

    suspend fun setFloatList(
        key: Preferences.Key<String>,
        value: List<Float>,
    ) {
        preferencesManager.setFloatList(key, value)
    }
}
