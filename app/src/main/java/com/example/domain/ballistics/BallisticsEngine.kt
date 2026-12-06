package com.example.domain.ballistics

import com.example.domain.model.BallisticSolution
import com.example.domain.model.BallisticTableRow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

object BallisticsEngine {

  private const val BB_DIAMETER_M = 0.00595 // 5.95 mm standard match BB
  private const val BB_RADIUS_M = BB_DIAMETER_M / 2.0
  private const val BB_AREA_M2 = PI * BB_RADIUS_M * BB_RADIUS_M
  private const val AIR_DENSITY = 1.225 // kg/m^3 sea level
  private const val DRAG_COEFF = 0.47 // sphere Cd
  private const val GRAVITY = 9.80665
  private const val FPS_TO_MPS = 0.3048
  private const val MPS_TO_FPS = 1.0 / FPS_TO_MPS
  private const val MIL_PER_RADIAN = 1000.0
  private const val MOA_PER_MIL = 3.4377468

  fun fpsToJoules(fps: Float, bbWeightGrams: Float): Float {
    val massKg = bbWeightGrams / 1000.0
    val velocityMps = fps * FPS_TO_MPS
    return (0.5 * massKg * velocityMps * velocityMps).toFloat()
  }

  fun joulesToFps(joules: Float, bbWeightGrams: Float): Float {
    val massKg = (bbWeightGrams / 1000.0).coerceAtLeast(0.0001)
    val velocityMps = sqrt((2.0 * joules.coerceAtLeast(0.05f)) / massKg)
    return (velocityMps * MPS_TO_FPS).toFloat()
  }

  fun calculateStadiametricDistance(targetHeightMeters: Float, measuredMils: Float): Float {
    if (measuredMils <= 0.1f) return 0f
    return (targetHeightMeters * 1000f) / measuredMils
  }

  private data class TrajectoryPoint(
    val xM: Double,
    val yM: Double,
    val zM: Double,
    val speedMps: Double,
    val timeS: Double,
  )

  private fun simulateTrajectory(
    bbWeightGrams: Float,
    muzzleFps: Float,
    hopUpFactor: Float,
    sightHeightMm: Float,
    launchPitchRad: Double,
    cantDegrees: Float,
    maxDistanceM: Double,
  ): TrajectoryPoint {
    val massKg = (bbWeightGrams / 1000.0).coerceIn(0.00012, 0.00060)
    val v0 = (muzzleFps * FPS_TO_MPS).coerceIn(20.0, 220.0)
    val cantRad = Math.toRadians(cantDegrees.toDouble())
    val dragFactor = 0.5 * AIR_DENSITY * DRAG_COEFF * BB_AREA_M2 / massKg

    // Hop-up Magnus lift accelerates upward perpendicular to flight path, decaying slowly with spin drag.
    // Optimal lift roughly offsets ~95% of gravity near muzzle velocity.
    val baseLiftCoeff = (GRAVITY * hopUpFactor.toDouble()) / v0.coerceAtLeast(1.0)

    var x = 0.0
    var y = -(sightHeightMm / 1000.0) // bore sits below optical line of sight
    var z = 0.0 // lateral drift (+ right, - left)
    var vx = v0 * cos(launchPitchRad)
    var vy = v0 * sin(launchPitchRad)
    var vz = 0.0
    var t = 0.0
    val dt = 0.002

    while (x < maxDistanceM && t < 3.5) {
      val speed = hypot(hypot(vx, vy), vz).coerceAtLeast(0.1)
      val dragDecel = dragFactor * speed
      val spinDecay = kotlin.math.exp(-0.22 * t)
      val magnusAccel = baseLiftCoeff * speed * spinDecay

      val ax = -dragDecel * vx
      val ay = -GRAVITY + magnusAccel * cos(cantRad) - dragDecel * vy
      val az = magnusAccel * sin(cantRad) - dragDecel * vz

      vx += ax * dt
      vy += ay * dt
      vz += az * dt
      x += vx * dt
      y += vy * dt
      z += vz * dt
      t += dt
    }

    val finalSpeed = hypot(hypot(vx, vy), vz)
    return TrajectoryPoint(xM = x, yM = y, zM = z, speedMps = finalSpeed, timeS = t)
  }

  private fun solveZeroPitchRad(
    bbWeightGrams: Float,
    muzzleFps: Float,
    hopUpFactor: Float,
    sightHeightMm: Float,
    zeroDistanceM: Float,
  ): Double {
    var low = -0.05
    var high = 0.08
    val targetZero = zeroDistanceM.toDouble().coerceIn(5.0, 90.0)
    repeat(14) {
      val mid = (low + high) * 0.5
      val pt =
        simulateTrajectory(
          bbWeightGrams = bbWeightGrams,
          muzzleFps = muzzleFps,
          hopUpFactor = hopUpFactor,
          sightHeightMm = sightHeightMm,
          launchPitchRad = mid,
          cantDegrees = 0f,
          maxDistanceM = targetZero,
        )
      if (pt.yM < 0.0) {
        low = mid
      } else {
        high = mid
      }
    }
    return (low + high) * 0.5
  }

