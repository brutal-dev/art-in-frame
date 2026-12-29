package dev.brutal.artinframe.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.brutal.artinframe.domain.AppSettings
import dev.brutal.artinframe.domain.FillMode
import dev.brutal.artinframe.domain.FrameStyle
import dev.brutal.artinframe.domain.MatteWidthLevel
import dev.brutal.artinframe.domain.Preset
import dev.brutal.artinframe.domain.ResolutionMode
import dev.brutal.artinframe.domain.UiLanguage
import dev.brutal.artinframe.domain.WorkTypeFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "artinframe_settings",
)

/**
 * RF-14: persisted settings (DataStore Preferences — no database, ADR-0003/matrix: migrations n/a).
 * Enums are stored by name; unknown/missing values fall back to domain defaults.
 */
private object Keys {
    val FRAME = stringPreferencesKey("frame_style")
    val PRESET = stringPreferencesKey("preset")
    val FILL = stringPreferencesKey("fill_mode")
    val MATTE_ENABLED = booleanPreferencesKey("matte_enabled")
    val MATTE_WIDTH = stringPreferencesKey("matte_width")
    val RESOLUTION = stringPreferencesKey("resolution_mode")
    val CAPTION_VISIBLE = booleanPreferencesKey("caption_visible")
    val DIM_ENABLED = booleanPreferencesKey("dim_enabled")
    val WORK_TYPE = stringPreferencesKey("work_type")
    val LANGUAGE = stringPreferencesKey("language")
    val FRAME_ADAPT = booleanPreferencesKey("frame_adapt_to_artwork")
}

class SettingsRepository(
    private val store: DataStore<Preferences>,
) {
    companion object {
        fun fromContext(context: Context): SettingsRepository = SettingsRepository(context.settingsDataStore)
    }

    val settings: Flow<AppSettings> = store.data.map { it.toSettings() }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        store.edit { prefs ->
            val next = transform(prefs.toSettings())
            prefs[Keys.FRAME] = next.frameStyle.name
            prefs[Keys.PRESET] = next.preset.name
            prefs[Keys.FILL] = next.fillMode.name
            prefs[Keys.MATTE_ENABLED] = next.matteEnabled
            prefs[Keys.MATTE_WIDTH] = next.matteWidth.name
            prefs[Keys.RESOLUTION] = next.resolutionMode.name
            prefs[Keys.CAPTION_VISIBLE] = next.captionVisible
            prefs[Keys.DIM_ENABLED] = next.dimEnabled
            prefs[Keys.WORK_TYPE] = next.workType.name
            prefs[Keys.LANGUAGE] = next.language.name
            prefs[Keys.FRAME_ADAPT] = next.frameAdaptToArtwork
        }
    }
}

private fun Preferences.toSettings(): AppSettings {
    val defaults = AppSettings()
    return AppSettings(
        frameStyle =
            this[Keys.FRAME]?.let { runCatching { FrameStyle.valueOf(it) }.getOrNull() }
                ?: defaults.frameStyle,
        preset =
            this[Keys.PRESET]?.let { runCatching { Preset.valueOf(it) }.getOrNull() }
                ?: defaults.preset,
        fillMode =
            this[Keys.FILL]?.let { runCatching { FillMode.valueOf(it) }.getOrNull() }
                ?: defaults.fillMode,
        matteEnabled = this[Keys.MATTE_ENABLED] ?: defaults.matteEnabled,
        matteWidth =
            this[Keys.MATTE_WIDTH]?.let { runCatching { MatteWidthLevel.valueOf(it) }.getOrNull() }
                ?: defaults.matteWidth,
        resolutionMode =
            this[Keys.RESOLUTION]?.let { runCatching { ResolutionMode.valueOf(it) }.getOrNull() }
                ?: defaults.resolutionMode,
        captionVisible = this[Keys.CAPTION_VISIBLE] ?: defaults.captionVisible,
        // Rodada 60: captionTimerSeconds é constante de domínio (não persistido).
        captionTimerSeconds = defaults.captionTimerSeconds,
        dimEnabled = this[Keys.DIM_ENABLED] ?: defaults.dimEnabled,
        workType =
            this[Keys.WORK_TYPE]?.let { runCatching { WorkTypeFilter.valueOf(it) }.getOrNull() }
                ?: defaults.workType,
        language =
            this[Keys.LANGUAGE]?.let { runCatching { UiLanguage.valueOf(it) }.getOrNull() }
                ?: defaults.language,
        frameAdaptToArtwork = this[Keys.FRAME_ADAPT] ?: defaults.frameAdaptToArtwork,
    )
}
