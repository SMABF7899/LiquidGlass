package com.liquidglass.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.liquidglass.engine.GlassParams
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.glassDataStore: DataStore<Preferences> by preferencesDataStore(name = "liquid_glass")

class SettingsRepository(context: Context) {

    private val store = context.applicationContext.glassDataStore

    val params: Flow<GlassParams> = store.data.map { prefs ->
        val d = GlassParams.Default
        GlassParams(
            intensity = prefs[INTENSITY] ?: d.intensity,
            transparency = prefs[TRANSPARENCY] ?: d.transparency,
            refraction = prefs[REFRACTION] ?: d.refraction,
            highlight = prefs[HIGHLIGHT] ?: d.highlight,
            blur = prefs[BLUR] ?: d.blur,
            lightAngleDegrees = prefs[LIGHT] ?: d.lightAngleDegrees,
            cornerRadius = prefs[CORNER] ?: d.cornerRadius,
        ).sanitized()
    }

    val applied: Flow<Set<String>> = store.data.map { it[APPLIED] ?: emptySet() }

    suspend fun saveParams(value: GlassParams) {
        val p = value.sanitized()
        store.edit { prefs ->
            prefs[INTENSITY] = p.intensity
            prefs[TRANSPARENCY] = p.transparency
            prefs[REFRACTION] = p.refraction
            prefs[HIGHLIGHT] = p.highlight
            prefs[BLUR] = p.blur
            prefs[LIGHT] = p.lightAngleDegrees
            prefs[CORNER] = p.cornerRadius
        }
    }

    suspend fun saveApplied(packages: Set<String>) {
        store.edit { it[APPLIED] = packages }
    }

    private companion object {
        val INTENSITY = floatPreferencesKey("intensity")
        val TRANSPARENCY = floatPreferencesKey("transparency")
        val REFRACTION = floatPreferencesKey("refraction")
        val HIGHLIGHT = floatPreferencesKey("highlight")
        val BLUR = floatPreferencesKey("blur")
        val LIGHT = floatPreferencesKey("light_angle")
        val CORNER = floatPreferencesKey("corner_radius")
        val APPLIED = stringSetPreferencesKey("applied_packages")
    }
}
