package com.gaalf.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gaalf.golf.HoleScoreState
import com.gaalf.physics.CourseDefinition
import com.gaalf.theme.BasaltBorder
import com.gaalf.theme.BasaltHigh
import com.gaalf.theme.BasaltRaised
import com.gaalf.theme.CrimsonAlert
import com.gaalf.theme.JadeFairway
import com.gaalf.theme.LimestoneMuted
import com.gaalf.theme.LimestoneText
import com.gaalf.theme.ObsidianBg
import com.gaalf.theme.SunGold

internal data class SlotHolePresentation(
  val hole: HolePlayState,
  val isInteractive: Boolean,
)

internal fun resolveSlotHolePresentation(
  slotCourseId: String,
  liveHole: HolePlayState?,
  cachedHole: HolePlayState?,
): SlotHolePresentation? =
  when {
    liveHole != null && liveHole.course.id == slotCourseId ->
      SlotHolePresentation(hole = liveHole, isInteractive = true)
    cachedHole != null && cachedHole.course.id == slotCourseId ->
      SlotHolePresentation(hole = cachedHole, isInteractive = false)
    else -> null
  }

private class HoleStateCache(
  var value: HolePlayState? = null,
)

@Composable
fun GaalfApp(
  viewModel: GameViewModel = viewModel(),
) {
  val uiState by viewModel.uiState.collectAsState()

  BackHandler(enabled = uiState.activeHole != null) {
    viewModel.returnToHub()
  }

  Surface(
    modifier = Modifier.fillMaxSize(),
    color = ObsidianBg,
  ) {
    AnimatedContent(
      targetState = uiState.activeHole?.course?.id,
      transitionSpec = { fadeIn() togetherWith fadeOut() },
      label = "gaalfScreen",
    ) { courseId ->
      if (courseId == null) {
        SanctumHubScreen(
          courses = uiState.courses,
          bestScores = uiState.bestScores,
          onSelectCourse = { viewModel.openCourse(it.id) },
        )
      } else {
        val holeCache = remember(courseId) { HoleStateCache() }
        val liveHole = uiState.activeHole
        if (liveHole != null && liveHole.course.id == courseId) {
          holeCache.value = liveHole
        }
        val presentation =
          resolveSlotHolePresentation(
            slotCourseId = courseId,
            liveHole = liveHole,
            cachedHole = holeCache.value,
          ) ?: return@AnimatedContent
        val interactive = presentation.isInteractive
        HolePlayScreen(
          hole = presentation.hole,
          interactive = interactive,
          onBack = { if (interactive) viewModel.returnToHub() },
          onReset = { if (interactive) viewModel.resetHole() },
          onSelectClub = viewModel::selectClub,
          onPowerChange = viewModel::setPower,
          onToggleDirection1D2D = viewModel::toggleDirection1D2D,
          onAzimuthChange3D = viewModel::setAzimuth3D,
          onSteer4D = viewModel::steer4D,
          onAlignToCup = viewModel::alignTowardCup,
          onStrike = viewModel::strike,
          onNextHole = { if (interactive) viewModel.openNextCourse() },
        )
      }
    }
  }
}

@Composable
private fun SanctumHubScreen(
  courses: List<CourseDefinition>,
  bestScores: Map<String, Int>,
  onSelectCourse: (CourseDefinition) -> Unit,
) {
  Column(
    modifier =
      Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 20.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Text(
      text = "GAALF",
      style = MaterialTheme.typography.titleLarge,
      color = SunGold,
    )
    Text(
      text = "Multidimensional Links of the Sun-Storm Sanctum",
      style = MaterialTheme.typography.bodyMedium,
      color = LimestoneMuted,
    )
    Text(
      text = "Choose a dimensional threshold. Each course shares one unified N-D engine, sliced live along your aim plane.",
      style = MaterialTheme.typography.bodySmall,
      color = LimestoneMuted.copy(alpha = 0.85f),
    )

    Spacer(modifier = Modifier.height(6.dp))

    for (course in courses) {
      val best = bestScores[course.id]
      CourseCard(
        course = course,
        bestStrokes = best,
        onClick = { onSelectCourse(course) },
      )
    }
  }
}

@Composable
private fun CourseCard(
  course: CourseDefinition,
  bestStrokes: Int?,
  onClick: () -> Unit,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .background(BasaltRaised)
        .border(1.dp, BasaltBorder, RoundedCornerShape(16.dp))
        .clickable(onClick = onClick)
        .padding(16.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Box(
      modifier =
        Modifier
          .size(52.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(SunGold.copy(alpha = 0.14f))
          .border(1.dp, SunGold.copy(alpha = 0.55f), RoundedCornerShape(12.dp)),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = "${course.dimension}D",
        style = MaterialTheme.typography.titleMedium,
        color = SunGold,
      )
    }

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = course.name,
        style = MaterialTheme.typography.titleMedium,
        color = LimestoneText,
      )
      Text(
        text = course.epithet,
        style = MaterialTheme.typography.bodySmall,
        color = LimestoneMuted,
      )
      Text(
        text =
          if (bestStrokes != null) {
            "Par ${course.par} · Best $bestStrokes"
          } else {
            "Par ${course.par} · Unplayed"
          },
        style = MaterialTheme.typography.labelMedium,
        color = if (bestStrokes != null) JadeFairway else SunGold.copy(alpha = 0.85f),
      )
    }
  }
}

