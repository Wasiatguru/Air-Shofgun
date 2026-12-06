package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "shot_sessions")
data class ShotSessionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val loadoutName: String,
  val mode: String,
  val startDelayMs: Int,
  val firstShotMs: Int,
  val splitTimesCsv: String,
  val shotCount: Int,
  val avgStabilityPercent: Float,
  val peakCantDeg: Float,
  val targetDistanceM: Float,
  val createdAt: Long = System.currentTimeMillis(),
) {
  fun splitList(): List<Int> =
    splitTimesCsv.split(",").mapNotNull { it.trim().toIntOrNull() }
}
