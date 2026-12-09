package com.galaxyrio.sudokusolver.domain.model

import java.util.UUID
import kotlinx.serialization.Serializable

@Serializable
enum class EditKind(val isCandidate: Boolean, val isAddition: Boolean) {
    ADD_DIGIT(false, true), REMOVE_DIGIT(false, false),
    ADD_CANDIDATE(true, true), REMOVE_CANDIDATE(true, false),
}

@Serializable
data class BoardEdit(val cell: Int, val kind: EditKind, val digit: Int? = null)

@Serializable
data class CellChange(val index: Int, val before: Cell, val after: Cell)

@Serializable
data class HistoryNode(
    val parent: Int,
    val changes: List<CellChange>,
    val edits: List<BoardEdit>,
    val moveId: String,
)

enum class HistoryMark { BOOKMARK, BRANCH_POINT, ERROR }

@Serializable
data class HistoryPosition(
    val current: Int = 0,
    val preferredChildren: Map<Int, Int> = emptyMap(),
    val bookmarks: Set<Int> = emptySet(),
    val generation: Long = 0,
    val branchPoints: Set<Int> = emptySet(),
    val errors: Set<Int> = emptySet(),
)

/** Node zero is the board at the start of recording, including an existing save on upgrade. */
data class GameHistory(
    val nodes: List<HistoryNode> = emptyList(),
    val position: HistoryPosition = HistoryPosition(),
) {
    val current get() = position.current
    val parent get() = node(current)?.parent
    val redo get() = position.preferredChildren[current] ?: children[current]?.lastOrNull()
    val children: Map<Int, List<Int>> by lazy {
        nodes.indices.groupBy({ nodes[it].parent }, { it + 1 })
    }

    fun node(id: Int): HistoryNode? = nodes.getOrNull(id - 1)

    fun record(before: Sudoku, after: Sudoku, edits: List<BoardEdit>? = null): GameHistory {
        val changes = before.cells.mapIndexedNotNull { index, cell ->
            val next = after.cells[index]
            if (cell == next) null else CellChange(index, cell, next)
        }
        if (changes.isEmpty()) return this
        val nextId = nodes.size + 1
        // A newly appended child is the default redo choice at this fork.
        return GameHistory(
            nodes = nodes + HistoryNode(
                parent = current,
                changes = changes,
                edits = edits ?: describeChanges(changes),
                moveId = UUID.randomUUID().toString(),
            ),
            position = position.copy(current = nextId, preferredChildren = position.preferredChildren - current),
        )
    }

    fun restart() = GameHistory(position = HistoryPosition(generation = position.generation + 1))

    /** Remember the selected route through each fork, including after undoing back past it. */
    fun moveTo(target: Int): GameHistory {
        require(target in 0..nodes.size)
        if (current == target) return this
        val choices = position.preferredChildren.toMutableMap()
        var id = target
        while (id != 0) {
            val parentId = nodes[id - 1].parent
            val siblings = children.getValue(parentId)
            if (siblings.size > 1) {
                if (id == siblings.last()) choices.remove(parentId) else choices[parentId] = id
            }
            id = parentId
        }
        return copy(position = position.copy(current = target, preferredChildren = choices))
    }

    fun toggleBookmark(id: Int) = toggleMark(id, HistoryMark.BOOKMARK)

    fun toggleMark(id: Int, mark: HistoryMark): GameHistory {
        require(id in 0..nodes.size)
        fun Set<Int>.toggled() = if (id in this) this - id else this + id
        val next = when (mark) {
            HistoryMark.BOOKMARK -> position.copy(bookmarks = position.bookmarks.toggled())
            HistoryMark.BRANCH_POINT -> position.copy(branchPoints = position.branchPoints.toggled())
            HistoryMark.ERROR -> position.copy(errors = position.errors.toggled())
        }
        return copy(position = next)
    }

    fun boardAt(board: Sudoku, target: Int): Sudoku {
        require(target in 0..nodes.size)
        if (target == current) return board
        val cells = board.cells.toMutableList()
        val forward = ArrayDeque<HistoryNode>()
        var from = current
        var to = target
        // Parents have smaller ids. Both walks stop at their lowest common ancestor.
        while (from != to) {
            if (from > to) {
                val step = nodes[from - 1]
                step.changes.forEach { cells[it.index] = it.before }
                from = step.parent
            } else {
                val step = nodes[to - 1]
                forward.addFirst(step)
                to = step.parent
            }
        }
        forward.forEach { step -> step.changes.forEach { cells[it.index] = it.after } }
        return Sudoku(cells)
    }
}

private fun describeChanges(changes: List<CellChange>): List<BoardEdit> {
    // Placing a value also clears pencil marks in its cell and peers. Those effects are
    // reversible cell changes, but the placement is the only edit the player made.
    val digits = changes.filter { it.before.value != it.after.value }
    if (digits.isNotEmpty()) return digits.map { (index, before, after) ->
        if (after.isSolved()) BoardEdit(index, EditKind.ADD_DIGIT, after.value)
        else BoardEdit(index, EditKind.REMOVE_DIGIT, before.value)
    }
    return buildList {
        for ((index, before, after) in changes) {
            for (digit in (before.candidates - after.candidates).sorted()) {
                add(BoardEdit(index, EditKind.REMOVE_CANDIDATE, digit))
            }
            for (digit in (after.candidates - before.candidates).sorted()) {
                add(BoardEdit(index, EditKind.ADD_CANDIDATE, digit))
            }
            if (before.candidates == after.candidates) {
                val kind = if (after.isCandidateSetExplicit) EditKind.ADD_CANDIDATE else EditKind.REMOVE_CANDIDATE
                add(BoardEdit(index, kind))
            }
        }
    }
}
