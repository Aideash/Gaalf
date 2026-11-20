package com.gaalf.physics

/**
 * Physical and thematic surface materials across Gaalf courses.
 */
enum class SurfaceKind(
  val displayName: String,
  val rollingDrag: Double,
  val bounceRestitution: Double,
  val impactTangentRetention: Double,
  val isPenaltyHazard: Boolean = false,
) {
  Fairway(
    displayName = "Jade Fairway",
    rollingDrag = 0.72,
    bounceRestitution = 0.44,
    impactTangentRetention = 0.85,
  ),
  Rough(
    displayName = "Basalt Scrub",
    rollingDrag = 1.65,
    bounceRestitution = 0.24,
    impactTangentRetention = 0.68,
  ),
  Green(
    displayName = "Sanctum Green",
    rollingDrag = 0.44,
    bounceRestitution = 0.34,
    impactTangentRetention = 0.91,
  ),
  AshBunker(
    displayName = "Copper Ash",
    rollingDrag = 4.60,
    bounceRestitution = 0.04,
    impactTangentRetention = 0.35,
  ),
  WaterChannel(
    displayName = "Storm Channel",
    rollingDrag = 5.00,
    bounceRestitution = 0.0,
    impactTangentRetention = 0.20,
    isPenaltyHazard = true,
  ),
  StoneMonolith(
    displayName = "Carved Monolith",
    rollingDrag = 0.65,
    bounceRestitution = 0.72,
    impactTangentRetention = 0.92,
  ),
}
