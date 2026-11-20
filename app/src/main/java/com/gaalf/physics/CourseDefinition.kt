package com.gaalf.physics

import com.gaalf.math.AimDirection
import com.gaalf.math.VecN

/**
 * Full N-dimensional course/hole definition.
 */
data class CourseDefinition(
  val id: String,
  val name: String,
  val epithet: String,
  val dimension: Int,
  val par: Int,
  val teeHorizontal: VecN,
  val cupHorizontal: VecN,
  val terrain: TerrainField,
  val obstacles: List<Obstacle> = emptyList(),
  val boundsMinHorizontal: VecN,
  val boundsMaxHorizontal: VecN,
  val defaultAim: AimDirection = AimDirection.defaultForWorldDimension(dimension),
  val cupRadius: Double = 0.62,
  val sliceBackwardMargin: Double = 6.0,
  val sliceForwardRange: Double = 46.0,
) {
  val hasVertical: Boolean
    get() = dimension >= 2

  val horizontalDimension: Int
    get() = AimDirection.horizontalDimForWorld(dimension)

  fun teePosition(): VecN {
    val up = if (hasVertical) terrain.elevationAt(teeHorizontal) + BallSimulator.BALL_RADIUS else 0.0
    return VecN.fromHorizontalAndUp(teeHorizontal, up, dimension)
  }

  fun cupPosition(): VecN {
    val up = if (hasVertical) terrain.elevationAt(cupHorizontal) else 0.0
    return VecN.fromHorizontalAndUp(cupHorizontal, up, dimension)
  }

  fun isOutOfBounds(horizontal: VecN): Boolean {
    for (i in 0 until horizontalDimension) {
      if (horizontal[i] < boundsMinHorizontal[i] || horizontal[i] > boundsMaxHorizontal[i]) {
        return true
      }
    }
    return false
  }
}
