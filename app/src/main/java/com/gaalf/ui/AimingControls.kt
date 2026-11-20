package com.gaalf.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gaalf.golf.Club
import com.gaalf.math.AimDirection
import com.gaalf.math.VecN
import com.gaalf.physics.CourseDefinition
import com.gaalf.physics.CupSliceProjection
import com.gaalf.theme.BasaltBorder
import com.gaalf.theme.BasaltHigh
import com.gaalf.theme.BasaltRaised
import com.gaalf.theme.JadeFairway
import com.gaalf.theme.LimestoneDim
import com.gaalf.theme.LimestoneMuted
import com.gaalf.theme.LimestoneText
import com.gaalf.theme.ObsidianBg
import com.gaalf.theme.StormWaterCrest
import com.gaalf.theme.SunGold
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun AimingControlsPanel(
  course: CourseDefinition,
  ballHorizontal: VecN,
  aim: AimDirection,
  cupProjection: CupSliceProjection?,
  selectedClub: Club,
  powerFraction: Float,
  enabled: Boolean,
  onSelectClub: (Club) -> Unit,
  onPowerChange: (Float) -> Unit,
  onToggleDirection1D2D: () -> Unit,
  onAzimuthChange3D: (Double) -> Unit,
  onSteer4D: (Double, Double) -> Unit,
  onAlignToCup: () -> Unit,
  onStrike: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .background(BasaltRaised)
        .border(1.dp, BasaltBorder, RoundedCornerShape(16.dp))
        .padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // Dimension-adaptive steering block
    when (course.dimension) {
      1, 2 -> {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = if (aim.sign1D >= 0) "Aiming: Forward (+X)" else "Aiming: Back (-X)",
            style = MaterialTheme.typography.labelLarge,
            color = LimestoneText,
          )
          OutlinedButton(
            onClick = onToggleDirection1D2D,
            enabled = enabled,
          ) {
            Text(if (aim.sign1D >= 0) "Flip -X" else "Flip +X")
          }
        }
      }
      3 -> {
        val deg = ((aim.azimuthRad * 180.0 / PI)).roundToInt()
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          RadarCompass2D(
            ballHorizontal = ballHorizontal,
            cupHorizontal = course.cupHorizontal,
            aim = aim,
            modifier = Modifier.size(72.dp),
          )
          Column(modifier = Modifier.weight(1f)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Azimuth (X–Z): ${deg}°",
                style = MaterialTheme.typography.labelLarge,
                color = LimestoneText,
              )
              OutlinedButton(
                onClick = onAlignToCup,
                enabled = enabled,
              ) {
                Text("Snap")
              }
            }
            Slider(
              value = aim.azimuthRad.toFloat(),
              onValueChange = { onAzimuthChange3D(it.toDouble()) },
              valueRange = (-PI).toFloat()..(PI).toFloat(),
              enabled = enabled,
              colors =
                SliderDefaults.colors(
                  thumbColor = SunGold,
                  activeTrackColor = SunGold,
                  inactiveTrackColor = BasaltBorder,
                ),
            )
          }
        }
      }
      else -> {
        // 4D+ steering: 2D Joystick for (Z-azimuth, W-hyper) + Hyper-Compass
        val thetaDeg = ((aim.azimuthRad * 180.0 / PI)).roundToInt()
        val phiDeg = ((aim.hyperAngleRad * 180.0 / PI)).roundToInt()
        val miss = cupProjection?.missDistance ?: 0.0
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          AimJoystick4D(
            enabled = enabled,
            onDelta = { dx, dy ->
              // Dragging X steers X-Z azimuth; dragging Y steers into +/- W hyper-axis.
              onSteer4D(dx * 0.022, -dy * 0.022)
            },
            modifier = Modifier.size(84.dp),
          )
          HyperCompass4D(
            ballHorizontal = ballHorizontal,
            cupHorizontal = course.cupHorizontal,
            aim = aim,
            modifier = Modifier.size(84.dp),
          )
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text = "4D Slice Aim",
              style = MaterialTheme.typography.labelLarge,
              color = SunGold,
            )
            Text(
              text = "θ(X–Z) ${thetaDeg}° · φ(W) ${phiDeg}°",
              style = MaterialTheme.typography.bodySmall,
              color = LimestoneText,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                if (cupProjection?.inPlane == true) {
                  "Cup aligned in slice"
                } else {
                  "Slice Δ⊥ %.1f m".format(miss)
                },
              style = MaterialTheme.typography.labelMedium,
              color = if (cupProjection?.inPlane == true) JadeFairway else StormWaterCrest,
            )
            OutlinedButton(
              onClick = onAlignToCup,
              enabled = enabled,
            ) {
              Text("Align Cup")
            }
          }
        }
      }
    }

    // Club selector row
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      for (club in Club.entries) {
        val selected = club == selectedClub
        FilterChip(
          selected = selected,
          onClick = { onSelectClub(club) },
          enabled = enabled,
          modifier = Modifier.weight(1f),
          label = {
            val loftTag = if (course.dimension <= 1 || club == Club.Putter) "0°" else "${club.loftDeg.toInt()}°"
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(club.shortLabel, style = MaterialTheme.typography.labelLarge)
              Text(loftTag, style = MaterialTheme.typography.labelSmall)
            }
          },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = SunGold.copy(alpha = 0.22f),
              selectedLabelColor = SunGold,
              containerColor = BasaltHigh,
              labelColor = LimestoneMuted,
            ),
        )
      }
    }

    // Power slider + Strike button
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Power ${(powerFraction * 100f).roundToInt()}% · ${selectedClub.displayName}",
          style = MaterialTheme.typography.labelMedium,
          color = LimestoneMuted,
        )
        Slider(
          value = powerFraction,
          onValueChange = onPowerChange,
          valueRange = 0.1f..1.0f,
          enabled = enabled,
          colors =
            SliderDefaults.colors(
              thumbColor = SunGold,
              activeTrackColor = SunGold,
              inactiveTrackColor = BasaltBorder,
            ),
        )
      }
      Button(
        onClick = onStrike,
        enabled = enabled,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = SunGold,
            contentColor = ObsidianBg,
          ),
        modifier = Modifier.height(48.dp).width(104.dp),
      ) {
        Text("STRIKE", style = MaterialTheme.typography.labelLarge)
      }
    }
  }
}

