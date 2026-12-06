package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ScopeUserPrefs
import com.example.data.local.entity.LoadoutProfileEntity
import com.example.data.local.entity.ShotSessionEntity
import com.example.domain.ballistics.BallisticsEngine
import com.example.domain.model.BallisticSolution
import com.example.domain.model.ScopeMode
import com.example.ui.scope.ScopeOverlayCanvasPainter
import com.example.ui.scope.ScopeOverlaySpec
import com.example.ui.theme.NvgGreen
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalSurfaceElevated
import com.example.ui.theme.TacticalTextPrimary
import com.example.ui.theme.TacticalTextSecondary

@Composable
fun HubScreen(
  activeLoadout: LoadoutProfileEntity,
  prefs: ScopeUserPrefs,
  solution: BallisticSolution,
  recentSessions: List<ShotSessionEntity>,
  onLaunchScope: (ScopeMode) -> Unit,
  onNavigateLoadouts: () -> Unit,
  onNavigateBallistics: () -> Unit,
  onNavigateShotLog: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Tactical Header
      item {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "AIRSOFT SCOPE TRAINER",
            style = MaterialTheme.typography.displaySmall,
            color = NvgGreen,
          )
          Text(
            text = "Optical zeroing, FFP/SFP drills, ballistics holdover & ScopeCam telemetry",
            style = MaterialTheme.typography.bodyMedium,
            color = TacticalTextSecondary,
          )
        }
      }

      // Active Loadout + Mini Reticle Preview Hero Card
      item {
        val muzzleJ =
          BallisticsEngine.fpsToJoules(activeLoadout.muzzleFps, activeLoadout.bbWeightGrams)
        Card(
          colors = CardDefaults.cardColors(containerColor = TacticalSurface),
          shape = RoundedCornerShape(16.dp),
          modifier =
            Modifier.fillMaxWidth().border(1.dp, TacticalBorder, RoundedCornerShape(16.dp)),
        ) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .background(
                  Brush.horizontalGradient(
                    listOf(TacticalSurface, TacticalSurfaceElevated)
                  )
                )
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            // Mini Live Reticle Preview
            Box(
              modifier =
                Modifier.size(96.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(TacticalObsidian)
                  .border(1.dp, TacticalBorder, RoundedCornerShape(14.dp)),
              contentAlignment = Alignment.Center,
            ) {
              val spec =
                ScopeOverlaySpec(
                  reticleType = activeLoadout.resolvedReticle(),
                  reticleColor = prefs.reticleColor,
                  reticleBrightness = prefs.reticleBrightness,
                  focalPlane = activeLoadout.resolvedFocalPlane(),
                  zoomRatio = 4.0f,
                  elevationMil = activeLoadout.elevationMil(),
                  windageMil = activeLoadout.windageMil(),
                  holdoverMil = solution.holdoverMil,
                  cantDegrees = 0f,
                  targetDistanceM = prefs.targetDistanceM,
                  stadiaMeasuredMils = 40f,
                  showStadiaBrackets = false,
                )
              Canvas(modifier = Modifier.fillMaxSize()) {
                drawIntoCanvas { canvas ->
                  ScopeOverlayCanvasPainter.drawScopeOverlay(
                    canvas = canvas.nativeCanvas,
                    width = size.width,
                    height = size.height,
                    spec = spec,
                  )
                }
              }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = "ACTIVE LOADOUT",
                style = MaterialTheme.typography.labelSmall,
                color = TacticalAmber,
              )
              Text(
                text = activeLoadout.name,
                style = MaterialTheme.typography.titleLarge,
                color = TacticalTextPrimary,
              )
              Text(
                text =
                  String.format(
                    "%.2fg BB • %d FPS (%.2fJ) • Zero %dm",
                    activeLoadout.bbWeightGrams,
                    activeLoadout.muzzleFps.toInt(),
                    muzzleJ,
                    activeLoadout.zeroDistanceM.toInt(),
                  ),
                style = MaterialTheme.typography.labelMedium,
                color = TacticalTextSecondary,
              )
              Text(
                text =
                  String.format(
                    "%s • %s • ELV %+d / WND %+d",
                    activeLoadout.resolvedReticle().label,
                    activeLoadout.resolvedFocalPlane().label,
                    activeLoadout.elevationClicks,
                    activeLoadout.windageClicks,
                  ),
                style = MaterialTheme.typography.labelSmall,
                color = NvgGreen,
              )
            }
          }
        }
      }

      // Primary Launch Action Cards (Landscape Locked Scope)
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Button(
            onClick = { onLaunchScope(ScopeMode.CAMERA) },
            modifier =
              Modifier.weight(1f)
                .height(74.dp)
                .minimumInteractiveComponentSize()
                .testTag("launch_live_camera_button"),
            shape = RoundedCornerShape(14.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = NvgGreen,
                contentColor = TacticalObsidian,
              ),
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Icon(Icons.Default.CameraAlt, contentDescription = null)
              Spacer(Modifier.height(2.dp))
              Text("LIVE SCOPE CAM", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
          }

          OutlinedButton(
            onClick = { onLaunchScope(ScopeMode.SIMULATION) },
            modifier =
              Modifier.weight(1f)
                .height(74.dp)
                .minimumInteractiveComponentSize()
                .testTag("launch_sim_scope_button"),
            shape = RoundedCornerShape(14.dp),
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Icon(Icons.Default.PlayArrow, contentDescription = null, tint = TacticalAmber)
              Spacer(Modifier.height(2.dp))
              Text(
                "2D TARGET SIM",
                style = MaterialTheme.typography.titleMedium,
                color = TacticalAmber,
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }
      }

      // Quick Telemetry Summary Cards
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          QuickSummaryCard(
            title = "HOLDOVER @ ${prefs.targetDistanceM.toInt()}m",
            headline = String.format("%+.2f MIL", solution.holdoverMil),
            subtext = String.format("Drop %.1fcm • %dms", solution.dropCm, solution.timeOfFlightMs),
            accent = TacticalAmber,
            icon = Icons.Default.Calculate,
            onClick = onNavigateBallistics,
            modifier = Modifier.weight(1f),
          )
          val lastDrill = recentSessions.firstOrNull()
          QuickSummaryCard(
            title = "LAST SHOT DRILL",
            headline =
              if (lastDrill != null) String.format("%.2fs", lastDrill.firstShotMs / 1000f)
              else "--.-- s",
            subtext =
              if (lastDrill != null)
                "${lastDrill.shotCount} shots • ${lastDrill.avgStabilityPercent.toInt()}% stab"
              else "Run timer in Scope HUD",
            accent = TacticalCyan,
            icon = Icons.Default.Timer,
            onClick = onNavigateShotLog,
            modifier = Modifier.weight(1f),
          )
        }
      }

      // Training Modules Checklist
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = TacticalSurface),
          shape = RoundedCornerShape(14.dp),
          modifier =
            Modifier.fillMaxWidth()
              .border(1.dp, TacticalBorder, RoundedCornerShape(14.dp))
              .clickable(onClick = onNavigateLoadouts),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Default.Tune, contentDescription = null, tint = NvgGreen)
              Column {
                Text("Unit Loadouts & Zero Presets", style = MaterialTheme.typography.titleMedium, color = TacticalTextPrimary)
                Text(
                  "Manage Sniper Spring, DMR, AEG zeroing clicks and BB weights",
                  style = MaterialTheme.typography.bodyMedium,
                  color = TacticalTextSecondary,
                )
              }
            }
            Icon(Icons.Default.GpsFixed, contentDescription = null, tint = TacticalTextSecondary)
          }
        }
      }
    }
  }
}

@Composable
private fun QuickSummaryCard(
  title: String,
  headline: String,
  subtext: String,
  accent: Color,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = TacticalSurface),
    shape = RoundedCornerShape(14.dp),
    modifier =
      modifier
        .border(1.dp, TacticalBorder, RoundedCornerShape(14.dp))
        .clickable(onClick = onClick),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary)
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
      }
      Text(headline, style = MaterialTheme.typography.headlineMedium, color = accent)
      Text(subtext, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary)
    }
  }
}
