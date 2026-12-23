package com.gaalf.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gaalf.courses.FirstSliceCourses
import com.gaalf.golf.Club
import com.gaalf.golf.HoleScoreState
import com.gaalf.math.AimDirection
import com.gaalf.math.VecN
import com.gaalf.physics.BallSimulationState
import com.gaalf.physics.BallSimulator
import com.gaalf.physics.CourseDefinition
import com.gaalf.physics.ProjectedTrailPoint
import com.gaalf.physics.SimulationOutcome
import com.gaalf.physics.SliceSample
import com.gaalf.physics.SliceSampler
import com.gaalf.physics.SurfaceKind
import com.gaalf.physics.ViewMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class HolePlayState(
  val course: CourseDefinition,
  val viewMode: ViewMode = ViewMode.SliceView,
  val simState: BallSimulationState,
  val sliceSample: SliceSample,
  val aim: AimDirection,
  val selectedClub: Club,
  val powerFraction: Float,
  val previewArc: List<ProjectedTrailPoint>,
  val shotTrail: List<VecN>,
  val projectedTrail: List<ProjectedTrailPoint>,
  val score: HoleScoreState,
  val statusBanner: String? = null,
) {
  init {
    require(simState.position.size == course.dimension) {
      "simState dimension ${simState.position.size} does not match course dimension ${course.dimension}"
    }
    require(aim.horizontalDimension == course.horizontalDimension) {
      "aim horizontalDimension ${aim.horizontalDimension} does not match course horizontalDimension ${course.horizontalDimension}"
    }
  }

  val isAiming: Boolean
    get() = simState.outcome != SimulationOutcome.InFlight && !score.completed

  val isInFlight: Boolean
    get() = simState.outcome == SimulationOutcome.InFlight

  val isHoleComplete: Boolean
    get() = score.completed
}

data class GameUiState(
  val courses: List<CourseDefinition> = FirstSliceCourses.all,
  val bestScores: Map<String, Int> = emptyMap(),
  val activeHole: HolePlayState? = null,
)

class GameViewModel : ViewModel() {
  private val _uiState = MutableStateFlow(GameUiState())
  val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

  private var flightJob: Job? = null

  fun openCourse(courseId: String) {
    val course = FirstSliceCourses.byId(courseId) ?: return
    flightJob?.cancel()
    val initSim = BallSimulator.initialState(course)
    val defaultClub = if (course.dimension == 1) Club.Iron5 else Club.Driver
    val startAim = course.defaultAim
    val baseHole =
      buildHolePlayState(
        course = course,
        simState = initSim,
        aim = startAim,
        selectedClub = defaultClub,
        powerFraction = 0.68f,
        shotTrail = emptyList(),
        score = HoleScoreState(courseId = course.id, par = course.par),
        statusBanner = null,
      )
    _uiState.update { it.copy(activeHole = baseHole) }
  }

  fun returnToHub() {
    flightJob?.cancel()
    _uiState.update { it.copy(activeHole = null) }
  }

  fun resetHole() {
    val active = _uiState.value.activeHole?.course ?: return
    openCourse(active.id)
  }

  fun openNextCourse() {
    val current = _uiState.value.activeHole?.course ?: return
    val list = _uiState.value.courses
    val idx = list.indexOfFirst { it.id == current.id }
    val next = list.getOrNull(idx + 1)
    if (next != null) {
      openCourse(next.id)
    } else {
      returnToHub()
    }
  }

  fun selectClub(club: Club) {
    updateActiveHole { hole ->
      if (!hole.isAiming) return@updateActiveHole hole
      recomputeProjections(hole.copy(selectedClub = club, statusBanner = null))
    }
  }

  fun setPower(powerFraction: Float) {
    val clamped = powerFraction.coerceIn(0.08f, 1.0f)
    updateActiveHole { hole ->
      if (!hole.isAiming) return@updateActiveHole hole
      recomputeProjections(hole.copy(powerFraction = clamped))
    }
  }

  fun toggleDirection1D2D() {
    updateActiveHole { hole ->
      if (!hole.isAiming) return@updateActiveHole hole
      recomputeProjections(hole.copy(aim = hole.aim.flipped()))
    }
  }

  fun setAzimuth3D(thetaRad: Double) {
    updateActiveHole { hole ->
      if (!hole.isAiming || hole.course.dimension < 3) return@updateActiveHole hole
      val nextAim =
        if (hole.course.dimension == 3) {
          AimDirection.fromAzimuth2D(thetaRad)
        } else {
          AimDirection.fromSpherical3D(thetaRad, hole.aim.hyperAngleRad)
        }
      recomputeProjections(hole.copy(aim = nextAim))
    }
  }

