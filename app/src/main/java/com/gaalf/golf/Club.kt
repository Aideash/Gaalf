package com.gaalf.golf

import com.gaalf.math.AimDirection
import com.gaalf.physics.ShotLaunchSpec
import com.gaalf.physics.SurfaceKind
import kotlin.math.PI
import kotlin.math.pow

enum class Club(
  val shortLabel: String,
  val displayName: String,
  val maxSpeed: Double,
  val loftDeg: Double,
  val powerExponent: Double = 1.0,
) {
  Driver(
    shortLabel = "DR",
    displayName = "Sun Driver",
    maxSpeed = 22.0,
    loftDeg = 22.0,
    powerExponent = 0.92,
  ),
  Iron5(
    shortLabel = "5I",
    displayName = "Storm Iron",
    maxSpeed = 18.8,
    loftDeg = 36.0,
    powerExponent = 1.0,
  ),
  Wedge(
    shortLabel = "WG",
    displayName = "Sky Wedge",
    maxSpeed = 15.8,
    loftDeg = 56.0,
    powerExponent = 1.04,
  ),
  Putter(
    shortLabel = "PT",
    displayName = "Altar Putter",
    maxSpeed = 10.8,
    loftDeg = 0.0,
    powerExponent = 1.15,
  ),
  ;

  fun toLaunchSpec(
    aim: AimDirection,
    powerFraction: Float,
    lieSurface: SurfaceKind,
    totalDimension: Int,
  ): ShotLaunchSpec {
    val clampedPower = powerFraction.coerceIn(0.05f, 1.0f).toDouble()
    val liePenalty =
      when (lieSurface) {
        SurfaceKind.AshBunker -> if (this == Wedge) 0.78 else if (this == Putter) 0.48 else 0.58
        SurfaceKind.Rough -> if (this == Driver) 0.76 else 0.88
        else -> 1.0
      }
    val curvedPower = clampedPower.pow(powerExponent)
    val effectiveSpeed = maxSpeed * curvedPower * liePenalty
    val loftRad =
      if (totalDimension <= 1 || this == Putter) {
        0.0
      } else {
        (loftDeg * PI) / 180.0
      }
    return ShotLaunchSpec(
      aim = aim,
      speed = effectiveSpeed,
      loftAngleRad = loftRad,
    )
  }
}

data class HoleScoreState(
  val courseId: String,
  val par: Int,
  val strokes: Int = 0,
  val penalties: Int = 0,
  val completed: Boolean = false,
) {
  val totalScore: Int
    get() = strokes

  val relativeToPar: Int
    get() = strokes - par

  fun scoreLabel(): String {
    if (strokes == 1) return "Ascension (Ace)"
    return when (relativeToPar) {
      -3 -> "Albatross (-3)"
      -2 -> "Eagle (-2)"
      -1 -> "Birdie (-1)"
      0 -> "Par (E)"
      1 -> "Bogey (+1)"
      2 -> "Double (+2)"
      else -> if (relativeToPar > 0) "+$relativeToPar" else "$relativeToPar"
    }
  }
}
