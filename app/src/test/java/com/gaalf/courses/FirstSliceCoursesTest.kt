package com.gaalf.courses

import com.gaalf.golf.Club
import com.gaalf.math.AimDirection
import com.gaalf.physics.BallSimulator
import com.gaalf.physics.SimulationOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FirstSliceCoursesTest {
  @Test
  fun allStarterHolesHaveConsistentDimensionsAndValidTeeCupBounds() {
    val courses = FirstSliceCourses.all
    assertEquals(listOf(1, 2, 3, 4), courses.map { it.dimension })

    for (course in courses) {
      assertFalse("Tee must be in bounds for ${course.id}", course.isOutOfBounds(course.teeHorizontal))
      assertFalse("Cup must be in bounds for ${course.id}", course.isOutOfBounds(course.cupHorizontal))
      assertEquals(course.dimension, course.teePosition().size)
      assertEquals(course.dimension, course.cupPosition().size)
      assertEquals(course.horizontalDimension, course.defaultAim.horizontalDimension)
    }
  }

  @Test
  fun wedgeClearsSteppedCausewayMonolithIn2D() {
    val hole2D = FirstSliceCourses.hole2D()
    val shot =
      Club.Wedge.toLaunchSpec(
        aim = AimDirection.fromSign1D(1),
        powerFraction = 0.95f,
        lieSurface = hole2D.terrain.surfaceAt(hole2D.teeHorizontal),
        totalDimension = hole2D.dimension,
      )
    val (endState, _) = BallSimulator.simulateToRest(hole2D, hole2D.teePosition(), shot)
    assertTrue(endState.outcome != SimulationOutcome.OutOfBounds)
  }

  @Test
  fun aligned4DShotAdvancesTowardCupWithoutHittingHyperWall() {
    val hole4D = FirstSliceCourses.hole4D()
    val towardCup = AimDirection.towards(hole4D.cupHorizontal - hole4D.teeHorizontal)
    val shot =
      Club.Driver.toLaunchSpec(
        aim = towardCup,
        powerFraction = 0.85f,
        lieSurface = hole4D.terrain.surfaceAt(hole4D.teeHorizontal),
        totalDimension = hole4D.dimension,
      )
    val (endState, _) = BallSimulator.simulateToRest(hole4D, hole4D.teePosition(), shot)
    val startDist = hole4D.teeHorizontal.distanceTo(hole4D.cupHorizontal)
    val endDist = endState.position.horizontalPart(4).distanceTo(hole4D.cupHorizontal)
    assertTrue(
      "Expected progress toward 4D cup ($startDist -> $endDist), end=${endState.position}",
      endDist < startDist * 0.45,
    )
  }
}
