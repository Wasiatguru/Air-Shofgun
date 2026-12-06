package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.FocalPlaneMode
import com.example.domain.model.HopUpPreset
import com.example.domain.model.ReticleType
import com.example.domain.model.TurretUnit

@Entity(tableName = "loadout_profiles")
data class LoadoutProfileEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val rifleClass: String,
  val bbWeightGrams: Float,
  val muzzleFps: Float,
  val zeroDistanceM: Float,
  val hopUpPreset: String = HopUpPreset.OPTIMAL.name,
  val reticleType: String = ReticleType.MIL_DOT.name,
  val focalPlane: String = FocalPlaneMode.FFP.name,
  val turretUnit: String = TurretUnit.MIL_01.name,
  val elevationClicks: Int = 0,
  val windageClicks: Int = 0,
  val sightHeightMm: Float = 48f,
  val updatedAt: Long = System.currentTimeMillis(),
) {
  fun resolvedHopUp(): HopUpPreset =
    HopUpPreset.entries.find { it.name == hopUpPreset } ?: HopUpPreset.OPTIMAL

  fun resolvedReticle(): ReticleType =
    ReticleType.entries.find { it.name == reticleType } ?: ReticleType.MIL_DOT

  fun resolvedFocalPlane(): FocalPlaneMode =
    FocalPlaneMode.entries.find { it.name == focalPlane } ?: FocalPlaneMode.FFP

  fun resolvedTurretUnit(): TurretUnit =
    TurretUnit.entries.find { it.name == turretUnit } ?: TurretUnit.MIL_01

  fun elevationMil(): Float = elevationClicks * resolvedTurretUnit().milPerClick

  fun windageMil(): Float = windageClicks * resolvedTurretUnit().milPerClick
}
