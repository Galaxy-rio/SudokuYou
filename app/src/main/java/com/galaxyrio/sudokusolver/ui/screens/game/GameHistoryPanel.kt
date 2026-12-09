package com.galaxyrio.sudokusolver.ui.screens.game

import android.content.res.Resources
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.galaxyrio.sudokusolver.R
import com.galaxyrio.sudokusolver.data.settings.CoordinateNotation
import com.galaxyrio.sudokusolver.domain.model.EditKind
import com.galaxyrio.sudokusolver.domain.model.GameHistory
import com.galaxyrio.sudokusolver.domain.model.HistoryMark
import com.galaxyrio.sudokusolver.domain.model.HistoryNode
import com.galaxyrio.sudokusolver.domain.model.HistoryPosition
import com.galaxyrio.sudokusolver.domain.solver.CellRef
import com.galaxyrio.sudokusolver.ui.util.cellCoordinateLabel
import kotlin.math.ceil

@Composable
internal fun HistoryBottomBar(
    position: HistoryPosition,
    selectedId: Int,
    onToggleMark: (HistoryMark) -> Unit,
    onRestore: () -> Unit,
    onExit: () -> Unit,
) {
    val bookmarked = selectedId in position.bookmarks
    val split = selectedId in position.branchPoints
    val error = selectedId in position.errors
    val theme = MaterialTheme.colorScheme
    val markColors = IconButtonDefaults.iconToggleButtonColors(
        checkedContainerColor = theme.secondaryContainer, checkedContentColor = theme.onSecondaryContainer,
    )
    BottomAppBar {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            IconToggleButton(bookmarked, { onToggleMark(HistoryMark.BOOKMARK) }, colors = markColors) {
                Icon(
                    if (bookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                    stringResource(if (bookmarked) R.string.history_unbookmark else R.string.history_bookmark),
                )
            }
            IconToggleButton(split, { onToggleMark(HistoryMark.BRANCH_POINT) }, colors = markColors) {
                Icon(
                    painterResource(R.drawable.ic_material_symbol_arrow_split),
                    stringResource(if (split) R.string.history_unmark_branch_point else R.string.history_branch_point),
                )
            }
            IconToggleButton(error, { onToggleMark(HistoryMark.ERROR) }, colors = IconButtonDefaults.iconToggleButtonColors(
                checkedContainerColor = theme.errorContainer, checkedContentColor = theme.onErrorContainer,
            )) {
                Icon(
                    if (error) Icons.Filled.Error else Icons.Outlined.ErrorOutline,
                    stringResource(if (error) R.string.history_unmark_error else R.string.history_mark_error),
                )
            }
            IconButton(onClick = onRestore, enabled = selectedId != position.current) {
                Icon(Icons.Filled.SettingsBackupRestore, stringResource(R.string.history_restore))
            }
            IconButton(onClick = onExit) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, stringResource(R.string.history_exit))
            }
        }
    }
}

@Composable
internal fun GameHistoryPanel(
    history: GameHistory,
    selectedId: Int,
    notation: CoordinateNotation,
    onSelect: (Int) -> Unit,
) {
    var expandedGroup by rememberSaveable { mutableStateOf<Int?>(null) }
    val graph = remember(history, expandedGroup) { history.layoutGraph(expandedGroup) }
    val selected = remember(graph, selectedId) { graph.points.firstOrNull { selectedId in it.ids } }
    if (selected == null) {
        // Removing the last mark on a short, abandoned branch hides it again.
        LaunchedEffect(selectedId) {
            expandedGroup = null
            onSelect(history.current)
        }
        return
    }
    val resources = LocalResources.current
    val marks = resources.markDescription(history.position, selectedId, selected.isError)
    val details = remember(history.node(selectedId), notation, resources) {
        history.node(selectedId)?.let { resources.moveDetails(it, notation) }.orEmpty()
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth().weight(1f),
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.medium,
        ) {
            HistoryTimeline(graph, history, selected, selectedId) { point ->
                expandedGroup = point.group
                onSelect(if (selectedId in point.ids) selectedId else point.ids.first())
            }
        }
        key(selectedId) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                item {
                    val title = if (selectedId == 0) {
                        stringResource(R.string.history_start)
                    } else {
                        stringResource(R.string.history_step, selectedId)
                    }
                    val heading = if (selectedId == history.current) {
                        "$title · ${stringResource(R.string.history_current)}"
                    } else title
                    Text(heading, style = MaterialTheme.typography.titleSmall)
                }
                items(details) { Text(it, style = MaterialTheme.typography.bodyMedium) }
                if (marks.isNotEmpty()) item { Text(marks, style = MaterialTheme.typography.labelMedium) }
            }
        }
    }
}

