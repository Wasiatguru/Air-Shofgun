package com.example.ui.scope

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ScopeUserPrefs
import com.example.data.local.entity.LoadoutProfileEntity
import com.example.domain.ballistics.BallisticsEngine
import com.example.domain.model.BallisticSolution
import com.example.domain.model.FocalPlaneMode
import com.example.domain.model.ReticleColorOption
import com.example.domain.model.ReticleType
import com.example.domain.model.SensorTelemetry
import com.example.domain.model.SimTargetType
import com.example.domain.model.StadiaReference
import com.example.domain.model.TurretUnit
import com.example.hardware.ShotTimerState
import com.example.hardware.TimerPhase
import com.example.ui.ScopeHudUiState
import com.example.ui.ScopeToolPanel
import com.example.ui.theme.NvgGreen
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalSurfaceElevated
import com.example.ui.theme.TacticalTextPrimary
import com.example.ui.theme.TacticalTextSecondary
import kotlin.math.abs

@Composable
fun ScopeToolSideDrawer(
  panel: ScopeToolPanel,
  hudState: ScopeHudUiState,
  loadout: LoadoutProfileEntity,
  prefs: ScopeUserPrefs,
  ballisticSolution: BallisticSolution,
  telemetry: SensorTelemetry,
  timerState: ShotTimerState,
  hasMicPermission: Boolean,
  onClose: () -> Unit,
  onSelectReticle: (ReticleType) -> Unit,
  onSelectReticleColor: (ReticleColorOption) -> Unit,
  onBrightnessChange: (Float) -> Unit,
  onToggleFocalPlane: () -> Unit,
  onAdjustTurret: (Int, Int) -> Unit,
  onToggleTurretUnit: () -> Unit,
  onResetZero: () -> Unit,
  onTargetDistanceChange: (Float) -> Unit,
  onSelectStadiaRef: (StadiaReference) -> Unit,
  onStadiaMilsChange: (Float) -> Unit,
  onLockStadiaRange: () -> Unit,
  onToggleBeep: (Boolean) -> Unit,
  onMicSensitivityChange: (Float) -> Unit,
  onStartTimer: () -> Unit,
  onManualShot: () -> Unit,
  onStopAndSaveTimer: () -> Unit,
  onRequestMicPermission: () -> Unit,
  onSelectSimTarget: (SimTargetType) -> Unit,
  onClearImpacts: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier =
      modifier
        .width(292.dp)
        .fillMaxHeight()
        .clip(RoundedCornerShape(16.dp))
        .background(TacticalSurface.copy(alpha = 0.94f))
        .border(1.dp, TacticalBorder, RoundedCornerShape(16.dp))
        .padding(12.dp)
        .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text =
          when (panel) {
            ScopeToolPanel.RETICLE -> "RETICLE & OPTICS"
            ScopeToolPanel.TURRET -> "ZEROING TURRETS"
            ScopeToolPanel.BALLISTICS -> "BB BALLISTICS"
            ScopeToolPanel.RANGEFINDER -> "STADIA RANGEFINDER"
            ScopeToolPanel.TIMER_SWAY -> "SHOT TIMER & SWAY"
            ScopeToolPanel.SIM_TARGET -> "SIM TARGET DRILLS"
            ScopeToolPanel.NONE -> ""
          },
        style = MaterialTheme.typography.titleMedium,
        color = NvgGreen,
      )
      IconButton(onClick = onClose, modifier = Modifier.minimumInteractiveComponentSize()) {
        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cd_back), tint = TacticalTextSecondary)
      }
    }
    HorizontalDivider(color = TacticalBorder)

    when (panel) {
      ScopeToolPanel.RETICLE ->
        ReticlePanelContent(
          loadout = loadout,
          prefs = prefs,
          zoomRatio = hudState.zoomRatio,
          onSelectReticle = onSelectReticle,
          onSelectColor = onSelectReticleColor,
          onBrightnessChange = onBrightnessChange,
          onToggleFocalPlane = onToggleFocalPlane,
        )
      ScopeToolPanel.TURRET ->
        TurretPanelContent(
          loadout = loadout,
          onAdjustTurret = onAdjustTurret,
          onToggleUnit = onToggleTurretUnit,
          onResetZero = onResetZero,
        )
      ScopeToolPanel.BALLISTICS ->
        BallisticsPanelContent(
          loadout = loadout,
          targetDistanceM = prefs.targetDistanceM,
          solution = ballisticSolution,
          onTargetDistanceChange = onTargetDistanceChange,
        )
      ScopeToolPanel.RANGEFINDER ->
        RangefinderPanelContent(
          prefs = prefs,
          stadiaMils = hudState.stadiaMeasuredMils,
          azimuthDeg = telemetry.azimuthDegrees,
          cardinal = telemetry.cardinalDirection,
          onSelectRef = onSelectStadiaRef,
          onMilsChange = onStadiaMilsChange,
          onLockRange = onLockStadiaRange,
        )
      ScopeToolPanel.TIMER_SWAY ->
        TimerSwayPanelContent(
          telemetry = telemetry,
          timerState = timerState,
          prefs = prefs,
          hasMicPermission = hasMicPermission,
          onToggleBeep = onToggleBeep,
          onSensitivityChange = onMicSensitivityChange,
          onStartTimer = onStartTimer,
          onManualShot = onManualShot,
          onStopAndSave = onStopAndSaveTimer,
          onRequestMic = onRequestMicPermission,
        )
      ScopeToolPanel.SIM_TARGET ->
        SimTargetPanelContent(
          currentType = hudState.simTargetType,
          impactsCount = hudState.simImpacts.size,
          hitsCount = hudState.simImpacts.count { it.isHit },
          onSelectTarget = onSelectSimTarget,
          onClearImpacts = onClearImpacts,
        )
      ScopeToolPanel.NONE -> Unit
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReticlePanelContent(
  loadout: LoadoutProfileEntity,
  prefs: ScopeUserPrefs,
  zoomRatio: Float,
  onSelectReticle: (ReticleType) -> Unit,
  onSelectColor: (ReticleColorOption) -> Unit,
  onBrightnessChange: (Float) -> Unit,
  onToggleFocalPlane: () -> Unit,
) {
  val fp = loadout.resolvedFocalPlane()
  Text("Reticle Pattern", style = MaterialTheme.typography.labelLarge, color = TacticalTextSecondary)
  FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    ReticleType.entries.forEach { type ->
      FilterChip(
        selected = loadout.resolvedReticle() == type,
        onClick = { onSelectReticle(type) },
        label = { Text(type.label, style = MaterialTheme.typography.labelMedium) },
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = TacticalSurfaceElevated, selectedLabelColor = NvgGreen),
      )
    }
  }

  Text("Focal Plane Mode", style = MaterialTheme.typography.labelLarge, color = TacticalTextSecondary)
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(fp.fullName, style = MaterialTheme.typography.bodyMedium, color = TacticalTextPrimary)
      val factor = if (fp == FocalPlaneMode.FFP) 1.0f else 4.0f / zoomRatio.coerceAtLeast(1f)
      Text(
        if (fp == FocalPlaneMode.FFP) "True MIL at all zooms (1:1)"
        else String.format("SFP @ 4x cal: 1 hash = %.2f MIL", factor),
        style = MaterialTheme.typography.labelSmall,
        color = TacticalAmber,
      )
    }
    OutlinedButton(onClick = onToggleFocalPlane, modifier = Modifier.minimumInteractiveComponentSize()) {
      Text(fp.label)
    }
  }

  Text("Illumination Color", style = MaterialTheme.typography.labelLarge, color = TacticalTextSecondary)
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    ReticleColorOption.entries.forEach { opt ->
      val swatch =
        when (opt) {
          ReticleColorOption.RED -> Color(0xFFFF2A2A)
          ReticleColorOption.GREEN -> NvgGreen
          ReticleColorOption.BLACK -> Color(0xFF1A2024)
        }
      FilterChip(
        selected = prefs.reticleColor == opt,
        onClick = { onSelectColor(opt) },
        leadingIcon = { Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(swatch)) },
        label = { Text(opt.label, style = MaterialTheme.typography.labelMedium) },
      )
    }
  }

  Text(
    "Brightness: ${(prefs.reticleBrightness * 100).toInt()}%",
    style = MaterialTheme.typography.labelLarge,
    color = TacticalTextSecondary,
  )
  Slider(
    value = prefs.reticleBrightness,
    onValueChange = onBrightnessChange,
    valueRange = 0.15f..1.0f,
    colors = SliderDefaults.colors(thumbColor = NvgGreen, activeTrackColor = NvgGreen),
  )
}

