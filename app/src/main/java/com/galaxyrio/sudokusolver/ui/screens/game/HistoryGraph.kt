package com.galaxyrio.sudokusolver.ui.screens.game

import com.galaxyrio.sudokusolver.domain.model.GameHistory

internal const val NODE_SPACING_DP = 40
internal const val EXPANDED_NODE_SPACING_DP = 28

internal data class HistoryPoint(
    val ids: List<Int>,
    val centerXDp: Int,
    val lane: Int,
    val group: Int? = null,
    val isError: Boolean = false,
)

internal data class HistoryLink(val from: HistoryPoint, val to: HistoryPoint, val active: Boolean, val isError: Boolean)

internal class HistoryGraph(val points: List<HistoryPoint>, val links: List<HistoryLink>) {
    val widthDp = points.maxOf { it.centerXDp } + NODE_SPACING_DP / 2
    val lanes = points.maxOf { it.lane } + 1
    val pointsByColumn = points.groupBy { it.centerXDp / NODE_SPACING_DP }
    val linksByColumn = links.groupBy { it.to.centerXDp / NODE_SPACING_DP }
}

private data class PendingBranch(val id: Int, val parent: HistoryPoint, val sameLane: Boolean)

internal fun GameHistory.layoutGraph(expandedGroup: Int? = null): HistoryGraph {
    val activePath = mutableSetOf(0)
    var ancestor = current
    while (activePath.add(ancestor)) ancestor = nodes[ancestor - 1].parent
    val marks = position.bookmarks + position.branchPoints + position.errors
    val branches = visibleBranches(activePath, marks)
    val errorEdges = errorEdges()
    val root = HistoryPoint(listOf(0), centerXDp = NODE_SPACING_DP / 2, lane = 0, isError = 0 in position.errors)
    val points = mutableListOf(root)
    val links = mutableListOf<HistoryLink>()
    val pending = ArrayDeque<PendingBranch>()
    var nextLane = 1

    fun enqueueChildren(id: Int, parent: HistoryPoint) {
        val children = branches[id].orEmpty()
        val preferred = position.preferredChildren[id] ?: this.children[id]?.lastOrNull()
        val ordered = children.sortedBy { if (it == preferred) 0 else 1 }
        for (index in ordered.indices.reversed()) {
            pending.addLast(PendingBranch(ordered[index], parent, sameLane = index == 0))
        }
    }

    enqueueChildren(0, root)
    while (pending.isNotEmpty()) {
        val (id, parent, sameLane) = pending.removeLast()
        val lane = if (sameLane) parent.lane else nextLane++
        val run = candidateRun(id, branches, marks, errorEdges)
        val group = id.takeIf { run.size > 1 }
        var previous = parent
        fun addPoint(ids: List<Int>, compact: Boolean) {
            val spacing = if (compact) EXPANDED_NODE_SPACING_DP else NODE_SPACING_DP
            val first = ids.first()
            val point = HistoryPoint(ids, previous.centerXDp + spacing, lane, group,
                isError = first in errorEdges || first in position.errors)
            points.add(point)
            if (!compact) links.add(HistoryLink(previous, point, active = first in activePath, isError = first in errorEdges))
            previous = point
        }
        if (id == expandedGroup && run.size > 1) {
            run.forEachIndexed { index, member -> addPoint(listOf(member), compact = index > 0) }
        } else {
            addPoint(run, compact = false)
        }
        enqueueChildren(run.last(), previous)
    }
    return HistoryGraph(points, links)
}

/** A link is identified by its child. Only explicit errors propagate into descendants. */
private fun GameHistory.errorEdges(): Set<Int> {
    if (position.errors.isEmpty()) return emptySet()
    val splits = position.branchPoints
    val hasFork = children.values.any { it.size > 1 }
    if (!hasFork && splits.isEmpty()) return emptySet()

    val boundary = IntArray(nodes.size + 1)
    boundary[0] = if (hasFork || 0 in splits) 0 else -1
    for (id in 1..nodes.size) {
        val parent = nodes[id - 1].parent
        val inherited = boundary[parent]
        boundary[id] = when {
            id in splits -> id
            inherited in splits -> inherited
            children.getValue(parent).size > 1 -> parent
            else -> inherited
        }
    }

    val edges = mutableSetOf<Int>()
    for (tip in position.errors) {
        val stop = boundary[tip]
        if (stop < 0) continue
        var id = tip
        while (id != stop && edges.add(id)) id = nodes[id - 1].parent
    }
    // A red ancestor on the way back to a split may still have healthy siblings.
    // Carry the error forward only from the move the player actually marked.
    val followsError = BooleanArray(nodes.size + 1)
    followsError[0] = 0 in position.errors && boundary[0] >= 0
    for (id in 1..nodes.size) {
        val parentFailed = followsError[nodes[id - 1].parent]
        if (parentFailed) edges.add(id)
        followsError[id] = parentFailed || (id in position.errors && boundary[id] >= 0)
    }
    return edges
}

private fun GameHistory.visibleBranches(activePath: Set<Int>, marks: Set<Int>): Map<Int, List<Int>> {
    val protected = activePath.toMutableSet()
    for (tip in marks) {
        var id = tip
        while (protected.add(id)) id = nodes[id - 1].parent
    }
    val height = IntArray(nodes.size + 1) { 1 }
    for (id in nodes.size downTo 1) {
        val parent = nodes[id - 1].parent
        height[parent] = maxOf(height[parent], 1 + height[id])
    }
    val visible = BooleanArray(nodes.size + 1)
    visible[0] = true
    return buildMap<Int, MutableList<Int>> {
        for (id in 1..nodes.size) {
            val parent = nodes[id - 1].parent
            if (!visible[parent]) continue
            val startsBranch = parent == current || children.getValue(parent).size > 1
            if (id !in protected && startsBranch && height[id] <= 2) continue
            visible[id] = true
            getOrPut(parent) { mutableListOf() }.add(id)
        }
    }
}

private fun GameHistory.candidateRun(
    start: Int,
    branches: Map<Int, List<Int>>,
    marks: Set<Int>,
    errorEdges: Set<Int>,
): List<Int> {
    val run = mutableListOf(start)
    fun candidateEdits(id: Int) = node(id)?.edits?.takeIf { edits ->
        id !in marks && branches[id].orEmpty().size <= 1 &&
            edits.isNotEmpty() && edits.all { it.kind.isCandidate }
    }
    val initial = candidateEdits(start) ?: return run
    var cell = initial.first().cell.takeIf { cell -> initial.all { it.cell == cell } }
    var digit = initial.first().digit?.takeIf { digit -> initial.all { it.digit == digit } }
    while (true) {
        val next = branches[run.last()]?.singleOrNull() ?: break
        if ((next in errorEdges) != (start in errorEdges)) break
        val edits = candidateEdits(next) ?: break
        cell = cell?.takeIf { cell -> edits.all { it.cell == cell } }
        digit = digit?.takeIf { digit -> edits.all { it.digit == digit } }
        if (cell == null && digit == null) break
        run.add(next)
    }
    return run
}
