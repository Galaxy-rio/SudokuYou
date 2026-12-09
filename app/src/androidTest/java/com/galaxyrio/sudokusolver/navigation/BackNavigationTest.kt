package com.galaxyrio.sudokusolver.navigation

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertTextEquals
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.galaxyrio.sudokusolver.R
import com.galaxyrio.sudokusolver.data.AppContainer
import com.galaxyrio.sudokusolver.data.settings.CoordinateNotation
import com.galaxyrio.sudokusolver.domain.model.Difficulty
import com.galaxyrio.sudokusolver.domain.model.SavedGame
import com.galaxyrio.sudokusolver.domain.model.Sudoku
import com.galaxyrio.sudokusolver.domain.model.SudokuSolution
import com.galaxyrio.sudokusolver.ui.screens.game.GameViewModel
import com.galaxyrio.sudokusolver.ui.screens.settings.SettingsCategory
import com.galaxyrio.sudokusolver.ui.screens.settings.SettingsUiState
import com.galaxyrio.sudokusolver.ui.screens.settings.SettingsViewModel
import com.galaxyrio.sudokusolver.ui.theme.SudokuYouTheme
import com.galaxyrio.sudokusolver.ui.util.nameResourceId
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var container: AppContainer
    private lateinit var controller: NavHostController
    private val createdGameIds = mutableSetOf<Long>()
    private val backLabel get() = context.getString(R.string.common_back)

    @Before
    fun showApp() {
        val isolatedContext = object : ContextWrapper(context) {
            private fun isolated(name: String) = "back_navigation_test_$name"
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                super.getSharedPreferences(isolated(name), mode)
            override fun getDatabasePath(name: String): File = super.getDatabasePath(isolated(name))
            override fun openOrCreateDatabase(
                name: String, mode: Int, factory: SQLiteDatabase.CursorFactory?,
            ): SQLiteDatabase = super.openOrCreateDatabase(isolated(name), mode, factory)
            override fun openOrCreateDatabase(
                name: String, mode: Int, factory: SQLiteDatabase.CursorFactory?,
                errorHandler: DatabaseErrorHandler?,
            ): SQLiteDatabase = super.openOrCreateDatabase(isolated(name), mode, factory, errorHandler)
        }
        container = AppContainer(isolatedContext)
        compose.setContent {
            controller = rememberNavController()
            val settings: SettingsViewModel = viewModel(
                factory = SettingsViewModel.factory(container.settingsRepository),
            )
            SudokuYouTheme(dynamicColor = false) {
                AppNavHost(controller, container, SettingsUiState(), settings)
            }
        }
        compose.waitForIdle()
        assertDestination<HomeDestination>()
    }

    @After
    fun removeTestGames() {
        compose.mainClock.autoAdvance = true
        compose.activityRule.scenario.close()
        runBlocking { container.gameRepository.deleteGames(createdGameIds) }
    }

    @Test
    fun newGameRapidBackTapsKeepHome() {
        compose.runOnIdle { controller.navigate(NewGameDestination(Difficulty.EASY)) }
        awaitGame()
        compose.runOnIdle {
            val entry = requireNotNull(controller.currentBackStackEntry)
            val game = ViewModelProvider(entry)[GameViewModel::class.java]
            createdGameIds += requireNotNull(game.uiState.value.gameId)
        }
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription(backLabel).performTouchInput {
            repeat(3) {
                click()
                advanceEventTime(40)
            }
        }
        assertDestination<HomeDestination>()
        assertHomeAfterTransition()
    }

    @Test
    fun historyPreviewsExpandsBookmarksAndRestoresWithoutEditingTheLiveBoard() {
        val settings = container.settingsRepository
        val original = settings.settings.value
        try {
            settings.setShowTimer(true)
            openSavedGame(useContainerTransform = false)
            fun button(resource: Int) = compose.onNode(
                hasContentDescription(context.getString(resource)) and
                    SemanticsMatcher("visible bounds") { !it.boundsInRoot.isEmpty },
            )
            val timer = compose.onNodeWithText("00:", substring = true)
            timer.assertIsDisplayed()
            val bolt = button(R.string.game_advanced_mode).assertIsDisplayed()
            assertTrue(bolt.fetchSemanticsNode().boundsInRoot.right <=
                button(R.string.game_more_options).fetchSemanticsNode().boundsInRoot.left)
            bolt.performClick()
            button(R.string.game_simple_mode).performClick()

            val game = compose.runOnIdle {
                container.settingsRepository.setCoordinateNotation(CoordinateNotation.EXCEL)
                container.settingsRepository.setShowTimer(false)
                ViewModelProvider(controller.currentBackStackEntry!!)[GameViewModel::class.java].also { game ->
                    game.toggleNoteMode()
                    game.onCellSelected(0, 0)
                    listOf(1, 2, 3).forEach(game::onNumberSelected)
                    game.toggleNoteMode()
                    game.onCellSelected(0, 1)
                    game.onNumberSelected(4)
                    game.onNumberSelected(5)
                }
            }
            fun openHistory() {
                button(R.string.game_more_options).performClick()
                compose.onNodeWithText(context.getString(R.string.game_history)).performClick()
            }
            timer.assertDoesNotExist()
            openHistory()
            val group = compose.onNodeWithContentDescription(context.getString(R.string.history_group, 3))
            val secondStep = compose.onNodeWithContentDescription(context.getString(R.string.history_step, 2))
            group.performClick()
            secondStep.performClick()
            group.assertDoesNotExist()
            button(R.string.history_start).performClick()
            secondStep.assertDoesNotExist()
            group.assertIsDisplayed().performClick()
            secondStep.performClick()
            val description = context.resources.getQuantityString(R.plurals.history_add_candidate, 1, "A1", "2")
            compose.onNodeWithText(description).assertIsDisplayed()
            val previewCell = context.getString(R.string.game_cell_empty, 1, 2) + ", " +
                context.getString(R.string.tutorial_board_read_only)
            compose.onNodeWithContentDescription(previewCell).assert(!hasClickAction())
            compose.runOnIdle { assertEquals(4, game.uiState.value.history.current) }
            button(R.string.history_bookmark).performClick()
            button(R.string.history_unbookmark).assertIsDisplayed()
            val branchPoint = button(R.string.history_branch_point)
            val error = button(R.string.history_mark_error)
            assertTrue(button(R.string.history_unbookmark).fetchSemanticsNode().boundsInRoot.right <=
                branchPoint.fetchSemanticsNode().boundsInRoot.left)
            assertTrue(branchPoint.fetchSemanticsNode().boundsInRoot.right <= error.fetchSemanticsNode().boundsInRoot.left)
            branchPoint.performClick()
            error.performClick()
            compose.runOnIdle {
                assertEquals(setOf(2), game.uiState.value.history.position.bookmarks)
                assertEquals(setOf(2), game.uiState.value.history.position.branchPoints)
                assertEquals(setOf(2), game.uiState.value.history.position.errors)
                assertEquals(4, game.uiState.value.history.current)
            }
            button(R.string.history_unmark_error).performClick()
            button(R.string.history_unmark_branch_point).performClick()
            button(R.string.history_restore).performClick()
            compose.runOnIdle {
                assertEquals(2, game.uiState.value.history.current)
                assertEquals(setOf(1, 2), game.uiState.value.sudoku.getCell(0, 0).candidates)
            }
            button(R.string.game_redo).performClick()
            openHistory()
            button(R.string.history_start).performClick()
            button(R.string.history_exit).performClick()
            compose.runOnIdle { assertEquals(3, game.uiState.value.history.current) }
        } finally {
            settings.setShowTimer(original.showTimer)
            settings.setCoordinateNotation(original.coordinateNotation)
        }
    }

    @Test
    fun savedGameRepeatedBackDuringContainerTransformKeepsHome() {
        openSavedGame(useContainerTransform = true)
        repeatBackDuringTransition()
        assertHomeAfterTransition()
    }

    @Test
    fun importedGameRepeatedBackDuringHierarchyTransitionKeepsHome() {
        openSavedGame(useContainerTransform = false)
        repeatBackDuringTransition()
        assertHomeAfterTransition()
    }

    @Test
    fun settingsRootRepeatedBackKeepsHome() {
        compose.runOnIdle { controller.navigate(SettingsRootDestination) }
        compose.waitForIdle()
        repeatBackDuringTransition()
        assertHomeAfterTransition()
    }

    @Test
    fun tutorialEntryAndRepeatedBackKeepTheTutorialList() {
        compose.onNodeWithContentDescription(context.getString(R.string.nav_open_menu)).performClick()
        compose.onNodeWithText(context.getString(R.string.nav_tutorial)).performClick()
        compose.onNodeWithText(context.getString(R.string.technique_hidden_single)).performClick()
        compose.waitForIdle()
        assertDestination<TutorialTechniqueDestination>()
        repeatBackDuringTransition()
        assertHomeAfterTransition()
        compose.onNodeWithText(context.getString(R.string.tutorial_category_hidden)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.technique_hidden_single)).assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertDestination<TutorialTechniqueDestination>()
        compose.onNodeWithContentDescription(backLabel).performClick()
        assertHomeAfterTransition()
    }

    @Test
    fun hintTutorialReturnsToSameGameAndSelectedHintWithoutApplyingIt() {
        val puzzle = "530070000600195000098000060800060003400803001700020006060000280000419005000080079"
        val answer = "534678912672195348198342567859761423426853791713924856961537284287419635345286179"
        val id = runBlocking {
            container.gameRepository.saveGame(SavedGame(
                difficulty = Difficulty.EASY, sudoku = Sudoku.fromGridString(puzzle),
                solution = SudokuSolution(answer.map(Char::digitToInt)),
            ))
        }
        createdGameIds += id
        compose.runOnIdle { controller.navigate(SavedGameDestination(id, false)) }
        awaitGame()
        lateinit var game: GameViewModel
        compose.runOnIdle { game = ViewModelProvider(controller.currentBackStackEntry!!)[GameViewModel::class.java] }
        compose.onNodeWithContentDescription(context.getString(R.string.game_hint)).performClick()
        compose.waitUntil(30_000) { game.uiState.value.hintTrace?.steps?.size?.let { it > 1 } == true }
        compose.runOnIdle { game.revealHintDetails(); game.selectHintStep(1) }
        val before = game.uiState.value
        val technique = before.hintTrace!!.steps[1].technique
        val name = context.getString(technique.nameResourceId())
        val link = context.getString(R.string.game_hint_open_tutorial, name)
        compose.onNodeWithContentDescription(link).assertIsDisplayed().performClick()
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(technique.name, controller.currentBackStackEntry!!.toRoute<TutorialTechniqueDestination>().techniqueId)
            assertTrue(controller.previousBackStackEntry!!.destination.hasRoute<SavedGameDestination>())
        }
        compose.onNodeWithTag("tutorial_technique_title").assertTextEquals(name)
        compose.onNodeWithContentDescription(backLabel).performClick()
        compose.waitForIdle()
        assertDestination<SavedGameDestination>()
        compose.onNodeWithContentDescription(link).assertIsDisplayed()
        compose.runOnIdle {
            val after = game.uiState.value
            assertEquals(before.sudoku, after.sudoku)
            assertEquals(before.advancedNotes, after.advancedNotes)
            assertEquals(before.hintTrace, after.hintTrace)
            assertEquals(before.selectedHintStepIndex, after.selectedHintStepIndex)
            assertEquals(before.areHintDetailsVisible, after.areHintDetailsVisible)
            assertEquals(before.canUndo, after.canUndo)
        }
    }

    @Test
    fun settingsDetailRepeatedBackStopsAtSettingsRoot() {
        compose.runOnIdle { controller.navigate(SettingsRootDestination) }
        compose.waitForIdle()
        compose.runOnIdle { controller.navigate(SettingsDestination(SettingsCategory.GAME)) }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        // Capture the detail page's actual toolbar action before both toolbars are composed.
        val backAction = compose.onNodeWithContentDescription(backLabel).fetchSemanticsNode()
            .config[SemanticsActions.OnClick].action!!
        compose.runOnIdle { backAction() }
        assertDestination<SettingsRootDestination>()
        compose.mainClock.advanceTimeBy(32)
        compose.runOnIdle { repeat(3) { backAction() } }
        assertDestination<SettingsRootDestination>()
        compose.runOnIdle {
            assertTrue(controller.previousBackStackEntry?.destination?.hasRoute<HomeDestination>() == true)
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithContentDescription(backLabel).performClick()
        assertHomeAfterTransition()
    }

    @Test
    fun backOnEnteringPageWaitsForTransitionToFinish() {
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { controller.navigate(SettingsRootDestination) }
        compose.mainClock.advanceTimeBy(32)
        compose.runOnIdle {
            assertEquals(Lifecycle.State.STARTED, controller.currentBackStackEntry?.lifecycle?.currentState)
        }
        compose.onNodeWithContentDescription(backLabel).performClick()
        assertDestination<SettingsRootDestination>()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithContentDescription(backLabel).performClick()
        assertHomeAfterTransition()
    }

    @Test
    fun normalReturnThenRepeatedRailOpenAndCloseKeepsHome() {
        openSavedGame(useContainerTransform = true)
        compose.onNodeWithContentDescription(backLabel).performClick()
        assertHomeAfterTransition()
        repeat(3) {
            compose.onNodeWithContentDescription(context.getString(R.string.nav_open_menu))
                .assertIsDisplayed().performClick()
            compose.onNodeWithContentDescription(context.getString(R.string.nav_close_menu))
                .assertIsDisplayed().performClick()
            assertDestination<HomeDestination>()
        }
    }

    @Test
    fun tappingSamePositionAcrossReturnAndRailAnimationsKeepsHome() {
        val homeButtonBounds = compose.onNodeWithContentDescription(context.getString(R.string.nav_open_menu))
            .fetchSemanticsNode().boundsInWindow
        openSavedGame(useContainerTransform = true)
        val buttonCenter = compose.onNodeWithContentDescription(backLabel)
            .fetchSemanticsNode().boundsInWindow.center
        assertTrue("Both controls must share the tested position", homeButtonBounds.contains(buttonCenter))
        val windowOrigin = IntArray(2)
        compose.runOnIdle { compose.activity.window.decorView.getLocationOnScreen(windowOrigin) }
        compose.mainClock.autoAdvance = false
        var railOpened = false
        repeat(40) {
            // Inject into the active window, including the modal rail once it appears.
            tapOnScreen(buttonCenter.x + windowOrigin[0], buttonCenter.y + windowOrigin[1])
            compose.mainClock.advanceTimeBy(32)
            assertDestination<HomeDestination>()
            railOpened = railOpened || compose.onAllNodes(
                hasContentDescription(context.getString(R.string.nav_close_menu)),
            ).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue("The repeated taps must also reach the home navigation menu", railOpened)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        if (compose.onAllNodes(hasContentDescription(context.getString(R.string.nav_close_menu)))
                .fetchSemanticsNodes().isNotEmpty()
        ) {
            compose.onNodeWithContentDescription(context.getString(R.string.nav_close_menu)).performClick()
        }
        assertHomeAfterTransition()
    }

    private fun tapOnScreen(x: Float, y: Float) {
        val downTime = SystemClock.uptimeMillis()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, x, y, 0)
            try {
                event.source = InputDevice.SOURCE_TOUCHSCREEN
                assertTrue(automation.injectInputEvent(event, true))
            } finally {
                event.recycle()
            }
        }
    }

    private fun repeatBackDuringTransition() {
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription(backLabel).performClick()
        assertDestination<HomeDestination>()
        compose.mainClock.advanceTimeBy(32)
        compose.onNodeWithContentDescription(backLabel).assertIsDisplayed().performClick()
        assertDestination<HomeDestination>()
    }

    private fun openSavedGame(useContainerTransform: Boolean) {
        val solution = SudokuSolution(
            "534678912672195348198342567859761423426853791713924856961537284287419635345286179"
                .map(Char::digitToInt),
        )
        val id = runBlocking {
            container.gameRepository.saveGame(
                SavedGame(difficulty = Difficulty.EASY, sudoku = Sudoku(), solution = solution),
            )
        }
        createdGameIds += id
        compose.runOnIdle { controller.navigate(SavedGameDestination(id, useContainerTransform)) }
        awaitGame()
    }

    private fun awaitGame() {
        compose.waitUntil(30_000) {
            compose.onAllNodes(hasContentDescription(backLabel)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription(backLabel).assertIsDisplayed()
    }

    private fun assertHomeAfterTransition() {
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertDestination<HomeDestination>()
        compose.runOnIdle { assertNull(controller.previousBackStackEntry) }
        compose.onNodeWithContentDescription(context.getString(R.string.nav_open_menu)).assertIsDisplayed()
        compose.onNodeWithContentDescription(backLabel).assertDoesNotExist()
    }

    private inline fun <reified T : Any> assertDestination() = compose.runOnIdle {
        assertTrue(
            "Expected ${T::class.simpleName}, actual ${controller.currentDestination?.route}",
            controller.currentDestination?.hasRoute<T>() == true,
        )
    }
}
