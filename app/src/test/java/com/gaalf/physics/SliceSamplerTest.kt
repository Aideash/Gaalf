package com.gaalf.physics

import com.gaalf.courses.FirstSliceCourses
import com.gaalf.math.AimDirection
import com.gaalf.math.VecN
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SliceSamplerTest {
  @Test
  fun fourDimensionalHyperWallAppearsWhenAimedAtZeroWAndClearsWhenSteered() {
    val course4D = FirstSliceCourses.hole4D()
    val tee = course4D.teePosition()

    // Aiming directly along +X (W = 0) slices straight through the W-axis hyper-wall.
    val straightAim = AimDirection(VecN.of(1.0, 0.0, 0.0))
    val blockedSlice = SliceSampler.sample(course4D, course4D.teeHorizontal, tee, straightAim)
    assertTrue(
      "Expected W-Axis Hyper-Wall in straight +X slice",
      blockedSlice.obstacles.any { it.label == "W-Axis Hyper-Wall" },
    )
    assertFalse(blockedSlice.cupProjection.inPlane)

    // Aiming straight toward the cup at (30, 8, -9) aligns the cup in-plane and bypasses the hyper-wall.
    val cupAim = AimDirection.towards(course4D.cupHorizontal - course4D.teeHorizontal)
    val alignedSlice = SliceSampler.sample(course4D, course4D.teeHorizontal, tee, cupAim)
    assertTrue(alignedSlice.cupProjection.inPlane)
    assertEquals(0.0, alignedSlice.cupProjection.missDistance, 1e-6)
    assertEquals(1.0f, alignedSlice.cupProjection.visibilityAlpha, 1e-6f)
  }
}
