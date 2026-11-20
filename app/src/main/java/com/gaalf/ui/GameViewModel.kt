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

data class GameUiState(
  val courses: List<CourseDefinition> = FirstSliceCourses.all,
  val activeCourse: CourseDefinition? = null,
  val bestScores: Map<String, Int> = emptyMap(),
  val viewMode: ViewMode = ViewMode.SliceView,
  val simState: BallSimulationState? = null,
  val sliceSample: SliceSample? = null,
  val aim: AimDirection = AimDirection.defaultForWorldDimension(2),
  val selectedClub: Club = Club.Iron5,
  val powerFraction: Float = 0.65f,
  val previewArc: List<ProjectedTrailPoint> = emptyList(),
  val shotTrail: List<VecN> = emptyList(),
  val projectedTrail: List<ProjectedTrailPoint> = emptyList(),
  val score: HoleScoreState? = null,
  val statusBanner: String? = null,
) {
  val isAiming: Boolean
    get() = simState != null && simState.outcome != SimulationOutcome.InFlight && !(score?.completed ?: false)

  val isInFlight: Boolean
    get() = simState?.outcome == SimulationOutcome.InFlight

  val isHoleComplete: Boolean
    get() = score?.completed == true
}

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
    val baseState =
      GameUiState(
        courses = _uiState.value.courses,
        activeCourse = course,
        bestScores = _uiState.value.bestScores,
        viewMode = ViewMode.SliceView,
        simState = initSim,
        aim = startAim,
        selectedClub = defaultClub,
        powerFraction = 0.68f,
        shotTrail = emptyList(),
        score = HoleScoreState(courseId = course.id, par = course.par),
        statusBanner = null,
      )
    _uiState.value = recomputeProjections(baseState)
  }

  fun returnToHub() {
    flightJob?.cancel()
    _uiState.update {
      it.copy(
        activeCourse = null,
        simState = null,
        sliceSample = null,
        previewArc = emptyList(),
        shotTrail = emptyList(),
        projectedTrail = emptyList(),
        score = null,
        statusBanner = null,
      )
    }
  }

  fun resetHole() {
    val active = _uiState.value.activeCourse ?: return
    openCourse(active.id)
  }

  fun openNextCourse() {
    val current = _uiState.value.activeCourse ?: return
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
    _uiState.update { state ->
      if (!state.isAiming) return@update state
      recomputeProjections(state.copy(selectedClub = club, statusBanner = null))
    }
  }

  fun setPower(powerFraction: Float) {
    val clamped = powerFraction.coerceIn(0.08f, 1.0f)
    _uiState.update { state ->
      if (!state.isAiming) return@update state
      recomputeProjections(state.copy(powerFraction = clamped))
    }
  }

  fun toggleDirection1D2D() {
    _uiState.update { state ->
      if (!state.isAiming) return@update state
      recomputeProjections(state.copy(aim = state.aim.flipped()))
    }
  }

  fun setAzimuth3D(thetaRad: Double) {
    _uiState.update { state ->
      val course = state.activeCourse ?: return@update state
      if (!state.isAiming || course.dimension < 3) return@update state
      val nextAim =
        if (course.dimension == 3) {
          AimDirection.fromAzimuth2D(thetaRad)
        } else {
          AimDirection.fromSpherical3D(thetaRad, state.aim.hyperAngleRad)
        }
      recomputeProjections(state.copy(aim = nextAim))
    }
  }

  fun steer4D(deltaAzimuthRad: Double, deltaHyperRad: Double) {
    _uiState.update { state ->
      val course = state.activeCourse ?: return@update state
      if (!state.isAiming || course.dimension < 4) return@update state
      val nextAim = state.aim.steered4D(deltaAzimuthRad, deltaHyperRad)
      recomputeProjections(state.copy(aim = nextAim))
    }
  }

  fun alignTowardCup() {
    _uiState.update { state ->
      val course = state.activeCourse ?: return@update state
      val sim = state.simState ?: return@update state
      if (!state.isAiming) return@update state
      val ballH = sim.position.horizontalPart(course.dimension)
      val nextAim = AimDirection.towards(course.cupHorizontal - ballH)
      recomputeProjections(state.copy(aim = nextAim))
    }
  }

  fun strike() {
    val snapshot = _uiState.value
    val course = snapshot.activeCourse ?: return
    val sim = snapshot.simState ?: return
    val currentScore = snapshot.score ?: return
    if (!snapshot.isAiming) return

    flightJob?.cancel()
    val shot =
      snapshot.selectedClub.toLaunchSpec(
        aim = snapshot.aim,
        powerFraction = snapshot.powerFraction,
        lieSurface = sim.currentSurface,
        totalDimension = course.dimension,
      )
    val launched = BallSimulator.launchState(course, sim.position, shot)
    val nextScore = currentScore.copy(strokes = currentScore.strokes + 1)

    _uiState.update { state ->
      recomputeProjections(
        state.copy(
          simState = launched,
          score = nextScore,
          shotTrail = listOf(launched.position),
          statusBanner = null,
        ),
      )
    }

    flightJob =
      viewModelScope.launch {
        val frameSec = 1.0 / 60.0
        var tick = 0
        while (isActive) {
          delay(16L)
          val currState = _uiState.value
          val activeCourse = currState.activeCourse ?: break
          val currSim = currState.simState ?: break
          if (currSim.outcome != SimulationOutcome.InFlight) break

          val stepped = BallSimulator.step(activeCourse, currSim, frameSec)
          tick++
          val updatedTrail =
            if (tick % 2 == 0 || stepped.outcome != SimulationOutcome.InFlight) {
              (currState.shotTrail + stepped.position).takeLast(140)
            } else {
              currState.shotTrail
            }

          when (stepped.outcome) {
            SimulationOutcome.InFlight -> {
              _uiState.update { s ->
                recomputeProjections(
                  s.copy(simState = stepped, shotTrail = updatedTrail),
                )
              }
            }
            SimulationOutcome.AtRest -> {
              val ballH = stepped.position.horizontalPart(activeCourse.dimension)
              val nextAim =
                if (activeCourse.dimension >= 2) {
                  val toCup = activeCourse.cupHorizontal - ballH
                  if (toCup.norm() > 0.2) AimDirection.towards(toCup) else currState.aim
                } else {
                  currState.aim
                }
              val settled = stepped.copy(lastSafePosition = stepped.position)
              val distToCup = ballH.distanceTo(activeCourse.cupHorizontal)
              val autoClub =
                when {
                  distToCup < 7.0 -> Club.Putter
                  currState.selectedClub == Club.Driver -> Club.Iron5
                  else -> currState.selectedClub
                }
              _uiState.update { s ->
                recomputeProjections(
                  s.copy(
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
                    activeCourse.terrain.surfaceAt(
                      stepped.lastSafePosition.horizontalPart(activeCourse.dimension),
                    ),
                )
              val penalizedScore =
                currState.score?.let {
                  it.copy(strokes = it.strokes + 1, penalties = it.penalties + 1)
                }
              _uiState.update { s ->
                recomputeProjections(
                  s.copy(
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
              val finalScore = currState.score?.copy(completed = true)
              val prevBest = currState.bestScores[activeCourse.id]
              val newBest =
                if (finalScore != null && (prevBest == null || finalScore.strokes < prevBest)) {
                  currState.bestScores + (activeCourse.id to finalScore.strokes)
                } else {
                  currState.bestScores
                }
              _uiState.update { s ->
                recomputeProjections(
                  s.copy(
                    simState = stepped,
                    score = finalScore,
                    bestScores = newBest,
                    shotTrail = updatedTrail,
                    statusBanner = null,
                  ),
                )
              }
              break
            }
          }
        }
      }
  }

  private fun recomputeProjections(state: GameUiState): GameUiState {
    val course = state.activeCourse ?: return state
    val sim = state.simState ?: return state
    val originH = sim.position.horizontalPart(course.dimension)
    val slice =
      SliceSampler.sample(
        course = course,
        originHorizontal = originH,
        ballPosition = sim.position,
        aim = state.aim,
      )
    val preview =
      if (sim.outcome != SimulationOutcome.InFlight && !(state.score?.completed ?: false)) {
        val shot =
          state.selectedClub.toLaunchSpec(
            aim = state.aim,
            powerFraction = state.powerFraction,
            lieSurface = sim.currentSurface,
            totalDimension = course.dimension,
          )
        val previewWorldPts =
          BallSimulator.previewArc(
            course = course,
            fromPosition = sim.position,
            shot = shot,
            previewSeconds = if (course.dimension == 1) 0.55 else 0.72,
          )
        SliceSampler.projectPoints(previewWorldPts, originH, state.aim, course.dimension)
      } else {
        emptyList()
      }
    val trailProj =
      SliceSampler.projectPoints(state.shotTrail, originH, state.aim, course.dimension)

    return state.copy(
      sliceSample = slice,
      previewArc = preview,
      projectedTrail = trailProj,
    )
  }

  override fun onCleared() {
    flightJob?.cancel()
    super.onCleared()
  }
}

internal fun surfaceTintHint(surface: SurfaceKind): String = surface.displayName
