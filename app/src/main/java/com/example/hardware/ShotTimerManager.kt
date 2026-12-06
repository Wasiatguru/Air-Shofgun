package com.example.hardware

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class TimerPhase {
  IDLE,
  STANDBY,
  LISTENING,
  FINISHED,
}

data class ShotTimerState(
  val phase: TimerPhase = TimerPhase.IDLE,
  val plannedDelayMs: Int = 0,
  val elapsedAfterBeepMs: Long = 0L,
  val shotTimestampsMs: List<Long> = emptyList(),
  val liveAudioLevel: Float = 0f,
  val micActive: Boolean = false,
) {
  val firstShotMs: Long?
    get() = shotTimestampsMs.firstOrNull()

  val splitIntervalsMs: List<Long>
    get() =
      if (shotTimestampsMs.size <= 1) emptyList()
      else shotTimestampsMs.zipWithNext { prev, next -> next - prev }
}

class ShotTimerManager(
  private val context: Context,
  private val scope: CoroutineScope,
) {
  private val _state = MutableStateFlow(ShotTimerState())
  val state: StateFlow<ShotTimerState> = _state.asStateFlow()

  private var timerJob: Job? = null
  private var audioJob: Job? = null
  private var beepEpochMs: Long = 0L
  private var lastShotWallMs: Long = 0L
  private var sensitivity: Float = 0.55f
  private var beepEnabled: Boolean = true
  private var hasMicPermission: Boolean = false

  fun updateConfig(sensitivity: Float, beepEnabled: Boolean, hasMicPermission: Boolean) {
    this.sensitivity = sensitivity.coerceIn(0.1f, 1.0f)
    this.beepEnabled = beepEnabled
    this.hasMicPermission = hasMicPermission
  }

  fun startDrill(onDrillFinished: ((ShotTimerState) -> Unit)? = null) {
    stopInternal()
    val delayMs = Random.nextInt(1500, 3800)
    _state.value = ShotTimerState(phase = TimerPhase.STANDBY, plannedDelayMs = delayMs)

    timerJob =
      scope.launch {
        delay(delayMs.toLong())
        if (beepEnabled) {
          playTacticalBeep()
        }
        vibratePulse(45L)
        beepEpochMs = System.currentTimeMillis()
        lastShotWallMs = beepEpochMs
        _state.update {
          it.copy(
            phase = TimerPhase.LISTENING,
            elapsedAfterBeepMs = 0L,
            micActive = hasMicPermission,
          )
        }
        if (hasMicPermission) {
          startMicrophoneDetection()
        }
        while (isActive && _state.value.phase == TimerPhase.LISTENING) {
          val elapsed = System.currentTimeMillis() - beepEpochMs
          _state.update { it.copy(elapsedAfterBeepMs = elapsed) }
          delay(40L)
        }
        onDrillFinished?.invoke(_state.value)
      }
  }

  fun registerShot() {
    val current = _state.value
    if (current.phase != TimerPhase.LISTENING) return
    val now = System.currentTimeMillis()
    if (now - lastShotWallMs < 140L) return
    lastShotWallMs = now
    val shotTime = (now - beepEpochMs).coerceAtLeast(1L)
    _state.update { it.copy(shotTimestampsMs = it.shotTimestampsMs + shotTime) }
  }

  fun stopDrill(): ShotTimerState {
    val snapshot =
      _state.value.let {
        if (it.phase == TimerPhase.LISTENING) it.copy(phase = TimerPhase.FINISHED, micActive = false)
        else it.copy(phase = TimerPhase.IDLE, micActive = false)
      }
    stopInternal()
    _state.value = snapshot
    return snapshot
  }

  fun reset() {
    stopInternal()
    _state.value = ShotTimerState()
  }

  private fun stopInternal() {
    timerJob?.cancel()
    timerJob = null
    audioJob?.cancel()
    audioJob = null
  }

  @SuppressLint("MissingPermission")
  private fun startMicrophoneDetection() {
    audioJob?.cancel()
    audioJob =
      scope.launch(Dispatchers.IO) {
        val sampleRate = 16000
        val minBuf =
          AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
          )
        if (minBuf <= 0) return@launch
        val bufferSize = (minBuf * 2).coerceAtLeast(2048)
        var recorder: AudioRecord? = null
        try {
          recorder =
            AudioRecord(
              MediaRecorder.AudioSource.MIC,
              sampleRate,
              AudioFormat.CHANNEL_IN_MONO,
              AudioFormat.ENCODING_PCM_16BIT,
              bufferSize,
            )
          if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return@launch
          }
          recorder.startRecording()
          val samples = ShortArray(512)
          while (isActive && _state.value.phase == TimerPhase.LISTENING) {
            val read = recorder.read(samples, 0, samples.size)
            if (read > 0) {
              var maxAbs = 0
              for (i in 0 until read) {
                val a = abs(samples[i].toInt())
                if (a > maxAbs) maxAbs = a
              }
              val normalized = (maxAbs / 32767f).coerceIn(0f, 1f)
              _state.update { it.copy(liveAudioLevel = normalized) }

              // Higher sensitivity => lower trigger threshold
              val threshold = 0.85f - sensitivity * 0.65f
              if (normalized >= threshold) {
                registerShot()
              }
            }
          }
        } catch (_: SecurityException) {
          _state.update { it.copy(micActive = false) }
        } catch (_: Throwable) {
          _state.update { it.copy(micActive = false) }
        } finally {
          try {
            recorder?.stop()
          } catch (_: Throwable) {}
          try {
            recorder?.release()
          } catch (_: Throwable) {}
        }
      }
  }

  private fun playTacticalBeep() {
    scope.launch(Dispatchers.IO) {
      try {
        val sampleRate = 22050
        val durationMs = 210
        val numSamples = (sampleRate * durationMs) / 1000
        val buffer = ShortArray(numSamples)
        val freq = 1850.0
        for (i in 0 until numSamples) {
          val envelope =
            when {
              i < 120 -> i / 120.0
              i > numSamples - 200 -> (numSamples - i) / 200.0
              else -> 1.0
            }
          buffer[i] = (sin(2.0 * PI * i * freq / sampleRate) * Short.MAX_VALUE * 0.72 * envelope).toInt().toShort()
        }
        val track =
          AudioTrack.Builder()
            .setAudioAttributes(
              AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            )
            .setAudioFormat(
              AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            )
            .setBufferSizeInBytes(buffer.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(buffer, 0, buffer.size)
        track.play()
        delay(durationMs.toLong() + 80L)
        track.stop()
        track.release()
      } catch (_: Throwable) {
        try {
          val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 90)
          tg.startTone(ToneGenerator.TONE_PROP_BEEP, 200)
          delay(250L)
          tg.release()
        } catch (_: Throwable) {}
      }
    }
  }

  @Suppress("DEPRECATION")
  private fun vibratePulse(durationMs: Long) {
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vm?.defaultVibrator?.vibrate(
          VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
        )
      } else {
        val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          v?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
          v?.vibrate(durationMs)
        }
      }
    } catch (_: Throwable) {}
  }
}
