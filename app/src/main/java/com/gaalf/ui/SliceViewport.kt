package com.gaalf.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.gaalf.physics.CourseDefinition
import com.gaalf.physics.ProjectedTrailPoint
import com.gaalf.physics.SliceSample
import com.gaalf.physics.SurfaceKind
import com.gaalf.theme.AshBunker
import com.gaalf.theme.AshBunkerDark
import com.gaalf.theme.BasaltBorder
import com.gaalf.theme.BasaltHigh
import com.gaalf.theme.BasaltRaised
import com.gaalf.theme.JadeFairway
import com.gaalf.theme.LimestoneDim
import com.gaalf.theme.LimestoneMuted
import com.gaalf.theme.LimestoneText
import com.gaalf.theme.MonolithEdge
import com.gaalf.theme.MonolithStone
import com.gaalf.theme.ObsidianBg
import com.gaalf.theme.StormWater
import com.gaalf.theme.StormWaterCrest
import com.gaalf.theme.SunGold
import com.gaalf.theme.TurfGreen
import com.gaalf.theme.TurfRough
import kotlin.math.abs

@Composable
fun SliceViewport(
  course: CourseDefinition,
  slice: SliceSample,
  previewArc: List<ProjectedTrailPoint>,
  shotTrail: List<ProjectedTrailPoint>,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .clip(RoundedCornerShape(16.dp))
        .background(ObsidianBg),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val sMin = slice.sMin
      val sMax = slice.sMax
      val sSpan = (sMax - sMin).coerceAtLeast(1.0)

      val minElev = slice.terrainPoints.minOfOrNull { it.elevation } ?: 0.0
      val maxElev = slice.terrainPoints.maxOfOrNull { it.elevation } ?: 0.0
      val upBottom = if (course.hasVertical) minElev - 3.6 else -4.0
      val upTop =
        if (course.hasVertical) {
          maxOf(maxElev + 11.5, slice.ballUp + 6.5)
        } else {
          5.0
        }
      val upSpan = (upTop - upBottom).coerceAtLeast(1.0)

      fun toScreenX(s: Double): Float = ((s - sMin) / sSpan).toFloat() * size.width
      fun toScreenY(up: Double): Float =
        size.height - (((up - upBottom) / upSpan).toFloat() * size.height)

      drawMythicBackdrop(course = course, hasVertical = course.hasVertical)

      if (!course.hasVertical) {
        draw1DCordViewport(
          slice = slice,
          previewArc = previewArc,
          shotTrail = shotTrail,
          toScreenX = ::toScreenX,
          centerY = size.height * 0.56f,
          scalePxPerMeter = (size.width / sSpan).toFloat(),
        )
      } else {
        draw2DPlusSliceViewport(
          course = course,
          slice = slice,
          previewArc = previewArc,
          shotTrail = shotTrail,
          toScreenX = ::toScreenX,
          toScreenY = ::toScreenY,
          scalePxPerMeter = (size.width / sSpan).toFloat(),
        )
      }

      // Subtle stone frame
      drawRect(
        color = BasaltBorder,
        topLeft = Offset.Zero,
        size = size,
        style = Stroke(width = 2.dp.toPx()),
      )
    }
  }
}

