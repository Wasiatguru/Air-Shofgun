package com.example.data.repository

import com.example.data.local.dao.LoadoutDao
import com.example.data.local.dao.ShotSessionDao
import com.example.data.local.entity.LoadoutProfileEntity
import com.example.data.local.entity.ShotSessionEntity
import com.example.domain.model.FocalPlaneMode
import com.example.domain.model.HopUpPreset
import com.example.domain.model.ReticleType
import com.example.domain.model.TurretUnit
import kotlinx.coroutines.flow.Flow

class TacticalRepository(
  private val loadoutDao: LoadoutDao,
  private val shotSessionDao: ShotSessionDao,
) {
  val loadouts: Flow<List<LoadoutProfileEntity>> = loadoutDao.observeAllLoadouts()
  val recentSessions: Flow<List<ShotSessionEntity>> = shotSessionDao.observeRecentSessions()

  suspend fun ensureDefaultLoadouts() {
    if (loadoutDao.count() == 0) {
      loadoutDao.insertAll(
        listOf(
          LoadoutProfileEntity(
            name = "VSR-10 Sniper Spring",
            rifleClass = "Sniper Bolt-Action",
            bbWeightGrams = 0.40f,
            muzzleFps = 450f,
            zeroDistanceM = 35f,
            hopUpPreset = HopUpPreset.OPTIMAL.name,
            reticleType = ReticleType.MIL_DOT.name,
            focalPlane = FocalPlaneMode.FFP.name,
            turretUnit = TurretUnit.MIL_01.name,
            elevationClicks = 0,
            windageClicks = 0,
            sightHeightMm = 52f,
          ),
          LoadoutProfileEntity(
            name = "MK12 SPR DMR",
            rifleClass = "DMR Semi-Auto",
            bbWeightGrams = 0.32f,
            muzzleFps = 410f,
            zeroDistanceM = 30f,
            hopUpPreset = HopUpPreset.OPTIMAL.name,
            reticleType = ReticleType.BDC.name,
            focalPlane = FocalPlaneMode.FFP.name,
            turretUnit = TurretUnit.MIL_01.name,
            elevationClicks = 2,
            windageClicks = -1,
            sightHeightMm = 48f,
          ),
          LoadoutProfileEntity(
            name = "M4A1 CQB AEG",
            rifleClass = "AEG Carbine",
            bbWeightGrams = 0.25f,
            muzzleFps = 350f,
            zeroDistanceM = 20f,
            hopUpPreset = HopUpPreset.OPTIMAL.name,
            reticleType = ReticleType.RED_DOT_HOLO.name,
            focalPlane = FocalPlaneMode.SFP.name,
            turretUnit = TurretUnit.MOA_025.name,
            elevationClicks = 0,
            windageClicks = 0,
            sightHeightMm = 64f,
          ),
        )
      )
    }
  }

  suspend fun saveLoadout(profile: LoadoutProfileEntity): Long =
    if (profile.id == 0L) {
      loadoutDao.insert(profile.copy(updatedAt = System.currentTimeMillis()))
    } else {
      loadoutDao.update(profile.copy(updatedAt = System.currentTimeMillis()))
      profile.id
    }

  suspend fun deleteLoadout(id: Long) = loadoutDao.deleteById(id)

  suspend fun saveShotSession(session: ShotSessionEntity): Long = shotSessionDao.insert(session)

  suspend fun deleteShotSession(id: Long) = shotSessionDao.deleteById(id)

  suspend fun clearAllSessions() = shotSessionDao.clearAll()
}
