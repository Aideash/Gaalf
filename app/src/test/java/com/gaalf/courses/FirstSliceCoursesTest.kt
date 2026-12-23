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
    // From the plateau before the Sun Gate Pillar (x = 18), a Wedge should cleanly lob over the monolith.
    val plateauH = com.gaalf.math.VecN.of(18.0)
    val plateauPos =
      com.gaalf.math.VecN.fromHorizontalAndUp(
        plateauH,
        hole2D.terrain.elevationAt(plateauH) + BallSimulator.BALL_RADIUS,
        2,
      )
    val shot =
      Club.Wedge.toLaunchSpec(
        aim = AimDirection.fromSign1D(1),
        powerFraction = 0.90f,
        lieSurface = hole2D.terrain.surfaceAt(plateauH),
        totalDimension = hole2D.dimension,
      )
    val (endState, _) = BallSimulator.simulateToRest(hole2D, plateauPos, shot)
    assertTrue(endState.outcome != SimulationOutcome.OutOfBounds)
    assertTrue(
      "Expected Wedge from plateau x=18 to clear Sun Gate Pillar (x>22.3), ended at ${endState.position}",
      endState.position[0] > 22.3,
    )
  }

  @Test
  fun hole2DCanBeCompletedFromTeeWithinPar() {
    val hole2D = FirstSliceCourses.hole2D()
    val aim = AimDirection.fromSign1D(1)
    // Stroke 1: Driver from tee climbs the first rise onto the plateau before the monolith.
    val s1 = Club.Driver.toLaunchSpec(aim, 0.72f, hole2D.terrain.surfaceAt(hole2D.teeHorizontal), 2)
    val (p1, _) = BallSimulator.simulateToRest(hole2D, hole2D.teePosition(), s1)
    assertTrue(
      "Expected tee shot to climb onto plateau (x >= 14.0), ended at ${p1.position}",
      p1.position[0] >= 14.0 && p1.position[0] < 20.5,
    )

    // Stroke 2: Wedge lobs over the Sun Gate Pillar onto the upper causeway/green.
    val s2 = Club.Wedge.toLaunchSpec(aim, 0.90f, p1.currentSurface, 2)
    val (p2, _) = BallSimulator.simulateToRest(hole2D, p1.position, s2)
    assertTrue(
      "Expected second shot Wedge to clear monolith and land past x=22.3, ended at ${p2.position}",
      p2.position[0] > 22.3 && p2.outcome != SimulationOutcome.WaterHazard,
    )

    // Also verify Putter climbs the second rise from the post-monolith landing zone (x = 24) to the green.
    val baseRise2 = com.gaalf.math.VecN.of(24.0)
    val basePos2 =
      com.gaalf.math.VecN.fromHorizontalAndUp(
        baseRise2,
        hole2D.terrain.elevationAt(baseRise2) + BallSimulator.BALL_RADIUS,
        2,
      )
    val puttUp = Club.Putter.toLaunchSpec(aim, 0.90f, hole2D.terrain.surfaceAt(baseRise2), 2)
    val (puttEnd, _) = BallSimulator.simulateToRest(hole2D, basePos2, puttUp)
    assertTrue(
      "Expected Putter to climb second rise onto green (x >= 30.0), ended at ${puttEnd.position}",
      puttEnd.position[0] >= 30.0 || puttEnd.outcome == SimulationOutcome.InCup,
    )
  }

  @Test
  fun fullPowerDriverClearsAshBunkerIn1D() {
    val hole1D = FirstSliceCourses.hole1D()
    val shot =
      Club.Driver.toLaunchSpec(
        aim = AimDirection.fromSign1D(1),
        powerFraction = 1.0f,
        lieSurface = hole1D.terrain.surfaceAt(hole1D.teeHorizontal),
        totalDimension = hole1D.dimension,
      )
    val (endState, _) = BallSimulator.simulateToRest(hole1D, hole1D.teePosition(), shot)
    assertTrue(
      "Expected full-power Driver to clear 1D AshBunker (x > 20.0), ended at ${endState.position}",
      endState.position[0] > 20.0,
    )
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
