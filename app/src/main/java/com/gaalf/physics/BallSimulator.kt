package com.gaalf.physics

import com.gaalf.math.AimDirection
import com.gaalf.math.VecN
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

enum class SimulationOutcome {
  InFlight,
  AtRest,
  InCup,
  WaterHazard,
  OutOfBounds,
}

data class BallSimulationState(
  val position: VecN,
  val velocity: VecN,
  val lastSafePosition: VecN,
  val outcome: SimulationOutcome = SimulationOutcome.AtRest,
  val elapsedSec: Double = 0.0,
  val settleTimerSec: Double = 0.0,
  val isAirborne: Boolean = false,
  val currentSurface: SurfaceKind = SurfaceKind.Fairway,
)

data class ShotLaunchSpec(
  val aim: AimDirection,
  val speed: Double,
  val loftAngleRad: Double,
  val backspinFactor: Double = 0.0,
)

/**
 * Deterministic N-dimensional golf ball physics simulator operating at fixed 1/120 s substeps.
 */
object BallSimulator {
  const val SUBSTEP_DT = 1.0 / 120.0
  const val GRAVITY = 9.81
  const val BALL_RADIUS = 0.22
  const val AIR_DRAG = 0.17
  const val MAX_CUP_CAPTURE_SPEED = 8.5
  const val REST_SPEED_THRESHOLD = 0.14
  const val SLOPE_HOLD_SPEED_THRESHOLD = 0.24
  const val SETTLE_DURATION_SEC = 0.22
  const val MAX_FLIGHT_SECONDS = 18.0

  fun initialState(course: CourseDefinition): BallSimulationState {
    val tee = course.teePosition()
    return BallSimulationState(
      position = tee,
      velocity = VecN.zero(course.dimension),
      lastSafePosition = tee,
      outcome = SimulationOutcome.AtRest,
      currentSurface = course.terrain.surfaceAt(course.teeHorizontal),
    )
  }

  fun launchState(
    course: CourseDefinition,
    fromPosition: VecN,
    shot: ShotLaunchSpec,
  ): BallSimulationState {
    val dim = course.dimension
    val v0 =
      if (dim == 1) {
        shot.aim.unitVector * shot.speed
      } else {
        val hSpeed = shot.speed * cos(shot.loftAngleRad)
        val vSpeed = shot.speed * sin(shot.loftAngleRad)
        VecN.fromHorizontalAndUp(shot.aim.unitVector * hSpeed, vSpeed, dim)
      }
    return BallSimulationState(
      position = fromPosition,
      velocity = v0,
      lastSafePosition = fromPosition,
      outcome = SimulationOutcome.InFlight,
      elapsedSec = 0.0,
      settleTimerSec = 0.0,
      isAirborne = dim >= 2 && shot.loftAngleRad > 0.02,
      currentSurface = course.terrain.surfaceAt(fromPosition.horizontalPart(dim)),
    )
  }

  /**
   * Advances [state] by [deltaSec] using fixed [SUBSTEP_DT] integration steps.
   */
  fun step(
    course: CourseDefinition,
    state: BallSimulationState,
    deltaSec: Double,
  ): BallSimulationState {
    if (state.outcome != SimulationOutcome.InFlight) return state
    var current = state
    var remaining = deltaSec.coerceAtLeast(0.0)
    while (remaining > 1e-9 && current.outcome == SimulationOutcome.InFlight) {
      val dt = minOf(SUBSTEP_DT, remaining)
      current = substep(course, current, dt)
      remaining -= dt
    }
    return current
  }

  /**
   * Runs a full shot synchronously until the ball comes to rest, enters the cup, or hits a hazard.
   */
  fun simulateToRest(
    course: CourseDefinition,
    fromPosition: VecN,
    shot: ShotLaunchSpec,
    recordTrailStride: Int = 4,
  ): Pair<BallSimulationState, List<VecN>> {
    var state = launchState(course, fromPosition, shot)
    val trail = mutableListOf(state.position)
    var ticks = 0
    while (state.outcome == SimulationOutcome.InFlight && state.elapsedSec < MAX_FLIGHT_SECONDS) {
      state = substep(course, state, SUBSTEP_DT)
      ticks++
      if (ticks % recordTrailStride == 0 || state.outcome != SimulationOutcome.InFlight) {
        trail.add(state.position)
      }
    }
    if (state.outcome == SimulationOutcome.InFlight) {
      state = state.copy(velocity = VecN.zero(course.dimension), outcome = SimulationOutcome.AtRest)
    }
    return state to trail
  }