@Composable
private fun RadarCompass2D(
  ballHorizontal: VecN,
  cupHorizontal: VecN,
  aim: AimDirection,
  modifier: Modifier = Modifier,
) {
  Canvas(
    modifier =
      modifier
        .clip(CircleShape)
        .background(ObsidianBg)
        .border(1.dp, BasaltBorder, CircleShape),
  ) {
    val c = Offset(size.width / 2f, size.height / 2f)
    val r = size.minDimension * 0.42f
    drawCircle(color = BasaltBorder, radius = r, center = c, style = Stroke(1.dp.toPx()))

    // Relative cup dot scaled into radar circle
    val delta = cupHorizontal - ballHorizontal
    val dist = delta.norm().coerceAtLeast(1e-6)
    val clampedScale = (dist / 40.0).coerceIn(0.15, 1.0)
    val cupDirX = (delta[0] / dist).toFloat()
    val cupDirZ = (delta[1] / dist).toFloat()
    val cupPos =
      Offset(
        c.x + cupDirX * r * clampedScale.toFloat(),
        c.y - cupDirZ * r * clampedScale.toFloat(),
      )
    drawCircle(color = SunGold, radius = 4.dp.toPx(), center = cupPos)

    // Aim ray
    val ax = aim.unitVector[0].toFloat()
    val az = aim.unitVector[1].toFloat()
    drawLine(
      color = JadeFairway,
      start = c,
      end = Offset(c.x + ax * r, c.y - az * r),
      strokeWidth = 2.5.dp.toPx(),
    )
    drawCircle(color = LimestoneText, radius = 3.dp.toPx(), center = c)
  }
}

