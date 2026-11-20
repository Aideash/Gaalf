package com.gaalf.courses

import com.gaalf.math.AimDirection
import com.gaalf.math.VecN
import com.gaalf.physics.CourseDefinition
import com.gaalf.physics.Obstacle
import com.gaalf.physics.SurfaceKind
import com.gaalf.physics.SurfaceZone
import com.gaalf.physics.TerrainFeature
import com.gaalf.physics.TerrainField

/**
 * First-slice holes spanning 1D, 2D, 3D, and 4D inside the Sun-Storm Sanctum.
 */
object FirstSliceCourses {
  val all: List<CourseDefinition> by lazy {
    listOf(
      hole1D(),
      hole2D(),
      hole3D(),
      hole4D(),
    )
  }

  fun byId(id: String): CourseDefinition? = all.firstOrNull { it.id == id }

  /**
   * 1D: Pure distance, lie-penalty awareness, and a stone backstop behind the cup.
   */
  fun hole1D(): CourseDefinition {
    val zones =
      listOf(
        SurfaceZone.BoxZone(VecN.of(-4.0), VecN.of(12.0), SurfaceKind.Fairway),
        SurfaceZone.BoxZone(VecN.of(12.0), VecN.of(16.0), SurfaceKind.Rough),
        SurfaceZone.BoxZone(VecN.of(16.0), VecN.of(20.0), SurfaceKind.AshBunker),
        SurfaceZone.BoxZone(VecN.of(20.0), VecN.of(28.0), SurfaceKind.Fairway),
        SurfaceZone.BoxZone(VecN.of(28.0), VecN.of(39.0), SurfaceKind.Green),
      )
    val obstacles =
      listOf(
        Obstacle.BoxObstacle(
          minHorizontal = VecN.of(38.8),
          maxHorizontal = VecN.of(40.2),
          minUp = -1.0,
          maxUp = 2.0,
          surface = SurfaceKind.StoneMonolith,
          label = "Backstop Stele",
        ),
      )
    return CourseDefinition(
      id = "sanctum_1d",
      name = "The First Line",
      epithet = "1D Horizon Cord · No vertical loft",
      dimension = 1,
      par = 3,
      teeHorizontal = VecN.of(0.0),
      cupHorizontal = VecN.of(34.0),
      terrain =
        TerrainField(
          horizontalDimension = 1,
          baseElevation = 0.0,
          defaultSurface = SurfaceKind.Rough,
          zones = zones,
        ),
      obstacles = obstacles,
      boundsMinHorizontal = VecN.of(-12.0),
      boundsMaxHorizontal = VecN.of(44.0),
      defaultAim = AimDirection.fromSign1D(1),
      sliceBackwardMargin = 6.0,
      sliceForwardRange = 46.0,
    )
  }

  /**
   * 2D: Side-view X + Up/Down course with terraced rise, monolith wall requiring a Wedge lob,
   * and a sunken Storm Channel beyond the green.
   */
  fun hole2D(): CourseDefinition {
    val features =
      listOf(
        TerrainFeature.SmoothStepRise(axisIndex = 0, startCoord = 8.0, endCoord = 18.0, deltaHeight = 2.4),
        TerrainFeature.SmoothStepRise(axisIndex = 0, startCoord = 24.0, endCoord = 32.0, deltaHeight = 1.4),
        TerrainFeature.RadialMound(centerHorizontal = VecN.of(40.5), radius = 2.8, peakHeight = -1.6),
      )
    val zones =
      listOf(
        SurfaceZone.BoxZone(VecN.of(-3.0), VecN.of(26.0), SurfaceKind.Fairway),
        SurfaceZone.BoxZone(VecN.of(26.0), VecN.of(37.5), SurfaceKind.Green),
        SurfaceZone.BoxZone(VecN.of(37.5), VecN.of(43.5), SurfaceKind.WaterChannel),
      )
    val obstacles =
      listOf(
        Obstacle.BoxObstacle(
          minHorizontal = VecN.of(20.5),
          maxHorizontal = VecN.of(22.3),
          minUp = 0.0,
          maxUp = 6.0,
          surface = SurfaceKind.StoneMonolith,
          label = "Sun Gate Pillar",
        ),
      )
    return CourseDefinition(
      id = "sanctum_2d",
      name = "The Stepped Causeway",
      epithet = "2D Vertical Plane · Loft & terraces",
      dimension = 2,
      par = 3,
      teeHorizontal = VecN.of(0.0),
      cupHorizontal = VecN.of(33.5),
      terrain =
        TerrainField(
          horizontalDimension = 1,
          baseElevation = 0.0,
          defaultSurface = SurfaceKind.Rough,
          features = features,
          zones = zones,
        ),
      obstacles = obstacles,
      boundsMinHorizontal = VecN.of(-10.0),
      boundsMaxHorizontal = VecN.of(48.0),
      defaultAim = AimDirection.fromSign1D(1),
      sliceBackwardMargin = 6.0,
      sliceForwardRange = 46.0,
    )
  }

