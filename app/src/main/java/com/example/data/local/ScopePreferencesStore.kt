package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.ReticleColorOption
import com.example.domain.model.StadiaReference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.scopeDataStore by preferencesDataStore(name = "scope_trainer_prefs")

data class ScopeUserPrefs(
  val activeLoadoutId: Long = 1L,
  val reticleColor: ReticleColorOption = ReticleColorOption.GREEN,
  val reticleBrightness: Float = 0.90f,
  val timerBeepEnabled: Boolean = true,
  val micSensitivity: Float = 0.55f,
  val stadiaReference: StadiaReference = StadiaReference.STANDING_HUMAN,
  val targetDistanceM: Float = 30f,
)

class ScopePreferencesStore(private val context: Context) {
  private object Keys {
    val ACTIVE_LOADOUT_ID = longPreferencesKey("active_loadout_id")
    val RETICLE_COLOR = stringPreferencesKey("reticle_color")
    val RETICLE_BRIGHTNESS = floatPreferencesKey("reticle_brightness")
    val TIMER_BEEP = booleanPreferencesKey("timer_beep_enabled")
    val MIC_SENSITIVITY = floatPreferencesKey("mic_sensitivity")
    val STADIA_REF = stringPreferencesKey("stadia_reference")
    val TARGET_DISTANCE = floatPreferencesKey("target_distance_m")
  }

  val preferences: Flow<ScopeUserPrefs> =
    context.scopeDataStore.data.map { prefs ->
      ScopeUserPrefs(
        activeLoadoutId = prefs[Keys.ACTIVE_LOADOUT_ID] ?: 1L,
        reticleColor =
          ReticleColorOption.entries.find { it.name == prefs[Keys.RETICLE_COLOR] }
            ?: ReticleColorOption.GREEN,
        reticleBrightness = prefs[Keys.RETICLE_BRIGHTNESS] ?: 0.90f,
        timerBeepEnabled = prefs[Keys.TIMER_BEEP] ?: true,
        micSensitivity = prefs[Keys.MIC_SENSITIVITY] ?: 0.55f,
        stadiaReference =
          StadiaReference.entries.find { it.name == prefs[Keys.STADIA_REF] }
            ?: StadiaReference.STANDING_HUMAN,
        targetDistanceM = prefs[Keys.TARGET_DISTANCE] ?: 30f,
      )
    }

  suspend fun setActiveLoadoutId(id: Long) {
    context.scopeDataStore.edit { it[Keys.ACTIVE_LOADOUT_ID] = id }
  }

  suspend fun setReticleColor(color: ReticleColorOption) {
    context.scopeDataStore.edit { it[Keys.RETICLE_COLOR] = color.name }
  }

  suspend fun setReticleBrightness(value: Float) {
    context.scopeDataStore.edit { it[Keys.RETICLE_BRIGHTNESS] = value.coerceIn(0.15f, 1.0f) }
  }

  suspend fun setTimerBeepEnabled(enabled: Boolean) {
    context.scopeDataStore.edit { it[Keys.TIMER_BEEP] = enabled }
  }

  suspend fun setMicSensitivity(value: Float) {
    context.scopeDataStore.edit { it[Keys.MIC_SENSITIVITY] = value.coerceIn(0.1f, 1.0f) }
  }

  suspend fun setStadiaReference(ref: StadiaReference) {
    context.scopeDataStore.edit { it[Keys.STADIA_REF] = ref.name }
  }

  suspend fun setTargetDistance(distanceM: Float) {
    context.scopeDataStore.edit { it[Keys.TARGET_DISTANCE] = distanceM.coerceIn(10f, 80f) }
  }
}