@Composable
private fun HolePlayScreen(
  hole: HolePlayState,
  interactive: Boolean,
  onBack: () -> Unit,
  onReset: () -> Unit,
  onSelectClub: (com.gaalf.golf.Club) -> Unit,
  onPowerChange: (Float) -> Unit,
  onToggleDirection1D2D: () -> Unit,
  onAzimuthChange3D: (Double) -> Unit,
  onSteer4D: (Double, Double) -> Unit,
  onAlignToCup: () -> Unit,
  onStrike: () -> Unit,
  onNextHole: () -> Unit,
) {
  val course = hole.course
  val sim = hole.simState
  val slice = hole.sliceSample
  val score = hole.score
  val ballH = sim.position.horizontalPart(course.dimension)
  val distToCup = ballH.distanceTo(course.cupHorizontal)

  Column(
    modifier =
      Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(horizontal = 12.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // Top bar
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      IconButton(onClick = onBack, enabled = interactive) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = "Back",
          tint = LimestoneText,
        )
      }
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text = "${course.dimension}D · ${course.name}",
          style = MaterialTheme.typography.titleMedium,
          color = LimestoneText,
        )
        Text(
          text =
            "Par ${course.par} · Strokes ${score.strokes} · To Cup %.1f m · %s"
              .format(distToCup, sim.currentSurface.displayName),
          style = MaterialTheme.typography.labelMedium,
          color = LimestoneMuted,
        )
      }
      IconButton(onClick = onReset, enabled = interactive) {
        Icon(
          imageVector = Icons.Filled.Refresh,
          contentDescription = "Reset hole",
          tint = LimestoneText,
        )
      }
    }

    // Status banner (e.g., water penalty)
    hole.statusBanner?.let { banner ->
      Text(
        text = banner,
        style = MaterialTheme.typography.labelMedium,
        color = CrimsonAlert,
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(BasaltHigh)
            .padding(horizontal = 12.dp, vertical = 6.dp),
      )
    }

    // Primary 2D aim-plane slice viewport
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .weight(1f),
    ) {
      SliceViewport(
        course = course,
        slice = slice,
        previewArc = hole.previewArc,
        shotTrail = hole.projectedTrail,
        modifier = Modifier.fillMaxSize(),
      )

      if (hole.isHoleComplete) {
        HoleCompleteOverlay(
          course = course,
          score = score,
          interactive = interactive,
          onReplay = onReset,
          onNextHole = onNextHole,
          onHub = onBack,
          modifier = Modifier.align(Alignment.Center).padding(20.dp),
        )
      }
    }

    // Controls panel
    AimingControlsPanel(
      course = course,
      ballHorizontal = ballH,
      aim = hole.aim,
      cupProjection = slice.cupProjection,
      selectedClub = hole.selectedClub,
      powerFraction = hole.powerFraction,
      enabled = interactive && hole.isAiming,
      onSelectClub = onSelectClub,
      onPowerChange = onPowerChange,
      onToggleDirection1D2D = onToggleDirection1D2D,
      onAzimuthChange3D = onAzimuthChange3D,
      onSteer4D = onSteer4D,
      onAlignToCup = onAlignToCup,
      onStrike = onStrike,
    )
  }
}

@Composable
private fun HoleCompleteOverlay(
  course: CourseDefinition,
  score: HoleScoreState,
  interactive: Boolean,
  onReplay: () -> Unit,
  onNextHole: () -> Unit,
  onHub: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .background(BasaltRaised.copy(alpha = 0.96f))
        .border(1.5.dp, SunGold, RoundedCornerShape(18.dp))
        .padding(20.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = "Sanctum Claimed",
      style = MaterialTheme.typography.titleLarge,
      color = SunGold,
    )
    Text(
      text = "${course.dimension}D · ${course.name}",
      style = MaterialTheme.typography.titleSmall,
      color = LimestoneText,
    )
    Text(
      text = "${score.strokes} strokes · ${score.scoreLabel()}",
      style = MaterialTheme.typography.bodyLarge,
      color = JadeFairway,
    )
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedButton(
        onClick = onHub,
        enabled = interactive,
        modifier = Modifier.weight(1f),
      ) {
        Text("Sanctum")
      }
      OutlinedButton(
        onClick = onReplay,
        enabled = interactive,
        modifier = Modifier.weight(1f),
      ) {
        Text("Replay")
      }
      Button(
        onClick = onNextHole,
        enabled = interactive,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = SunGold,
            contentColor = ObsidianBg,
          ),
        modifier = Modifier.weight(1f),
      ) {
        Text("Next")
      }
    }
  }
}