  /**
   * 3D: 2D horizontal (X, Z) + Up/Down. Twin monolith pillars frame a dogleg corridor,
   * guarded by a copper ash bunker on the inside corner.
   */
  fun hole3D(): CourseDefinition {
    val features =
      listOf(
        TerrainFeature.SmoothStepRise(axisIndex = 0, startCoord = 14.0, endCoord = 28.0, deltaHeight = 2.2),
        TerrainFeature.RadialMound(centerHorizontal = VecN.of(21.0, 2.0), radius = 4.2, peakHeight = -0.9),
        TerrainFeature.Terrace(
          minHorizontal = VecN.of(28.0, 6.0),
          maxHorizontal = VecN.of(38.0, 16.0),
          height = 0.9,
          bevel = 4.0,
        ),
      )
    val zones =
      listOf(
        SurfaceZone.BoxZone(VecN.of(-4.0, -5.0), VecN.of(24.0, 6.0), SurfaceKind.Fairway),
        SurfaceZone.BoxZone(VecN.of(18.0, -3.0), VecN.of(39.0, 17.0), SurfaceKind.Fairway),
        SurfaceZone.SphereZone(VecN.of(21.0, 2.0), radius = 3.2, surface = SurfaceKind.AshBunker),
        SurfaceZone.SphereZone(VecN.of(33.0, 11.0), radius = 5.4, surface = SurfaceKind.Green),
        SurfaceZone.BoxZone(VecN.of(40.0, 4.0), VecN.of(47.0, 20.0), SurfaceKind.WaterChannel),
      )
    val obstacles =
      listOf(
        Obstacle.PillarObstacle(
          centerHorizontal = VecN.of(16.0, 0.0),
          radius = 1.7,
          minUp = -1.0,
          maxUp = 7.0,
          surface = SurfaceKind.StoneMonolith,
          label = "North Threshold Pillar",
        ),
        Obstacle.PillarObstacle(
          centerHorizontal = VecN.of(17.5, 8.0),
          radius = 1.7,
          minUp = -1.0,
          maxUp = 7.0,
          surface = SurfaceKind.StoneMonolith,
          label = "South Threshold Pillar",
        ),
      )
    return CourseDefinition(
      id = "sanctum_3d",
      name = "The Twin Pillars",
      epithet = "3D Chamber · Azimuth steering & bank angles",
      dimension = 3,
      par = 4,
      teeHorizontal = VecN.of(0.0, 0.0),
      cupHorizontal = VecN.of(33.0, 11.0),
      terrain =
        TerrainField(
          horizontalDimension = 2,
          baseElevation = 0.0,
          defaultSurface = SurfaceKind.Rough,
          features = features,
          zones = zones,
        ),
      obstacles = obstacles,
      boundsMinHorizontal = VecN.of(-12.0, -18.0),
      boundsMaxHorizontal = VecN.of(48.0, 26.0),
      // Start slightly off-axis so the player immediately sees the ghost cup brighten as they aim.
      defaultAim = AimDirection.fromAzimuth2D(0.12),
      sliceBackwardMargin = 6.0,
      sliceForwardRange = 46.0,
    )
  }

