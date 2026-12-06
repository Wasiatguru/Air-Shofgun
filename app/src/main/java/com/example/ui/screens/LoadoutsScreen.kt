package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.LoadoutProfileEntity
import com.example.domain.ballistics.BallisticsEngine
import com.example.domain.model.FocalPlaneMode
import com.example.domain.model.HopUpPreset
import com.example.domain.model.ReticleType
import com.example.domain.model.TurretUnit
import com.example.ui.theme.NvgGreen
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalSurfaceElevated
import com.example.ui.theme.TacticalTextPrimary
import com.example.ui.theme.TacticalTextSecondary

@Composable
fun LoadoutsScreen(
  loadouts: List<LoadoutProfileEntity>,
  activeLoadoutId: Long,
  onSelectLoadout: (Long) -> Unit,
  onSaveLoadout: (
    id: Long,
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
    existingElevationClicks: Int,
    existingWindageClicks: Int,
  ) -> Unit,
  onDeleteLoadout: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  var editingProfile by remember { mutableStateOf<LoadoutProfileEntity?>(null) }
  var showCreateDialog by remember { mutableStateOf(false) }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = Color.Transparent,
    floatingActionButton = {
      FloatingActionButton(
        onClick = { showCreateDialog = true },
        containerColor = NvgGreen,
        contentColor = TacticalObsidian,
        modifier = Modifier.testTag("add_loadout_fab"),
      ) {
        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.cd_add_loadout))
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("UNIT LOADOUT PROFILES", style = MaterialTheme.typography.headlineMedium, color = NvgGreen)
            Text(
              "Store zeroing clicks, BB weights, muzzle velocity, and optic focal plane per airsoft replica.",
              style = MaterialTheme.typography.bodyMedium,
              color = TacticalTextSecondary,
            )
          }
        }

        items(loadouts, key = { it.id }) { profile ->
          val isActive = profile.id == activeLoadoutId
          val joules = BallisticsEngine.fpsToJoules(profile.muzzleFps, profile.bbWeightGrams)
          Card(
            colors =
              CardDefaults.cardColors(
                containerColor = if (isActive) TacticalSurfaceElevated else TacticalSurface
              ),
            shape = RoundedCornerShape(14.dp),
            modifier =
              Modifier.fillMaxWidth()
                .border(
                  width = if (isActive) 1.5.dp else 1.dp,
                  color = if (isActive) NvgGreen else TacticalBorder,
                  shape = RoundedCornerShape(14.dp),
                )
                .clickable { onSelectLoadout(profile.id) },
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isActive) {
                      Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = NvgGreen,
                        modifier = Modifier.padding(end = 6.dp),
                      )
                    }
                    Text(profile.name, style = MaterialTheme.typography.titleLarge, color = TacticalTextPrimary)
                  }
                  Text(profile.rifleClass, style = MaterialTheme.typography.labelMedium, color = TacticalAmber)
                }

                Row {
                  IconButton(
                    onClick = { editingProfile = profile },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                  ) {
                    Icon(
                      Icons.Default.Edit,
                      contentDescription = stringResource(R.string.cd_edit_loadout),
                      tint = TacticalTextSecondary,
                    )
                  }
                  if (loadouts.size > 1) {
                    IconButton(
                      onClick = { onDeleteLoadout(profile.id) },
                      modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                      Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(R.string.cd_delete_loadout),
                        tint = TacticalCrimson,
                      )
                    }
                  }
                }
              }

              Text(
                text =
                  String.format(
                    "%.2fg BB  |  %d FPS (%.2fJ)  |  Zero %dm  |  %s",
                    profile.bbWeightGrams,
                    profile.muzzleFps.toInt(),
                    joules,
                    profile.zeroDistanceM.toInt(),
                    profile.resolvedHopUp().label,
                  ),
                style = MaterialTheme.typography.labelMedium,
                color = TacticalTextPrimary,
              )
              Text(
                text =
                  String.format(
                    "Optic: %s (%s)  |  Turret: ELV %+d / WND %+d (%s)",
                    profile.resolvedReticle().label,
                    profile.resolvedFocalPlane().label,
                    profile.elevationClicks,
                    profile.windageClicks,
                    profile.resolvedTurretUnit().label,
                  ),
                style = MaterialTheme.typography.labelSmall,
                color = TacticalTextSecondary,
              )
            }
          }
        }
        item { Spacer(Modifier.height(72.dp)) }
      }
    }
  }

  if (showCreateDialog || editingProfile != null) {
    LoadoutEditorDialog(
      initial = editingProfile,
      onDismiss = {
        showCreateDialog = false
        editingProfile = null
      },
      onSave = { name, rifleClass, weight, fps, zeroM, hopUp, reticle, fp, unit, sightMm ->
        onSaveLoadout(
          editingProfile?.id ?: 0L,
          name,
          rifleClass,
          weight,
          fps,
          zeroM,
          hopUp,
          reticle,
          fp,
          unit,
          sightMm,
          editingProfile?.elevationClicks ?: 0,
          editingProfile?.windageClicks ?: 0,
        )
        showCreateDialog = false
        editingProfile = null
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LoadoutEditorDialog(
  initial: LoadoutProfileEntity?,
  onDismiss: () -> Unit,
  onSave: (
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
  ) -> Unit,
) {
  var name by remember { mutableStateOf(initial?.name ?: "") }
  var rifleClass by remember { mutableStateOf(initial?.rifleClass ?: "AEG Carbine") }
  var bbWeight by remember { mutableFloatStateOf(initial?.bbWeightGrams ?: 0.30f) }
  var muzzleFps by remember { mutableFloatStateOf(initial?.muzzleFps ?: 380f) }
  var zeroDistance by remember { mutableFloatStateOf(initial?.zeroDistanceM ?: 30f) }
  var hopUp by remember { mutableStateOf(initial?.resolvedHopUp() ?: HopUpPreset.OPTIMAL) }
  var reticle by remember { mutableStateOf(initial?.resolvedReticle() ?: ReticleType.MIL_DOT) }
  var focalPlane by remember { mutableStateOf(initial?.resolvedFocalPlane() ?: FocalPlaneMode.FFP) }
  var turretUnit by remember { mutableStateOf(initial?.resolvedTurretUnit() ?: TurretUnit.MIL_01) }
  var sightHeight by remember { mutableFloatStateOf(initial?.sightHeightMm ?: 48f) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = TacticalSurface,
    title = {
      Text(
        if (initial == null) "New Unit Loadout" else "Edit Unit Loadout",
        style = MaterialTheme.typography.titleLarge,
        color = NvgGreen,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Unit Name (e.g. SRS A2)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf("Sniper Spring", "DMR Semi-Auto", "AEG Carbine", "GBB Rifle").forEach { cls ->
            FilterChip(
              selected = rifleClass == cls,
              onClick = { rifleClass = cls },
              label = { Text(cls, style = MaterialTheme.typography.labelSmall) },
            )
          }
        }
        Text(
          String.format("BB Weight: %.2fg", bbWeight),
          style = MaterialTheme.typography.labelLarge,
          color = TacticalAmber,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(0.20f, 0.25f, 0.28f, 0.32f, 0.36f, 0.40f, 0.45f, 0.48f).forEach { w ->
            FilterChip(
              selected = kotlin.math.abs(bbWeight - w) < 0.005f,
              onClick = { bbWeight = w },
              label = { Text(String.format("%.2fg", w), style = MaterialTheme.typography.labelSmall) },
            )
          }
        }
        val j = BallisticsEngine.fpsToJoules(muzzleFps, bbWeight)
        Text(
          String.format("Velocity: %d FPS (%.2f J)", muzzleFps.toInt(), j),
          style = MaterialTheme.typography.labelLarge,
          color = NvgGreen,
        )
        Slider(value = muzzleFps, onValueChange = { muzzleFps = it }, valueRange = 220f..600f)

        Text("Zero Distance: ${zeroDistance.toInt()} m", style = MaterialTheme.typography.labelLarge)
        Slider(value = zeroDistance, onValueChange = { zeroDistance = it }, valueRange = 10f..60f)

        Text("Reticle & Focal Plane", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ReticleType.entries.forEach { r ->
            FilterChip(
              selected = reticle == r,
              onClick = { reticle = r },
              label = { Text(r.shortLabel, style = MaterialTheme.typography.labelSmall) },
            )
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FocalPlaneMode.entries.forEach { fp ->
            FilterChip(
              selected = focalPlane == fp,
              onClick = { focalPlane = fp },
              label = { Text(fp.label) },
            )
          }
          TurretUnit.entries.forEach { tu ->
            FilterChip(
              selected = turretUnit == tu,
              onClick = { turretUnit = tu },
              label = { Text(tu.label) },
            )
          }
        }

        Text("Hop-Up Curve", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          HopUpPreset.entries.forEach { hp ->
            FilterChip(
              selected = hopUp == hp,
              onClick = { hopUp = hp },
              label = { Text(hp.label, style = MaterialTheme.typography.labelSmall) },
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(name, rifleClass, bbWeight, muzzleFps, zeroDistance, hopUp, reticle, focalPlane, turretUnit, sightHeight)
        },
        colors = ButtonDefaults.buttonColors(containerColor = NvgGreen, contentColor = TacticalObsidian),
      ) {
        Text("Save Unit")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
