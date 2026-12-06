package com.example.ui.scope

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.example.domain.model.FocalPlaneMode
import com.example.domain.model.ReticleColorOption
import com.example.domain.model.ReticleType
import kotlin.math.min

data class ScopeOverlaySpec(
  val reticleType: ReticleType,
  val reticleColor: ReticleColorOption,
  val reticleBrightness: Float,
  val focalPlane: FocalPlaneMode,
  val zoomRatio: Float,
  val elevationMil: Float,
  val windageMil: Float,
  val holdoverMil: Float,
  val cantDegrees: Float,
  val targetDistanceM: Float,
  val stadiaMeasuredMils: Float,
  val showStadiaBrackets: Boolean,
  val showHudBurnIn: Boolean = false,
)

/**
 * Pure Android Canvas renderer shared by the Compose Scope HUD and CameraX ScopeCam OverlayEffect
 * so recorded videos burn in the exact reticle, holdover dot, zoom, cant, and range telemetry.
 */
object ScopeOverlayCanvasPainter {

  private const val BASE_MIL_CALIBRATION_ZOOM = 4.0f

  fun pixelsPerMil(width: Float, height: Float, zoomRatio: Float, focalPlane: FocalPlaneMode): Float {
    val minDim = min(width, height)
    val baseUnitAt1x = minDim * 0.0115f
    return when (focalPlane) {
      FocalPlaneMode.FFP -> baseUnitAt1x * zoomRatio.coerceIn(1f, 12f)
      FocalPlaneMode.SFP -> baseUnitAt1x * BASE_MIL_CALIBRATION_ZOOM
    }
  }

  fun targetPixelsPerMil(width: Float, height: Float, zoomRatio: Float): Float {
    val minDim = min(width, height)
    return minDim * 0.0115f * zoomRatio.coerceIn(1f, 12f)
  }

  fun drawScopeOverlay(canvas: Canvas, width: Float, height: Float, spec: ScopeOverlaySpec) {
    val minDim = min(width, height)
    val cx = width / 2f
    val cy = height / 2f
    val tubeRadius = minDim * 0.45f

    // Subtle darkened scope vignette outside the ocular tube
    val vignettePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(185, 5, 7, 9)
        style = Paint.Style.STROKE
        strokeWidth = (maxOf(width, height) - tubeRadius) * 2f
      }
    canvas.drawCircle(cx, cy, tubeRadius + vignettePaint.strokeWidth / 2f, vignettePaint)

