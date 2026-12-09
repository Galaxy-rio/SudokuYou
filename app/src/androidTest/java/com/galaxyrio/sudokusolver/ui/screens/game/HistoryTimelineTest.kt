package com.galaxyrio.sudokusolver.ui.screens.game

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.galaxyrio.sudokusolver.R
import com.galaxyrio.sudokusolver.data.settings.CoordinateNotation
import com.galaxyrio.sudokusolver.domain.model.BoardEdit
import com.galaxyrio.sudokusolver.domain.model.EditKind
import com.galaxyrio.sudokusolver.domain.model.GameHistory
import com.galaxyrio.sudokusolver.domain.model.HistoryNode
import com.galaxyrio.sudokusolver.domain.model.HistoryPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HistoryTimelineTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val scheme = lightColorScheme()

    @Test
    fun digitsAndCandidatesUseTheirOwnFillAndStrokeInsideTheSelectionRing() {
        show(listOf(EditKind.ADD_DIGIT, EditKind.REMOVE_DIGIT, EditKind.ADD_CANDIDATE, EditKind.REMOVE_CANDIDATE))
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.history_group, 2)).performClick()

        fun checkColors(id: Int, fill: Color, stroke: Color) {
            val image = move(id).captureToImage().toPixelMap()
            fun expect(dx: Float, dy: Float, expected: Color) = with(compose.density) {
                assertEquals("Move $id, offset ($dx, $dy)", expected.toArgb(), image[
                    image.width / 2 + dx.dp.roundToPx(), image.height / 2 + dy.dp.roundToPx(),
                ].toArgb())
            }
            expect(7f, -3f, fill)
            expect(0f, -11f, stroke)
            if (id == 4) {
                expect(0f, -12.5f, scheme.surfaceContainer)
                expect(0f, -14f, scheme.secondary)
            }
        }
        checkColors(1, scheme.primary, scheme.primary)
        checkColors(2, scheme.tertiary, scheme.tertiary)
        checkColors(3, scheme.primaryContainer, scheme.primary)
        checkColors(4, scheme.tertiaryContainer, scheme.tertiary)
    }

    @Test
    fun markedShapesHaveAntialiasedEdgesAndTheFocusRingHasAVisibleGap() {
        show(List(4) { EditKind.ADD_DIGIT }, HistoryPosition(current = 4, bookmarks = setOf(2), branchPoints = setOf(3)))
        val border = Color(0xFF533C00).toArgb()
        val background = scheme.surfaceContainer.toArgb()
        for (id in 2..3) {
            val image = move(id).captureToImage().toPixelMap()
            var minX = image.width
            var maxX = -1
            var blendedEdges = 0
            for (y in 0 until image.height) {
                val row = (0 until image.width).filter { x -> image[x, y].toArgb() == border }
                if (row.isEmpty()) continue
                minX = minOf(minX, row.first())
                maxX = maxOf(maxX, row.last())
                if (y < image.height / 2 - 3) {
                    for (x in listOf(row.first() - 1, row.last() + 1)) {
                        // The outline has no blue. A middle value means partial pixel coverage.
                        if (image[x, y].blue in 0.08f..(scheme.surfaceContainer.blue - 0.08f)) blendedEdges++
                    }
                }
            }
            assertTrue("Shape $id must appear larger than the 24dp digit", maxX - minX >= with(compose.density) { 25.dp.toPx() })
            assertTrue("Shape $id must blend into its background along curved edges", blendedEdges >= 6)
        }
        val selected = move(4).captureToImage().toPixelMap()
        fun colorAboveCenter(dp: Int) = selected[selected.width / 2, selected.height / 2 - with(compose.density) { dp.dp.roundToPx() }].toArgb()
        assertEquals(background, colorAboveCenter(13))
        assertEquals(scheme.secondary.toArgb(), colorAboveCenter(16))
    }

    @Test
    fun longTimelineScrollsToTheCurrentPositionAndKeepsNearbyMovesSelectable() {
        val last = 2500
        show(List(last) { EditKind.ADD_DIGIT })
        move(last).assertIsDisplayed().assertIsSelected()
        move(last - 1).performClick().assertIsSelected()
        move(1).assertDoesNotExist()
    }

    private fun move(id: Int): SemanticsNodeInteraction =
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.history_step, id))

    private fun show(kinds: List<EditKind>, position: HistoryPosition = HistoryPosition(current = kinds.size)) {
        val history = GameHistory(
            nodes = kinds.mapIndexed { index, kind ->
                HistoryNode(index, emptyList(), listOf(BoardEdit(0, kind, 3)), index.toString())
            },
            position = position,
        )
        compose.setContent {
            var selected by remember { mutableIntStateOf(history.current) }
            MaterialTheme(colorScheme = scheme) {
                Box(Modifier.size(280.dp, 180.dp)) {
                    GameHistoryPanel(history, selected, CoordinateNotation.EXCEL) { selected = it }
                }
            }
        }
    }
}
