package com.example

import com.example.domain.ballistics.BallisticsEngine
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BallisticsEngineTest {

  @Test
  fun jouleAndFpsConversionIsConsistent() {
    val joules = BallisticsEngine.fpsToJoules(fps = 400f, bbWeightGrams = 0.20f)
    assertEquals(1.486f, joules, 0.03f)
    val roundTripFps = BallisticsEngine.joulesToFps(joules = joules, bbWeightGrams = 0.20f)
    assertEquals(400f, roundTripFps, 0.5f)
  }

  @Test
  fun stadiametricRangefinderCalculatesAccurateDistance() {
    // 1.70m standing person subtending 34 MIL => 50m
    val dist = BallisticsEngine.calculateStadiametricDistance(targetHeightMeters = 1.70f, measuredMils = 34f)
    assertEquals(50f, dist, 0.1f)
  }

  @Test
  fun zeroedDistanceHasNearZeroDropAndCantIntroducesDrift() {
    val zeroSolution =
      BallisticsEngine.solveAtDistance(
        bbWeightGrams = 0.40f,
        muzzleFps = 450f,
        zeroDistanceM = 35f,
        targetDistanceM = 35f,
        cantDegrees = 0f,
      )
    assertTrue(abs(zeroSolution.dropCm) < 2.0f)

    val cantedFarSolution =
      BallisticsEngine.solveAtDistance(
        bbWeightGrams = 0.40f,
        muzzleFps = 450f,
        zeroDistanceM = 35f,
        targetDistanceM = 55f,
        cantDegrees = 8.0f,
      )
    assertTrue(abs(cantedFarSolution.cantDriftCm) > 5.0f)
  }
}
