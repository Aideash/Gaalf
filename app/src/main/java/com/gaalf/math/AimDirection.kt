package com.gaalf.math

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Unit aim vector inside the `(D - 1)`-dimensional horizontal subspace (or `1`D for 1D courses).
 */
data class AimDirection(
  val unitVector: VecN,
) {
  val horizontalDimension: Int
    get() = unitVector.size

  val sign1D: Int
    get() = if (unitVector[0] >= 0.0) 1 else -1

  /**
   * Azimuth angle in the X-Z plane (radians, 0 = +X, +PI/2 = +Z). Defined for horizontalDim >= 2.
   */
  val azimuthRad: Double
    get() = if (horizontalDimension >= 2) atan2(unitVector[1], unitVector[0]) else 0.0

  /**
   * Elevation into the W axis (radians in [-PI/2, +PI/2]). Defined for horizontalDim >= 3.
   */
  val hyperAngleRad: Double
    get() = if (horizontalDimension >= 3) asin(unitVector[2].coerceIn(-1.0, 1.0)) else 0.0

  fun flipped(): AimDirection = AimDirection(-unitVector)

  fun rotatedXZ(deltaRad: Double): AimDirection {
    if (horizontalDimension == 1) {
      return if (deltaRad < 0.0) AimDirection(VecN.of(-1.0)) else AimDirection(VecN.of(1.0))
    }
    if (horizontalDimension == 2) {
      return fromAzimuth2D(azimuthRad + deltaRad)
    }
    return fromSpherical3D(azimuthRad + deltaRad, hyperAngleRad)
  }

  fun steered4D(deltaAzimuthRad: Double, deltaHyperRad: Double): AimDirection {
    require(horizontalDimension >= 3) { "steered4D requires horizontalDimension >= 3" }
    val nextTheta = normalizeAngleRad(azimuthRad + deltaAzimuthRad)
    val maxPhi = (88.0 * PI) / 180.0
    val nextPhi = (hyperAngleRad + deltaHyperRad).coerceIn(-maxPhi, maxPhi)
    return if (horizontalDimension == 3) {
      fromSpherical3D(nextTheta, nextPhi)
    } else {
      // Preserve higher axes (5D+) while rotating the first three horizontal axes.
      val raw = unitVector.toDoubleArray()
      val higherSq = (3 until horizontalDimension).sumOf { raw[it] * raw[it] }
      val subScale = kotlin.math.sqrt((1.0 - higherSq).coerceAtLeast(0.0))
      val base3 = fromSpherical3D(nextTheta, nextPhi).unitVector
      raw[0] = base3[0] * subScale
      raw[1] = base3[1] * subScale
      raw[2] = base3[2] * subScale
      AimDirection(VecN(raw).normalized())
    }
  }

  /**
   * Rotates in the plane spanned by axis [axisA] and axis [axisB] for arbitrary N-D steering (5D+).
   */
  fun rotatedPlane(axisA: Int, axisB: Int, deltaRad: Double): AimDirection {
    require(axisA in 0 until horizontalDimension && axisB in 0 until horizontalDimension && axisA != axisB)
    val arr = unitVector.toDoubleArray()
    val c = cos(deltaRad)
    val s = sin(deltaRad)
    val a = arr[axisA]
    val b = arr[axisB]
    arr[axisA] = a * c - b * s
    arr[axisB] = a * s + b * c
    return AimDirection(VecN(arr).normalized())
  }

  companion object {
    fun defaultForWorldDimension(totalDimension: Int): AimDirection {
      val hDim = horizontalDimForWorld(totalDimension)
      return AimDirection(VecN.axis(hDim, 0, 1.0))
    }

    fun horizontalDimForWorld(totalDimension: Int): Int {
      require(totalDimension >= 1)
      return if (totalDimension == 1) 1 else totalDimension - 1
    }

    fun fromSign1D(sign: Int): AimDirection =
      AimDirection(VecN.of(if (sign >= 0) 1.0 else -1.0))

    fun fromAzimuth2D(thetaRad: Double): AimDirection =
      AimDirection(VecN.of(cos(thetaRad), sin(thetaRad)).normalized())

    fun fromSpherical3D(thetaRad: Double, phiRad: Double): AimDirection {
      val cPhi = cos(phiRad)
      return AimDirection(
        VecN.of(
          cPhi * cos(thetaRad),
          cPhi * sin(thetaRad),
          sin(phiRad),
        ).normalized(),
      )
    }

    fun towards(deltaHorizontal: VecN): AimDirection {
      val n = deltaHorizontal.norm()
      if (n < 1e-9) {
        return AimDirection(VecN.axis(deltaHorizontal.size, 0, 1.0))
      }
      return AimDirection(deltaHorizontal / n)
    }

    fun normalizeAngleRad(angle: Double): Double {
      var a = (angle + PI) % (2.0 * PI)
      if (a < 0.0) a += 2.0 * PI
      return a - PI
    }
  }
}