private fun DrawScope.drawMythicBackdrop(
  course: CourseDefinition,
  hasVertical: Boolean,
) {
  // Deep sanctum sky gradient
  drawRect(
    brush =
      Brush.verticalGradient(
        colors = listOf(Color(0xFF0E111A), BasaltRaised, Color(0xFF151923)),
      ),
  )

  // Distant celestial sun-storm eclipse ring
  val sunCenter = Offset(size.width * 0.78f, size.height * 0.22f)
  val sunRadius = size.minDimension * 0.11f
  drawCircle(
    color = SunGold.copy(alpha = 0.09f),
    radius = sunRadius * 1.9f,
    center = sunCenter,
  )
  drawCircle(
    color = SunGold.copy(alpha = 0.25f),
    radius = sunRadius,
    center = sunCenter,
    style = Stroke(width = 2.dp.toPx()),
  )
  drawCircle(
    color = SunGold.copy(alpha = 0.14f),
    radius = sunRadius * 0.55f,
    center = sunCenter,
  )

  // Abstract stepped cyclopean silhouette in the far background (no real-world cultural motifs)
  if (hasVertical) {
    val baseY = size.height * 0.72f
    val templePath =
      Path().apply {
        moveTo(size.width * 0.08f, baseY)
        lineTo(size.width * 0.14f, baseY - size.height * 0.14f)
        lineTo(size.width * 0.21f, baseY - size.height * 0.14f)
        lineTo(size.width * 0.24f, baseY - size.height * 0.25f)
        lineTo(size.width * 0.34f, baseY - size.height * 0.25f)
        lineTo(size.width * 0.37f, baseY - size.height * 0.14f)
        lineTo(size.width * 0.44f, baseY - size.height * 0.14f)
        lineTo(size.width * 0.50f, baseY)
        close()
      }
    drawPath(templePath, color = BasaltHigh.copy(alpha = 0.55f))
  }

  // Subtle horizontal / hyper-plane grid lines
  val gridRows = if (hasVertical) 4 else 2
  for (i in 1..gridRows) {
    val y = size.height * (i.toFloat() / (gridRows + 1))
    drawLine(
      color = LimestoneDim.copy(alpha = if (course.dimension >= 4) 0.13f else 0.08f),
      start = Offset(0f, y),
      end = Offset(size.width, y),
      strokeWidth = 1.dp.toPx(),
      pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 10f)),
    )
  }
}

private fun DrawScope.draw1DCordViewport(
  slice: SliceSample,
  previewArc: List<ProjectedTrailPoint>,
  shotTrail: List<ProjectedTrailPoint>,
  toScreenX: (Double) -> Float,
  centerY: Float,
  scalePxPerMeter: Float,
) {
  // Base 1D cord
  drawLine(
    color = BasaltBorder,
    start = Offset(0f, centerY),
    end = Offset(size.width, centerY),
    strokeWidth = 8.dp.toPx(),
  )

  // Surface segments along the 1D cord
  val pts = slice.terrainPoints
  for (i in 0 until pts.size - 1) {
    val a = pts[i]
    val b = pts[i + 1]
    val x1 = toScreenX(a.s)
    val x2 = toScreenX(b.s)
    drawLine(
      color = surfaceColor(a.surface),
      start = Offset(x1, centerY),
      end = Offset(x2, centerY),
      strokeWidth = 7.dp.toPx(),
      cap = StrokeCap.Butt,
    )
  }

  // Sliced obstacles along the 1D cord
  for (obs in slice.obstacles) {
    val x1 = toScreenX(obs.sStart)
    val x2 = toScreenX(obs.sEnd)
    val w = (x2 - x1).coerceAtLeast(6f)
    val h = 28.dp.toPx()
    drawRect(
      color = MonolithStone,
      topLeft = Offset(x1, centerY - h * 0.5f),
      size = Size(w, h),
    )
    drawRect(
      color = MonolithEdge,
      topLeft = Offset(x1, centerY - h * 0.5f),
      size = Size(w, h),
      style = Stroke(width = 1.5.dp.toPx()),
    )
  }

  // Cup socket on the 1D line
  val cupX = toScreenX(slice.cupProjection.sCup)
  drawCircle(
    color = SunGold.copy(alpha = 0.35f),
    radius = 13.dp.toPx(),
    center = Offset(cupX, centerY),
  )
  drawCircle(
    color = ObsidianBg,
    radius = 7.dp.toPx(),
    center = Offset(cupX, centerY),
  )
  drawCircle(
    color = SunGold,
    radius = 7.dp.toPx(),
    center = Offset(cupX, centerY),
    style = Stroke(width = 2.dp.toPx()),
  )
  drawLine(
    color = SunGold,
    start = Offset(cupX, centerY),
    end = Offset(cupX, centerY - 38.dp.toPx()),
    strokeWidth = 2.dp.toPx(),
  )
  val flagPath =
    Path().apply {
      moveTo(cupX, centerY - 38.dp.toPx())
      lineTo(cupX + 16.dp.toPx(), centerY - 31.dp.toPx())
      lineTo(cupX, centerY - 24.dp.toPx())
      close()
    }
  drawPath(flagPath, color = SunGold)

  // Shot trail
  if (shotTrail.size >= 2) {
    val trailPath = Path()
    shotTrail.forEachIndexed { idx, p ->
      val px = toScreenX(p.s)
      if (idx == 0) trailPath.moveTo(px, centerY) else trailPath.lineTo(px, centerY)
    }
    drawPath(
      path = trailPath,
      color = LimestoneMuted.copy(alpha = 0.5f),
      style = Stroke(width = 2.5.dp.toPx()),
    )
  }

  // Preview ray
  if (previewArc.size >= 2) {
    val startX = toScreenX(previewArc.first().s)
    val endX = toScreenX(previewArc.last().s)
    drawLine(
      color = SunGold.copy(alpha = 0.78f),
      start = Offset(startX, centerY - 12.dp.toPx()),
      end = Offset(endX, centerY - 12.dp.toPx()),
      strokeWidth = 2.5.dp.toPx(),
      pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
    )
  }

  // Ball
  val ballX = toScreenX(slice.ballS)
  val ballRadiusPx = (0.22f * scalePxPerMeter).coerceIn(6.dp.toPx(), 10.dp.toPx())
  drawCircle(
    color = LimestoneText,
    radius = ballRadiusPx,
    center = Offset(ballX, centerY),
  )
  drawCircle(
    color = SunGold,
    radius = ballRadiusPx,
    center = Offset(ballX, centerY),
    style = Stroke(width = 1.5.dp.toPx()),
  )
}