  fun steer4D(deltaAzimuthRad: Double, deltaHyperRad: Double) {
    updateActiveHole { hole ->
      if (!hole.isAiming || hole.course.dimension < 4) return@updateActiveHole hole
      val nextAim = hole.aim.steered4D(deltaAzimuthRad, deltaHyperRad)
      recomputeProjections(hole.copy(aim = nextAim))
    }
  }

  fun alignTowardCup() {
    updateActiveHole { hole ->
      if (!hole.isAiming) return@updateActiveHole hole
      val ballH = hole.simState.position.horizontalPart(hole.course.dimension)
      val nextAim = AimDirection.towards(hole.course.cupHorizontal - ballH)
      recomputeProjections(hole.copy(aim = nextAim))
    }
  }

  fun strike() {
    val hole = _uiState.value.activeHole ?: return
    if (!hole.isAiming) return
    val course = hole.course
    val sim = hole.simState

    flightJob?.cancel()
    val shot =
      hole.selectedClub.toLaunchSpec(
        aim = hole.aim,
        powerFraction = hole.powerFraction,
        lieSurface = sim.currentSurface,
        totalDimension = course.dimension,
      )
    val launched = BallSimulator.launchState(course, sim.position, shot)
    val nextScore = hole.score.copy(strokes = hole.score.strokes + 1)

    _uiState.update { state ->
      val currentHole = state.activeHole
      if (currentHole == null || currentHole.course.id != course.id) return@update state
      state.copy(
        activeHole =
          recomputeProjections(
            currentHole.copy(
              simState = launched,
              score = nextScore,
              shotTrail = listOf(launched.position),
              statusBanner = null,
            ),
          ),
      )
    }

    flightJob =
      viewModelScope.launch {
        val frameSec = 1.0 / 60.0
        var tick = 0
        while (isActive) {
          delay(16L)
          val currHole = _uiState.value.activeHole ?: break
          if (currHole.course.id != course.id) break
          val currSim = currHole.simState
          if (currSim.outcome != SimulationOutcome.InFlight) break

          val stepped = BallSimulator.step(course, currSim, frameSec)
          tick++
          val updatedTrail =
            if (tick % 2 == 0 || stepped.outcome != SimulationOutcome.InFlight) {
              (currHole.shotTrail + stepped.position).takeLast(140)
            } else {
              currHole.shotTrail
            }

          when (stepped.outcome) {
            SimulationOutcome.InFlight -> {
              updateActiveHoleForCourse(course.id) { h ->
                recomputeProjections(
                  h.copy(simState = stepped, shotTrail = updatedTrail),
                )
              }
            }
            SimulationOutcome.AtRest -> {
              val ballH = stepped.position.horizontalPart(course.dimension)
              val nextAim =
                if (course.dimension >= 2) {
                  val toCup = course.cupHorizontal - ballH
                  if (toCup.norm() > 0.2) AimDirection.towards(toCup) else currHole.aim
                } else {
                  currHole.aim
                }
              val settled = stepped.copy(lastSafePosition = stepped.position)
              val distToCup = ballH.distanceTo(course.cupHorizontal)
              val autoClub =
                when {
                  distToCup < 7.0 -> Club.Putter
                  currHole.selectedClub == Club.Driver -> Club.Iron5
                  else -> currHole.selectedClub
                }
              updateActiveHoleForCourse(course.id) { h ->
                recomputeProjections(
                  h.copy(
                    simState = settled,
                    aim = nextAim,
                    selectedClub = autoClub,
                    shotTrail = updatedTrail,
                  ),
                )
              }
              break
            }
            SimulationOutcome.WaterHazard, SimulationOutcome.OutOfBounds -> {
              val penaltyMsg =
                if (stepped.outcome == SimulationOutcome.WaterHazard) {
                  "Storm channel hazard · +1 penalty stroke"
                } else {
                  "Out of sanctum bounds · +1 penalty stroke"
                }
              val recovered =
                stepped.copy(
                  position = stepped.lastSafePosition,
                  outcome = SimulationOutcome.AtRest,
                  currentSurface =
                    course.terrain.surfaceAt(
                      stepped.lastSafePosition.horizontalPart(course.dimension),
                    ),
                )
              updateActiveHoleForCourse(course.id) { h ->
                val penalizedScore =
                  h.score.copy(strokes = h.score.strokes + 1, penalties = h.score.penalties + 1)
                recomputeProjections(
                  h.copy(
                    simState = recovered,
                    score = penalizedScore,
                    shotTrail = updatedTrail,
                    statusBanner = penaltyMsg,
                  ),
                )
              }
              break
            }
            SimulationOutcome.InCup -> {
              _uiState.update { s ->
                val h = s.activeHole
                if (h == null || h.course.id != course.id) return@update s
                val finalScore = h.score.copy(completed = true)
                val prevBest = s.bestScores[course.id]
                val newBest =
                  if (prevBest == null || finalScore.strokes < prevBest) {
                    s.bestScores + (course.id to finalScore.strokes)
                  } else {
                    s.bestScores
                  }
                s.copy(
                  bestScores = newBest,
                  activeHole =
                    recomputeProjections(
                      h.copy(
                        simState = stepped,
                        score = finalScore,
                        shotTrail = updatedTrail,
                        statusBanner = null,
                      ),
                    ),
                )
              }
              break
            }
          }
        }
      }
  }

