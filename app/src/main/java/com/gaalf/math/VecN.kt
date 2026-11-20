package com.gaalf.math

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Immutable N-dimensional Euclidean vector.
 *
 * World coordinate convention across Gaalf:
 * - 1D: `[x]` (no vertical axis)
 * - 2D: `[x, yUp]`
 * - 3D: `[x, z, yUp]`
 * - 4D: `[x, z, w, yUp]`
 * - ND (N >= 2): horizontal indices `0 until (N - 1)`, vertical up axis at index `N - 1`.
 */
class VecN(private val values: DoubleArray) {
  val size: Int
    get() = values.size

  operator fun get(index: Int): Double = values[index]

  fun toDoubleArray(): DoubleArray = values.copyOf()

  operator fun plus(other: VecN): VecN {
    requireSameDimension(other)
    return VecN(DoubleArray(size) { i -> values[i] + other.values[i] })
  }

  operator fun minus(other: VecN): VecN {
    requireSameDimension(other)
    return VecN(DoubleArray(size) { i -> values[i] - other.values[i] })
  }

  operator fun unaryMinus(): VecN = VecN(DoubleArray(size) { i -> -values[i] })

  operator fun times(scalar: Double): VecN = VecN(DoubleArray(size) { i -> values[i] * scalar })

  operator fun div(scalar: Double): VecN {
    require(scalar != 0.0) { "Division by zero" }
    return VecN(DoubleArray(size) { i -> values[i] / scalar })
  }

  infix fun dot(other: VecN): Double {
    requireSameDimension(other)
    var sum = 0.0
    for (i in 0 until size) {
      sum += values[i] * other.values[i]
    }
    return sum
  }

  fun normSquared(): Double = this dot this

  fun norm(): Double = sqrt(normSquared())

  fun distanceTo(other: VecN): Double = (this - other).norm()

  fun normalized(): VecN {
    val n = norm()
    if (n < 1e-12) return zero(size)
    return this / n
  }

  fun withComponent(index: Int, value: Double): VecN {
    require(index in 0 until size) { "Index $index out of bounds for dimension $size" }
    val copy = values.copyOf()
    copy[index] = value
    return VecN(copy)
  }

  /**
   * Returns the horizontal subspace projection for a world with [totalDimension] dimensions.
   * For 1D, the whole vector is horizontal; for D >= 2, drops the final vertical component.
   */
  fun horizontalPart(totalDimension: Int = size): VecN {
    require(totalDimension >= 1 && size == totalDimension) {
      "Vector size $size does not match totalDimension $totalDimension"
    }
    if (totalDimension == 1) return this
    return VecN(values.copyOfRange(0, totalDimension - 1))
  }

  fun verticalPart(totalDimension: Int = size): Double {
    require(totalDimension >= 1 && size == totalDimension) {
      "Vector size $size does not match totalDimension $totalDimension"
    }
    return if (totalDimension == 1) 0.0 else values[totalDimension - 1]
  }

  fun withVertical(up: Double, totalDimension: Int = size): VecN {
    require(totalDimension >= 2 && size == totalDimension) {
      "Vertical axis requires dimension >= 2 (got $totalDimension)"
    }
    return withComponent(totalDimension - 1, up)
  }

  /**
   * Signed distance along [unitAim] from [origin] in the horizontal subspace.
   */
  fun signedForwardAlongAim(origin: VecN, unitAim: VecN): Double {
    requireSameDimension(origin)
    requireSameDimension(unitAim)
    return (this - origin) dot unitAim
  }

  /**
   * Vector perpendicular to [unitAim] from [origin] to `this` in the horizontal subspace.
   */
  fun orthogonalOffsetFromAim(origin: VecN, unitAim: VecN): VecN {
    val forward = signedForwardAlongAim(origin, unitAim)
    return (this - origin) - (unitAim * forward)
  }

  /**
   * Euclidean distance from `this` to the line `origin + s * unitAim`.
   */
  fun orthogonalMissDistance(origin: VecN, unitAim: VecN): Double =
    orthogonalOffsetFromAim(origin, unitAim).norm()

  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is VecN) return false
    return values.contentEquals(other.values)
  }

  override fun hashCode(): Int = values.contentHashCode()

  override fun toString(): String =
    values.joinToString(prefix = "VecN(", postfix = ")") { "%.3f".format(it) }

  private fun requireSameDimension(other: VecN) {
    require(size == other.size) { "Dimension mismatch: $size vs ${other.size}" }
  }

  companion object {
    fun of(vararg components: Double): VecN {
      require(components.isNotEmpty()) { "VecN must have at least 1 component" }
      return VecN(components)
    }

    fun zero(dimension: Int): VecN {
      require(dimension >= 1) { "Dimension must be >= 1" }
      return VecN(DoubleArray(dimension))
    }

    fun axis(dimension: Int, axisIndex: Int, value: Double = 1.0): VecN {
      require(axisIndex in 0 until dimension) { "Axis $axisIndex out of bounds for $dimension" }
      val arr = DoubleArray(dimension)
      arr[axisIndex] = value
      return VecN(arr)
    }

    fun fromHorizontalAndUp(horizontal: VecN, up: Double, totalDimension: Int): VecN {
      if (totalDimension == 1) {
        require(horizontal.size == 1) { "1D world expects 1D horizontal vector" }
        return horizontal
      }
      require(horizontal.size == totalDimension - 1) {
        "Expected ${totalDimension - 1} horizontal components for ${totalDimension}D world, got ${horizontal.size}"
      }
      val arr = DoubleArray(totalDimension)
      for (i in 0 until horizontal.size) {
        arr[i] = horizontal[i]
      }
      arr[totalDimension - 1] = up
      return VecN(arr)
    }

    fun nearlyEqual(a: VecN, b: VecN, epsilon: Double = 1e-6): Boolean {
      if (a.size != b.size) return false
      for (i in 0 until a.size) {
        if (abs(a[i] - b[i]) > epsilon) return false
      }
      return true
    }
  }
}

operator fun Double.times(vec: VecN): VecN = vec * this