  /**
   * 4D: 3D horizontal (X, Z, W) + Up/Down.
   * A carved hyper-wall blocks the W = 0 plane; steering in (Z, W) with the joystick opens
   * a side corridor around the wall toward the offset sanctum cup at (30, 8, -9).
   */
  fun hole4D(): CourseDefinition {
    val features =
      listOf(
        TerrainFeature.SmoothStepRise(axisIndex = 0, startCoord = 10.0, endCoord = 26.0, deltaHeight = 0.8),
        TerrainFeature.RadialMound(centerHorizontal = VecN.of(22.0, 4.0, -4.5), radius = 4.2, peakHeight = 0.45),
        TerrainFeature.Terrace(
          minHorizontal = VecN.of(26.0, 3.0, -14.0),
          maxHorizontal = VecN.of(36.0, 13.0, -4.0),
          height = 0.45,
          bevel = 4.0,
        ),
      )
    val zones =
      listOf(
        SurfaceZone.BoxZone(VecN.of(-4.0, -6.0, -6.0), VecN.of(22.0, 10.0, 6.0), SurfaceKind.Fairway),
        SurfaceZone.BoxZone(VecN.of(14.0, -2.0, -15.0), VecN.of(38.0, 15.0, 2.0), SurfaceKind.Fairway),
        SurfaceZone.SphereZone(VecN.of(21.0, 5.5, -2.5), radius = 3.0, surface = SurfaceKind.AshBunker),
        SurfaceZone.SphereZone(VecN.of(30.0, 8.0, -9.0), radius = 5.2, surface = SurfaceKind.Green),
        SurfaceZone.BoxZone(VecN.of(38.0, -4.0, -18.0), VecN.of(45.0, 18.0, 4.0), SurfaceKind.WaterChannel),
      )
    val obstacles =
      listOf(
        // Blocks the W ≈ 0 center line unless the player steers into negative W (or high loft).
        Obstacle.BoxObstacle(
          minHorizontal = VecN.of(14.5, -5.0, -3.5),
          maxHorizontal = VecN.of(17.0, 8.0, 4.5),
          minUp = -1.0,
          maxUp = 7.5,
          surface = SurfaceKind.StoneMonolith,
          label = "W-Axis Hyper-Wall",
        ),
        Obstacle.PillarObstacle(
          centerHorizontal = VecN.of(23.5, 4.2, -5.2),
          radius = 1.6,
          minUp = -1.0,
          maxUp = 6.5,
          surface = SurfaceKind.StoneMonolith,
          label = "Tessera Obelisk",
        ),
      )
    return CourseDefinition(
      id = "sanctum_4d",
      name = "The Tessera Vault",
      epithet = "4D Hyper-Slice · Aim along X, Z, W + Up",
      dimension = 4,
      par = 4,
      teeHorizontal = VecN.of(0.0, 0.0, 0.0),
      cupHorizontal = VecN.of(30.0, 8.0, -9.0),
      terrain =
        TerrainField(
          horizontalDimension = 3,
          baseElevation = 0.0,
          defaultSurface = SurfaceKind.Rough,
          features = features,
          zones = zones,
        ),
      obstacles = obstacles,
      boundsMinHorizontal = VecN.of(-12.0, -18.0, -22.0),
      boundsMaxHorizontal = VecN.of(46.0, 24.0, 18.0),
      defaultAim = AimDirection.fromSpherical3D(thetaRad = 0.14, phiRad = -0.10),
      sliceBackwardMargin = 6.0,
      sliceForwardRange = 46.0,
    )
  }
}
