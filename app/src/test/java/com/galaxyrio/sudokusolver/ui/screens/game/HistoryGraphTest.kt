package com.galaxyrio.sudokusolver.ui.screens.game

import com.galaxyrio.sudokusolver.domain.model.BoardEdit
import com.galaxyrio.sudokusolver.domain.model.EditKind
import com.galaxyrio.sudokusolver.domain.model.GameHistory
import com.galaxyrio.sudokusolver.domain.model.HistoryMark
import com.galaxyrio.sudokusolver.domain.model.Sudoku
import org.junit.Assert.*
import org.junit.Test

class HistoryGraphTest {
    private var board = Sudoku()
    private var history = GameHistory()

    private fun move(next: Sudoku) {
        history = history.record(board, next)
        board = next
    }

    private fun restore(id: Int) {
        board = history.boardAt(board, id)
        history = history.moveTo(id)
    }

    @Test
    fun placementUndoesAutomaticPeerCleanupAsPartOfTheSameMove() {
        move(board.toggleCandidate(0, 0, 5))
        move(board.toggleCandidate(0, 1, 5))
        val marked = board
        move(board.setCell(0, 0, 5))
        assertEquals(listOf(BoardEdit(0, EditKind.ADD_DIGIT, 5)), history.node(3)!!.edits)
        assertTrue(board.getCell(0, 1).candidates.isEmpty())
        restore(2)
        assertEquals(marked, board)
        restore(0)
        assertEquals(Sudoku(), board)
    }

    @Test
    fun twoUndoneMovesStaySavedAndAreHiddenUntilRedoneOrBookmarked() {
        move(board.setCell(0, 0, 1))
        move(board.setCell(0, 1, 2))
        move(board.setCell(0, 2, 3))
        restore(1)
        fun visible() = history.layoutGraph().points.flatMap { it.ids }.toSet()
        assertEquals(setOf(0, 1), visible())
        assertEquals(2, history.redo)
        history = history.toggleBookmark(3)
        assertEquals(setOf(0, 1, 2, 3), visible())
        history = history.toggleBookmark(3)
        move(board.setCell(1, 0, 4))
        move(board.setCell(1, 1, 5))
        move(board.setCell(1, 2, 6))
        restore(3)
        assertEquals((0..6).toSet(), visible())
        val graph = history.layoutGraph()
        assertEquals(2, graph.lanes)
        assertEquals(setOf(1, 2, 3), graph.links.filter { it.active }.map { it.to.ids.single() }.toSet())
        assertEquals(setOf(4, 5, 6), graph.links.filterNot { it.active }.map { it.to.ids.single() }.toSet())
        restore(5)
        assertEquals(setOf(1, 4, 5), history.layoutGraph().links.filter { it.active }.map { it.to.ids.single() }.toSet())
    }

    @Test
    fun candidateRunsUseCompactSpacingWithoutInternalLinks() {
        move(board.toggleCandidate(0, 0, 4))
        move(board.toggleCandidate(0, 1, 4))
        move(board.toggleCandidate(0, 2, 4))
        move(board.toggleCandidate(1, 1, 2))
        move(board.toggleCandidate(1, 1, 7))
        move(board.toggleCandidate(1, 1, 2))
        val collapsed = history.layoutGraph()
        assertEquals(listOf(listOf(0), listOf(1, 2, 3), listOf(4, 5, 6)), collapsed.points.map { it.ids })
        assertEquals(listOf(20, 60, 100), collapsed.points.map { it.centerXDp })
        val opened = history.layoutGraph(expandedGroup = 1)
        assertEquals(listOf(20, 60, 88, 116, 156), opened.points.map { it.centerXDp })
        assertEquals(listOf(0 to 1, 3 to 4), opened.links.map { it.from.ids.last() to it.to.ids.first() })
        val switched = history.layoutGraph(expandedGroup = 4)
        assertEquals(listOf(listOf(0), listOf(1, 2, 3), listOf(4), listOf(5), listOf(6)), switched.points.map { it.ids })
        history = history.toggleBookmark(2)
        assertEquals(listOf(2), history.layoutGraph().points.single { 2 in it.ids }.ids)
    }

    @Test
    fun anErrorInALinearHistoryMarksJustTheMoveUntilABranchPointIsSet() {
        for (digit in 1..5) move(board.toggleCandidate(0, 0, digit))
        history = history.toggleMark(3, HistoryMark.ERROR)
        fun redNodes() = history.layoutGraph().points.filter { it.isError }.flatMap { it.ids }.toSet()
        assertEquals(setOf(3), redNodes())
        assertFalse(history.layoutGraph().links.any { it.isError })
        history = history.toggleMark(1, HistoryMark.BRANCH_POINT)
        assertEquals(setOf(2, 3, 4, 5), redNodes())
        assertEquals(listOf(1), history.layoutGraph().points.single { 1 in it.ids }.ids)
        assertEquals(listOf(3), history.layoutGraph().points.single { 3 in it.ids }.ids)
        history = history.toggleMark(1, HistoryMark.BRANCH_POINT)
        assertEquals(setOf(3), redNodes())
        history = history.toggleMark(3, HistoryMark.ERROR)
        assertEquals(listOf(1, 2, 3, 4, 5), history.layoutGraph().points.last().ids)
    }

    @Test
    fun errorsStopAtTheChosenSplitAndOnlyFlowForwardFromAnExplicitError() {
        for (col in 0..6) move(board.setCell(0, col, col + 1))
        restore(1)
        for (col in 0..2) move(board.setCell(1, col, col + 1)) // moves 8–10
        restore(4)
        for (col in 0..2) move(board.setCell(2, col, col + 1)) // moves 11–13
        fun redLinks() = history.layoutGraph().links.filter { it.isError }.map { it.to.ids.first() }.toSet()

        history = history.toggleMark(6, HistoryMark.ERROR)
        assertEquals(setOf(5, 6, 7), redLinks())
        history = history.toggleMark(3, HistoryMark.BRANCH_POINT)
        assertEquals(setOf(4, 5, 6, 7), redLinks())
        history = history.toggleMark(5, HistoryMark.BRANCH_POINT)
        assertEquals(setOf(6, 7), redLinks())
        history = history.toggleMark(12, HistoryMark.ERROR)
        assertEquals(setOf(4, 6, 7, 11, 12, 13), redLinks())
        history = history.toggleMark(6, HistoryMark.ERROR)
        assertEquals(setOf(4, 11, 12, 13), redLinks())
        history = history.toggleMark(4, HistoryMark.ERROR)
        assertEquals(setOf(4, 5, 6, 7, 11, 12, 13), redLinks())
    }

    @Test
    fun eitherManualMarkKeepsAShortAbandonedBranchVisible() {
        move(board.toggleCandidate(0, 0, 1))
        move(board.toggleCandidate(0, 0, 2))
        restore(0)
        move(board.setCell(1, 1, 3))
        for (mark in listOf(HistoryMark.ERROR, HistoryMark.BRANCH_POINT)) {
            history = history.toggleMark(2, mark)
            assertEquals(listOf(2), history.layoutGraph().points.single { 2 in it.ids }.ids)
            history = history.toggleMark(2, mark)
            assertFalse(history.layoutGraph().points.any { 2 in it.ids })
        }
    }
}
