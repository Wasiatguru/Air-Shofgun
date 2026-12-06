package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.LoadoutProfileEntity
import com.example.domain.ballistics.BallisticsEngine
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BallisticsScreen(
  activeLoadout: LoadoutProfileEntity,
  targetDistanceM: Float,
  onTargetDistanceChange: (Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  var bbWeight by remember(activeLoadout.id) { mutableFloatStateOf(activeLoadout.bbWeightGrams) }
  var useJoules by remember { mutableStateOf(false) }
  var muzzleFps by remember(activeLoadout.id) { mutableFloatStateOf(activeLoadout.muzzleFps) }
  var zeroDist by remember(activeLoadout.id) { mutableFloatStateOf(activeLoadout.zeroDistanceM) }
  var simCantDeg by remember { mutableFloatStateOf(0f) }

  val joules = BallisticsEngine.fpsToJoules(muzzleFps, bbWeight)
  val solution =
    remember(bbWeight, muzzleFps, zeroDist, targetDistanceM, simCantDeg, activeLoadout.hopUpPreset) {
      BallisticsEngine.solveAtDistance(
        bbWeightGrams = bbWeight,
        muzzleFps = muzzleFps,
        zeroDistanceM = zeroDist,
        targetDistanceM = targetDistanceM,
        hopUpFactor = activeLoadout.resolvedHopUp().liftFactor,
        sightHeightMm = activeLoadout.sightHeightMm,
        cantDegrees = simCantDeg,
      )
    }
  val dropTable =
    remember(bbWeight, muzzleFps, zeroDist, activeLoadout.hopUpPreset) {
      BallisticsEngine.generateDropTable(
        bbWeightGrams = bbWeight,
        muzzleFps = muzzleFps,
        zeroDistanceM = zeroDist,
        hopUpFactor = activeLoadout.resolvedHopUp().liftFactor,
        sightHeightMm = activeLoadout.sightHeightMm,
      )
    }
  val baseline020Table =
    remember(muzzleFps, zeroDist) {
      BallisticsEngine.generateDropTable(
        bbWeightGrams = 0.20f,
        muzzleFps = BallisticsEngine.joulesToFps(joules, 0.20f),
        zeroDistanceM = zeroDist,
      )
    }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Text("BB BALLISTICS & HOLDOVER", style = MaterialTheme.typography.headlineMedium, color = TacticalAmber)
        Text(
          "Compare BB mass (0.20g–0.48g), FPS/Joule energy retention, hop-up cant drift, and holdover curve.",
          style = MaterialTheme.typography.bodyMedium,
          color = TacticalTextSecondary,
        )
      }

      // Input Parameters Card
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = TacticalSurface),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().border(1.dp, TacticalBorder, RoundedCornerShape(14.dp)),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(String.format("BB Weight: %.2fg", bbWeight), style = MaterialTheme.typography.labelLarge, color = TacticalAmber)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              listOf(0.20f, 0.25f, 0.28f, 0.30f, 0.32f, 0.36f, 0.40f, 0.45f, 0.48f).forEach { w ->
                FilterChip(
                  selected = abs(bbWeight - w) < 0.005f,
                  onClick = { bbWeight = w },
                  label = { Text(String.format("%.2fg", w), style = MaterialTheme.typography.labelSmall) },
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                if (useJoules) String.format("Energy: %.2f J (%d FPS)", joules, muzzleFps.toInt())
                else String.format("Velocity: %d FPS (%.2f J)", muzzleFps.toInt(), joules),
                style = MaterialTheme.typography.labelLarge,
                color = NvgGreen,
              )
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = !useJoules, onClick = { useJoules = false }, label = { Text("FPS") })
                FilterChip(selected = useJoules, onClick = { useJoules = true }, label = { Text("Joule") })
              }
            }

            if (useJoules) {
              Slider(
                value = joules.coerceIn(0.4f, 3.5f),
                onValueChange = { j -> muzzleFps = BallisticsEngine.joulesToFps(j, bbWeight) },
                valueRange = 0.4f..3.5f,
              )
            } else {
              Slider(
                value = muzzleFps.coerceIn(220f, 600f),
                onValueChange = { muzzleFps = it },
                valueRange = 220f..600f,
              )
            }

            Text("Target Distance: ${targetDistanceM.toInt()} m  |  Zero: ${zeroDist.toInt()} m", style = MaterialTheme.typography.labelLarge)
            Slider(
              value = targetDistanceM,
              onValueChange = onTargetDistanceChange,
              valueRange = 10f..80f,
              colors = SliderDefaults.colors(thumbColor = TacticalAmber, activeTrackColor = TacticalAmber),
            )

            Text(
              String.format("Simulated Rifle Cant: %.1f°  (Hop-Up Lateral Drift: %+.1f cm)", simCantDeg, solution.cantDriftCm),
              style = MaterialTheme.typography.labelLarge,
              color = if (abs(simCantDeg) > 2.0f) TacticalCrimson else TacticalCyan,
            )
            Slider(
              value = simCantDeg,
              onValueChange = { simCantDeg = it },
              valueRange = -15f..15f,
              colors =
                SliderDefaults.colors(
                  thumbColor = if (abs(simCantDeg) > 2f) TacticalCrimson else TacticalCyan,
                  activeTrackColor = if (abs(simCantDeg) > 2f) TacticalCrimson else TacticalCyan,
                ),
            )
          }
        }
      }

      // Live Trajectory Comparison Chart (Current BB vs 0.20g at same Joules)
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = TacticalSurface),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().border(1.dp, TacticalBorder, RoundedCornerShape(14.dp)),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("TRAJECTORY DROP CURVE (10–70m)", style = MaterialTheme.typography.labelLarge, color = TacticalTextPrimary)
              Text(
                String.format("%.2fg (Green) vs 0.20g (Gray)", bbWeight),
                style = MaterialTheme.typography.labelSmall,
                color = TacticalTextSecondary,
              )
            }
            Canvas(
              modifier =
                Modifier.fillMaxWidth()
                  .height(145.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(TacticalObsidian)
                  .padding(10.dp)
            ) {
              val w = size.width
              val h = size.height
              val losY = h * 0.28f
              // Line of sight
              drawLine(TacticalBorder, Offset(0f, losY), Offset(w, losY), strokeWidth = 2f)

              fun drawCurve(rows: List<com.example.domain.model.BallisticTableRow>, color: Color) {
                if (rows.size < 2) return
                val path = Path()
                rows.forEachIndexed { idx, row ->
                  val x = ((row.distanceM - 10f) / 60f).coerceIn(0f, 1f) * w
                  val y = (losY - (row.dropCm / 220f) * (h * 0.65f)).coerceIn(4f, h - 4f)
                  if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, color = color, style = Stroke(width = 3.5f))
              }

              drawCurve(baseline020Table, Color(0xFF5D707A))
              drawCurve(dropTable, NvgGreen)

              // Selected Target Distance Vertical Marker
              val tx = ((targetDistanceM - 10f) / 60f).coerceIn(0f, 1f) * w
              drawLine(TacticalAmber, Offset(tx, 0f), Offset(tx, h), strokeWidth = 2f)
            }
          }
        }
      }

      // Drop Table Header
      item {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
              .background(TacticalSurfaceElevated)
              .padding(horizontal = 12.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text("DIST", style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary, modifier = Modifier.weight(0.8f))
          Text("DROP", style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary, modifier = Modifier.weight(1f))
          Text("HOLD", style = MaterialTheme.typography.labelSmall, color = TacticalAmber, modifier = Modifier.weight(1f))
          Text("TOF", style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary, modifier = Modifier.weight(0.8f))
          Text("IMPACT", style = MaterialTheme.typography.labelSmall, color = NvgGreen, modifier = Modifier.weight(1f))
        }
      }

      items(dropTable) { row ->
        val isHighlighted = abs(row.distanceM - targetDistanceM) <= 3f
        Column {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .background(if (isHighlighted) TacticalSurfaceElevated else TacticalSurface)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text("${row.distanceM}m", style = MaterialTheme.typography.labelMedium, color = TacticalTextPrimary, modifier = Modifier.weight(0.8f))
            Text(String.format("%+.1fcm", row.dropCm), style = MaterialTheme.typography.labelMedium, color = TacticalTextPrimary, modifier = Modifier.weight(1f))
            Text(String.format("%+.1f MIL", row.holdoverMil), style = MaterialTheme.typography.labelMedium, color = TacticalAmber, modifier = Modifier.weight(1f))
            Text("${row.timeOfFlightMs}ms", style = MaterialTheme.typography.labelMedium, color = TacticalTextSecondary, modifier = Modifier.weight(0.8f))
            Text("${row.impactVelocityFps}fps", style = MaterialTheme.typography.labelMedium, color = NvgGreen, modifier = Modifier.weight(1f))
          }
          HorizontalDivider(color = TacticalBorder)
        }
      }
    }
  }
}
