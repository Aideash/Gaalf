package com.gaalf.physics

import com.gaalf.math.AimDirection
import com.gaalf.math.VecN
import kotlin.math.exp

/**
 * Abstraction for viewport rendering modes.
 * SliceView is the primary view for the first slice; additional views (TopDown, Iso) plug in here later.
 */
enum class ViewMode {
  SliceView,
}

data class SliceTerrainPoint(
  val s: Double,
  val elevation: Double,
  val surface: SurfaceKind,
)

data class CupSliceProjection(
  val sCup: Double,
  val cupElevation: Double,
  val missDistance: Double,
  val inPlane: Boolean,
  val visibilityAlpha: Float,
)

data class ProjectedTrailPoint(
  val s: Double,
  val up: Double,
  val missDistance: Double,
)

data class SliceSample(
  val sMin: Double,
  val sMax: Double,
  val ballS: Double,
  val ballUp: Double,
  val terrainPoints: List<SliceTerrainPoint>,
  val obstacles: List<SlicedObstacleInterval>,
  val cupProjection: CupSliceProjection,
)

/**
 * Projects an N-dimensional course onto the 2D vertical cross-section spanned by `(aimDir, up)`
 * anchored at [originHorizontal] (typically the ball's horizontal position).
 */
object SliceSampler {
  fun sample(
    course: CourseDefinition,
    originHorizontal: VecN,
    ballPosition: VecN,
    aim: AimDirection,
    sMin: Double = -course.sliceBackwardMargin,
    sMax: Double = course.sliceForwardRange,
    steps: Int = 110,
  ): SliceSample {
    val dim = course.dimension
    val clampedSteps = steps.coerceAtLeast(16)
    val points = ArrayList<SliceTerrainPoint>(clampedSteps + 1)
    for (i in 0..clampedSteps) {
      val s = sMin + (sMax - sMin) * (i.toDouble() / clampedSteps)
      val h = originHorizontal + (aim.unitVector * s)
      val elevation = if (course.hasVertical) course.terrain.elevationAt(h) else 0.0
      val surface =
        if (course.isOutOfBounds(h)) SurfaceKind.Rough else course.terrain.surfaceAt(h)
      points.add(SliceTerrainPoint(s = s, elevation = elevation, surface = surface))
    }

    val slicedObstacles =
      course.obstacles.mapNotNull { obstacle ->
        obstacle.intersectSliceRay(
          originHorizontal = originHorizontal,
          unitAim = aim.unitVector,
          sMin = sMin,
          sMax = sMax,
        )
      }

    val sCup = course.cupHorizontal.signedForwardAlongAim(originHorizontal, aim.unitVector)
    val missDist = course.cupHorizontal.orthogonalMissDistance(originHorizontal, aim.unitVector)
    val cupElev = if (course.hasVertical) course.terrain.elevationAt(course.cupHorizontal) else 0.0
    val inPlane = missDist <= course.cupRadius * 1.15
    // Smooth visibility falloff: full opacity in-plane, ghostly beacon when off-plane so the player can steer toward it.
    val alpha =
      if (inPlane) {
        1.0f
      } else {
        (0.24 + 0.66 * exp(-missDist / 6.0)).toFloat().coerceIn(0.24f, 0.92f)
      }

    val ballH = ballPosition.horizontalPart(dim)
    val ballS = ballH.signedForwardAlongAim(originHorizontal, aim.unitVector)
    val ballUp = if (course.hasVertical) ballPosition.verticalPart(dim) else 0.0

    return SliceSample(
      sMin = sMin,
      sMax = sMax,
      ballS = ballS,
      ballUp = ballUp,
      terrainPoints = points,
      obstacles = slicedObstacles,
      cupProjection =
        CupSliceProjection(
          sCup = sCup,
          cupElevation = cupElev,
          missDistance = missDist,
          inPlane = inPlane,
          visibilityAlpha = alpha,
        ),
    )
  }

  fun projectPoints(
    points: List<VecN>,
    originHorizontal: VecN,
    aim: AimDirection,
    totalDimension: Int,
  ): List<ProjectedTrailPoint> =
    points.map { p ->
      val h = p.horizontalPart(totalDimension)
      val s = h.signedForwardAlongAim(originHorizontal, aim.unitVector)
      val miss = h.orthogonalMissDistance(originHorizontal, aim.unitVector)
      val up = if (totalDimension >= 2) p.verticalPart(totalDimension) else 0.0
      ProjectedTrailPoint(s = s, up = up, missDistance = miss)
    }
}
