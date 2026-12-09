package com.galaxyrio.sudokusolver.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.galaxyrio.sudokusolver.domain.model.Difficulty
import com.galaxyrio.sudokusolver.domain.model.HistoryNode
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
    @Query("SELECT * FROM games ORDER BY lastPlayed DESC")
    fun observeAllGames(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE id = :id")
    suspend fun getGame(id: Long): GameEntity?

    @Upsert
    suspend fun upsertGame(game: GameEntity): Long

    @Query("SELECT * FROM game_history WHERE gameId = :id ORDER BY nodeId")
    suspend fun historyNodes(id: Long): List<HistoryNodeEntity>

    @Query("SELECT * FROM game_history WHERE gameId = :id ORDER BY nodeId DESC LIMIT 1")
    suspend fun lastNode(id: Long): HistoryNodeEntity?

    @Insert
    suspend fun insertNodes(nodes: List<HistoryNodeEntity>)

    @Query("DELETE FROM game_history WHERE gameId = :id")
    suspend fun clearNodes(id: Long)

    @Transaction
    suspend fun getGameWithHistory(id: Long): Pair<GameEntity, List<HistoryNode>>? {
        val game = getGame(id) ?: return null
        return game to historyNodes(id).map { it.node }
    }

    @Query("DELETE FROM games WHERE id = :id")
    suspend fun deleteGame(id: Long)

    @Query("DELETE FROM games WHERE id IN (:ids)")
    suspend fun deleteGames(ids: Set<Long>)

    @Query("SELECT * FROM game_statistics")
    fun observeStatistics(): Flow<List<GameStatisticsEntity>>

    @Query("SELECT * FROM game_statistics WHERE difficulty = :difficulty")
    suspend fun getStatistics(difficulty: Difficulty): GameStatisticsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStatistics(statistics: GameStatisticsEntity)

    @Query("SELECT generation FROM statistics_metadata WHERE id = 0")
    suspend fun getStatisticsGeneration(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStatisticsMetadata(metadata: StatisticsMetadataEntity)

    @Query("DELETE FROM game_statistics")
    suspend fun deleteAllStatistics()

    @Transaction
    suspend fun upsertGameWithStatistics(game: GameEntity, nodes: List<HistoryNode>): Long {
        val generation = getStatisticsGeneration() ?: 0
        val previous = game.id.takeIf { it != 0L }?.let { getGame(it) }
        val current = game.copy(
            statisticsGeneration = generation,
            completionRecorded = game.hasCompletedPuzzle() ||
                (previous != null && !game.restarts(previous) && previous.hasCompletedPuzzle()),
        )
        var savedCount = 0
        if (previous != null) {
            check(current.historyGeneration >= previous.historyGeneration) { "This puzzle has been restarted." }
            if (current.historyGeneration > previous.historyGeneration) {
                clearNodes(previous.id)
            } else {
                val last = lastNode(previous.id)
                if (last != null) {
                    // A different open session may already have appended a different move at this id.
                    check(nodes.getOrNull(last.nodeId - 1)?.moveId == last.node.moveId) {
                        "A newer version of this game's history has been saved."
                    }
                    savedCount = last.nodeId
                }
            }
        }
        val insertedId = upsertGame(current)
        val id = current.id.takeUnless { it == 0L } ?: insertedId
        if (nodes.size > savedCount) {
            insertNodes((savedCount until nodes.size).map { index ->
                HistoryNodeEntity(id, index + 1, nodes[index])
            })
        }
        val persisted = current.copy(id = id)
        val statistics = getStatistics(persisted.difficulty) ?: GameStatisticsEntity(
            difficulty = persisted.difficulty,
        )
        upsertStatistics(
            statistics.recordGameSave(
                previous = previous,
                current = persisted,
                currentGeneration = generation,
            )
        )
        return id
    }

    @Transaction
    suspend fun clearStatistics() {
        val nextGeneration = (getStatisticsGeneration() ?: 0) + 1
        deleteAllStatistics()
        upsertStatisticsMetadata(
            StatisticsMetadataEntity(generation = nextGeneration)
        )
    }
}