private val laneHeight = 48.dp
private val nodeDiameter = 24.dp
private val markedDiameter = 28.dp

@Composable
private fun HistoryTimeline(
    graph: HistoryGraph,
    history: GameHistory,
    selection: HistoryPoint,
    selectedId: Int,
    onClick: (HistoryPoint) -> Unit,
) {
    val horizontal = rememberScrollState()
    val vertical = rememberScrollState()
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val viewportWidth = constraints.maxWidth
        val viewportHeight = constraints.maxHeight
        val lanePx = with(density) { laneHeight.roundToPx() }
        val height = maxOf(viewportHeight, graph.lanes * lanePx)
        val topInset = (height - graph.lanes * lanePx) / 2
        val width = maxOf(viewportWidth, with(density) { graph.widthDp.dp.roundToPx() })

        // Compose only the part of a long history on screen. The extra column on each
        // side includes partially visible circles and connections crossing the viewport.
        val columnPx = with(density) { NODE_SPACING_DP.dp.toPx() }
        val firstColumn by remember(horizontal, columnPx) {
            derivedStateOf { (horizontal.value / columnPx).toInt() }
        }
        val visibleColumns = (firstColumn - 1)..(firstColumn + ceil(viewportWidth / columnPx).toInt() + 1)
        val points = remember(graph, visibleColumns) {
            visibleColumns.flatMap { graph.pointsByColumn[it].orEmpty() }
        }
        val links = remember(graph, visibleColumns) {
            visibleColumns.flatMap { graph.linksByColumn[it].orEmpty() }.sortedBy { it.active }
        }
        LaunchedEffect(selection.centerXDp, selection.lane, viewportWidth, viewportHeight, height, density) {
            val centerX = with(density) { selection.centerXDp.dp.roundToPx() }
            val margin = with(density) { (NODE_SPACING_DP / 2).dp.roundToPx() }
            if (centerX - margin < horizontal.value || centerX + margin > horizontal.value + viewportWidth) {
                horizontal.scrollTo((centerX - viewportWidth / 2).coerceAtLeast(0))
            }
            val top = topInset + selection.lane * lanePx
            if (top < vertical.value || top + lanePx > vertical.value + viewportHeight) {
                vertical.scrollTo((top - (viewportHeight - lanePx) / 2).coerceAtLeast(0))
            }
        }

        Layout(
            modifier = Modifier.fillMaxSize()
                .horizontalScroll(horizontal)
                .verticalScroll(vertical)
                .drawBehind {
                    fun center(point: HistoryPoint): Offset {
                        val x = point.centerXDp.dp.toPx()
                        return Offset(
                            if (layoutDirection == LayoutDirection.Rtl) size.width - x else x,
                            topInset + (point.lane + 0.5f) * lanePx,
                        )
                    }
                    for (link in links) {
                        drawLine(
                            color = if (link.isError) colors.error else colors.primary,
                            start = center(link.from),
                            end = center(link.to),
                            strokeWidth = if (link.active) 2.dp.toPx() else 1.dp.toPx(),
                        )
                    }
                },
            content = {
                for (point in points) key(point.ids.first()) {
                    HistoryNodeButton(history, point, selectedId, onClick)
                }
            },
        ) { measurables, _ ->
            val buttons = measurables.map { it.measure(Constraints()) }
            layout(width, height) {
                points.forEachIndexed { index, point ->
                    val button = buttons[index]
                    button.placeRelative(
                        x = point.centerXDp.dp.roundToPx() - button.width / 2,
                        y = topInset + point.lane * lanePx,
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryNodeButton(
    history: GameHistory,
    point: HistoryPoint,
    selectedId: Int,
    onClick: (HistoryPoint) -> Unit,
) {
    val selected = selectedId in point.ids
    val label = when {
        point.ids.size > 1 -> stringResource(R.string.history_group, point.ids.size)
        point.ids.first() == 0 -> stringResource(R.string.history_start)
        else -> stringResource(R.string.history_step, point.ids.first())
    }
    val compact = point.group != null && point.ids.size == 1
    val hitWidth = if (compact) EXPANDED_NODE_SPACING_DP else NODE_SPACING_DP
    val marks = LocalResources.current.markDescription(history.position, if (selected) selectedId else point.ids.first(), point.isError)
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier.size(hitWidth.dp, laneHeight)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) { onClick(point) }
            .semantics {
                contentDescription = label
                this.selected = selected
                if (marks.isNotEmpty()) stateDescription = marks
            },
        contentAlignment = Alignment.Center,
    ) {
        val shown = if (selected && point.ids.first() != selectedId) {
            listOf(selectedId) + point.ids.take(3).filter { it != selectedId }.take(2)
        } else point.ids.take(3)
        for (index in shown.indices.reversed()) {
            HistoryGlyph(
                history = history,
                id = shown[index],
                selected = selected && index == 0,
                compact = compact,
                isError = point.isError,
                interaction = interaction.takeIf { index == 0 },
                modifier = Modifier.offset(x = 5.dp * index - 2.5.dp * (shown.size - 1)),
            )
        }
        if (history.current in point.ids) {
            val color = if (point.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            Spacer(Modifier.align(Alignment.BottomCenter).size(4.dp).background(color, CircleShape))
        }
    }
}

private data class NodeColors(val fill: Color, val text: Color, val stroke: Color = fill)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HistoryGlyph(
    history: GameHistory,
    id: Int,
    selected: Boolean,
    compact: Boolean,
    isError: Boolean,
    interaction: MutableInteractionSource?,
    modifier: Modifier,
) {
    val edits = history.node(id)?.edits.orEmpty()
    val kind = edits.firstOrNull()?.kind
    val theme = MaterialTheme.colorScheme
    val polygon = when (id) {
        in history.position.branchPoints -> MaterialShapes.Cookie4Sided
        in history.position.bookmarks -> MaterialShapes.Ghostish
        else -> null
    }
    val colors = when {
        isError && kind?.isCandidate == true && polygon == null && id !in history.position.errors ->
            NodeColors(theme.errorContainer, theme.onErrorContainer, theme.error)
        isError -> NodeColors(theme.error, theme.onError)
        polygon != null -> NodeColors(Color(0xFFFFCB47), Color(0xFF533C00), Color(0xFF533C00))
        else -> when (kind) {
            EditKind.ADD_DIGIT -> NodeColors(theme.primary, theme.onPrimary)
            EditKind.REMOVE_DIGIT -> NodeColors(theme.tertiary, theme.onTertiary)
            EditKind.ADD_CANDIDATE -> NodeColors(theme.primaryContainer, theme.onPrimaryContainer, theme.primary)
            EditKind.REMOVE_CANDIDATE -> NodeColors(theme.tertiaryContainer, theme.onTertiaryContainer, theme.tertiary)
            null -> NodeColors(theme.surfaceVariant, theme.onSurfaceVariant, theme.outline)
        }
    }
    val materialPath = polygon?.toPath()
    val bounds = remember(polygon) { polygon?.calculateBounds(approximate = false) }
    val diameter = if (polygon == null) nodeDiameter else markedDiameter
    val feedback = if (interaction == null) Modifier else Modifier.indication(
        interaction, ripple(bounded = false, radius = diameter / 2, color = colors.text),
    )
    Box(
        modifier.size(diameter).drawWithCache {
            val borderWidth = 2.dp.toPx()
            val span = size.minDimension - borderWidth
            val path = Path().apply {
                if (materialPath == null || bounds == null) {
                    addOval(Rect(size.center, span / 2f))
                } else {
                    // Fit the actual Bézier extrema, not the control-point bounding box.
                    val scale = span / maxOf(bounds[2] - bounds[0], bounds[3] - bounds[1])
                    addPath(materialPath)
                    transform(Matrix().apply { scale(scale, scale) })
                    translate(size.center - Offset((bounds[0] + bounds[2]) / 2f, (bounds[1] + bounds[3]) / 2f) * scale)
                }
            }
            val gap = if (compact) 1.dp else 2.dp
            val ringWidth = if (compact) 2.dp else 3.dp
            val gapStroke = Stroke(borderWidth + 2 * gap.toPx(), join = StrokeJoin.Round)
            val ringStroke = Stroke(gapStroke.width + 2 * ringWidth.toPx(), join = StrokeJoin.Round)
            val border = Stroke(borderWidth, join = StrokeJoin.Round)
            val drawBody: DrawScope.() -> Unit = {
                if (selected) {
                    drawPath(path, theme.secondary, style = ringStroke)
                    drawPath(path, theme.surfaceContainer, style = gapStroke)
                }
                drawPath(path, colors.fill)
                drawPath(path, colors.stroke, style = border)
            }
            // Some hardware canvases stencil concave paths with a binary edge. A small
            // software canvas resolves coverage at this display's density and caches the result.
            val inset = if (selected) ceil((gap + ringWidth).toPx()).toInt() + 1 else 1
            val badge = if (materialPath == null) null else {
                val image = ImageBitmap(size.width.toInt() + 2 * inset, size.height.toInt() + 2 * inset)
                CanvasDrawScope().draw(this, layoutDirection, Canvas(image), size) {
                    translate(inset.toFloat(), inset.toFloat()) { drawBody() }
                }
                image
            }
            onDrawWithContent {
                if (badge == null) drawBody() else drawImage(badge, topLeft = Offset(-inset.toFloat(), -inset.toFloat()))
                clipPath(path) { this@onDrawWithContent.drawContent() }
            }
        }.then(feedback),
        contentAlignment = Alignment.Center,
    ) {
        val digit = edits.firstOrNull()?.digit?.takeIf { digit -> edits.all { it.digit == digit } }
        if (digit != null) Text(digit.toString(), color = colors.text, style = MaterialTheme.typography.labelSmall)
    }
}

private fun Resources.markDescription(position: HistoryPosition, id: Int, isError: Boolean): String = buildList {
    if (id in position.bookmarks) add(getString(R.string.history_bookmarked))
    if (id in position.branchPoints) add(getString(R.string.history_branch_point))
    if (id in position.errors) add(getString(R.string.history_marked_error))
    else if (isError) add(getString(R.string.history_error_branch))
}.joinToString(" · ")

private fun Resources.moveDetails(node: HistoryNode, notation: CoordinateNotation): List<String> =
    node.edits.groupBy { it.cell to it.kind }.map { (key, edits) ->
        val (cell, kind) = key
        val coordinate = cellCoordinateLabel(CellRef.fromIndex(cell), notation)
        val digits = edits.mapNotNull { it.digit }.joinToString(", ")
        val oldDigit = node.changes.firstOrNull { it.index == cell }?.before?.value ?: 0
        when {
            kind == EditKind.ADD_DIGIT && oldDigit != 0 ->
                getString(R.string.history_replace_digit, coordinate, oldDigit.toString(), digits)
            digits.isEmpty() -> {
                val label = if (kind.isAddition) R.string.history_set_marks else R.string.history_clear_marks
                getString(label, coordinate)
            }
            kind.isCandidate -> {
                val label = if (kind.isAddition) R.plurals.history_add_candidate else R.plurals.history_remove_candidate
                getQuantityString(label, edits.size, coordinate, digits)
            }
            else -> {
                val label = if (kind.isAddition) R.string.history_add_digit else R.string.history_remove_digit
                getString(label, coordinate, digits)
            }
        }
    }