@Composable
private fun AimJoystick4D(
  enabled: Boolean,
  onDelta: (Float, Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  var knobOffset by remember { mutableStateOf(Offset.Zero) }
  Canvas(
    modifier =
      modifier
        .clip(CircleShape)
        .background(ObsidianBg)
        .border(1.dp, SunGold.copy(alpha = 0.55f), CircleShape)
        .pointerInput(enabled) {
          if (!enabled) return@pointerInput
          detectDragGestures(
            onDragEnd = { knobOffset = Offset.Zero },
            onDragCancel = { knobOffset = Offset.Zero },
          ) { change, dragAmount ->
            change.consume()
            val maxR = size.width * 0.34f
            val next = knobOffset + dragAmount
            val len = next.getDistance()
            knobOffset = if (len > maxR && len > 0f) next * (maxR / len) else next
            onDelta(dragAmount.x, dragAmount.y)
          }
        },
  ) {
    val c = Offset(size.width / 2f, size.height / 2f)
    val ringR = size.minDimension * 0.36f
    drawLine(
      color = LimestoneDim.copy(alpha = 0.4f),
      start = Offset(c.x - ringR, c.y),
      end = Offset(c.x + ringR, c.y),
      strokeWidth = 1.dp.toPx(),
    )
    drawLine(
      color = LimestoneDim.copy(alpha = 0.4f),
      start = Offset(c.x, c.y - ringR),
      end = Offset(c.x, c.y + ringR),
      strokeWidth = 1.dp.toPx(),
    )
    drawCircle(
      color = SunGold,
      radius = 11.dp.toPx(),
      center = c + knobOffset,
    )
  }
}

@Composable
private fun HyperCompass4D(
  ballHorizontal: VecN,
  cupHorizontal: VecN,
  aim: AimDirection,
  modifier: Modifier = Modifier,
) {
  Canvas(
    modifier =
      modifier
        .clip(RoundedCornerShape(12.dp))
        .background(ObsidianBg)
        .border(1.dp, BasaltBorder, RoundedCornerShape(12.dp)),
  ) {
    val compassW = size.width * 0.72f
    val c = Offset(compassW * 0.54f, size.height * 0.5f)
    val r = compassW * 0.38f

    drawCircle(color = BasaltBorder, radius = r, center = c, style = Stroke(1.dp.toPx()))

    val delta = cupHorizontal - ballHorizontal
    val xzNorm = kotlin.math.hypot(delta[0], delta[1]).coerceAtLeast(1e-6)
    val xzScale = (xzNorm / 38.0).coerceIn(0.15, 1.0).toFloat()
    val cupDot =
      Offset(
        c.x + ((delta[0] / xzNorm).toFloat() * r * xzScale),
        c.y - ((delta[1] / xzNorm).toFloat() * r * xzScale),
      )
    drawCircle(color = SunGold, radius = 3.5.dp.toPx(), center = cupDot)

    // Aim projection on X-Z
    val ax = cos(aim.azimuthRad).toFloat() * cos(aim.hyperAngleRad).toFloat()
    val az = sin(aim.azimuthRad).toFloat() * cos(aim.hyperAngleRad).toFloat()
    drawLine(
      color = JadeFairway,
      start = c,
      end = Offset(c.x + ax * r, c.y - az * r),
      strokeWidth = 2.dp.toPx(),
    )
    drawCircle(color = LimestoneText, radius = 2.5.dp.toPx(), center = c)

    // Right-hand W-axis bar: compares cup's W offset vs aim's W component
    val barX = size.width * 0.85f
    val barTop = size.height * 0.16f
    val barBot = size.height * 0.84f
    val barMid = (barTop + barBot) * 0.5f
    val barHalf = (barBot - barTop) * 0.5f
    drawLine(
      color = BasaltBorder,
      start = Offset(barX, barTop),
      end = Offset(barX, barBot),
      strokeWidth = 3.dp.toPx(),
    )
    val wCupNorm = (delta[2] / 18.0).coerceIn(-1.0, 1.0).toFloat()
    val cupWY = barMid - wCupNorm * barHalf
    drawCircle(color = SunGold, radius = 3.5.dp.toPx(), center = Offset(barX, cupWY))

    val aimW = sin(aim.hyperAngleRad).toFloat()
    val aimWY = barMid - aimW * barHalf
    drawCircle(
      color = StormWaterCrest,
      radius = 3.dp.toPx(),
      center = Offset(barX, aimWY),
    )
  }
}
