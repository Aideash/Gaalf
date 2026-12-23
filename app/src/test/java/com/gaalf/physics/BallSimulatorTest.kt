package com.gaalf.physics

import com.gaalf.golf.Club
import com.gaalf.math.AimDirection
import com.gaalf.math.VecN
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BallSimulatorTest {
  @Test
  fun oneDimensionalShotRollsWithFrictionAndBankOffMonolith() {
    val course =
      CourseDefinition(
        id = "test_1d",
        name = "Test 1D",
        epithet = "1D",
        dimension = 1,
        par = 2,
        teeHorizontal = VecN.of(0.0),
        cupHorizontal = VecN.of(12.0),
        terrain = TerrainField(horizontalDimension = 1, defaultSurface = SurfaceKind.Fairway),
        obstacles =
          listOf(
            Obstacle.BoxObstacle(
              minHorizontal = VecN.of(15.0),
              maxHorizontal = VecN.of(16.0),
              minUp = -1.0,
              maxUp = 1.0,
              surface = SurfaceKind.StoneMonolith,
            ),
          ),
        boundsMinHorizontal = VecN.of(-10.0),
        boundsMaxHorizontal = VecN.of(25.0),
      )

    // Moderate putt reaches near the cup without skipping through.
    val (endState, _) =
      BallSimulator.simulateToRest(
        course = course,
        fromPosition = course.teePosition(),
        shot = ShotLaunchSpec(aim = AimDirection.fromSign1D(1), speed = 5.5, loftAngleRad = 0.0),
      )
    assertTrue("Expected positive travel, got ${endState.position}", endState.position[0] > 4.0)
    assertTrue(endState.outcome == SimulationOutcome.AtRest || endState.outcome == SimulationOutcome.InCup)

    // Hard shot bounces off the monolith at x = 15 instead of passing through it.
    val (bankState, _) =
      BallSimulator.simulateToRest(
        course = course,
        fromPosition = course.teePosition(),
        shot = ShotLaunchSpec(aim = AimDirection.fromSign1D(1), speed = 22.0, loftAngleRad = 0.0),
      )
    assertTrue("Ball must stay left of monolith at x=15, got ${bankState.position[0]}", bankState.position[0] < 15.0)
  }

  @Test
  fun waterHazardResetsBallToLastSafeLie() {
    val course =
      CourseDefinition(
        id = "test_water",
        name = "Water",
        epithet = "2D",
        dimension = 2,
        par = 2,
        teeHorizontal = VecN.of(0.0),
        cupHorizontal = VecN.of(25.0),
        terrain =
          TerrainField(
            horizontalDimension = 1,
            defaultSurface = SurfaceKind.Fairway,
            zones =
              listOf(
                SurfaceZone.BoxZone(VecN.of(6.0), VecN.of(16.0), SurfaceKind.WaterChannel),
              ),
          ),
        boundsMinHorizontal = VecN.of(-10.0),
        boundsMaxHorizontal = VecN.of(35.0),
      )

    val shot = Club.Putter.toLaunchSpec(AimDirection.fromSign1D(1), 0.9f, SurfaceKind.Fairway, 2)
    val (endState, _) = BallSimulator.simulateToRest(course, course.teePosition(), shot)
    assertEquals(SimulationOutcome.WaterHazard, endState.outcome)
    assertTrue(VecN.nearlyEqual(course.teePosition(), endState.position, 1e-4))
  }

  @Test
  fun excessSpeedSkipsPastCupWhileGentleShotCaptures() {
    val course =
      CourseDefinition(
        id = "test_cup",
        name = "Cup",
        epithet = "2D",
        dimension = 2,
        par = 2,
        teeHorizontal = VecN.of(0.0),
        cupHorizontal = VecN.of(4.0),
        terrain = TerrainField(horizontalDimension = 1, defaultSurface = SurfaceKind.Green),
        boundsMinHorizontal = VecN.of(-5.0),
        boundsMaxHorizontal = VecN.of(40.0),
      )

    val gentle = ShotLaunchSpec(AimDirection.fromSign1D(1), speed = 2.4, loftAngleRad = 0.0)
    val (captured, _) = BallSimulator.simulateToRest(course, course.teePosition(), gentle)
    assertEquals(SimulationOutcome.InCup, captured.outcome)

    val blazing = ShotLaunchSpec(AimDirection.fromSign1D(1), speed = 16.0, loftAngleRad = 0.0)
    val (overshot, _) = BallSimulator.simulateToRest(course, course.teePosition(), blazing)
    assertTrue("Blazing putt should overshoot cup at x=4, got ${overshot.position[0]}", overshot.position[0] > 6.0)
  }

  @Test
  fun ballSettlesOnModerateFairwaySlopeInsteadOfRollingBackToBottom() {
    val course =
      CourseDefinition(
        id = "test_slope",
        name = "Slope",
        epithet = "2D",
        dimension = 2,
        par = 2,
        teeHorizontal = VecN.of(0.0),
        cupHorizontal = VecN.of(25.0),
        terrain =
          TerrainField(
            horizontalDimension = 1,
            defaultSurface = SurfaceKind.Fairway,
            features =
              listOf(
                TerrainFeature.SmoothStepRise(
                  axisIndex = 0,
                  startCoord = 5.0,
                  endCoord = 15.0,
                  deltaHeight = 1.8,
                ),
              ),
          ),
        boundsMinHorizontal = VecN.of(-5.0),
        boundsMaxHorizontal = VecN.of(35.0),
      )

    val shot = ShotLaunchSpec(AimDirection.fromSign1D(1), speed = 9.0, loftAngleRad = 0.0)
    val (endState, _) = BallSimulator.simulateToRest(course, course.teePosition(), shot)
    assertEquals(SimulationOutcome.AtRest, endState.outcome)
    assertTrue(
      "Expected ball to come to rest on the slope (x > 8.0), got ${endState.position}",
      endState.position[0] > 8.0,
    )
  }
}
