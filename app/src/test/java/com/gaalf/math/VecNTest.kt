package com.gaalf.math

import kotlin.math.PI
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VecNTest {
  @Test
  fun arithmeticAndProjectionWorkFrom1DTo5D() {
    val origin5D = VecN.of(1.0, 2.0, -1.0, 4.0) // 4D horizontal for a 5D world
    val aim5D = VecN.of(0.0, 1.0, 0.0, 0.0)
    val target5D = VecN.of(4.0, 12.0, -1.0, 0.0)

    val forward = target5D.signedForwardAlongAim(origin5D, aim5D)
    val miss = target5D.orthogonalMissDistance(origin5D, aim5D)

    assertEquals(10.0, forward, 1e-6)
    assertEquals(5.0, miss, 1e-6) // sqrt((4-1)^2 + (0-4)^2) = 5
  }

  @Test
  fun horizontalAndVerticalPartitionMatchesConvention() {
    val p1 = VecN.of(7.5)
    assertEquals(VecN.of(7.5), p1.horizontalPart(1))
    assertEquals(0.0, p1.verticalPart(1), 1e-9)

    val p4 = VecN.of(3.0, -2.0, 5.0, 1.5)
    assertEquals(VecN.of(3.0, -2.0, 5.0), p4.horizontalPart(4))
    assertEquals(1.5, p4.verticalPart(4), 1e-9)
    assertEquals(VecN.of(3.0, -2.0, 5.0, 9.0), p4.withVertical(9.0, 4))
  }

  @Test
  fun aimDirectionSteeringPreservesUnitLengthIn4DAnd5D() {
    val aim4 = AimDirection.defaultForWorldDimension(4).steered4D(PI / 4.0, -PI / 6.0)
    assertEquals(3, aim4.horizontalDimension)
    assertEquals(1.0, aim4.unitVector.norm(), 1e-9)
    assertTrue(abs(aim4.azimuthRad - PI / 4.0) < 1e-6)
    assertTrue(abs(aim4.hyperAngleRad - (-PI / 6.0)) < 1e-6)

    val aim5 = AimDirection.defaultForWorldDimension(5).rotatedPlane(2, 3, PI / 3.0)
    assertEquals(4, aim5.horizontalDimension)
    assertEquals(1.0, aim5.unitVector.norm(), 1e-9)
  }
}