  /**
   * Computes a short preview trajectory in N-D space for aiming feedback.
   */
  fun previewArc(
    course: CourseDefinition,
    fromPosition: VecN,
    shot: ShotLaunchSpec,
    previewSeconds: Double = 0.85,
    sampleIntervalSec: Double = 0.05,
  ): List<VecN> {
    var state = launchState(course, fromPosition, shot)
    val points = mutableListOf(state.position)
    var nextSample = sampleIntervalSec
    while (state.outcome == SimulationOutcome.InFlight && state.elapsedSec < previewSeconds) {
      state = substep(course, state, SUBSTEP_DT)
      if (state.elapsedSec >= nextSample) {
        points.add(state.position)
        nextSample += sampleIntervalSec
      }
    }
    return points
  }

  private fun substep(
    course: CourseDefinition,
    state: BallSimulationState,
    dt: Double,
  ): BallSimulationState {
    val dim = course.dimension
    var pos = state.position
    var vel = state.velocity
    val elapsed = state.elapsedSec + dt

    if (dim == 1) {
      val surface = course.terrain.surfaceAt(pos)
      if (surface.isPenaltyHazard) {
        return state.copy(
          position = state.lastSafePosition,
          velocity = VecN.zero(1),
          outcome = SimulationOutcome.WaterHazard,
          elapsedSec = elapsed,
          currentSurface = surface,
        )
      }

      // Linear rolling friction along the 1D line.
      vel *= exp(-surface.rollingDrag * dt)
      pos += vel * dt

      for (obstacle in course.obstacles) {
        val hit = obstacle.collideSphere(pos, BALL_RADIUS, dim)
        if (hit != null) {
          pos += hit.normal * hit.penetration
          val vDotN = vel dot hit.normal
          if (vDotN < 0.0) {
            vel -= hit.normal * ((1.0 + hit.surface.bounceRestitution) * vDotN)
          }
        }
      }

      if (course.isOutOfBounds(pos)) {
        return state.copy(
          position = state.lastSafePosition,
          velocity = VecN.zero(1),
          outcome = SimulationOutcome.OutOfBounds,
          elapsedSec = elapsed,
          currentSurface = surface,
        )
      }

      val distCup = abs(pos[0] - course.cupHorizontal[0])
      val speed = vel.norm()
      if (distCup <= course.cupRadius * 0.85) {
        if (speed <= MAX_CUP_CAPTURE_SPEED) {
          return state.copy(
            position = course.cupPosition(),
            velocity = VecN.zero(1),
            outcome = SimulationOutcome.InCup,
            elapsedSec = elapsed,
            currentSurface = SurfaceKind.Green,
          )
        } else {
          // Excess speed skips over the rim with slight continuous drag instead of collapsing in 1 frame.
          vel *= exp(-1.2 * dt)
        }
      }

      val nextSettle = if (speed < REST_SPEED_THRESHOLD) state.settleTimerSec + dt else 0.0
      val settled = nextSettle >= SETTLE_DURATION_SEC
      return state.copy(
        position = pos,
        velocity = if (settled) VecN.zero(1) else vel,
        outcome = if (settled) SimulationOutcome.AtRest else SimulationOutcome.InFlight,
        elapsedSec = elapsed,
        settleTimerSec = nextSettle,
        isAirborne = false,
        currentSurface = course.terrain.surfaceAt(pos),
      )
    }

    // 2D and higher: full N-D gravity, air drag, terrain normal, and obstacle collisions.
    val gravityVec = VecN.axis(dim, dim - 1, -GRAVITY)
    val airDragFactor = if (state.isAirborne) exp(-AIR_DRAG * dt) else 1.0
    vel = (vel + gravityVec * dt) * airDragFactor
    pos += vel * dt

    // Resolve obstacle collisions first so monolith surfaces reflect cleanly.
    for (obstacle in course.obstacles) {
      val hit = obstacle.collideSphere(pos, BALL_RADIUS, dim)
      if (hit != null) {
        pos += hit.normal * hit.penetration
        val vDotN = vel dot hit.normal
        if (vDotN < 0.0) {
          val tangentVel = vel - hit.normal * vDotN
          if (vDotN < -1.15) {
            val reflectedN = -vDotN * hit.surface.bounceRestitution
            vel = (tangentVel * hit.surface.impactTangentRetention) + (hit.normal * reflectedN)
          } else {
            vel = tangentVel * kotlin.math.exp(-hit.surface.rollingDrag * dt)
          }
        }
      }
    }

    val hPos = pos.horizontalPart(dim)
    if (course.isOutOfBounds(hPos) || pos.verticalPart(dim) < -30.0) {
      return state.copy(
        position = state.lastSafePosition,
        velocity = VecN.zero(dim),
        outcome = SimulationOutcome.OutOfBounds,
        elapsedSec = elapsed,
        currentSurface = state.currentSurface,
      )
    }

    val groundUp = course.terrain.elevationAt(hPos)
    val surface = course.terrain.surfaceAt(hPos)
    val minAllowedUp = groundUp + BALL_RADIUS
    var airborne = true

    if (pos.verticalPart(dim) <= minAllowedUp) {
      if (surface.isPenaltyHazard) {
        return state.copy(
          position = state.lastSafePosition,
          velocity = VecN.zero(dim),
          outcome = SimulationOutcome.WaterHazard,
          elapsedSec = elapsed,
          currentSurface = surface,
        )
      }

      pos = pos.withVertical(minAllowedUp, dim)
      val normal = course.terrain.surfaceNormalAt(hPos, dim)
      val vDotN = vel dot normal
      if (vDotN < -1.15 && surface.bounceRestitution > 0.08) {
        // Rebound off terrain with tangential damping (spin check on wedges).
        val tangentVel = vel - normal * vDotN
        val reflectedN = -vDotN * surface.bounceRestitution
        vel = (tangentVel * surface.impactTangentRetention) + (normal * reflectedN)
        airborne = true
      } else {
        // Roll along the terrain tangent plane.
        // Note: gravityVec * dt was already added to vel above, so projecting out vDotN
        // already applies 1x slopeAccel * dt along the tangent plane.
        if (vDotN < 0.0) {
          vel -= normal * vDotN
        }
        val slopeAccel = gravityVec - normal * (gravityVec dot normal)
        val slopeMag = slopeAccel.norm()
        if (slopeMag > 1e-4) {
          val normalG = abs(gravityVec dot normal)
          val holdAccel = surface.slopeHoldFactor * normalG
          if (slopeMag <= holdAccel && vel.norm() < SLOPE_HOLD_SPEED_THRESHOLD) {
            vel = VecN.zero(dim)
          } else {
            val slopeDir = slopeAccel / slopeMag
            val vAlongSlope = vel dot slopeDir
            if (vAlongSlope > 0.0) {
              val counter = minOf(vAlongSlope, holdAccel * dt)
              vel -= slopeDir * counter
            }
            vel *= exp(-surface.rollingDrag * dt)
          }
        } else {
          vel *= exp(-surface.rollingDrag * dt)
        }
        airborne = false
      }
    }

    // Cup check (requires reasonable proximity, near ground height, and non-excessive speed).
    val cupGroundUp = course.terrain.elevationAt(course.cupHorizontal)
    val hDistCup = hPos.distanceTo(course.cupHorizontal)
    val vOffsetCup = abs(pos.verticalPart(dim) - (cupGroundUp + BALL_RADIUS))
    val speed = vel.norm()
    if (hDistCup <= course.cupRadius * 0.85 && vOffsetCup <= BALL_RADIUS * 2.1) {
      if (speed <= MAX_CUP_CAPTURE_SPEED) {
        return state.copy(
          position = VecN.fromHorizontalAndUp(course.cupHorizontal, cupGroundUp + BALL_RADIUS * 0.35, dim),
          velocity = VecN.zero(dim),
          outcome = SimulationOutcome.InCup,
          elapsedSec = elapsed,
          isAirborne = false,
          currentSurface = SurfaceKind.Green,
        )
      } else {
        vel *= exp(-1.2 * dt)
      }
    }

    val nextSettle =
      if (!airborne && speed < REST_SPEED_THRESHOLD) state.settleTimerSec + dt else 0.0
    val settled = nextSettle >= SETTLE_DURATION_SEC
    if (elapsed >= MAX_FLIGHT_SECONDS) {
      return state.copy(
        position = pos,
        velocity = VecN.zero(dim),
        outcome = SimulationOutcome.AtRest,
        elapsedSec = elapsed,
        isAirborne = airborne,
        currentSurface = surface,
      )
    }

    return state.copy(
      position = pos,
      velocity = if (settled) VecN.zero(dim) else vel,
      outcome = if (settled) SimulationOutcome.AtRest else SimulationOutcome.InFlight,
      elapsedSec = elapsed,
      settleTimerSec = nextSettle,
      isAirborne = airborne,
      currentSurface = surface,
    )
  }
}
