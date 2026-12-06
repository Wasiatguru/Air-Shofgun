package com.example.hardware

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PorterDuff
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.camera.core.Camera
import androidx.camera.core.CameraEffect
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.effects.OverlayEffect
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.ui.scope.ScopeOverlayCanvasPainter
import com.example.ui.scope.ScopeOverlaySpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ScopeCamController(private val context: Context) {

  private var cameraProvider: ProcessCameraProvider? = null
  private var camera: Camera? = null
  private var videoCapture: VideoCapture<Recorder>? = null
  private var activeRecording: Recording? = null
  private var overlayEffect: OverlayEffect? = null
  private var maxHardwareZoom: Float = 1.0f

  @Volatile private var latestOverlaySpec: ScopeOverlaySpec? = null

  fun updateOverlaySpec(spec: ScopeOverlaySpec) {
    latestOverlaySpec = spec
  }

  fun bindCamera(
    lifecycleOwner: LifecycleOwner,
    previewView: PreviewView,
    onHardwareMaxZoom: (Float) -> Unit,
    onError: (String) -> Unit,
  ) {
    val providerFuture = ProcessCameraProvider.getInstance(context)
    providerFuture.addListener(
      {
        try {
          val provider = providerFuture.get()
          cameraProvider = provider
          provider.unbindAll()

          val preview =
            Preview.Builder().build().also {
              it.surfaceProvider = previewView.surfaceProvider
            }

          val recorder =
            Recorder.Builder()
              .setQualitySelector(QualitySelector.from(Quality.HD))
              .build()
          val vidCapture = VideoCapture.withOutput(recorder)
          videoCapture = vidCapture

          val selector = CameraSelector.DEFAULT_BACK_CAMERA
          if (!provider.hasCamera(selector)) {
            onError("Back camera unavailable on this device. Use 2D Target Simulation mode.")
            return@addListener
          }

          val boundCamera =
            try {
              val effect =
                OverlayEffect(
                  CameraEffect.VIDEO_CAPTURE,
                  0,
                  Handler(Looper.getMainLooper()),
                ) { throwable ->
                  // Ignore non-fatal overlay frame error
                  throwable.printStackTrace()
                }
              effect.setOnDrawListener { frame ->
                val canvas = frame.overlayCanvas
                canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
                val spec = latestOverlaySpec
                if (spec != null) {
                  val bounds = canvas.clipBounds
                  val w = bounds.width().toFloat().coerceAtLeast(1f)
                  val h = bounds.height().toFloat().coerceAtLeast(1f)
                  ScopeOverlayCanvasPainter.drawScopeOverlay(
                    canvas = canvas,
                    width = w,
                    height = h,
                    spec = spec.copy(showHudBurnIn = true),
                  )
                }
                true
              }
              overlayEffect = effect
              val group =
                UseCaseGroup.Builder()
                  .addUseCase(preview)
                  .addUseCase(vidCapture)
                  .addEffect(effect)
                  .build()
              provider.bindToLifecycle(lifecycleOwner, selector, group)
            } catch (_: Throwable) {
              overlayEffect?.close()
              overlayEffect = null
              provider.bindToLifecycle(lifecycleOwner, selector, preview, vidCapture)
            }

          camera = boundCamera
          val zoomState = boundCamera.cameraInfo.zoomState.value
          maxHardwareZoom = (zoomState?.maxZoomRatio ?: 1.0f).coerceAtLeast(1.0f)
          onHardwareMaxZoom(maxHardwareZoom)
        } catch (e: Exception) {
          onError(e.localizedMessage ?: "Failed to initialize CameraX")
        }
      },
      ContextCompat.getMainExecutor(context),
    )
  }

  /**
   * Applies optical/hardware zoom up to device max, and returns the remaining digital scale factor
   * needed to achieve the requested 1x..12x total magnification.
   */
  fun applyZoom(requestedZoom: Float): Float {
    val cam = camera ?: return requestedZoom.coerceIn(1f, 12f)
    val clamped = requestedZoom.coerceIn(1f, 12f)
    val hwZoom = clamped.coerceAtMost(maxHardwareZoom)
    cam.cameraControl.setZoomRatio(hwZoom)
    return (clamped / hwZoom).coerceAtLeast(1f)
  }

  fun startRecording(
    onStarted: () -> Unit,
    onDurationSec: (Int) -> Unit,
    onFinalized: (String?) -> Unit,
    onError: (String) -> Unit,
  ) {
    val capture = videoCapture ?: run {
      onError("Camera not ready for recording.")
      return
    }
    if (activeRecording != null) return

    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val name = "ScopeCam_$timestamp.mp4"
    val contentValues =
      ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
        put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/AirsoftScopeTrainer")
        }
      }

    val mediaStoreOptions =
      MediaStoreOutputOptions.Builder(
          context.contentResolver,
          MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
        )
        .setContentValues(contentValues)
        .build()

    var pending = capture.output.prepareRecording(context, mediaStoreOptions)
    val hasAudio =
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    if (hasAudio) {
      pending = pending.withAudioEnabled()
    }

    activeRecording =
      pending.start(ContextCompat.getMainExecutor(context)) { event ->
        when (event) {
          is VideoRecordEvent.Start -> onStarted()
          is VideoRecordEvent.Status -> {
            val sec = (event.recordingStats.recordedDurationNanos / 1_000_000_000L).toInt()
            onDurationSec(sec)
          }
          is VideoRecordEvent.Finalize -> {
            activeRecording = null
            if (!event.hasError()) {
              onFinalized(event.outputResults.outputUri.toString())
            } else {
              onError("ScopeCam error (${event.error})")
              onFinalized(null)
            }
          }
        }
      }
  }

  fun stopRecording() {
    activeRecording?.stop()
    activeRecording = null
  }

  fun unbind() {
    stopRecording()
    overlayEffect?.close()
    overlayEffect = null
    cameraProvider?.unbindAll()
    camera = null
    videoCapture = null
  }
}
