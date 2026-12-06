package com.example.ui.scope

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.example.domain.model.SimImpactPoint
import com.example.domain.model.SimTargetType
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.sin

@Composable
fun SimulationRangeCanvas(
  zoomRatio: Float,
  targetDistanceM: Float,
  targetType: SimTargetType,
  impacts: List<SimImpactPoint>,
  swayOffsetXMil: Float,
  swayOffsetYMil: Float,
  modifier: Modifier = Modifier,
) {
  val textMeasurer = rememberTextMeasurer()
  val infinite = rememberInfiniteTransition(label = "sim_range")
  val moverPhase by
    infinite.animateFloat(
      initialValue = -1f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Reverse),
      label = "moving_target",
    )
  val breathePhase by
    infinite.animateFloat(
      initialValue = 0f,
      targetValue = (2f * Math.PI).toFloat(),
      animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing)),
      label = "breathing_sway",
    )

  Canvas(modifier = modifier.fillMaxSize()) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f

    // Indoor tactical CQB range background gradient
    drawRect(
      brush =
        Brush.verticalGradient(
          colors = listOf(Color(0xFF0E1418), Color(0xFF1A242B), Color(0xFF11181C))
        )
    )

    // Perspective range lane lines
    val horizonY = cy * 0.94f
    val lanePaintColor = Color(0xFF283741)
    for (i in -4..4) {
      val bottomX = cx + i * (w * 0.14f) * (1f + (zoomRatio - 1f) * 0.08f)
      val topX = cx + i * (w * 0.035f)
      drawLine(lanePaintColor, Offset(topX, horizonY * 0.65f), Offset(bottomX, h), strokeWidth = 1.5f)
    }

    // Overhead range bay light cones
    drawCircle(
      brush =
        Brush.radialGradient(
          colors = listOf(Color(0x336699AA), Color.Transparent),
          center = Offset(cx, cy * 0.55f),
          radius = w * 0.45f,
        ),
      radius = w * 0.45f,
      center = Offset(cx, cy * 0.55f),
    )

    val pxPerMil = ScopeOverlayCanvasPainter.targetPixelsPerMil(w, h, zoomRatio)

    // Subtle simulated natural breathing drift + live sensor sway
    val breatheX = sin(breathePhase) * 0.18f
    val breatheY = sin(breathePhase * 1.5f) * 0.28f
    val movingTargetXMil =
      if (targetType == SimTargetType.MOVING_POPPER) moverPhase * (120f / targetDistanceM) else 0f

    val targetCenterX = cx + (movingTargetXMil - swayOffsetXMil - breatheX) * pxPerMil
    val targetCenterY = cy + (-swayOffsetYMil - breatheY) * pxPerMil

    // 1m physical target height = 1000 / distanceM MILs
    val milScale = (1000f / targetDistanceM.coerceAtLeast(10f)) * pxPerMil

    when (targetType) {
      SimTargetType.IPSC_STATIC -> drawIpscTarget(targetCenterX, targetCenterY, milScale)
      SimTargetType.ZEROING_BULLSEYE ->
        drawZeroingBullseye(targetCenterX, targetCenterY, milScale, pxPerMil, textMeasurer)
      SimTargetType.MOVING_POPPER -> drawSteelPopper(targetCenterX, targetCenterY, milScale)
    }

    // Draw simulated BB impact points
    impacts.forEachIndexed { index, pt ->
      val ix = targetCenterX + pt.xMil * pxPerMil
      val iy = targetCenterY + pt.yMil * pxPerMil
      val isLatest = index == impacts.lastIndex
      val markerColor = if (pt.isHit) Color(0xFF00E676) else Color(0xFFFF3B30)
      drawCircle(
        color = markerColor.copy(alpha = if (isLatest) 0.95f else 0.6f),
        radius = (pxPerMil * 0.14f).coerceIn(4f, 11f),
        center = Offset(ix, iy),
      )
      if (isLatest) {
        drawCircle(
          color = Color.White,
          radius = (pxPerMil * 0.24f).coerceIn(7f, 16f),
          center = Offset(ix, iy),
          style = Stroke(width = 2f),
        )
      }
    }
  }
}