  fun solveAtDistance(
    bbWeightGrams: Float,
    muzzleFps: Float,
    zeroDistanceM: Float,
    targetDistanceM: Float,
    hopUpFactor: Float = 0.96f,
    sightHeightMm: Float = 48f,
    cantDegrees: Float = 0f,
  ): BallisticSolution {
    val dist = targetDistanceM.coerceIn(5f, 100f)
    val zeroPitch =
      solveZeroPitchRad(
        bbWeightGrams = bbWeightGrams,
        muzzleFps = muzzleFps,
        hopUpFactor = hopUpFactor,
        sightHeightMm = sightHeightMm,
        zeroDistanceM = zeroDistanceM,
      )
    val pt =
      simulateTrajectory(
        bbWeightGrams = bbWeightGrams,
        muzzleFps = muzzleFps,
        hopUpFactor = hopUpFactor,
        sightHeightMm = sightHeightMm,
        launchPitchRad = zeroPitch,
        cantDegrees = cantDegrees,
        maxDistanceM = dist.toDouble(),
      )

    val dropCm = (pt.yM * 100.0).toFloat() // negative = below LOS
    // Holdover MIL: positive means hold ABOVE target (aim higher because BB dropped)
    val holdoverMil = ((-atan(pt.yM / pt.xM.coerceAtLeast(1.0))) * MIL_PER_RADIAN).toFloat()
    val holdoverMoa = (holdoverMil * MOA_PER_MIL).toFloat()
    val cantDriftCm = (pt.zM * 100.0).toFloat()
    val cantDriftMil = ((atan(pt.zM / pt.xM.coerceAtLeast(1.0))) * MIL_PER_RADIAN).toFloat()
    val impactFps = (pt.speedMps * MPS_TO_FPS).toInt()
    val massKg = bbWeightGrams / 1000.0
    val energyJ = (0.5 * massKg * pt.speedMps * pt.speedMps).toFloat()

    return BallisticSolution(
      targetDistanceM = dist,
      dropCm = dropCm,
      holdoverMil = holdoverMil,
      holdoverMoa = holdoverMoa,
      timeOfFlightMs = (pt.timeS * 1000.0).toInt(),
      impactVelocityFps = impactFps,
      impactEnergyJ = energyJ,
      cantDriftCm = cantDriftCm,
      cantDriftMil = cantDriftMil,
    )
  }

  fun generateDropTable(
    bbWeightGrams: Float,
    muzzleFps: Float,
    zeroDistanceM: Float,
    hopUpFactor: Float = 0.96f,
    sightHeightMm: Float = 48f,
  ): List<BallisticTableRow> {
    val distances = listOf(10, 15, 20, 25, 30, 35, 40, 45, 50, 60, 70)
    val zeroPitch =
      solveZeroPitchRad(
        bbWeightGrams = bbWeightGrams,
        muzzleFps = muzzleFps,
        hopUpFactor = hopUpFactor,
        sightHeightMm = sightHeightMm,
        zeroDistanceM = zeroDistanceM,
      )
    return distances.map { dist ->
      val pt =
        simulateTrajectory(
          bbWeightGrams = bbWeightGrams,
          muzzleFps = muzzleFps,
          hopUpFactor = hopUpFactor,
          sightHeightMm = sightHeightMm,
          launchPitchRad = zeroPitch,
          cantDegrees = 0f,
          maxDistanceM = dist.toDouble(),
        )
      val dropCm = (pt.yM * 100.0).toFloat()
      val holdoverMil = ((-atan(pt.yM / pt.xM.coerceAtLeast(1.0))) * MIL_PER_RADIAN).toFloat()
      val impactFps = (pt.speedMps * MPS_TO_FPS).toInt()
      val massKg = bbWeightGrams / 1000.0
      val energyJ = (0.5 * massKg * pt.speedMps * pt.speedMps).toFloat()
      BallisticTableRow(
        distanceM = dist,
        dropCm = if (abs(dropCm) < 0.05f) 0f else dropCm,
        holdoverMil = if (abs(holdoverMil) < 0.02f) 0f else holdoverMil,
        timeOfFlightMs = (pt.timeS * 1000.0).toInt(),
        impactVelocityFps = impactFps,
        impactEnergyJ = energyJ,
      )
    }
  }
}
