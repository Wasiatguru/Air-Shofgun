package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.ScopePreferencesStore
import com.example.data.local.ScopeUserPrefs
import com.example.data.local.entity.LoadoutProfileEntity
import com.example.data.local.entity.ShotSessionEntity
import com.example.data.repository.TacticalRepository
import com.example.domain.ballistics.BallisticsEngine
import com.example.domain.model.BallisticSolution
import com.example.domain.model.BallisticTableRow
import com.example.domain.model.FocalPlaneMode
import com.example.domain.model.HopUpPreset
import com.example.domain.model.ReticleColorOption
import com.example.domain.model.ReticleType
import com.example.domain.model.ScopeMode
import com.example.domain.model.SensorTelemetry
import com.example.domain.model.SimImpactPoint
import com.example.domain.model.SimTargetType
import com.example.domain.model.StadiaReference
import com.example.domain.model.TurretUnit
import com.example.hardware.ShotTimerManager
import com.example.hardware.ShotTimerState
import com.example.hardware.TacticalSensorManager
import kotlin.math.abs
import kotlin.math.hypot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ScopeToolPanel {
  NONE,
  RETICLE,
  TURRET,
  BALLISTICS,
  RANGEFINDER,
  TIMER_SWAY,
  SIM_TARGET,
}

data class ScopeHudUiState(
  val scopeMode: ScopeMode = ScopeMode.SIMULATION,
  val zoomRatio: Float = 4.0f,
  val hardwareMaxZoom: Float = 1.0f,
  val cleanHud: Boolean = false,
  val activePanel: ScopeToolPanel = ScopeToolPanel.NONE,
  val simTargetType: SimTargetType = SimTargetType.IPSC_STATIC,
  val simImpacts: List<SimImpactPoint> = emptyList(),
  val stadiaMeasuredMils: Float = 42.5f,
  val showStadiaBrackets: Boolean = false,
  val isRecording: Boolean = false,
  val recordingSeconds: Int = 0,
  val statusMessage: String? = null,
)

class TacticalViewModel(application: Application) : AndroidViewModel(application) {

  private val db = AppDatabase.getInstance(application)
  private val repository = TacticalRepository(db.loadoutDao(), db.shotSessionDao())
  private val prefsStore = ScopePreferencesStore(application)
  private val sensorManager = TacticalSensorManager(application)
  private val shotTimerManager = ShotTimerManager(application, viewModelScope)

