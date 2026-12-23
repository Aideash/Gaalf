package com.gaalf.ui

import com.gaalf.courses.FirstSliceCourses
import com.gaalf.golf.Club
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelTest {
  private val testDispatcher = StandardTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }
  @Test
  fun openNextCourseAdvancesAcrossAllDimensionsAndReturnsToHub() {
    val vm = GameViewModel()
    vm.openCourse("sanctum_1d")

    val expectedOrder = listOf("sanctum_1d", "sanctum_2d", "sanctum_3d", "sanctum_4d")
    for (expectedId in expectedOrder) {
      val hole = vm.uiState.value.activeHole
      assertNotNull("Expected active hole $expectedId", hole)
      assertEquals(expectedId, hole!!.course.id)
      assertEquals(hole.course.dimension, hole.simState.position.size)
      assertEquals(hole.course.horizontalDimension, hole.aim.horizontalDimension)
      vm.openNextCourse()
    }

    assertNull("Expected return to hub after final hole", vm.uiState.value.activeHole)
  }

  @Test
  fun resolveSlotHolePresentationPreservesExitingHoleDuringCrossDimensionTransition() {
    val vm = GameViewModel()
    vm.openCourse("sanctum_1d")
    val hole1D = vm.uiState.value.activeHole!!

    vm.openNextCourse()
    val hole2D = vm.uiState.value.activeHole!!
    assertEquals(2, hole2D.course.dimension)

    val exiting1D =
      resolveSlotHolePresentation(
        slotCourseId = FirstSliceCourses.hole1D().id,
        liveHole = hole2D,
        cachedHole = hole1D,
      )
    assertNotNull(exiting1D)
    assertEquals("sanctum_1d", exiting1D!!.hole.course.id)
    assertEquals(1, exiting1D.hole.simState.position.size)
    assertFalse("Exiting hole should not be interactive", exiting1D.isInteractive)

    val entering2D =
      resolveSlotHolePresentation(
        slotCourseId = FirstSliceCourses.hole2D().id,
        liveHole = hole2D,
        cachedHole = null,
      )
    assertNotNull(entering2D)
    assertEquals("sanctum_2d", entering2D!!.hole.course.id)
    assertEquals(2, entering2D.hole.simState.position.size)
    assertTrue("Entering hole should be interactive", entering2D.isInteractive)
  }

  @Test
  fun resolveSlotHolePresentationPreserves3DHoleWhenTransitioningTo4D() {
    val vm = GameViewModel()
    vm.openCourse("sanctum_3d")
    val hole3D = vm.uiState.value.activeHole!!

    vm.openNextCourse()
    val hole4D = vm.uiState.value.activeHole!!
    assertEquals(4, hole4D.course.dimension)

    val exiting3D =
      resolveSlotHolePresentation(
        slotCourseId = "sanctum_3d",
        liveHole = hole4D,
        cachedHole = hole3D,
      )
    assertNotNull(exiting3D)
    assertEquals(3, exiting3D!!.hole.course.dimension)
    assertEquals(3, exiting3D.hole.simState.position.size)
    assertFalse(exiting3D.isInteractive)
  }

  @Test
  fun resolveSlotHolePresentationPreservesExitingHoleWhenReturningToHub() {
    val vm = GameViewModel()
    vm.openCourse("sanctum_4d")
    val hole4D = vm.uiState.value.activeHole!!

    vm.returnToHub()
    assertNull(vm.uiState.value.activeHole)

    val exiting4D =
      resolveSlotHolePresentation(
        slotCourseId = "sanctum_4d",
        liveHole = null,
        cachedHole = hole4D,
      )
    assertNotNull(exiting4D)
    assertEquals("sanctum_4d", exiting4D!!.hole.course.id)
    assertEquals(4, exiting4D.hole.simState.position.size)
    assertFalse(exiting4D.isInteractive)
  }

  @Test
  fun completing1DHoleAndAdvancingTo2DUpdatesBestScoreAndTransitionsCleanly() =
    runTest(testDispatcher) {
      val vm = GameViewModel()
      vm.openCourse("sanctum_1d")

      // Play until the ball reaches the cup on the 1D course.
      var guard = 0
      while (vm.uiState.value.activeHole?.isHoleComplete == false && guard < 12) {
        val hole = vm.uiState.value.activeHole!!
        val dist = hole.course.cupHorizontal[0] - hole.simState.position[0]
        if (dist < 0 && hole.aim.sign1D > 0 || dist > 0 && hole.aim.sign1D < 0) {
          vm.toggleDirection1D2D()
        }
        val club = if (kotlin.math.abs(dist) < 7.0) Club.Putter else Club.Iron5
        vm.selectClub(club)
        vm.setPower(if (club == Club.Putter) 0.55f else 0.72f)
        vm.strike()
        advanceTimeBy(15_000L)
        guard++
      }

      val completedHole = vm.uiState.value.activeHole!!
      assertTrue("Expected 1D hole to be completed", completedHole.isHoleComplete)
      assertEquals(completedHole.score.strokes, vm.uiState.value.bestScores["sanctum_1d"])

      vm.openNextCourse()
      val nextHole = vm.uiState.value.activeHole!!
      assertEquals("sanctum_2d", nextHole.course.id)
      assertEquals(2, nextHole.course.dimension)
      assertEquals(2, nextHole.simState.position.size)
      assertFalse(nextHole.isHoleComplete)

      val exiting1D =
        resolveSlotHolePresentation(
          slotCourseId = "sanctum_1d",
          liveHole = nextHole,
          cachedHole = completedHole,
        )
      assertNotNull(exiting1D)
      assertEquals(1, exiting1D!!.hole.simState.position.size)
      assertTrue(exiting1D.hole.isHoleComplete)
      assertFalse(exiting1D.isInteractive)
    }
}