private fun DrawScope.draw2DPlusSliceViewport(
  course: CourseDefinition,
  slice: SliceSample,
  previewArc: List<ProjectedTrailPoint>,
  shotTrail: List<ProjectedTrailPoint>,
  toScreenX: (Double) -> Float,
  toScreenY: (Double) -> Float,
  scalePxPerMeter: Float,
) {
  val pts = slice.terrainPoints
  if (pts.isEmpty()) return

  // Sub-surface basalt strata fill
  val terrainFill =
    Path().apply {
      moveTo(toScreenX(pts.first().s), size.height)
      for (p in pts) {
        lineTo(toScreenX(p.s), toScreenY(p.elevation))
      }
      lineTo(toScreenX(pts.last().s), size.height)
      close()
    }
  drawPath(
    path = terrainFill,
    brush =
      Brush.verticalGradient(
        colors = listOf(Color(0xFF232836), Color(0xFF141720)),
        startY = size.height * 0.45f,
        endY = size.height,
      ),
  )

  // Surface material crust ribbon
  for (i in 0 until pts.size - 1) {
    val a = pts[i]
    val b = pts[i + 1]
    val x1 = toScreenX(a.s)
    val y1 = toScreenY(a.elevation)
    val x2 = toScreenX(b.s)
    val y2 = toScreenY(b.elevation)
    val color = surfaceColor(a.surface)
    drawLine(
      color = color,
      start = Offset(x1, y1),
      end = Offset(x2, y2),
      strokeWidth = if (a.surface == SurfaceKind.WaterChannel) 6.dp.toPx() else 4.5.dp.toPx(),
      cap = StrokeCap.Round,
    )
    if (a.surface == SurfaceKind.WaterChannel) {
      drawLine(
        color = StormWaterCrest.copy(alpha = 0.6f),
        start = Offset(x1, y1 - 2.dp.toPx()),
        end = Offset(x2, y2 - 2.dp.toPx()),
        strokeWidth = 1.5.dp.toPx(),
      )
    } else if (a.surface == SurfaceKind.AshBunker) {
      drawLine(
        color = AshBunkerDark,
        start = Offset(x1, y1 + 3.dp.toPx()),
        end = Offset(x2, y2 + 3.dp.toPx()),
        strokeWidth = 2.dp.toPx(),
      )
    }
  }

  // Sliced solid monolith obstacles intersecting the active aim plane
  for (obs in slice.obstacles) {
    val x1 = toScreenX(obs.sStart)
    val x2 = toScreenX(obs.sEnd)
    val yTop = toScreenY(obs.maxUp)
    val yBot = toScreenY(obs.minUp)
    val left = minOf(x1, x2)
    val width = abs(x2 - x1).coerceAtLeast(4f)
    val top = minOf(yTop, yBot)
    val height = abs(yBot - yTop).coerceAtLeast(6f)
    drawRect(
      brush =
        Brush.verticalGradient(
          colors = listOf(MonolithStone, Color(0xFF33394A)),
          startY = top,
          endY = top + height,
        ),
      topLeft = Offset(left, top),
      size = Size(width, height),
    )
    drawRect(
      color = MonolithEdge,
      topLeft = Offset(left, top),
      size = Size(width, height),
      style = Stroke(width = 1.5.dp.toPx()),
    )
  }

  // Cup projection (solid when aim slice hits the cup, ghostly alignment beacon when off-plane)
  val cup = slice.cupProjection
  if (cup.sCup in (slice.sMin - 2.0)..(slice.sMax + 2.0)) {
    val cupX = toScreenX(cup.sCup)
    val cupY = toScreenY(cup.cupElevation)
    val alpha = cup.visibilityAlpha
    val poleTopY = cupY - 40.dp.toPx()

    // Alignment aura ring when slightly off-plane in 3D/4D
    if (!cup.inPlane) {
      drawCircle(
        color = SunGold.copy(alpha = alpha * 0.25f),
        radius = 15.dp.toPx(),
        center = Offset(cupX, cupY - 4.dp.toPx()),
        style = Stroke(width = 1.5.dp.toPx()),
      )
    }

    drawLine(
      color = SunGold.copy(alpha = alpha),
      start = Offset(cupX, cupY),
      end = Offset(cupX, poleTopY),
      strokeWidth = 2.dp.toPx(),
      pathEffect = if (cup.inPlane) null else PathEffect.dashPathEffect(floatArrayOf(6f, 5f)),
    )
    val flagPath =
      Path().apply {
        moveTo(cupX, poleTopY)
        lineTo(cupX + 16.dp.toPx(), poleTopY + 7.dp.toPx())
        lineTo(cupX, poleTopY + 14.dp.toPx())
        close()
      }
    drawPath(flagPath, color = SunGold.copy(alpha = alpha))

    drawCircle(
      color = ObsidianBg.copy(alpha = alpha),
      radius = 5.dp.toPx(),
      center = Offset(cupX, cupY),
    )
    drawCircle(
      color = SunGold.copy(alpha = alpha),
      radius = 5.dp.toPx(),
      center = Offset(cupX, cupY),
      style = Stroke(width = 1.8.dp.toPx()),
    )
  }

  // Ball trail (dimmed slightly if trail drifts out of the current rotated slice)
  if (shotTrail.size >= 2) {
    for (i in 0 until shotTrail.size - 1) {
      val a = shotTrail[i]
      val b = shotTrail[i + 1]
      val avgMiss = 0.5 * (a.missDistance + b.missDistance)
      val alpha = if (avgMiss < 0.6) 0.72f else (0.25f + 0.45f * kotlin.math.exp(-avgMiss / 4.0).toFloat())
      drawLine(
        color = LimestoneMuted.copy(alpha = alpha),
        start = Offset(toScreenX(a.s), toScreenY(a.up)),
        end = Offset(toScreenX(b.s), toScreenY(b.up)),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round,
      )
    }
  }

  // Aiming trajectory preview arc
  if (previewArc.size >= 2) {
    val previewPath = Path()
    previewArc.forEachIndexed { idx, p ->
      val px = toScreenX(p.s)
      val py = toScreenY(p.up)
      if (idx == 0) previewPath.moveTo(px, py) else previewPath.lineTo(px, py)
    }
    drawPath(
      path = previewPath,
      color = SunGold.copy(alpha = 0.75f),
      style =
        Stroke(
          width = 2.dp.toPx(),
          pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 7f)),
        ),
    )
  }

  // Ball sphere
  val bx = toScreenX(slice.ballS)
  val by = toScreenY(slice.ballUp)
  val rPx = (0.22f * scalePxPerMeter).coerceIn(5.5.dp.toPx(), 9.dp.toPx())
  drawCircle(
    color = SunGold.copy(alpha = 0.20f),
    radius = rPx * 1.6f,
    center = Offset(bx, by),
  )
  drawCircle(
    color = LimestoneText,
    radius = rPx,
    center = Offset(bx, by),
  )
  drawCircle(
    color = SunGold,
    radius = rPx,
    center = Offset(bx, by),
    style = Stroke(width = 1.4.dp.toPx()),
  )
}

private fun surfaceColor(surface: SurfaceKind): Color =
  when (surface) {
    SurfaceKind.Fairway -> JadeFairway
    SurfaceKind.Rough -> TurfRough
    SurfaceKind.Green -> TurfGreen
    SurfaceKind.AshBunker -> AshBunker
    SurfaceKind.WaterChannel -> StormWater
    SurfaceKind.StoneMonolith -> MonolithEdge
  }