@Composable
private fun TurretPanelContent(
  loadout: LoadoutProfileEntity,
  onAdjustTurret: (Int, Int) -> Unit,
  onToggleUnit: () -> Unit,
  onResetZero: () -> Unit,
) {
  val unit = loadout.resolvedTurretUnit()
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text("Click Step: ${unit.label}", style = MaterialTheme.typography.labelLarge, color = TacticalAmber)
    OutlinedButton(onClick = onToggleUnit, modifier = Modifier.minimumInteractiveComponentSize()) {
      Text("Switch Unit")
    }
  }

  // Elevation & Windage Readout
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(8.dp))
        .background(TacticalSurfaceElevated)
        .padding(10.dp),
    horizontalArrangement = Arrangement.SpaceAround,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text("ELEVATION", style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary)
      Text(
        String.format("%+d clk (%.2f MIL)", loadout.elevationClicks, loadout.elevationMil()),
        style = MaterialTheme.typography.labelMedium,
        color = NvgGreen,
      )
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text("WINDAGE", style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary)
      Text(
        String.format("%+d clk (%.2f MIL)", loadout.windageClicks, loadout.windageMil()),
        style = MaterialTheme.typography.labelMedium,
        color = TacticalCyan,
      )
    }
  }

  // Glove-friendly tactile turret cross pad
  Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
    Button(
      onClick = { onAdjustTurret(1, 0) },
      modifier = Modifier.size(width = 112.dp, height = 48.dp).testTag("turret_up_button"),
      colors = ButtonDefaults.buttonColors(containerColor = TacticalSurfaceElevated, contentColor = NvgGreen),
    ) {
      Icon(Icons.Default.KeyboardArrowUp, contentDescription = stringResource(R.string.cd_turret_up))
      Text("UP")
    }
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
      Button(
        onClick = { onAdjustTurret(0, -1) },
        modifier = Modifier.size(width = 104.dp, height = 48.dp).testTag("turret_left_button"),
        colors = ButtonDefaults.buttonColors(containerColor = TacticalSurfaceElevated, contentColor = TacticalCyan),
      ) {
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.cd_turret_left))
        Text("L")
      }
      Button(
        onClick = { onAdjustTurret(0, 1) },
        modifier = Modifier.size(width = 104.dp, height = 48.dp).testTag("turret_right_button"),
        colors = ButtonDefaults.buttonColors(containerColor = TacticalSurfaceElevated, contentColor = TacticalCyan),
      ) {
        Text("R")
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.cd_turret_right))
      }
    }
    Spacer(Modifier.height(6.dp))
    Button(
      onClick = { onAdjustTurret(-1, 0) },
      modifier = Modifier.size(width = 112.dp, height = 48.dp).testTag("turret_down_button"),
      colors = ButtonDefaults.buttonColors(containerColor = TacticalSurfaceElevated, contentColor = NvgGreen),
    ) {
      Icon(Icons.Default.KeyboardArrowDown, contentDescription = stringResource(R.string.cd_turret_down))
      Text("DN")
    }
  }

  OutlinedButton(
    onClick = onResetZero,
    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("reset_zero_button"),
  ) {
    Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.cd_reset_zero))
    Spacer(Modifier.width(6.dp))
    Text("RESET ZERO (0.0)")
  }
}