private fun DrawScope.drawIpscTarget(cx: Float, cy: Float, oneMeterPx: Float) {
  // Standard IPSC torso ~ 0.45m wide x 0.75m tall
  val w = oneMeterPx * 0.45f
  val h = oneMeterPx * 0.75f
  val headW = w * 0.34f
  val headH = h * 0.22f

  // Target stand pole
  drawLine(
    color = Color(0xFF4D585E),
    start = Offset(cx, cy + h * 0.45f),
    end = Offset(cx, cy + h * 1.15f),
    strokeWidth = (w * 0.08f).coerceIn(4f, 14f),
  )

  // Cardboard torso + head silhouette
  val cardboard = Color(0xFFC29B6B)
  val border = Color(0xFF5A452C)
  val torsoPath =
    Path().apply {
      moveTo(cx - headW * 0.5f, cy - h * 0.5f)
      lineTo(cx + headW * 0.5f, cy - h * 0.5f)
      lineTo(cx + headW * 0.5f, cy - h * 0.5f + headH)
      lineTo(cx + w * 0.5f, cy - h * 0.18f)
      lineTo(cx + w * 0.5f, cy + h * 0.35f)
      lineTo(cx + w * 0.35f, cy + h * 0.5f)
      lineTo(cx - w * 0.35f, cy + h * 0.5f)
      lineTo(cx - w * 0.5f, cy + h * 0.35f)
      lineTo(cx - w * 0.5f, cy - h * 0.18f)
      lineTo(cx - headW * 0.5f, cy - h * 0.5f + headH)
      close()
    }
  drawPath(torsoPath, color = cardboard)
  drawPath(torsoPath, color = border, style = Stroke(width = 2.5f))

  // C-zone inner outline
  drawRect(
    color = Color(0x665A452C),
    topLeft = Offset(cx - w * 0.32f, cy - h * 0.22f),
    size = Size(w * 0.64f, h * 0.56f),
    style = Stroke(width = 1.6f),
  )
  // A-zone center mass
  drawRect(
    color = Color(0xAA4A361E),
    topLeft = Offset(cx - w * 0.16f, cy - h * 0.14f),
    size = Size(w * 0.32f, h * 0.38f),
    style = Stroke(width = 2.0f),
  )
}

private fun DrawScope.drawZeroingBullseye(
  cx: Float,
  cy: Float,
  oneMeterPx: Float,
  pxPerMil: Float,
  textMeasurer: TextMeasurer,
) {
  val cardSize = oneMeterPx * 0.55f
  val topLeft = Offset(cx - cardSize / 2f, cy - cardSize / 2f)
  drawRect(color = Color(0xFFE6ECEE), topLeft = topLeft, size = Size(cardSize, cardSize))
  drawRect(
    color = Color(0xFF202A30),
    topLeft = topLeft,
    size = Size(cardSize, cardSize),
    style = Stroke(width = 3f),
  )

  // 1-MIL grid lines on zeroing card
  val halfGridCount = (cardSize / (2f * pxPerMil)).toInt().coerceAtMost(8)
  for (i in -halfGridCount..halfGridCount) {
    val offset = i * pxPerMil
    drawLine(
      color = Color(0x443B4E58),
      start = Offset(cx + offset, topLeft.y),
      end = Offset(cx + offset, topLeft.y + cardSize),
      strokeWidth = 1f,
    )
    drawLine(
      color = Color(0x443B4E58),
      start = Offset(topLeft.x, cy + offset),
      end = Offset(topLeft.x + cardSize, cy + offset),
      strokeWidth = 1f,
    )
  }

  // Concentric rings
  listOf(0.42f, 0.28f, 0.16f).forEach { factor ->
    drawCircle(
      color = Color(0xFF1A2227),
      radius = cardSize * factor,
      center = Offset(cx, cy),
      style = Stroke(width = 2.2f),
    )
  }
  drawCircle(color = Color(0xFFFF5722), radius = (cardSize * 0.06f).coerceAtLeast(3f), center = Offset(cx, cy))

  if (cardSize > 90f) {
    drawText(
      textMeasurer = textMeasurer,
      text = "ZERO GRID 1-MIL",
      topLeft = Offset(topLeft.x + 8f, topLeft.y + 6f),
      style = TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = Color(0xFF1A2227)),
    )
  }
}

private fun DrawScope.drawSteelPopper(cx: Float, cy: Float, oneMeterPx: Float) {
  val w = oneMeterPx * 0.34f
  val h = oneMeterPx * 0.65f
  // Base plate
  drawRect(
    color = Color(0xFF3A474E),
    topLeft = Offset(cx - w * 0.7f, cy + h * 0.45f),
    size = Size(w * 1.4f, h * 0.12f),
  )
  // Steel popper post + circular head
  drawRect(
    color = Color(0xFFDDE6EA),
    topLeft = Offset(cx - w * 0.28f, cy - h * 0.2f),
    size = Size(w * 0.56f, h * 0.66f),
  )
  drawCircle(
    color = Color(0xFFFF8A00),
    radius = w * 0.42f,
    center = Offset(cx, cy - h * 0.28f),
  )
  drawCircle(
    color = Color(0xFF182024),
    radius = w * 0.42f,
    center = Offset(cx, cy - h * 0.28f),
    style = Stroke(width = 2.5f),
  )
}
