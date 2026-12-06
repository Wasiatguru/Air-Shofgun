package com.example.domain.model

enum class ReticleType(val label: String, val shortLabel: String) {
  MIL_DOT("Mil-Dot", "MIL"),
  BDC("BDC Tree", "BDC"),
  CROSSHAIR_FINE("Fine Crosshair", "FINE"),
  RED_DOT_HOLO("Holo / Red Dot", "HOLO"),
}

enum class ReticleColorOption(val label: String) {
  RED("Red"),
  GREEN("Green"),
  BLACK("Black"),
}

enum class FocalPlaneMode(val label: String, val fullName: String) {
  FFP("FFP", "First Focal Plane"),
  SFP("SFP", "Second Focal Plane"),
}

enum class TurretUnit(val label: String, val milPerClick: Float) {
  MIL_01("0.1 MIL", 0.1f),
  MOA_025("1/4 MOA", 0.072722f),
}

enum class ScopeMode(val label: String) {
  CAMERA("LIVE CAM"),
  SIMULATION("2D SIM"),
}

enum class SimTargetType(val label: String) {
  IPSC_STATIC("IPSC Static"),
  ZEROING_BULLSEYE("Zeroing Grid"),
  MOVING_POPPER("Moving Popper"),
}

enum class HopUpPreset(val label: String, val liftFactor: Float) {
  UNDER("Under-Hop", 0.72f),
  OPTIMAL("Flat-Hop", 0.96f),
  OVER("Over-Hop", 1.18f),
}

enum class StadiaReference(val label: String, val heightMeters: Float) {
  STANDING_HUMAN("Standing (1.70m)", 1.70f),
  CROUCHING_OP("Crouching (0.95m)", 0.95f),
  IPSC_TORSO("IPSC Target (0.75m)", 0.75f),
  STEEL_PLATE("Steel Plate (0.45m)", 0.45f),
}

data class BallisticSolution(
  val targetDistanceM: Float,
  val dropCm: Float,
  val holdoverMil: Float,
  val holdoverMoa: Float,
  val timeOfFlightMs: Int,
  val impactVelocityFps: Int,
  val impactEnergyJ: Float,
  val cantDriftCm: Float,
  val cantDriftMil: Float,
)

data class BallisticTableRow(
  val distanceM: Int,
  val dropCm: Float,
  val holdoverMil: Float,
  val timeOfFlightMs: Int,
  val impactVelocityFps: Int,
  val impactEnergyJ: Float,
)

data class SimImpactPoint(
  val xMil: Float,
  val yMil: Float,
  val isHit: Boolean,
  val zoneLabel: String,
  val timestampMs: Long = System.currentTimeMillis(),
)

data class SwaySample(
  val yawDegPerSec: Float,
  val pitchDegPerSec: Float,
  val stabilityPercent: Float,
)

data class SensorTelemetry(
  val cantDegrees: Float = 0f,
  val pitchDegrees: Float = 0f,
  val azimuthDegrees: Float = 0f,
  val stabilityPercent: Float = 100f,
  val swayRadiusMil: Float = 0f,
  val swayHistory: List<SwaySample> = emptyList(),
  val hasGyroscope: Boolean = true,
  val hasCompass: Boolean = true,
) {
  val isCantWarning: Boolean
    get() = kotlin.math.abs(cantDegrees) > 2.0f

  val cardinalDirection: String
    get() {
      val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
      val idx = (((azimuthDegrees % 360f) + 360f) % 360f / 45f + 0.5f).toInt() % 8
      return dirs[idx]
    }
}
