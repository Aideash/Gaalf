package com.gaalf.physics

import com.gaalf.math.VecN
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class ObstacleCollision(
  val penetration: Double,
  val normal: VecN,
  val surface: SurfaceKind,
)

data class SlicedObstacleInterval(
  val sStart: Double,
  val sEnd: Double,
  val minUp: Double,
  val maxUp: Double,
  val surface: SurfaceKind,
  val label: String,
)

/**
 * Solid N-dimensional obstacle existing across horizontal space and optional vertical span.
 */
sealed interface Obstacle {
  val surface: SurfaceKind
  val label: String

  fun collideSphere(ballPos: VecN, ballRadius: Double, totalDimension: Int): ObstacleCollision?

  fun intersectSliceRay(
    originHorizontal: VecN,
    unitAim: VecN,
    sMin: Double,
    sMax: Double,
  ): SlicedObstacleInterval?

  /**
   * Axis-aligned hyper-box in horizontal space with vertical bounds `[minUp, maxUp]`.
   */
  data class BoxObstacle(
    val minHorizontal: VecN,
    val maxHorizontal: VecN,
    val minUp: Double,
    val maxUp: Double,
    override val surface: SurfaceKind = SurfaceKind.StoneMonolith,
    override val label: String = "Monolith",
  ) : Obstacle {
    override fun collideSphere(
      ballPos: VecN,
      ballRadius: Double,
      totalDimension: Int,
    ): ObstacleCollision? {
      val hDim = minHorizontal.size
      val closest = DoubleArray(totalDimension)
      val center = DoubleArray(totalDimension)
      for (i in 0 until hDim) {
        val x = ballPos[i]
        closest[i] = x.coerceIn(minHorizontal[i], maxHorizontal[i])
        center[i] = 0.5 * (minHorizontal[i] + maxHorizontal[i])
      }
      if (totalDimension >= 2) {
        val y = ballPos[totalDimension - 1]
        closest[totalDimension - 1] = y.coerceIn(minUp, maxUp)
        center[totalDimension - 1] = 0.5 * (minUp + maxUp)
      }
      val closestVec = VecN(closest)
      val diff = ballPos - closestVec
      val dist = diff.norm()
      if (dist >= ballRadius) return null

      val normal =
        if (dist > 1e-7) {
          diff / dist
        } else {
          // Ball center is inside the box; push out along shallowest face.
          var bestAxis = 0
          var minDepth = Double.MAX_VALUE
          var sign = 1.0
          for (i in 0 until hDim) {
            val dLo = ballPos[i] - minHorizontal[i]
            val dHi = maxHorizontal[i] - ballPos[i]
            if (dLo < minDepth) {
              minDepth = dLo
              bestAxis = i
              sign = -1.0
            }
            if (dHi < minDepth) {
              minDepth = dHi
              bestAxis = i
              sign = 1.0
            }
          }
          if (totalDimension >= 2) {
            val y = ballPos[totalDimension - 1]
            val dLo = y - minUp
            val dHi = maxUp - y
            if (dLo < minDepth) {
              minDepth = dLo
              bestAxis = totalDimension - 1
              sign = -1.0
            }
            if (dHi < minDepth) {
              minDepth = dHi
              bestAxis = totalDimension - 1
              sign = 1.0
            }
          }
          VecN.axis(totalDimension, bestAxis, sign)
        }
      return ObstacleCollision(
        penetration = ballRadius - dist,
        normal = normal,
        surface = surface,
      )
    }

    override fun intersectSliceRay(
      originHorizontal: VecN,
      unitAim: VecN,
      sMin: Double,
      sMax: Double,
    ): SlicedObstacleInterval? {
      var tNear = sMin
      var tFar = sMax
      for (i in 0 until originHorizontal.size) {
        val o = originHorizontal[i]
        val d = unitAim[i]
        val lo = minHorizontal[i]
        val hi = maxHorizontal[i]
        if (kotlin.math.abs(d) < 1e-9) {
          if (o < lo || o > hi) return null
        } else {
          val inv = 1.0 / d
          var t1 = (lo - o) * inv
          var t2 = (hi - o) * inv
          if (t1 > t2) {
            val tmp = t1
            t1 = t2
            t2 = tmp
          }
          tNear = max(tNear, t1)
          tFar = min(tFar, t2)
          if (tNear > tFar) return null
        }
      }
      if (tFar <= tNear) return null
      return SlicedObstacleInterval(
        sStart = tNear,
        sEnd = tFar,
        minUp = minUp,
        maxUp = maxUp,
        surface = surface,
        label = label,
      )
    }
  }

  /**
   * Cylindrical hyper-pillar: hypersphere of [radius] in horizontal space extruded over `[minUp, maxUp]`.
   */
  data class PillarObstacle(
    val centerHorizontal: VecN,
    val radius: Double,
    val minUp: Double,
    val maxUp: Double,
    override val surface: SurfaceKind = SurfaceKind.StoneMonolith,
    override val label: String = "Pillar",
  ) : Obstacle {
    override fun collideSphere(
      ballPos: VecN,
      ballRadius: Double,
      totalDimension: Int,
    ): ObstacleCollision? {
      val ballH = ballPos.horizontalPart(totalDimension)
      val deltaH = ballH - centerHorizontal
      val distH = deltaH.norm()

      val clampedH =
        if (distH > radius && distH > 1e-9) {
          centerHorizontal + (deltaH / distH) * radius
        } else {
          ballH
        }

      if (totalDimension == 1) {
        val diff = ballH - clampedH
        val d = diff.norm()
        if (d >= ballRadius) return null
        val n = if (d > 1e-7) diff / d else VecN.of(if (ballH[0] >= centerHorizontal[0]) 1.0 else -1.0)
        return ObstacleCollision(ballRadius - d, n, surface)
      }

      val ballUp = ballPos.verticalPart(totalDimension)
      val clampedUp = ballUp.coerceIn(minUp, maxUp)
      val closest = VecN.fromHorizontalAndUp(clampedH, clampedUp, totalDimension)
      val diff = ballPos - closest
      val dist = diff.norm()
      if (dist >= ballRadius) return null

      val normal =
        if (dist > 1e-7) {
          diff / dist
        } else {
          val radDir =
            if (distH > 1e-7) deltaH / distH else VecN.axis(centerHorizontal.size, 0, 1.0)
          VecN.fromHorizontalAndUp(radDir, 0.0, totalDimension)
        }
      return ObstacleCollision(
        penetration = ballRadius - dist,
        normal = normal,
        surface = surface,
      )
    }

    override fun intersectSliceRay(
      originHorizontal: VecN,
      unitAim: VecN,
      sMin: Double,
      sMax: Double,
    ): SlicedObstacleInterval? {
      val delta = originHorizontal - centerHorizontal
      val b = delta dot unitAim
      val c = delta.normSquared() - radius * radius
      val disc = b * b - c
      if (disc <= 0.0) return null
      val root = sqrt(disc)
      val sStart = max(sMin, -b - root)
      val sEnd = min(sMax, -b + root)
      if (sEnd <= sStart) return null
      return SlicedObstacleInterval(
        sStart = sStart,
        sEnd = sEnd,
        minUp = minUp,
        maxUp = maxUp,
        surface = surface,
        label = label,
      )
    }
  }
}
