package com.example.hardware

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import android.view.WindowManager
import com.example.domain.model.SensorTelemetry
import com.example.domain.model.SwaySample
import kotlin.math.abs
import kotlin.math.hypot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class TacticalSensorManager(private val context: Context) : SensorEventListener {

  private val sensorManager =
    context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

  private val rotationSensor: Sensor? =
    sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
  private val accelSensor: Sensor? =
    sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
  private val magnetSensor: Sensor? =
    sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
  private val gyroSensor: Sensor? =
    sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

  private val _telemetry =
    MutableStateFlow(
      SensorTelemetry(
        hasGyroscope = gyroSensor != null || rotationSensor != null,
        hasCompass = rotationSensor != null || (accelSensor != null && magnetSensor != null),
      )
    )
  val telemetry: StateFlow<SensorTelemetry> = _telemetry.asStateFlow()

  private val rotationMatrix = FloatArray(9)
  private val remappedMatrix = FloatArray(9)
  private val orientationAngles = FloatArray(3)
  private val accelValues = FloatArray(3)
  private val magnetValues = FloatArray(3)
  private var hasAccel = false
  private var hasMagnet = false

  private var smoothedCant = 0f
  private var smoothedPitch = 0f
  private var smoothedAzimuth = 0f
  private var isAzimuthInit = false

  private val swayWindow = ArrayDeque<SwaySample>(48)
  private var isListening = false

  fun start() {
    if (isListening) return
    isListening = true
    if (rotationSensor != null) {
      sensorManager.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_GAME)
    } else {
      accelSensor?.let {
        sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
      }
      magnetSensor?.let {
        sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
      }
    }
    gyroSensor?.let {
      sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
    }
  }

  fun stop() {
    if (!isListening) return
    isListening = false
    sensorManager.unregisterListener(this)
  }

  @Suppress("DEPRECATION")
  private fun currentDisplayRotation(): Int {
    val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    return wm?.defaultDisplay?.rotation ?: Surface.ROTATION_90
  }

  override fun onSensorChanged(event: SensorEvent) {
    when (event.sensor.type) {
      Sensor.TYPE_ROTATION_VECTOR -> {
        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
        processRotationMatrix()
      }
      Sensor.TYPE_ACCELEROMETER -> {
        System.arraycopy(event.values, 0, accelValues, 0, 3)
        hasAccel = true
        if (hasMagnet) {
          if (SensorManager.getRotationMatrix(rotationMatrix, null, accelValues, magnetValues)) {
            processRotationMatrix()
          }
        } else {
          // Fallback cant calculation using gravity vector alone
          val rot = currentDisplayRotation()
          val gx = accelValues[0]
          val gy = accelValues[1]
          val rawCant =
            when (rot) {
              Surface.ROTATION_90 -> Math.toDegrees(kotlin.math.atan2(gy.toDouble(), gx.toDouble())).toFloat()
              Surface.ROTATION_270 -> Math.toDegrees(kotlin.math.atan2(-gy.toDouble(), -gx.toDouble())).toFloat()
              else -> Math.toDegrees(kotlin.math.atan2(gx.toDouble(), gy.toDouble())).toFloat()
            }
          smoothedCant = smoothedCant * 0.78f + rawCant.coerceIn(-45f, 45f) * 0.22f
          _telemetry.update { it.copy(cantDegrees = smoothedCant) }
        }
      }
      Sensor.TYPE_MAGNETIC_FIELD -> {
        System.arraycopy(event.values, 0, magnetValues, 0, 3)
        hasMagnet = true
      }
      Sensor.TYPE_GYROSCOPE -> {
        val rot = currentDisplayRotation()
        // Map angular rates (rad/s -> deg/s) to scope pitch & yaw axes
        val degFactor = 57.29578f
        val (yawRate, pitchRate) =
          when (rot) {
            Surface.ROTATION_90 -> Pair(event.values[0] * degFactor, event.values[1] * degFactor)
            Surface.ROTATION_270 -> Pair(-event.values[0] * degFactor, -event.values[1] * degFactor)
            else -> Pair(event.values[1] * degFactor, event.values[0] * degFactor)
          }
        val mag = hypot(yawRate, pitchRate)
        val instantStability = (100f - mag * 5.2f).coerceIn(0f, 100f)
        val sample =
          SwaySample(
            yawDegPerSec = yawRate.coerceIn(-25f, 25f),
            pitchDegPerSec = pitchRate.coerceIn(-25f, 25f),
            stabilityPercent = instantStability,
          )
        synchronized(swayWindow) {
          if (swayWindow.size >= 45) swayWindow.removeFirst()
          swayWindow.addLast(sample)
          val avgStability = swayWindow.map { it.stabilityPercent }.average().toFloat()
          val rmsRate =
            kotlin.math.sqrt(
                swayWindow.map { it.yawDegPerSec * it.yawDegPerSec + it.pitchDegPerSec * it.pitchDegPerSec }.average()
              )
              .toFloat()
          // Approximate angular displacement in MIL over ~150ms breathing cycle
          val swayMil = (rmsRate * 0.17f * 17.45f * 0.08f).coerceIn(0f, 6.0f)
          val snapshot = swayWindow.toList()
          _telemetry.update {
            it.copy(
              stabilityPercent = avgStability,
              swayRadiusMil = swayMil,
              swayHistory = snapshot,
            )
          }
        }
      }
    }
  }

  private fun processRotationMatrix() {
    val rot = currentDisplayRotation()
    when (rot) {
      Surface.ROTATION_0 ->
        SensorManager.remapCoordinateSystem(
          rotationMatrix,
          SensorManager.AXIS_X,
          SensorManager.AXIS_Z,
          remappedMatrix,
        )
      Surface.ROTATION_90 ->
        SensorManager.remapCoordinateSystem(
          rotationMatrix,
          SensorManager.AXIS_Y,
          SensorManager.AXIS_MINUS_X,
          remappedMatrix,
        )
      Surface.ROTATION_180 ->
        SensorManager.remapCoordinateSystem(
          rotationMatrix,
          SensorManager.AXIS_MINUS_X,
          SensorManager.AXIS_MINUS_Z,
          remappedMatrix,
        )
      Surface.ROTATION_270 ->
        SensorManager.remapCoordinateSystem(
          rotationMatrix,
          SensorManager.AXIS_MINUS_Y,
          SensorManager.AXIS_X,
          remappedMatrix,
        )
      else -> System.arraycopy(rotationMatrix, 0, remappedMatrix, 0, 9)
    }

    // For camera-forward landscape scope, remap Z outward along optical axis
    val cameraMatrix = FloatArray(9)
    when (rot) {
      Surface.ROTATION_90 ->
        SensorManager.remapCoordinateSystem(
          rotationMatrix,
          SensorManager.AXIS_Y,
          SensorManager.AXIS_Z,
          cameraMatrix,
        )
      Surface.ROTATION_270 ->
        SensorManager.remapCoordinateSystem(
          rotationMatrix,
          SensorManager.AXIS_MINUS_Y,
          SensorManager.AXIS_Z,
          cameraMatrix,
        )
      else ->
        SensorManager.remapCoordinateSystem(
          rotationMatrix,
          SensorManager.AXIS_X,
          SensorManager.AXIS_Z,
          cameraMatrix,
        )
    }

    SensorManager.getOrientation(cameraMatrix, orientationAngles)
    val rawAzimuth = ((Math.toDegrees(orientationAngles[0].toDouble()).toFloat()) + 360f) % 360f
    val rawPitch = Math.toDegrees(orientationAngles[1].toDouble()).toFloat()
    val rawRoll = Math.toDegrees(orientationAngles[2].toDouble()).toFloat().coerceIn(-45f, 45f)

    smoothedCant = smoothedCant * 0.78f + rawRoll * 0.22f
    smoothedPitch = smoothedPitch * 0.80f + rawPitch * 0.20f

    if (!isAzimuthInit) {
      smoothedAzimuth = rawAzimuth
      isAzimuthInit = true
    } else {
      var delta = rawAzimuth - smoothedAzimuth
      if (delta > 180f) delta -= 360f
      if (delta < -180f) delta += 360f
      smoothedAzimuth = (smoothedAzimuth + delta * 0.20f + 360f) % 360f
    }

    // Fallback sway stability if dedicated gyroscope isn't present on device/emulator
    val hasDedicatedGyro = gyroSensor != null
    _telemetry.update { current ->
      if (hasDedicatedGyro) {
        current.copy(
          cantDegrees = if (abs(smoothedCant) < 0.05f) 0f else smoothedCant,
          pitchDegrees = smoothedPitch,
          azimuthDegrees = smoothedAzimuth,
        )
      } else {
        val deltaCant = abs(rawRoll - current.cantDegrees)
        val fallbackStability = (100f - deltaCant * 12f).coerceIn(35f, 100f)
        current.copy(
          cantDegrees = if (abs(smoothedCant) < 0.05f) 0f else smoothedCant,
          pitchDegrees = smoothedPitch,
          azimuthDegrees = smoothedAzimuth,
          stabilityPercent = current.stabilityPercent * 0.85f + fallbackStability * 0.15f,
        )
      }
    }
  }

  override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
