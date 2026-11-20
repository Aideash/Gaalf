package com.gaalf.physics

import com.gaalf.math.VecN
import kotlin.math.exp

/**
 * Analytic elevation feature defined in the horizontal subspace.
 * Works identically across 2D (1D horizontal), 3D (2D horizontal), 4D (3D horizontal), and higher.
 */
sealed interface TerrainFeature {
  fun elevationOffset(horizontal: VecN): Double

  /**
   * Smooth S-curve rise along [axisIndex] from [startCoord] to [endCoord].
   */
  data class SmoothStepRise(
    val axisIndex: Int,
    val startCoord: Double,
    val endCoord: Double,
    val deltaHeight: Double,
  ) : TerrainFeature {
    override fun elevationOffset(horizontal: VecN): Double {
      val v = horizontal[axisIndex]
      val span = (endCoord - startCoord).coerceAtLeast(1e-6)
      val t = ((v - startCoord) / span).coerceIn(0.0, 1.0)
      val smooth = t * t * (3.0 - 2.0 * t)
      return deltaHeight * smooth
    }
  }

  /**
   * Radial Gaussian mound or basin centered at [centerHorizontal].
   */
  data class RadialMound(
    val centerHorizontal: VecN,
    val radius: Double,
    val peakHeight: Double,
  ) : TerrainFeature {
    override fun elevationOffset(horizontal: VecN): Double {
      val d2 = (horizontal - centerHorizontal).normSquared()
      val r2 = (radius * radius).coerceAtLeast(1e-6)
      return peakHeight * exp(-d2 / r2)
    }
  }

  /**
   * Raised or sunken rectangular terrace inside [minHorizontal]..[maxHorizontal] with smooth bevel.
   */
  data class Terrace(
    val minHorizontal: VecN,
    val maxHorizontal: VecN,
    val height: Double,
    val bevel: Double = 1.2,
  ) : TerrainFeature {
    override fun elevationOffset(horizontal: VecN): Double {
      var weight = 1.0
      for (i in 0 until horizontal.size) {
        val x = horizontal[i]
        val lo = minHorizontal[i]
        val hi = maxHorizontal[i]
        val b = bevel.coerceAtLeast(1e-4)
        val wLo = ((x - (lo - b)) / b).coerceIn(0.0, 1.0)
        val wHi = (((hi + b) - x) / b).coerceIn(0.0, 1.0)
        val sLo = wLo * wLo * (3.0 - 2.0 * wLo)
        val sHi = wHi * wHi * (3.0 - 2.0 * wHi)
        weight *= kotlin.math.min(sLo, sHi)
      }
      return height * weight
    }
  }
}

sealed interface SurfaceZone {
  val surface: SurfaceKind
  fun contains(horizontal: VecN): Boolean

  data class BoxZone(
    val minHorizontal: VecN,
    val maxHorizontal: VecN,
    override val surface: SurfaceKind,
  ) : SurfaceZone {
    override fun contains(horizontal: VecN): Boolean {
      for (i in 0 until horizontal.size) {
        if (horizontal[i] < minHorizontal[i] || horizontal[i] > maxHorizontal[i]) {
          return false
        }
      }
      return true
    }
  }

  data class SphereZone(
    val centerHorizontal: VecN,
    val radius: Double,
    override val surface: SurfaceKind,
  ) : SurfaceZone {
    override fun contains(horizontal: VecN): Boolean =
      (horizontal - centerHorizontal).normSquared() <= radius * radius
  }
}

/**
 * Analytic N-dimensional terrain field providing height, surface normal, and ground material queries.
 */
data class TerrainField(
  val horizontalDimension: Int,
  val baseElevation: Double = 0.0,
  val defaultSurface: SurfaceKind = SurfaceKind.Rough,
  val features: List<TerrainFeature> = emptyList(),
  val zones: List<SurfaceZone> = emptyList(),
) {
  fun elevationAt(horizontal: VecN): Double {
    require(horizontal.size == horizontalDimension) {
      "Expected ${horizontalDimension}D horizontal vector, got ${horizontal.size}"
    }
    var h = baseElevation
    for (feature in features) {
      h += feature.elevationOffset(horizontal)
    }
    return h
  }

  fun surfaceAt(horizontal: VecN): SurfaceKind {
    require(horizontal.size == horizontalDimension)
    var resolved = defaultSurface
    for (zone in zones) {
      if (zone.contains(horizontal)) {
        resolved = zone.surface
      }
    }
    return resolved
  }

  /**
   * Returns a unit upward-pointing surface normal in the full [totalDimension]-D world space.
   */
  fun surfaceNormalAt(horizontal: VecN, totalDimension: Int): VecN {
    if (totalDimension <= 1) return VecN.of(1.0)
    val eps = 0.05
    val grad = DoubleArray(horizontalDimension)
    for (i in 0 until horizontalDimension) {
      val plus = horizontal.withComponent(i, horizontal[i] + eps)
      val minus = horizontal.withComponent(i, horizontal[i] - eps)
      grad[i] = (elevationAt(plus) - elevationAt(minus)) / (2.0 * eps)
    }
    val normalArr = DoubleArray(totalDimension)
    for (i in 0 until horizontalDimension) {
      normalArr[i] = -grad[i]
    }
    normalArr[totalDimension - 1] = 1.0
    return VecN(normalArr).normalized()
  }
}