@Composable
private fun BallisticsPanelContent(
  loadout: LoadoutProfileEntity,
  targetDistanceM: Float,
  solution: BallisticSolution,
  onTargetDistanceChange: (Float) -> Unit,
) {
  val muzzleJ = BallisticsEngine.fpsToJoules(loadout.muzzleFps, loadout.bbWeightGrams)
  Text(
    "${loadout.name} • ${String.format("%.2fg", loadout.bbWeightGrams)} @ ${loadout.muzzleFps.toInt()} FPS (${String.format("%.2fJ", muzzleJ)})",
    style = MaterialTheme.typography.labelMedium,
    color = TacticalTextSecondary,
  )
  Text(
    "Target Distance: ${targetDistanceM.toInt()} m (Zero @ ${loadout.zeroDistanceM.toInt()} m)",
    style = MaterialTheme.typography.labelLarge,
    color = TacticalAmber,
  )
  Slider(
    value = targetDistanceM,
    onValueChange = onTargetDistanceChange,
    valueRange = 10f..80f,
    colors = SliderDefaults.colors(thumbColor = TacticalAmber, activeTrackColor = TacticalAmber),
  )

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(8.dp))
        .background(TacticalSurfaceElevated)
        .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    MetricRow("Holdover", String.format("%+.2f MIL (%+.1f MOA)", solution.holdoverMil, solution.holdoverMoa), TacticalAmber)
    MetricRow("BB Drop", String.format("%+.1f cm", solution.dropCm), TacticalTextPrimary)
    MetricRow("Flight Time", "${solution.timeOfFlightMs} ms", TacticalTextPrimary)
    MetricRow("Impact Vel", "${solution.impactVelocityFps} FPS (${String.format("%.2fJ", solution.impactEnergyJ)})", NvgGreen)
    MetricRow(
      "Cant Drift",
      String.format("%+.1f cm (%+.2f MIL)", solution.cantDriftCm, solution.cantDriftMil),
      if (abs(solution.cantDriftCm) > 4f) TacticalCrimson else TacticalCyan,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RangefinderPanelContent(
  prefs: ScopeUserPrefs,
  stadiaMils: Float,
  azimuthDeg: Float,
  cardinal: String,
  onSelectRef: (StadiaReference) -> Unit,
  onMilsChange: (Float) -> Unit,
  onLockRange: () -> Unit,
) {
  val computedDist =
    BallisticsEngine.calculateStadiametricDistance(prefs.stadiaReference.heightMeters, stadiaMils)

  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(8.dp))
        .background(TacticalSurfaceElevated)
        .padding(10.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column {
      Text("EST. RANGE", style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary)
      Text(String.format("%.1f m", computedDist), style = MaterialTheme.typography.titleLarge, color = TacticalCyan)
    }
    Column(horizontalAlignment = Alignment.End) {
      Text("HEADING", style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary)
      Text("${azimuthDeg.toInt()}° $cardinal", style = MaterialTheme.typography.titleLarge, color = NvgGreen)
    }
  }

  Text("Target Reference Height", style = MaterialTheme.typography.labelLarge, color = TacticalTextSecondary)
  FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    StadiaReference.entries.forEach { ref ->
      FilterChip(
        selected = prefs.stadiaReference == ref,
        onClick = { onSelectRef(ref) },
        label = { Text(ref.label, style = MaterialTheme.typography.labelSmall) },
      )
    }
  }

  Text(
    "Bracket Height: ${String.format("%.1f MIL", stadiaMils)}",
    style = MaterialTheme.typography.labelLarge,
    color = TacticalCyan,
  )
  Slider(
    value = stadiaMils,
    onValueChange = onMilsChange,
    valueRange = 10f..120f,
    colors = SliderDefaults.colors(thumbColor = TacticalCyan, activeTrackColor = TacticalCyan),
  )

  Button(
    onClick = onLockRange,
    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
    colors = ButtonDefaults.buttonColors(containerColor = TacticalCyan, contentColor = TacticalObsidian),
  ) {
    Text("LOCK ${computedDist.toInt()}m TO HOLDOVER", fontWeight = FontWeight.Bold)
  }
}

