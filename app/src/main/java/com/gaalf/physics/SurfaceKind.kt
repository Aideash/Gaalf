package com.gaalf.physics

/**
 * Physical and thematic surface materials across Gaalf courses.
 */
enum class SurfaceKind(
  val displayName: String,
  val rollingDrag: Double,
  val bounceRestitution: Double,
  val impactTangentRetention: Double,
  val slopeHoldFactor: Double = 0.25,
  val isPenaltyHazard: Boolean = false,
) {
  Fairway(
    displayName = "Jade Fairway",
    rollingDrag = 0.54,
    bounceRestitution = 0.38,
    impactTangentRetention = 0.72,
    slopeHoldFactor = 0.36,
  ),
  Rough(
    displayName = "Basalt Scrub",
    rollingDrag = 1.20,
    bounceRestitution = 0.20,
    impactTangentRetention = 0.62,
    slopeHoldFactor = 0.55,
  ),
  Green(
    displayName = "Sanctum Green",
    rollingDrag = 0.44,
    bounceRestitution = 0.30,
    impactTangentRetention = 0.85,
    slopeHoldFactor = 0.18,
  ),
  AshBunker(
    displayName = "Copper Ash",
    rollingDrag = 2.30,
    bounceRestitution = 0.04,
    impactTangentRetention = 0.35,
    slopeHoldFactor = 0.78,
  ),
  WaterChannel(
    displayName = "Storm Channel",
    rollingDrag = 5.00,
    bounceRestitution = 0.0,
    impactTangentRetention = 0.20,
    slopeHoldFactor = 0.0,
    isPenaltyHazard = true,
  ),
  StoneMonolith(
    displayName = "Carved Monolith",
    rollingDrag = 0.65,
    bounceRestitution = 0.50,
    impactTangentRetention = 0.85,
    slopeHoldFactor = 0.12,
  ),
}
