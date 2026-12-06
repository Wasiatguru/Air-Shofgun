package com.example.ui.scope

import android.Manifest
import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.ScopeMode
import com.example.hardware.ScopeCamController
import com.example.ui.ScopeToolPanel
import com.example.ui.TacticalViewModel
import com.example.ui.theme.NvgGreen
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalSurfaceElevated
import com.example.ui.theme.TacticalTextPrimary
import com.example.ui.theme.TacticalTextSecondary
import kotlin.math.abs
import kotlinx.coroutines.delay

@Composable
fun ScopeHudScreen(
  viewModel: TacticalViewModel,
  onExitScope: () -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val activity = context as? Activity

  val hudState by viewModel.hudState.collectAsStateWithLifecycle()
  val loadout by viewModel.activeLoadout.collectAsStateWithLifecycle()
  val prefs by viewModel.userPrefs.collectAsStateWithLifecycle()
  val telemetry by viewModel.sensorTelemetry.collectAsStateWithLifecycle()
  val solution by viewModel.ballisticSolution.collectAsStateWithLifecycle()
  val timerState by viewModel.shotTimerState.collectAsStateWithLifecycle()

  var hasCameraPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  var hasMicPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    )
  }

  val cameraPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasCameraPermission = granted
      if (granted) {
        viewModel.setScopeMode(ScopeMode.CAMERA)
      } else {
        viewModel.setScopeMode(ScopeMode.SIMULATION)
        viewModel.setStatusMessage("Camera denied — Simulation Mode active")
      }
    }

  val micPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasMicPermission = granted
    }

  val scopeCamController = remember { ScopeCamController(context) }

  // Lock landscape orientation during Scope Mode and start hardware sensors
  DisposableEffect(Unit) {
    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    viewModel.startSensors()
    onDispose {
      scopeCamController.unbind()
      viewModel.stopSensors()
      viewModel.setRecordingState(false, 0)
      activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
  }

  // Request camera permission automatically if user launched directly into CAMERA mode
  LaunchedEffect(hudState.scopeMode, hasCameraPermission) {
    if (hudState.scopeMode == ScopeMode.CAMERA && !hasCameraPermission) {
      cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }
  }

  // Clear status toast banner automatically
  LaunchedEffect(hudState.statusMessage) {
    if (hudState.statusMessage != null) {
      delay(3200L)
      viewModel.setStatusMessage(null)
    }
  }

  BackHandler {
    scopeCamController.stopRecording()
    onExitScope()
  }

  val animatedZoom by
    animateFloatAsState(
      targetValue = hudState.zoomRatio,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "zoom_anim",
    )

  var digitalCameraScale by remember { mutableFloatStateOf(1.0f) }

  val overlaySpec =
    remember(loadout, prefs, animatedZoom, solution, telemetry, hudState) {
      ScopeOverlaySpec(
        reticleType = loadout.resolvedReticle(),
        reticleColor = prefs.reticleColor,
        reticleBrightness = prefs.reticleBrightness,
        focalPlane = loadout.resolvedFocalPlane(),
        zoomRatio = animatedZoom,
        elevationMil = loadout.elevationMil(),
        windageMil = loadout.windageMil(),
        holdoverMil = solution.holdoverMil,
        cantDegrees = telemetry.cantDegrees,
        targetDistanceM = prefs.targetDistanceM,
        stadiaMeasuredMils = hudState.stadiaMeasuredMils,
        showStadiaBrackets = hudState.showStadiaBrackets,
      )
    }

  LaunchedEffect(overlaySpec) { scopeCamController.updateOverlaySpec(overlaySpec) }

  LaunchedEffect(animatedZoom, hudState.scopeMode, hasCameraPermission) {
    if (hudState.scopeMode == ScopeMode.CAMERA && hasCameraPermission) {
      digitalCameraScale = scopeCamController.applyZoom(animatedZoom)
    } else {
      digitalCameraScale = 1.0f
    }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(TacticalObsidian)
        .pointerInput(Unit) {
          detectTransformGestures { _, _, zoomChange, _ ->
            if (zoomChange != 1f) {
              viewModel.setZoomRatio(hudState.zoomRatio * zoomChange)
            }
          }
        }
  ) {
    // 1. Background Viewport: Live CameraX OR 2D Target Simulation
    if (hudState.scopeMode == ScopeMode.CAMERA && hasCameraPermission) {
      AndroidView(
        factory = { ctx ->
          PreviewView(ctx).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scopeCamController.bindCamera(
              lifecycleOwner = lifecycleOwner,
              previewView = this,
              onHardwareMaxZoom = { maxHw -> viewModel.setHardwareMaxZoom(maxHw) },
              onError = { err -> viewModel.setStatusMessage(err) },
            )
          }
        },
        modifier =
          Modifier.fillMaxSize().graphicsLayer {
            scaleX = digitalCameraScale
            scaleY = digitalCameraScale
            transformOrigin = TransformOrigin.Center
          },
      )
    } else {
      val latestSway = telemetry.swayHistory.lastOrNull()
      val swayXMil = (latestSway?.yawDegPerSec ?: 0f) * 0.04f
      val swayYMil = (latestSway?.pitchDegPerSec ?: 0f) * 0.04f
      SimulationRangeCanvas(
        zoomRatio = animatedZoom,
        targetDistanceM = prefs.targetDistanceM,
        targetType = hudState.simTargetType,
        impacts = hudState.simImpacts,
        swayOffsetXMil = swayXMil,
        swayOffsetYMil = swayYMil,
        modifier = Modifier.fillMaxSize(),
      )
    }

    // 2. Optical Scope Tube & Reticle Overlay (always visible, even in Clean View!)
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawIntoCanvas { canvas ->
        ScopeOverlayCanvasPainter.drawScopeOverlay(
          canvas = canvas.nativeCanvas,
          width = size.width,
          height = size.height,
          spec = overlaySpec,
        )
      }
    }

    // 3. Clean View Floating Restore Button (when HUD is hidden)
    if (hudState.cleanHud) {
      IconButton(
        onClick = { viewModel.toggleCleanHud() },
        modifier =
          Modifier.align(Alignment.TopEnd)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(10.dp)
            .size(48.dp)
            .clip(CircleShape)
            .background(TacticalSurface.copy(alpha = 0.72f))
            .border(1.dp, TacticalBorder, CircleShape)
            .testTag("restore_hud_button"),
      ) {
        Icon(Icons.Default.Visibility, contentDescription = stringResource(R.string.cd_toggle_hud), tint = NvgGreen)
      }
    }

    // 4. Full Tactical HUD Controls (Perimeter rails so center lens stays clear)
    AnimatedVisibility(
      visible = !hudState.cleanHud,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.fillMaxSize(),
    ) {
      Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(8.dp)) {
        // TOP TELEMETRY STRIP (Compass, Active Unit, Anti-Cant, Range/Holdover, Clean View)
        Row(
          modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(horizontal = 64.dp),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          // Compass Heading
          HudPill(
            text = "${telemetry.azimuthDegrees.toInt()}° ${telemetry.cardinalDirection}",
            accentColor = TacticalCyan,
          )
          Spacer(Modifier.width(6.dp))
          // Zoom + Focal Plane + Reticle
          HudPill(
            text = String.format("%.1fx %s", animatedZoom, loadout.resolvedFocalPlane().label),
            accentColor = NvgGreen,
          )
          Spacer(Modifier.width(6.dp))
          // Anti-Cant Warning Pill
          val cantColor = if (telemetry.isCantWarning) TacticalCrimson else NvgGreen
          HudPill(
            text =
              if (telemetry.isCantWarning) String.format("CANT %+.1f° !", telemetry.cantDegrees)
              else String.format("LVL %+.1f°", telemetry.cantDegrees),
            accentColor = cantColor,
            filledWarning = telemetry.isCantWarning,
          )
          Spacer(Modifier.width(6.dp))
          // Holdover & Distance Pill
          HudPill(
            text = String.format("%dm | %+.1f MIL", prefs.targetDistanceM.toInt(), solution.holdoverMil),
            accentColor = TacticalAmber,
          )
        }

        // Clean View Toggle (Top Right Corner)
        IconButton(
          onClick = { viewModel.toggleCleanHud() },
          modifier =
            Modifier.align(Alignment.TopEnd)
              .size(48.dp)
              .clip(CircleShape)
              .background(TacticalSurface.copy(alpha = 0.85f))
              .border(1.dp, TacticalBorder, CircleShape)
              .testTag("clean_view_button"),
        ) {
          Icon(Icons.Default.VisibilityOff, contentDescription = stringResource(R.string.cd_toggle_hud), tint = TacticalTextPrimary)
        }

        // LEFT PERIMETER RAIL (Glove-friendly 50dp tactical buttons)
        Column(
          modifier = Modifier.align(Alignment.CenterStart).fillMaxHeight(),
          verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
          horizontalAlignment = Alignment.Start,
        ) {
          TacticalEdgeButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            label = "EXIT",
            active = false,
            testTag = "exit_scope_button",
            onClick = {
              scopeCamController.stopRecording()
              onExitScope()
            },
          )
          TacticalEdgeButton(
            icon = Icons.Default.Videocam,
            label = hudState.scopeMode.label,
            active = hudState.scopeMode == ScopeMode.CAMERA,
            accent = TacticalCyan,
            testTag = "toggle_scope_mode_button",
            onClick = {
              val next =
                if (hudState.scopeMode == ScopeMode.CAMERA) ScopeMode.SIMULATION
                else ScopeMode.CAMERA
              if (next == ScopeMode.CAMERA && !hasCameraPermission) {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
              } else {
                viewModel.setScopeMode(next)
              }
            },
          )
          TacticalEdgeButton(
            icon = Icons.Default.GpsFixed,
            label = loadout.resolvedFocalPlane().label,
            active = true,
            accent = NvgGreen,
            testTag = "toggle_ffp_sfp_button",
            onClick = { viewModel.toggleFocalPlane() },
          )
          TacticalEdgeButton(
            icon = Icons.Default.Adjust,
            label = "RETICLE",
            active = hudState.activePanel == ScopeToolPanel.RETICLE,
            testTag = "open_reticle_panel",
            onClick = { viewModel.toggleToolPanel(ScopeToolPanel.RETICLE) },
          )
          TacticalEdgeButton(
            icon = Icons.Default.Tune,
            label = "TURRET",
            active = hudState.activePanel == ScopeToolPanel.TURRET,
            testTag = "open_turret_panel",
            onClick = { viewModel.toggleToolPanel(ScopeToolPanel.TURRET) },
          )
          TacticalEdgeButton(
            icon = Icons.Default.Calculate,
            label = "BALISTK",
            active = hudState.activePanel == ScopeToolPanel.BALLISTICS,
            accent = TacticalAmber,
            testTag = "open_ballistics_panel",
            onClick = { viewModel.toggleToolPanel(ScopeToolPanel.BALLISTICS) },
          )
        }

        // RIGHT PERIMETER RAIL (Zoom Slider, Presets, Rangefinder, Timer, Record / Fire)
        Row(
          modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          // Vertical Zoom Presets + Smooth Slider
          Column(
            modifier =
              Modifier.clip(RoundedCornerShape(14.dp))
                .background(TacticalSurface.copy(alpha = 0.82f))
                .border(1.dp, TacticalBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            listOf(12f, 8f, 4f, 2f, 1f).forEach { preset ->
              val selected = abs(hudState.zoomRatio - preset) < 0.35f
              Box(
                modifier =
                  Modifier.size(width = 44.dp, height = 34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) NvgGreen else TacticalSurfaceElevated)
                    .clickable { viewModel.setZoomRatio(preset) },
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "${preset.toInt()}x",
                  style = MaterialTheme.typography.labelMedium,
                  color = if (selected) TacticalObsidian else TacticalTextPrimary,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }

          Column(
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.End,
          ) {
            TacticalEdgeButton(
              icon = Icons.Default.Straighten,
              label = "STADIA",
              active = hudState.activePanel == ScopeToolPanel.RANGEFINDER,
              accent = TacticalCyan,
              testTag = "open_rangefinder_panel",
              onClick = { viewModel.toggleToolPanel(ScopeToolPanel.RANGEFINDER) },
            )
            TacticalEdgeButton(
              icon = Icons.Default.Timer,
              label = "TIMER",
              active = hudState.activePanel == ScopeToolPanel.TIMER_SWAY,
              accent = TacticalAmber,
              testTag = "open_timer_panel",
              onClick = { viewModel.toggleToolPanel(ScopeToolPanel.TIMER_SWAY) },
            )
            if (hudState.scopeMode == ScopeMode.SIMULATION) {
              TacticalEdgeButton(
                icon = Icons.Default.GpsFixed,
                label = "TARGET",
                active = hudState.activePanel == ScopeToolPanel.SIM_TARGET,
                testTag = "open_sim_target_panel",
                onClick = { viewModel.toggleToolPanel(ScopeToolPanel.SIM_TARGET) },
              )
              // Big Glove-friendly DRY FIRE trigger button
              Button(
                onClick = {
                  val latestSway = telemetry.swayHistory.lastOrNull()
                  val aimX = (latestSway?.yawDegPerSec ?: 0f) * 0.04f
                  val aimY = (latestSway?.pitchDegPerSec ?: 0f) * 0.04f
                  viewModel.fireSimulatedShot(aimXMil = aimX, aimYMil = aimY)
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.size(width = 76.dp, height = 56.dp).testTag("dry_fire_button"),
                colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = TacticalObsidian),
                shape = RoundedCornerShape(12.dp),
              ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                  Icon(Icons.Default.RadioButtonChecked, contentDescription = stringResource(R.string.cd_dry_fire), modifier = Modifier.size(20.dp))
                  Text("FIRE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
              }
            } else {
              // ScopeCam Recorder Button
              Button(
                onClick = {
                  if (hudState.isRecording) {
                    scopeCamController.stopRecording()
                  } else {
                    if (!hasCameraPermission) {
                      cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    } else {
                      scopeCamController.startRecording(
                        onStarted = { viewModel.setRecordingState(true, 0) },
                        onDurationSec = { sec -> viewModel.setRecordingState(true, sec) },
                        onFinalized = { uri ->
                          viewModel.setRecordingState(false, 0)
                          if (uri != null) {
                            viewModel.setStatusMessage("ScopeCam video saved to Gallery")
                          }
                        },
                        onError = { err ->
                          viewModel.setRecordingState(false, 0)
                          viewModel.setStatusMessage(err)
                        },
                      )
                    }
                  }
                },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier.size(width = 76.dp, height = 56.dp).testTag("record_scopecam_button"),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = if (hudState.isRecording) TacticalCrimson else TacticalSurfaceElevated,
                    contentColor = if (hudState.isRecording) Color.White else TacticalCrimson,
                  ),
                shape = RoundedCornerShape(12.dp),
              ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                  Icon(
                    imageVector = if (hudState.isRecording) Icons.Default.Stop else Icons.Default.FiberManualRecord,
                    contentDescription = stringResource(R.string.cd_record_scopecam),
                    modifier = Modifier.size(20.dp),
                  )
                  Text(
                    text =
                      if (hudState.isRecording)
                        String.format("%02d:%02d", hudState.recordingSeconds / 60, hudState.recordingSeconds % 60)
                      else "REC",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            }
          }
        }

        // BOTTOM SMOOTH ZOOM SLIDER BAR
        Row(
          modifier =
            Modifier.align(Alignment.BottomCenter)
              .padding(horizontal = 92.dp, vertical = 2.dp)
              .clip(RoundedCornerShape(20.dp))
              .background(TacticalSurface.copy(alpha = 0.80f))
              .border(1.dp, TacticalBorder, RoundedCornerShape(20.dp))
              .padding(horizontal = 12.dp, vertical = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("1x", style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary)
          Slider(
            value = hudState.zoomRatio,
            onValueChange = { viewModel.setZoomRatio(it) },
            valueRange = 1.0f..12.0f,
            modifier = Modifier.width(210.dp).height(32.dp).testTag("zoom_slider"),
            colors = SliderDefaults.colors(thumbColor = NvgGreen, activeTrackColor = NvgGreen),
          )
          Text("12x", style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary)
        }

        // COLLAPSIBLE TOOL SIDE DRAWER
        AnimatedVisibility(
          visible = hudState.activePanel != ScopeToolPanel.NONE,
          enter = slideInHorizontally { -it } + fadeIn(),
          exit = slideOutHorizontally { -it } + fadeOut(),
          modifier = Modifier.align(Alignment.CenterStart).padding(start = 76.dp),
        ) {
          ScopeToolSideDrawer(
            panel = hudState.activePanel,
            hudState = hudState,
            loadout = loadout,
            prefs = prefs,
            ballisticSolution = solution,
            telemetry = telemetry,
            timerState = timerState,
            hasMicPermission = hasMicPermission,
            onClose = { viewModel.toggleToolPanel(hudState.activePanel) },
            onSelectReticle = viewModel::setReticleType,
            onSelectReticleColor = viewModel::setReticleColor,
            onBrightnessChange = viewModel::setReticleBrightness,
            onToggleFocalPlane = viewModel::toggleFocalPlane,
            onAdjustTurret = viewModel::adjustTurret,
            onToggleTurretUnit = viewModel::toggleTurretUnit,
            onResetZero = viewModel::resetZero,
            onTargetDistanceChange = viewModel::setTargetDistance,
            onSelectStadiaRef = viewModel::setStadiaReference,
            onStadiaMilsChange = viewModel::setStadiaMeasuredMils,
            onLockStadiaRange = viewModel::lockStadiaRangeToBallistics,
            onToggleBeep = viewModel::setTimerBeepEnabled,
            onMicSensitivityChange = viewModel::setMicSensitivity,
            onStartTimer = { viewModel.startShotTimerDrill(hasMicPermission) },
            onManualShot = viewModel::registerManualShot,
            onStopAndSaveTimer = viewModel::stopAndSaveShotTimerDrill,
            onRequestMicPermission = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
            onSelectSimTarget = viewModel::setSimTargetType,
            onClearImpacts = viewModel::clearSimImpacts,
          )
        }

        // STATUS TOAST BANNER
        hudState.statusMessage?.let { msg ->
          Box(
            modifier =
              Modifier.align(Alignment.BottomStart)
                .padding(start = 82.dp, bottom = 10.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(TacticalSurfaceElevated.copy(alpha = 0.95f))
                .border(1.dp, TacticalAmber, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp)
          ) {
            Text(msg, style = MaterialTheme.typography.labelMedium, color = TacticalTextPrimary)
          }
        }
      }
    }

    // Also render minimal status notification in Clean View if recording/saved
    if (hudState.cleanHud && hudState.isRecording) {
      HudPill(
        text = String.format("REC %02d:%02d", hudState.recordingSeconds / 60, hudState.recordingSeconds % 60),
        accentColor = TacticalCrimson,
        filledWarning = true,
        modifier = Modifier.align(Alignment.TopStart).windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp),
      )
    }
  }
}

@Composable
private fun HudPill(
  text: String,
  accentColor: Color,
  filledWarning: Boolean = false,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .clip(RoundedCornerShape(8.dp))
        .background(if (filledWarning) TacticalCrimson.copy(alpha = 0.88f) else TacticalSurface.copy(alpha = 0.82f))
        .border(1.dp, accentColor.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
        .padding(horizontal = 8.dp, vertical = 4.dp)
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelMedium,
      color = if (filledWarning) Color.White else accentColor,
      fontWeight = FontWeight.Bold,
    )
  }
}

@Composable
private fun TacticalEdgeButton(
  icon: ImageVector,
  label: String,
  active: Boolean,
  accent: Color = NvgGreen,
  testTag: String,
  onClick: () -> Unit,
) {
  Column(
    modifier =
      Modifier.size(width = 64.dp, height = 50.dp)
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(10.dp))
        .background(if (active) accent.copy(alpha = 0.22f) else TacticalSurface.copy(alpha = 0.85f))
        .border(1.dp, if (active) accent else TacticalBorder, RoundedCornerShape(10.dp))
        .clickable(onClick = onClick)
        .testTag(testTag),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = if (active) accent else TacticalTextPrimary,
      modifier = Modifier.size(18.dp),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = if (active) accent else TacticalTextSecondary,
      maxLines = 1,
    )
  }
}