@Composable
private fun TimerSwayPanelContent(
  telemetry: SensorTelemetry,
  timerState: ShotTimerState,
  prefs: ScopeUserPrefs,
  hasMicPermission: Boolean,
  onToggleBeep: (Boolean) -> Unit,
  onSensitivityChange: (Float) -> Unit,
  onStartTimer: () -> Unit,
  onManualShot: () -> Unit,
  onStopAndSave: () -> Unit,
  onRequestMic: () -> Unit,
) {
  // Sway Stability Box + Live Gyro Graph
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(8.dp))
        .background(TacticalSurfaceElevated)
        .padding(8.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(
        "STABILITY ${telemetry.stabilityPercent.toInt()}%",
        style = MaterialTheme.typography.labelLarge,
        color = if (telemetry.stabilityPercent >= 75f) NvgGreen else TacticalAmber,
      )
      Text(
        String.format("SWAY %.2f MIL", telemetry.swayRadiusMil),
        style = MaterialTheme.typography.labelMedium,
        color = TacticalCyan,
      )
    }
    Canvas(modifier = Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(6.dp)).background(TacticalObsidian)) {
      val samples = telemetry.swayHistory
      if (samples.size >= 2) {
        val stepX = size.width / (samples.size - 1).coerceAtLeast(1)
        val path = Path()
        samples.forEachIndexed { idx, s ->
          val x = idx * stepX
          val y = size.height * (1f - (s.stabilityPercent / 100f).coerceIn(0f, 1f))
          if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color = NvgGreen, style = Stroke(width = 2.5f))
      } else {
        drawLine(TacticalBorder, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), 1.5f)
      }
    }
  }

  // Shot Timer Controls
  val phaseLabel =
    when (timerState.phase) {
      TimerPhase.IDLE -> "READY"
      TimerPhase.STANDBY -> "WAIT FOR BEEP..."
      TimerPhase.LISTENING -> String.format("TIME %.2fs", timerState.elapsedAfterBeepMs / 1000f)
      TimerPhase.FINISHED -> "DRILL COMPLETE (${timerState.shotTimestampsMs.size} shots)"
    }
  Text(phaseLabel, style = MaterialTheme.typography.titleMedium, color = TacticalAmber)

  if (!hasMicPermission) {
    OutlinedButton(onClick = onRequestMic, modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()) {
      Icon(Icons.Default.Mic, contentDescription = null)
      Spacer(Modifier.width(6.dp))
      Text("Enable Mic Shot Detection")
    }
  } else {
    Text(
      "Mic Sensitivity: ${(prefs.micSensitivity * 100).toInt()}%",
      style = MaterialTheme.typography.labelSmall,
      color = TacticalTextSecondary,
    )
    Slider(
      value = prefs.micSensitivity,
      onValueChange = onSensitivityChange,
      valueRange = 0.1f..1.0f,
    )
  }

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text("Random Start Beep", style = MaterialTheme.typography.bodyMedium, color = TacticalTextPrimary)
    Switch(checked = prefs.timerBeepEnabled, onCheckedChange = onToggleBeep)
  }

  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
    if (timerState.phase == TimerPhase.IDLE || timerState.phase == TimerPhase.FINISHED) {
      Button(
        onClick = onStartTimer,
        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("start_timer_button"),
        colors = ButtonDefaults.buttonColors(containerColor = NvgGreen, contentColor = TacticalObsidian),
      ) {
        Icon(Icons.Default.PlayArrow, contentDescription = null)
        Spacer(Modifier.width(4.dp))
        Text("START")
      }
    } else {
      Button(
        onClick = onManualShot,
        enabled = timerState.phase == TimerPhase.LISTENING,
        modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
        colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = TacticalObsidian),
      ) {
        Text("LOG SHOT")
      }
      Button(
        onClick = onStopAndSave,
        modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
        colors = ButtonDefaults.buttonColors(containerColor = TacticalCrimson, contentColor = TacticalTextPrimary),
      ) {
        Icon(Icons.Default.Stop, contentDescription = null)
        Text("SAVE")
      }
    }
  }

  if (timerState.shotTimestampsMs.isNotEmpty()) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      timerState.shotTimestampsMs.takeLast(5).forEachIndexed { idx, ms ->
        val split = if (idx == 0) ms else ms - timerState.shotTimestampsMs[idx - 1]
        Text(
          String.format("Shot #%d: %.2fs  (Split +%.2fs)", idx + 1, ms / 1000f, split / 1000f),
          style = MaterialTheme.typography.labelMedium,
          color = TacticalTextPrimary,
        )
      }
    }
  }
}