  private inline fun updateActiveHole(transform: (HolePlayState) -> HolePlayState) {
    _uiState.update { state ->
      val current = state.activeHole ?: return@update state
      state.copy(activeHole = transform(current))
    }
  }

  private inline fun updateActiveHoleForCourse(
    courseId: String,
    transform: (HolePlayState) -> HolePlayState,
  ) {
    _uiState.update { state ->
      val current = state.activeHole ?: return@update state
      if (current.course.id != courseId) return@update state
      state.copy(activeHole = transform(current))
    }
  }

  private fun buildHolePlayState(
    course: CourseDefinition,
    simState: BallSimulationState,
    aim: AimDirection,
    selectedClub: Club,
    powerFraction: Float,
    shotTrail: List<VecN>,
    score: HoleScoreState,
    statusBanner: String?,
  ): HolePlayState {
    val (slice, preview, trailProj) =
      computeProjections(
        course = course,
        simState = simState,
        aim = aim,
        selectedClub = selectedClub,
        powerFraction = powerFraction,
        shotTrail = shotTrail,
        completed = score.completed,
      )
    return HolePlayState(
      course = course,
      viewMode = ViewMode.SliceView,
      simState = simState,
      sliceSample = slice,
      aim = aim,
      selectedClub = selectedClub,
      powerFraction = powerFraction,
      previewArc = preview,
      shotTrail = shotTrail,
      projectedTrail = trailProj,
      score = score,
      statusBanner = statusBanner,
    )
  }

  private fun recomputeProjections(hole: HolePlayState): HolePlayState {
    val (slice, preview, trailProj) =
      computeProjections(
        course = hole.course,
        simState = hole.simState,
        aim = hole.aim,
        selectedClub = hole.selectedClub,
        powerFraction = hole.powerFraction,
        shotTrail = hole.shotTrail,
        completed = hole.score.completed,
      )
    return hole.copy(
      sliceSample = slice,
      previewArc = preview,
      projectedTrail = trailProj,
    )
  }

  private fun computeProjections(
    course: CourseDefinition,
    simState: BallSimulationState,
    aim: AimDirection,
    selectedClub: Club,
    powerFraction: Float,
    shotTrail: List<VecN>,
    completed: Boolean,
  ): Triple<SliceSample, List<ProjectedTrailPoint>, List<ProjectedTrailPoint>> {
    val originH = simState.position.horizontalPart(course.dimension)
    val slice =
      SliceSampler.sample(
        course = course,
        originHorizontal = originH,
        ballPosition = simState.position,
        aim = aim,
      )
    val preview =
      if (simState.outcome != SimulationOutcome.InFlight && !completed) {
        val shot =
          selectedClub.toLaunchSpec(
            aim = aim,
            powerFraction = powerFraction,
            lieSurface = simState.currentSurface,
            totalDimension = course.dimension,
          )
        val previewWorldPts =
          BallSimulator.previewArc(
            course = course,
            fromPosition = simState.position,
            shot = shot,
            previewSeconds = if (course.dimension == 1) 0.55 else 0.72,
          )
        SliceSampler.projectPoints(previewWorldPts, originH, aim, course.dimension)
      } else {
        emptyList()
      }
    val trailProj =
      SliceSampler.projectPoints(shotTrail, originH, aim, course.dimension)
    return Triple(slice, preview, trailProj)
  }

  override fun onCleared() {
    flightJob?.cancel()
    super.onCleared()
  }
}

internal fun surfaceTintHint(surface: SurfaceKind): String = surface.displayName