    // Ocular metallic inner bezel ring
    val bezelPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(230, 32, 42, 48)
        style = Paint.Style.STROKE
        strokeWidth = minDim * 0.018f
      }
    canvas.drawCircle(cx, cy, tubeRadius, bezelPaint)

    // Clip to scope lens interior for reticle, zero shift, holdover, and stadia lines
    canvas.save()
    val clipPath =
      android.graphics.Path().apply { addCircle(cx, cy, tubeRadius * 0.985f, android.graphics.Path.Direction.CW) }
    canvas.clipPath(clipPath)

    val pxPerMilReticle = pixelsPerMil(width, height, spec.zoomRatio, spec.focalPlane)
    val pxPerMilTarget = targetPixelsPerMil(width, height, spec.zoomRatio)

    // Zeroing turret shifts reticle center relative to optical bore axis
    val zeroShiftX = spec.windageMil * pxPerMilTarget
    val zeroShiftY = -spec.elevationMil * pxPerMilTarget
    val rx = cx + zeroShiftX
    val ry = cy + zeroShiftY

    val alpha = (spec.reticleBrightness.coerceIn(0.15f, 1f) * 255).toInt()
    val mainColor =
      when (spec.reticleColor) {
        ReticleColorOption.RED -> Color.argb(alpha, 255, 42, 42)
        ReticleColorOption.GREEN -> Color.argb(alpha, 0, 255, 102)
        ReticleColorOption.BLACK -> Color.argb(alpha, 16, 20, 24)
      }

    // Contrast halo for black reticle or bright scenes
    val outlinePaint =
      if (spec.reticleColor == ReticleColorOption.BLACK) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.argb((alpha * 0.55f).toInt(), 230, 240, 245)
          strokeWidth = 3.6f
          style = Paint.Style.STROKE
        }
      } else null

    val linePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mainColor
        strokeWidth = if (spec.reticleType == ReticleType.CROSSHAIR_FINE) 1.8f else 2.4f
        style = Paint.Style.STROKE
      }
    val heavyPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mainColor
        strokeWidth = (linePaint.strokeWidth * 2.5f).coerceAtLeast(5.0f)
        style = Paint.Style.STROKE
      }
    val dotPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mainColor
        style = Paint.Style.FILL
      }

    when (spec.reticleType) {
      ReticleType.MIL_DOT -> {
        val innerSpan = 5.5f * pxPerMilReticle
        val outerSpan = tubeRadius * 1.15f
        // Fine crosshairs
        outlinePaint?.let {
          canvas.drawLine(rx - innerSpan, ry, rx + innerSpan, ry, it)
          canvas.drawLine(rx, ry - innerSpan, rx, ry + innerSpan, it)
        }
        canvas.drawLine(rx - innerSpan, ry, rx + innerSpan, ry, linePaint)
        canvas.drawLine(rx, ry - innerSpan, rx, ry + innerSpan, linePaint)

        // Heavy outer duplex posts
        canvas.drawLine(rx - outerSpan, ry, rx - innerSpan, ry, heavyPaint)
        canvas.drawLine(rx + innerSpan, ry, rx + outerSpan, ry, heavyPaint)
        canvas.drawLine(rx, ry - outerSpan, rx, ry - innerSpan, heavyPaint)
        canvas.drawLine(rx, ry + innerSpan, rx, ry + outerSpan, heavyPaint)

        // MIL dots & 0.5 MIL sub-hashes
        val dotRadius = (pxPerMilReticle * 0.11f).coerceIn(2.2f, 6.5f)
        val tickHalf = (pxPerMilReticle * 0.16f).coerceIn(3f, 8f)
        for (i in 1..5) {
          val d = i * pxPerMilReticle
          canvas.drawCircle(rx + d, ry, dotRadius, dotPaint)
          canvas.drawCircle(rx - d, ry, dotRadius, dotPaint)
          canvas.drawCircle(rx, ry + d, dotRadius, dotPaint)
          canvas.drawCircle(rx, ry - d, dotRadius, dotPaint)

          val half = (i - 0.5f) * pxPerMilReticle
          canvas.drawLine(rx + half, ry - tickHalf, rx + half, ry + tickHalf, linePaint)
          canvas.drawLine(rx - half, ry - tickHalf, rx - half, ry + tickHalf, linePaint)
          canvas.drawLine(rx - tickHalf, ry + half, rx + tickHalf, ry + half, linePaint)
          canvas.drawLine(rx - tickHalf, ry - half, rx + tickHalf, ry - half, linePaint)
        }
      }

      ReticleType.BDC -> {
        val span = 6.0f * pxPerMilReticle
        val outerSpan = tubeRadius * 1.15f
        canvas.drawLine(rx - span, ry, rx + span, ry, linePaint)
        canvas.drawLine(rx, ry - 3.0f * pxPerMilReticle, rx, ry + span, linePaint)

        canvas.drawLine(rx - outerSpan, ry, rx - span, ry, heavyPaint)
        canvas.drawLine(rx + span, ry, rx + outerSpan, ry, heavyPaint)
        canvas.drawLine(rx, ry + span, rx, ry + outerSpan, heavyPaint)

        // BDC holdover Christmas-tree cross bars (20m..60m style)
        val treeSteps = listOf(1.2f to 1.0f, 2.3f to 1.6f, 3.6f to 2.2f, 5.0f to 2.8f)
        val labelPaint =
          Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mainColor
            textSize = (pxPerMilReticle * 0.42f).coerceIn(14f, 26f)
            typeface = Typeface.MONOSPACE
          }
        treeSteps.forEachIndexed { idx, (milDown, halfWidthMil) ->
          val y = ry + milDown * pxPerMilReticle
          val hw = halfWidthMil * pxPerMilReticle
          canvas.drawLine(rx - hw, y, rx + hw, y, linePaint)
          val windTick = hw * 0.5f
          canvas.drawCircle(rx - windTick, y, 2.8f, dotPaint)
          canvas.drawCircle(rx + windTick, y, 2.8f, dotPaint)
          canvas.drawText("${(idx + 3) * 10}m", rx + hw + 6f, y + 5f, labelPaint)
        }
      }

      ReticleType.CROSSHAIR_FINE -> {
        val gap = (pxPerMilReticle * 0.25f).coerceIn(4f, 10f)
        val span = tubeRadius * 1.15f
        outlinePaint?.let {
          canvas.drawLine(rx - span, ry, rx - gap, ry, it)
          canvas.drawLine(rx + gap, ry, rx + span, ry, it)
          canvas.drawLine(rx, ry - span, rx, ry - gap, it)
          canvas.drawLine(rx, ry + gap, rx, ry + span, it)
        }
        canvas.drawLine(rx - span, ry, rx - gap, ry, linePaint)
        canvas.drawLine(rx + gap, ry, rx + span, ry, linePaint)
        canvas.drawLine(rx, ry - span, rx, ry - gap, linePaint)
        canvas.drawLine(rx, ry + gap, rx, ry + span, linePaint)
        canvas.drawCircle(rx, ry, 2.4f, dotPaint)
      }

      ReticleType.RED_DOT_HOLO -> {
        val ringRadius = (1.9f * pxPerMilReticle).coerceIn(minDim * 0.07f, minDim * 0.26f)
        val holoPaint =
          Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mainColor
            strokeWidth = 3.4f
            style = Paint.Style.STROKE
          }
        canvas.drawCircle(rx, ry, ringRadius, holoPaint)
        val tick = ringRadius * 0.28f
        canvas.drawLine(rx - ringRadius - tick * 0.5f, ry, rx - ringRadius + tick, ry, holoPaint)
        canvas.drawLine(rx + ringRadius - tick, ry, rx + ringRadius + tick * 0.5f, ry, holoPaint)
        canvas.drawLine(rx, ry - ringRadius - tick * 0.5f, rx, ry - ringRadius + tick, holoPaint)
        canvas.drawLine(rx, ry + ringRadius - tick, rx, ry + ringRadius + tick * 0.5f, holoPaint)
        canvas.drawCircle(rx, ry, (ringRadius * 0.08f).coerceAtLeast(3.5f), dotPaint)
      }
    }

    // Automatic BB Ballistics Holdover Dot (amber diamond below center when BB drops)
    if (kotlin.math.abs(spec.holdoverMil) > 0.08f) {
      val holdY = ry + spec.holdoverMil * pxPerMilTarget
      val holdPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.argb(235, 255, 138, 0)
          style = Paint.Style.FILL
        }
      val holdStroke =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.argb(240, 10, 13, 14)
          style = Paint.Style.STROKE
          strokeWidth = 2.5f
        }
      val r = (minDim * 0.013f).coerceIn(5.5f, 10f)
      val path =
        android.graphics.Path().apply {
          moveTo(rx, holdY - r)
          lineTo(rx + r, holdY)
          lineTo(rx, holdY + r)
          lineTo(rx - r, holdY)
          close()
        }
      canvas.drawPath(path, holdPaint)
      canvas.drawPath(path, holdStroke)

      val holdTextPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.argb(235, 255, 175, 64)
          textSize = (minDim * 0.025f).coerceIn(14f, 22f)
          typeface = Typeface.MONOSPACE
        }
      canvas.drawText(
        String.format("HOLD %+.1f MIL", spec.holdoverMil),
        rx + r + 8f,
        holdY + 6f,
        holdTextPaint,
      )
    }

    // Stadiametric Rangefinder Brackets
    if (spec.showStadiaBrackets) {
      val stadiaHalfH = (spec.stadiaMeasuredMils * pxPerMilTarget) * 0.5f
      val stadiaX = rx + tubeRadius * 0.42f
      val stadiaW = minDim * 0.045f
      val stadiaPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.argb(220, 56, 229, 255)
          strokeWidth = 2.6f
          style = Paint.Style.STROKE
        }
      // Top bracket
      canvas.drawLine(stadiaX - stadiaW, ry - stadiaHalfH, stadiaX + stadiaW, ry - stadiaHalfH, stadiaPaint)
      // Bottom bracket
      canvas.drawLine(stadiaX - stadiaW, ry + stadiaHalfH, stadiaX + stadiaW, ry + stadiaHalfH, stadiaPaint)
      // Vertical guide ticks
      canvas.drawLine(stadiaX - stadiaW, ry - stadiaHalfH, stadiaX - stadiaW, ry - stadiaHalfH + 10f, stadiaPaint)
      canvas.drawLine(stadiaX - stadiaW, ry + stadiaHalfH, stadiaX - stadiaW, ry + stadiaHalfH - 10f, stadiaPaint)
    }

    // Anti-Cant Bubble / Tilt Indicator inside bottom of lens
    val cantWarn = kotlin.math.abs(spec.cantDegrees) > 2.0f
    val cantColor =
      if (cantWarn) Color.argb(240, 255, 59, 48) else Color.argb(210, 0, 230, 118)
    val levelY = cy + tubeRadius * 0.78f
    val barHalfW = tubeRadius * 0.28f
    val levelLinePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(170, 200, 215, 220)
        strokeWidth = 2.2f
        style = Paint.Style.STROKE
      }
    canvas.save()
    canvas.rotate(-spec.cantDegrees, cx, levelY)
    canvas.drawLine(cx - barHalfW, levelY, cx + barHalfW, levelY, levelLinePaint)
    canvas.drawLine(cx - 10f, levelY - 7f, cx - 10f, levelY + 7f, levelLinePaint)
    canvas.drawLine(cx + 10f, levelY - 7f, cx + 10f, levelY + 7f, levelLinePaint)
    canvas.restore()

    val bubbleOffset = (spec.cantDegrees / 15f).coerceIn(-1f, 1f) * barHalfW
    val bubblePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = cantColor
        style = Paint.Style.FILL
      }
    canvas.drawCircle(cx + bubbleOffset, levelY, 7f, bubblePaint)

    if (spec.showHudBurnIn) {
      val burnPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.argb(230, 232, 240, 242)
          textSize = (minDim * 0.032f).coerceIn(18f, 30f)
          typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
      val tagText =
        String.format(
          "ZOOM %.1fx | %s | RNG %.0fm | CANT %+.1f°",
          spec.zoomRatio,
          spec.focalPlane.label,
          spec.targetDistanceM,
          spec.cantDegrees,
        )
      canvas.drawText(tagText, 28f, height - 28f, burnPaint)
    }

    canvas.restore()
  }
}