  val loadouts: StateFlow<List<LoadoutProfileEntity>> =
    repository.loadouts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val recentSessions: StateFlow<List<ShotSessionEntity>> =
    repository.recentSessions.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      emptyList(),
    )

  val userPrefs: StateFlow<ScopeUserPrefs> =
    prefsStore.preferences.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      ScopeUserPrefs(),
    )

  val sensorTelemetry: StateFlow<SensorTelemetry> = sensorManager.telemetry
  val shotTimerState: StateFlow<ShotTimerState> = shotTimerManager.state

  private val _hudState = MutableStateFlow(ScopeHudUiState())
  val hudState: StateFlow<ScopeHudUiState> = _hudState.asStateFlow()

  val activeLoadout: StateFlow<LoadoutProfileEntity> =
    combine(loadouts, userPrefs) { list, prefs ->
        list.find { it.id == prefs.activeLoadoutId } ?: list.firstOrNull() ?: fallbackLoadout()
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), fallbackLoadout())

  val ballisticSolution: StateFlow<BallisticSolution> =
    combine(activeLoadout, userPrefs, sensorTelemetry) { loadout, prefs, sensor ->
        BallisticsEngine.solveAtDistance(
          bbWeightGrams = loadout.bbWeightGrams,
          muzzleFps = loadout.muzzleFps,
          zeroDistanceM = loadout.zeroDistanceM,
          targetDistanceM = prefs.targetDistanceM,
          hopUpFactor = loadout.resolvedHopUp().liftFactor,
          sightHeightMm = loadout.sightHeightMm,
          cantDegrees = sensor.cantDegrees,
        )
      }
      .stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        BallisticsEngine.solveAtDistance(0.40f, 450f, 35f, 30f),
      )

  val dropTable: StateFlow<List<BallisticTableRow>> =
    combine(activeLoadout) { (loadout) ->
        BallisticsEngine.generateDropTable(
          bbWeightGrams = loadout.bbWeightGrams,
          muzzleFps = loadout.muzzleFps,
          zeroDistanceM = loadout.zeroDistanceM,
          hopUpFactor = loadout.resolvedHopUp().liftFactor,
          sightHeightMm = loadout.sightHeightMm,
        )
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  private var peakCantDuringDrill: Float = 0f

  init {
    viewModelScope.launch { repository.ensureDefaultLoadouts() }
  }

  fun startSensors() {
    sensorManager.start()
  }

  fun stopSensors() {
    sensorManager.stop()
  }

  fun setScopeMode(mode: ScopeMode) {
    _hudState.update { it.copy(scopeMode = mode) }
  }

  fun setZoomRatio(zoom: Float) {
    _hudState.update { it.copy(zoomRatio = zoom.coerceIn(1.0f, 12.0f)) }
  }

  fun setHardwareMaxZoom(maxZoom: Float) {
    _hudState.update { it.copy(hardwareMaxZoom = maxZoom) }
  }

  fun toggleCleanHud() {
    _hudState.update { it.copy(cleanHud = !it.cleanHud, activePanel = ScopeToolPanel.NONE) }
  }

  fun toggleToolPanel(panel: ScopeToolPanel) {
    _hudState.update {
      it.copy(
        activePanel = if (it.activePanel == panel) ScopeToolPanel.NONE else panel,
        showStadiaBrackets =
          if (panel == ScopeToolPanel.RANGEFINDER) it.activePanel != panel else it.showStadiaBrackets,
      )
    }
  }

  fun setSimTargetType(type: SimTargetType) {
    _hudState.update { it.copy(simTargetType = type, simImpacts = emptyList()) }
  }

  fun clearSimImpacts() {
    _hudState.update { it.copy(simImpacts = emptyList()) }
  }

  fun fireSimulatedShot(aimXMil: Float, aimYMil: Float) {
    val loadout = activeLoadout.value
    val solution = ballisticSolution.value
    val targetDist = userPrefs.value.targetDistanceM

    // Effective POI relative to where center crosshair sits:
    // Reticle center is shifted by turret zero (elevationMil, windageMil) + natural ballistic drop + cant drift.
    val poiXMil = aimXMil + loadout.windageMil() + solution.cantDriftMil
    val poiYMil = aimYMil - loadout.elevationMil() + solution.holdoverMil

    // Target radius in MILs based on target distance (approx 0.45m width torso -> 450 / dist MIL)
    val halfWidthMil = (225f / targetDist.coerceAtLeast(10f))
    val halfHeightMil = (375f / targetDist.coerceAtLeast(10f))
    val isHit =
      when (_hudState.value.simTargetType) {
        SimTargetType.IPSC_STATIC ->
          abs(poiXMil) <= halfWidthMil && abs(poiYMil) <= halfHeightMil
        SimTargetType.ZEROING_BULLSEYE ->
          hypot(poiXMil, poiYMil) <= (200f / targetDist.coerceAtLeast(10f))
        SimTargetType.MOVING_POPPER ->
          hypot(poiXMil, poiYMil) <= (160f / targetDist.coerceAtLeast(10f))
      }

    val zoneLabel =
      if (!isHit) {
        "MISS"
      } else {
        val radialMil = hypot(poiXMil, poiYMil)
        when {
          radialMil <= (60f / targetDist) -> "ALPHA"
          radialMil <= (140f / targetDist) -> "CHARLIE"
          else -> "DELTA"
        }
      }

    val impact = SimImpactPoint(xMil = poiXMil, yMil = poiYMil, isHit = isHit, zoneLabel = zoneLabel)
    _hudState.update {
      it.copy(simImpacts = (it.simImpacts + impact).takeLast(12))
    }
    if (shotTimerState.value.phase == com.example.hardware.TimerPhase.LISTENING) {
      shotTimerManager.registerShot()
    }
  }

  fun setReticleType(type: ReticleType) {
    val current = activeLoadout.value
    if (current.id > 0L) {
      viewModelScope.launch { repository.saveLoadout(current.copy(reticleType = type.name)) }
    }
  }

  fun toggleFocalPlane() {
    val current = activeLoadout.value
    val next =
      if (current.resolvedFocalPlane() == FocalPlaneMode.FFP) FocalPlaneMode.SFP
      else FocalPlaneMode.FFP
    if (current.id > 0L) {
      viewModelScope.launch { repository.saveLoadout(current.copy(focalPlane = next.name)) }
    }
  }

  fun toggleTurretUnit() {
    val current = activeLoadout.value
    val next =
      if (current.resolvedTurretUnit() == TurretUnit.MIL_01) TurretUnit.MOA_025
      else TurretUnit.MIL_01
    if (current.id > 0L) {
      viewModelScope.launch { repository.saveLoadout(current.copy(turretUnit = next.name)) }
    }
  }

  fun adjustTurret(deltaElevationClicks: Int, deltaWindageClicks: Int) {
    val current = activeLoadout.value
    val nextElev = (current.elevationClicks + deltaElevationClicks).coerceIn(-120, 120)
    val nextWind = (current.windageClicks + deltaWindageClicks).coerceIn(-120, 120)
    if (current.id > 0L) {
      viewModelScope.launch {
        repository.saveLoadout(
          current.copy(elevationClicks = nextElev, windageClicks = nextWind)
        )
      }
    }
  }

  fun resetZero() {
    val current = activeLoadout.value
    if (current.id > 0L) {
      viewModelScope.launch {
        repository.saveLoadout(current.copy(elevationClicks = 0, windageClicks = 0))
      }
    }
  }

  fun setReticleColor(color: ReticleColorOption) {
    viewModelScope.launch { prefsStore.setReticleColor(color) }
  }

  fun setReticleBrightness(value: Float) {
    viewModelScope.launch { prefsStore.setReticleBrightness(value) }
  }

  fun setTargetDistance(distanceM: Float) {
    viewModelScope.launch { prefsStore.setTargetDistance(distanceM) }
  }

  fun setStadiaReference(ref: StadiaReference) {
    viewModelScope.launch { prefsStore.setStadiaReference(ref) }
  }

  fun setStadiaMeasuredMils(mils: Float) {
    _hudState.update { it.copy(stadiaMeasuredMils = mils.coerceIn(5f, 150f)) }
  }

  fun toggleStadiaBrackets() {
    _hudState.update { it.copy(showStadiaBrackets = !it.showStadiaBrackets) }
  }

  fun lockStadiaRangeToBallistics() {
    val dist =
      BallisticsEngine.calculateStadiametricDistance(
        targetHeightMeters = userPrefs.value.stadiaReference.heightMeters,
        measuredMils = _hudState.value.stadiaMeasuredMils,
      )
    if (dist in 5f..95f) {
      setTargetDistance(dist)
      setStatusMessage("Range locked: ${dist.toInt()}m")
    }
  }

  fun setTimerBeepEnabled(enabled: Boolean) {
    viewModelScope.launch { prefsStore.setTimerBeepEnabled(enabled) }
  }

  fun setMicSensitivity(value: Float) {
    viewModelScope.launch { prefsStore.setMicSensitivity(value) }
  }

  fun startShotTimerDrill(hasMicPermission: Boolean) {
    peakCantDuringDrill = abs(sensorTelemetry.value.cantDegrees)
    shotTimerManager.updateConfig(
      sensitivity = userPrefs.value.micSensitivity,
      beepEnabled = userPrefs.value.timerBeepEnabled,
      hasMicPermission = hasMicPermission,
    )
    shotTimerManager.startDrill()
  }

  fun registerManualShot() {
    val cantNow = abs(sensorTelemetry.value.cantDegrees)
    if (cantNow > peakCantDuringDrill) peakCantDuringDrill = cantNow
    shotTimerManager.registerShot()
  }

  fun stopAndSaveShotTimerDrill() {
    val result = shotTimerManager.stopDrill()
    if (result.shotTimestampsMs.isNotEmpty()) {
      val loadout = activeLoadout.value
      val stability = sensorTelemetry.value.stabilityPercent
      val cantPeak = maxOf(peakCantDuringDrill, abs(sensorTelemetry.value.cantDegrees))
      val session =
        ShotSessionEntity(
          loadoutName = loadout.name,
          mode = _hudState.value.scopeMode.label,
          startDelayMs = result.plannedDelayMs,
          firstShotMs = (result.firstShotMs ?: 0L).toInt(),
          splitTimesCsv = result.splitIntervalsMs.joinToString(","),
          shotCount = result.shotTimestampsMs.size,
          avgStabilityPercent = stability,
          peakCantDeg = cantPeak,
          targetDistanceM = userPrefs.value.targetDistanceM,
        )
      viewModelScope.launch {
        repository.saveShotSession(session)
        setStatusMessage("Drill saved (${result.shotTimestampsMs.size} shots)")
      }
    }
  }

  fun resetShotTimer() {
    shotTimerManager.reset()
  }

  fun setRecordingState(recording: Boolean, seconds: Int = 0) {
    _hudState.update { it.copy(isRecording = recording, recordingSeconds = seconds) }
  }

  fun setStatusMessage(msg: String?) {
    _hudState.update { it.copy(statusMessage = msg) }
  }

  fun selectLoadout(id: Long) {
    viewModelScope.launch { prefsStore.setActiveLoadoutId(id) }
  }

  fun saveLoadout(
    id: Long = 0L,
    name: String,
    rifleClass: String,
    bbWeightGrams: Float,
    muzzleFps: Float,
    zeroDistanceM: Float,
    hopUpPreset: HopUpPreset,
    reticleType: ReticleType,
    focalPlane: FocalPlaneMode,
    turretUnit: TurretUnit,
    sightHeightMm: Float,
    existingElevationClicks: Int = 0,
    existingWindageClicks: Int = 0,
  ) {
    viewModelScope.launch {
      val savedId =
        repository.saveLoadout(
          LoadoutProfileEntity(
            id = id,
            name = name.ifBlank { "Custom Unit" },
            rifleClass = rifleClass.ifBlank { "AEG" },
            bbWeightGrams = bbWeightGrams.coerceIn(0.20f, 0.48f),
            muzzleFps = muzzleFps.coerceIn(200f, 650f),
            zeroDistanceM = zeroDistanceM.coerceIn(10f, 70f),
            hopUpPreset = hopUpPreset.name,
            reticleType = reticleType.name,
            focalPlane = focalPlane.name,
            turretUnit = turretUnit.name,
            elevationClicks = existingElevationClicks,
            windageClicks = existingWindageClicks,
            sightHeightMm = sightHeightMm.coerceIn(25f, 85f),
          )
        )
      prefsStore.setActiveLoadoutId(savedId)
    }
  }

  fun deleteLoadout(id: Long) {
    viewModelScope.launch {
      if (loadouts.value.size > 1) {
        repository.deleteLoadout(id)
        val remaining = loadouts.value.firstOrNull { it.id != id }
        if (remaining != null && userPrefs.value.activeLoadoutId == id) {
          prefsStore.setActiveLoadoutId(remaining.id)
        }
      }
    }
  }

  fun deleteSession(id: Long) {
    viewModelScope.launch { repository.deleteShotSession(id) }
  }

  fun clearSessions() {
    viewModelScope.launch { repository.clearAllSessions() }
  }

  override fun onCleared() {
    super.onCleared()
    sensorManager.stop()
    shotTimerManager.reset()
  }

  private fun fallbackLoadout() =
    LoadoutProfileEntity(
      id = 1L,
      name = "VSR-10 Sniper Spring",
      rifleClass = "Sniper Bolt-Action",
      bbWeightGrams = 0.40f,
      muzzleFps = 450f,
      zeroDistanceM = 35f,
    )
}
