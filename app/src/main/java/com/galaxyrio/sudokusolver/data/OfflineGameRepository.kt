package com.galaxyrio.sudokusolver.data

import com.galaxyrio.sudokusolver.data.local.GameDao
import com.galaxyrio.sudokusolver.data.local.GameEntity
import com.galaxyrio.sudokusolver.data.local.GameStatisticsEntity
import com.galaxyrio.sudokusolver.domain.game.PuzzleSolutionResolver
import com.galaxyrio.sudokusolver.domain.game.ImportedPuzzleSolutionResolver
import com.galaxyrio.sudokusolver.domain.game.PuzzleDifficultyEvaluator
import com.galaxyrio.sudokusolver.domain.game.SudokuGenerator
import com.galaxyrio.sudokusolver.domain.model.AdvancedNotes
import com.galaxyrio.sudokusolver.domain.model.Difficulty
import com.galaxyrio.sudokusolver.domain.model.GameHistory
import com.galaxyrio.sudokusolver.domain.model.HistoryPosition
import com.galaxyrio.sudokusolver.domain.model.GameStatistics
import com.galaxyrio.sudokusolver.domain.model.SavedGame
import com.galaxyrio.sudokusolver.domain.model.Sudoku
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class OfflineGameRepository(
    private val gameDao: GameDao,
    private val generator: SudokuGenerator = SudokuGenerator(),
    private val computationDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val puzzleInventory: PuzzleInventory = EmptyPuzzleInventory,
) : GameRepository {
    private val solutionResolver = PuzzleSolutionResolver()
    private val importedSolutionResolver = ImportedPuzzleSolutionResolver()
    private val difficultyEvaluator = PuzzleDifficultyEvaluator()
    private val gameAccess = Mutex()

    override val savedGames: Flow<List<SavedGame>> =
        gameDao.observeAllGames().map { games -> games.map(GameEntity::asExternalModel) }

    override val statistics: Flow<List<GameStatistics>> =
        gameDao.observeStatistics().map { statistics ->
            statistics.map(GameStatisticsEntity::asExternalModel)
        }

    override suspend fun getGame(id: Long): SavedGame? = gameAccess.withLock {
        val (stored, nodes) = gameDao.getGameWithHistory(id) ?: return null
        val history = GameHistory(nodes, stored.historyPosition ?: HistoryPosition())
        val game = stored.asExternalModel().copy(history = history)
        if (game.solution != null) return game
        val solution = withContext(computationDispatcher) {
            solutionResolver.resolve(game.sudoku)
        } ?: return game
        gameDao.upsertGame(stored.copy(solution = solution))
        game.copy(solution = solution)
    }

    override suspend fun createGame(difficulty: Difficulty): SavedGame {
        val sudoku = puzzleInventory.take(difficulty) ?: withContext(computationDispatcher) {
            generator.generate(difficulty)
        }
        val solution = withContext(computationDispatcher) {
            requireNotNull(solutionResolver.resolve(sudoku)) {
                "Generated puzzle must have exactly one solution."
            }
        }
        val game = SavedGame(
            difficulty = difficulty,
            sudoku = sudoku,
            solution = solution,
        )
        return game.copy(id = saveGame(game)).also {
            puzzleInventory.requestRefill(priority = difficulty)
        }
    }

    override suspend fun createImportedGame(sudoku: Sudoku): SavedGame? {
        val solution = withContext(computationDispatcher) {
            importedSolutionResolver.resolve(sudoku)
        } ?: return null
        val difficulty = withContext(computationDispatcher) {
            difficultyEvaluator.evaluate(sudoku)?.difficulty ?: Difficulty.BRUTAL
        }
        val game = SavedGame(
            difficulty = difficulty,
            sudoku = sudoku,
            solution = solution,
        )
        return game.copy(id = saveGame(game))
    }

    override suspend fun saveGame(game: SavedGame): Long = gameAccess.withLock {
        gameDao.upsertGameWithStatistics(game.asEntity(), game.history.nodes)
    }

    override suspend fun deleteGame(id: Long) {
        gameAccess.withLock { gameDao.deleteGame(id) }
    }

    override suspend fun deleteGames(ids: Set<Long>) {
        if (ids.isNotEmpty()) gameAccess.withLock { gameDao.deleteGames(ids) }
    }

    override suspend fun clearStatistics() {
        gameDao.clearStatistics()
    }
}

private fun GameStatisticsEntity.asExternalModel(): GameStatistics = GameStatistics(
    difficulty = difficulty,
    totalPlayTimeSeconds = totalPlayTimeSeconds,
    gamesStarted = gamesStarted,
    gamesCompleted = gamesCompleted,
    totalCompletionTimeSeconds = totalCompletionTimeSeconds,
    bestCompletionTimeSeconds = bestCompletionTimeSeconds,
)

private fun GameEntity.asExternalModel(): SavedGame = SavedGame(
    id = id,
    difficulty = difficulty,
    sudoku = sudoku,
    solution = solution,
    advancedNotes = advancedNotes ?: AdvancedNotes(),
    timeSpentSeconds = timeSpent,
    lastPlayedEpochMillis = lastPlayed,
)

private fun SavedGame.asEntity(): GameEntity = GameEntity(
    id = id,
    difficulty = difficulty,
    sudoku = sudoku,
    solution = solution,
    advancedNotes = advancedNotes,
    timeSpent = timeSpentSeconds,
    lastPlayed = lastPlayedEpochMillis,
    historyPosition = history.position,
)
