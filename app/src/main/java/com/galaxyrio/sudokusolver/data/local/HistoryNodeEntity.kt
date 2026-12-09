package com.galaxyrio.sudokusolver.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import com.galaxyrio.sudokusolver.domain.model.HistoryNode

@Entity(
    tableName = "game_history",
    primaryKeys = ["gameId", "nodeId"],
    foreignKeys = [ForeignKey(
        entity = GameEntity::class,
        parentColumns = ["id"],
        childColumns = ["gameId"],
        onDelete = ForeignKey.CASCADE,
    )],
)
data class HistoryNodeEntity(val gameId: Long, val nodeId: Int, val node: HistoryNode)
