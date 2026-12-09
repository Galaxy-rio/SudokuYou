package com.galaxyrio.sudokusolver.navigation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.galaxyrio.sudokusolver.data.AppContainer
import com.galaxyrio.sudokusolver.domain.model.Difficulty
import com.galaxyrio.sudokusolver.domain.solver.TechniqueId
import com.galaxyrio.sudokusolver.domain.tutorial.tutorialId
import com.galaxyrio.sudokusolver.ui.components.BoardConfig
import com.galaxyrio.sudokusolver.ui.guide.LocalUsageGuide
import com.galaxyrio.sudokusolver.ui.screens.game.GameRoute
import com.galaxyrio.sudokusolver.ui.screens.game.GameViewModel
import com.galaxyrio.sudokusolver.ui.screens.home.HomeScreen
import com.galaxyrio.sudokusolver.ui.screens.play.PlayViewModel
import com.galaxyrio.sudokusolver.ui.screens.settings.SettingsCategory
import com.galaxyrio.sudokusolver.ui.screens.settings.SettingsScreen
import com.galaxyrio.sudokusolver.ui.screens.settings.SettingsUiState
import com.galaxyrio.sudokusolver.ui.screens.settings.SettingsViewModel
import com.galaxyrio.sudokusolver.ui.screens.settings.details.AboutSettingsScreen
import com.galaxyrio.sudokusolver.ui.screens.settings.details.AppLanguage
import com.galaxyrio.sudokusolver.ui.screens.settings.details.AppearanceSettingsScreen
import com.galaxyrio.sudokusolver.ui.screens.settings.details.AssistanceSettingsScreen
import com.galaxyrio.sudokusolver.ui.screens.settings.details.ChangelogsScreen
import com.galaxyrio.sudokusolver.ui.screens.settings.details.CrashDetailsScreen
import com.galaxyrio.sudokusolver.ui.screens.settings.details.CrashHistoryScreen
import com.galaxyrio.sudokusolver.ui.screens.settings.details.FilesSettingsScreen
import com.galaxyrio.sudokusolver.ui.screens.settings.details.GameSettingsScreen
import com.galaxyrio.sudokusolver.ui.screens.settings.details.ToolbarSettingsScreen
import com.galaxyrio.sudokusolver.ui.screens.settings.details.LanguageSettingsScreen
import com.galaxyrio.sudokusolver.ui.screens.settings.details.LicensesScreen
import com.galaxyrio.sudokusolver.ui.screens.statistics.StatisticsViewModel
import com.galaxyrio.sudokusolver.ui.screens.tutorial.TutorialDetailScreen
import com.galaxyrio.sudokusolver.ui.motion.materialBackwardEnter
import com.galaxyrio.sudokusolver.ui.motion.materialBackwardExit
import com.galaxyrio.sudokusolver.ui.motion.materialContainerEnter
import com.galaxyrio.sudokusolver.ui.motion.materialContainerExit
import com.galaxyrio.sudokusolver.ui.motion.materialForwardEnter
import com.galaxyrio.sudokusolver.ui.motion.materialForwardExit

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AppNavHost(
    navController: NavHostController,
    appContainer: AppContainer,
    settingsUiState: SettingsUiState,
    settingsViewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
) {
    val hierarchyTravelPx = with(LocalDensity.current) { HierarchyTravel.roundToPx() }
    val usageGuide = LocalUsageGuide.current

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        SharedTransitionLayout {
            val sharedTransitionScope = this

            NavHost(
                navController = navController,
                startDestination = HomeDestination,
                enterTransition = { EnterTransition.None },
                exitTransition = { ExitTransition.None },
                popEnterTransition = { EnterTransition.None },
                popExitTransition = { ExitTransition.None },
            ) {
                composable<HomeDestination>(
                    enterTransition = { EnterTransition.None },
                    exitTransition = {
                        if (targetState.usesHomeContainerTransform()) {
                            materialContainerExit()
                        } else {
                            materialForwardExit(hierarchyTravelPx)
                        }
                    },
                    popEnterTransition = {
                        if (initialState.usesHomeContainerTransform()) {
                            materialContainerEnter()
                        } else {
                            materialBackwardEnter(hierarchyTravelPx)
                        }
                    },
                    popExitTransition = { ExitTransition.None },
                ) { backStackEntry ->
                    val playViewModel: PlayViewModel = viewModel(
                        factory = PlayViewModel.factory(appContainer.gameRepository)
                    )
                    val statisticsViewModel: StatisticsViewModel = viewModel(
                        factory = StatisticsViewModel.factory(appContainer.gameRepository)
                    )
                    HomeScreen(
                        playViewModel = playViewModel,
                        statisticsViewModel = statisticsViewModel,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = this,
                        onStartGame = { difficulty ->
                            navController.navigate(NewGameDestination(difficulty))
                        },
                        onContinueGame = { gameId ->
                            navController.navigate(
                                SavedGameDestination(
                                    gameId = gameId,
                                    useContainerTransform = true,
                                )
                            )
                        },
                        onOpenImportedGame = { gameId ->
                            navController.navigate(
                                SavedGameDestination(
                                    gameId = gameId,
                                    useContainerTransform = false,
                                )
                            )
                        },
                        onOpenSettings = {
                            navController.navigate(SettingsRootDestination)
                        },
                        onOpenTechnique = { techniqueId ->
                            if (navController.currentBackStackEntry === backStackEntry &&
                                backStackEntry.lifecycle.currentState == Lifecycle.State.RESUMED
                            ) {
                                navController.navigate(TutorialTechniqueDestination(techniqueId)) {
                                    launchSingleTop = true
                                }
                            }
                        },
                    )
                }

                composable<TutorialTechniqueDestination>(
                    enterTransition = { materialContainerEnter() },
                    exitTransition = { materialContainerExit() },
                    popEnterTransition = { materialContainerEnter() },
                    popExitTransition = { materialContainerExit() },
                ) { backStackEntry ->
                    TutorialDetailScreen(
                        techniqueId = backStackEntry.toRoute<TutorialTechniqueDestination>().techniqueId,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = this,
                        boardConfig = BoardConfig(
                            useHighContrastColors = settingsUiState.highContrastColors,
                            useHighContrastFont = settingsUiState.highContrastFont,
                            highlightCross = settingsUiState.positionLines,
                            highlightBlock = settingsUiState.positionBlock,
                            useAltErrorColor = settingsUiState.alternativeErrorColor,
                        ),
                        coordinateNotation = settingsUiState.coordinateNotation,
                        onBack = { navController.popBackStackFrom(backStackEntry) },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                composable<SettingsRootDestination>(
                    enterTransition = { materialForwardEnter(hierarchyTravelPx) },
                    exitTransition = { materialForwardExit(hierarchyTravelPx) },
                    popEnterTransition = { materialBackwardEnter(hierarchyTravelPx) },
                    popExitTransition = { materialBackwardExit(hierarchyTravelPx) },
                ) { backStackEntry ->
                    SettingsScreen(
                        onBack = { navController.popBackStackFrom(backStackEntry) },
                        onNavigateTo = { category ->
                            navController.navigate(SettingsDestination(category))
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                composable<NewGameDestination>(
                    enterTransition = { materialForwardEnter(hierarchyTravelPx) },
                    exitTransition = { materialForwardExit(hierarchyTravelPx) },
                    popEnterTransition = { materialBackwardEnter(hierarchyTravelPx) },
                    popExitTransition = { materialBackwardExit(hierarchyTravelPx) },
                ) { backStackEntry ->
                    val destination = backStackEntry.toRoute<NewGameDestination>()
                    GameDestinationContent(
                        appContainer = appContainer,
                        newGameDifficulty = destination.difficulty,
                        onOpenTutorial = { technique -> navController.openTutorialFrom(backStackEntry, technique) },
                        savedGameId = null,
                        useContainerTransform = false,
                        settingsUiState = settingsUiState,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = this,
                        onBack = { navController.popBackStackFrom(backStackEntry) },
                    )
                }

                composable<SavedGameDestination>(
                    enterTransition = {
                        if (targetState.usesHomeContainerTransform()) {
                            materialContainerEnter()
                        } else {
                            materialForwardEnter(hierarchyTravelPx)
                        }
                    },
                    exitTransition = {
                        if (initialState.usesHomeContainerTransform()) {
                            materialContainerExit()
                        } else {
                            materialForwardExit(hierarchyTravelPx)
                        }
                    },
                    popEnterTransition = {
                        if (targetState.usesHomeContainerTransform()) {
                            materialContainerEnter()
                        } else {
                            materialBackwardEnter(hierarchyTravelPx)
                        }
                    },
                    popExitTransition = {
                        if (initialState.usesHomeContainerTransform()) {
                            materialContainerExit()
                        } else {
                            materialBackwardExit(hierarchyTravelPx)
                        }
                    },
                ) { backStackEntry ->
                    val destination = backStackEntry.toRoute<SavedGameDestination>()
                    GameDestinationContent(
                        appContainer = appContainer,
                        newGameDifficulty = null,
                        onOpenTutorial = { technique -> navController.openTutorialFrom(backStackEntry, technique) },
                        savedGameId = destination.gameId,
                        useContainerTransform = destination.useContainerTransform,
                        settingsUiState = settingsUiState,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = this,
                        onBack = { navController.popBackStackFrom(backStackEntry) },
                    )
                }

                composable<SettingsDestination>(
                    enterTransition = { materialForwardEnter(hierarchyTravelPx) },
                    exitTransition = { materialForwardExit(hierarchyTravelPx) },
                    popEnterTransition = { materialBackwardEnter(hierarchyTravelPx) },
                    popExitTransition = { materialBackwardExit(hierarchyTravelPx) },
                ) { backStackEntry ->
                    val destination = backStackEntry.toRoute<SettingsDestination>()
                    val onBack: () -> Unit = { navController.popBackStackFrom(backStackEntry) }

                    when (destination.category) {
                        SettingsCategory.APPEARANCE -> AppearanceSettingsScreen(
                            uiState = settingsUiState,
                            onThemeModeChange = settingsViewModel::setThemeMode,
                            onThemeColorChange = settingsViewModel::selectThemeColor,
                            onPaletteStyleChange = settingsViewModel::setPaletteStyle,
                            onDynamicColorsChange = settingsViewModel::setUseDynamicColors,
                            onAmoledChange = settingsViewModel::setIsAmoled,
                            onHighContrastColorsChange = settingsViewModel::setHighContrastColors,
                            onHighContrastFontChange = settingsViewModel::setHighContrastFont,
                            onColorfulNumbersChange = settingsViewModel::setColorfulNumbers,
                            onPositionLinesChange = settingsViewModel::setPositionLines,
                            onPositionBlockChange = settingsViewModel::setPositionBlock,
                            onAlternativeErrorColorChange =
                                settingsViewModel::setAlternativeErrorColor,
                            onShowT9CandidateDotsChange = settingsViewModel::setShowT9CandidateDots,
                            onT9ShapeHighlightChange = settingsViewModel::setT9ShapeHighlight,
                            onT9OutlineHighlightChange = settingsViewModel::setT9OutlineHighlight,
                            onBack = onBack,
                            modifier = Modifier.fillMaxSize(),
                        )

                        SettingsCategory.GAME -> GameSettingsScreen(
                            uiState = settingsUiState,
                            onShowHintDetailsChange = settingsViewModel::setShowHintDetails,
                            onShowErrorDetailsChange = settingsViewModel::setShowErrorDetails,
                            onHighlightConflictingNumbersChange =
                                settingsViewModel::setHighlightConflictingNumbers,
                            onShowErrorsImmediatelyChange =
                                settingsViewModel::setShowErrorsImmediately,
                            onCoordinateNotationChange =
                                settingsViewModel::setCoordinateNotation,
                            onOpenToolbar = { navController.navigate(ToolbarSettingsDestination) },
                            onLongPressSwapsNoteModeChange =
                                settingsViewModel::setLongPressSwapsNoteMode,
                            onShowTimerChange = settingsViewModel::setShowTimer,
                            onAutoDeselectDigitChange = settingsViewModel::setAutoDeselectDigit,
                            onBack = onBack,
                            modifier = Modifier.fillMaxSize(),
                        )

                        SettingsCategory.ASSISTANCE -> AssistanceSettingsScreen(
                            onBack = onBack,
                            onReplayUsageGuide = {
                                usageGuide?.replay()
                                navController.navigate(HomeDestination) {
                                    popUpTo<HomeDestination> { inclusive = true }
                                    launchSingleTop = true
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )

                        SettingsCategory.FILES -> FilesSettingsScreen(
                            uiState = settingsUiState,
                            onExportFormatChange = settingsViewModel::setExportFormat,
                            onIncludeCandidatesChange =
                                settingsViewModel::setIncludeCandidatesInCurrentExport,
                            onBack = onBack,
                            modifier = Modifier.fillMaxSize(),
                        )

                        SettingsCategory.LANGUAGE -> LanguageSettingsScreen(
                            selectedLanguage = AppLanguage.current(),
                            onLanguageSelected = AppLanguage::apply,
                            onBack = onBack,
                            modifier = Modifier.fillMaxSize(),
                        )

                        SettingsCategory.ABOUT -> AboutSettingsScreen(
                            onOpenChangelogs = {
                                navController.navigate(ChangelogsDestination)
                            },
                            onOpenLicenses = {
                                navController.navigate(LicensesDestination)
                            },
                            onOpenCrashHistory = {
                                navController.navigate(CrashHistoryDestination)
                            },
                            onBack = onBack,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                composable<ToolbarSettingsDestination>(
                    enterTransition = { materialForwardEnter(hierarchyTravelPx) },
                    exitTransition = { materialForwardExit(hierarchyTravelPx) },
                    popEnterTransition = { materialBackwardEnter(hierarchyTravelPx) },
                    popExitTransition = { materialBackwardExit(hierarchyTravelPx) },
                ) { backStackEntry ->
                    ToolbarSettingsScreen(
                        configuration = settingsUiState.toolbar,
                        onToolCountChange = settingsViewModel::setToolbarToolCount,
                        onToolOrderChange = settingsViewModel::setToolbarToolOrder,
                        onBack = { navController.popBackStackFrom(backStackEntry) },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                composable<ChangelogsDestination>(
                    enterTransition = { materialForwardEnter(hierarchyTravelPx) },
                    exitTransition = { materialForwardExit(hierarchyTravelPx) },
                    popEnterTransition = { materialBackwardEnter(hierarchyTravelPx) },
                    popExitTransition = { materialBackwardExit(hierarchyTravelPx) },
                ) { backStackEntry ->
                    ChangelogsScreen(
                        onBack = { navController.popBackStackFrom(backStackEntry) },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                composable<LicensesDestination>(
                    enterTransition = { materialForwardEnter(hierarchyTravelPx) },
                    exitTransition = { materialForwardExit(hierarchyTravelPx) },
                    popEnterTransition = { materialBackwardEnter(hierarchyTravelPx) },
                    popExitTransition = { materialBackwardExit(hierarchyTravelPx) },
                ) { backStackEntry ->
                    LicensesScreen(
                        repository = appContainer.licensesRepository,
                        onBack = { navController.popBackStackFrom(backStackEntry) },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                composable<CrashHistoryDestination>(
                    enterTransition = { materialForwardEnter(hierarchyTravelPx) },
                    exitTransition = { materialForwardExit(hierarchyTravelPx) },
                    popEnterTransition = { materialBackwardEnter(hierarchyTravelPx) },
                    popExitTransition = { materialBackwardExit(hierarchyTravelPx) },
                ) { backStackEntry ->
                    CrashHistoryScreen(
                        repository = appContainer.crashHistoryRepository,
                        onOpenCrash = { reportId ->
                            navController.navigate(CrashDetailsDestination(reportId))
                        },
                        onBack = { navController.popBackStackFrom(backStackEntry) },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                composable<CrashDetailsDestination>(
                    enterTransition = { materialForwardEnter(hierarchyTravelPx) },
                    exitTransition = { materialForwardExit(hierarchyTravelPx) },
                    popEnterTransition = { materialBackwardEnter(hierarchyTravelPx) },
                    popExitTransition = { materialBackwardExit(hierarchyTravelPx) },
                ) { backStackEntry ->
                    val destination = backStackEntry.toRoute<CrashDetailsDestination>()
                    CrashDetailsScreen(
                        reportId = destination.reportId,
                        repository = appContainer.crashHistoryRepository,
                        onBack = { navController.popBackStackFrom(backStackEntry) },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun GameDestinationContent(
    appContainer: AppContainer,
    newGameDifficulty: Difficulty?,
    savedGameId: Long?,
    useContainerTransform: Boolean,
    settingsUiState: SettingsUiState,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onBack: () -> Unit,
    onOpenTutorial: (TechniqueId) -> Unit,
) {
    val gameViewModel: GameViewModel = viewModel(
        factory = GameViewModel.factory(
            repository = appContainer.gameRepository,
            newGameDifficulty = newGameDifficulty,
            savedGameId = savedGameId,
            settings = appContainer.settingsRepository.settings,
        )
    )
    GameRoute(
        viewModel = gameViewModel,
        boardConfig = BoardConfig(
            useHighContrastColors = settingsUiState.highContrastColors,
            useHighContrastFont = settingsUiState.highContrastFont,
            highlightCross = settingsUiState.positionLines,
            highlightBlock = settingsUiState.positionBlock,
            useAltErrorColor = settingsUiState.alternativeErrorColor,
            highlightConflictingNumbers = settingsUiState.highlightConflictingNumbers,
        ),
        originGameId = savedGameId.takeIf { useContainerTransform },
        sharedTransitionScope = sharedTransitionScope,
        animatedVisibilityScope = animatedVisibilityScope,
        onBack = onBack,
        onOpenTutorial = onOpenTutorial,
        modifier = Modifier.fillMaxSize(),
    )
}

private fun NavHostController.openTutorialFrom(source: NavBackStackEntry, technique: TechniqueId) {
    if (currentBackStackEntry === source && source.lifecycle.currentState == Lifecycle.State.RESUMED) {
        navigate(TutorialTechniqueDestination(technique.tutorialId)) { launchSingleTop = true }
    }
}

private fun NavHostController.popBackStackFrom(source: NavBackStackEntry): Boolean {
    // Exiting content can still receive clicks while its navigation transition is running.
    // Only the current, fully entered page may pop, and the root must stay in the stack.
    if (currentBackStackEntry !== source ||
        source.lifecycle.currentState != Lifecycle.State.RESUMED ||
        previousBackStackEntry == null
    ) {
        return false
    }
    return popBackStack()
}

private fun NavBackStackEntry.usesHomeContainerTransform(): Boolean =
    destination.hasRoute<TutorialTechniqueDestination>() ||
        (destination.hasRoute<SavedGameDestination>() &&
            toRoute<SavedGameDestination>().useContainerTransform)

private val HierarchyTravel = 30.dp