@Composable
private fun SimTargetPanelContent(
  currentType: SimTargetType,
  impactsCount: Int,
  hitsCount: Int,
  onSelectTarget: (SimTargetType) -> Unit,
  onClearImpacts: () -> Unit,
) {
  Text("Target Scenario", style = MaterialTheme.typography.labelLarge, color = TacticalTextSecondary)
  SimTargetType.entries.forEach { t ->
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .clip(RoundedCornerShape(8.dp))
          .background(if (currentType == t) TacticalSurfaceElevated else TacticalObsidian)
          .border(1.dp, if (currentType == t) NvgGreen else TacticalBorder, RoundedCornerShape(8.dp))
          .clickable { onSelectTarget(t) }
          .padding(12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(t.label, style = MaterialTheme.typography.bodyMedium, color = TacticalTextPrimary)
      if (currentType == t) {
        Text("ACTIVE", style = MaterialTheme.typography.labelSmall, color = NvgGreen)
      }
    }
  }
  Text("Shots: $impactsCount | Hits: $hitsCount", style = MaterialTheme.typography.labelLarge, color = TacticalAmber)
  OutlinedButton(onClick = onClearImpacts, modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()) {
    Text("Clear BB Marks")
  }
}

@Composable
private fun MetricRow(label: String, value: String, valueColor: Color) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label, style = MaterialTheme.typography.labelMedium, color = TacticalTextSecondary)
    Text(value, style = MaterialTheme.typography.labelMedium, color = valueColor)
  }
}
