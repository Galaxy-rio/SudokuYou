package com.galaxyrio.sudokusolver.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.galaxyrio.sudokusolver.data.OfflineGameRepository
import com.galaxyrio.sudokusolver.domain.model.GameHistory
import com.galaxyrio.sudokusolver.domain.model.HistoryMark
import com.galaxyrio.sudokusolver.domain.model.Sudoku
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GameHistoryPersistenceTest {
    @Test
    fun upgradeAndReopenKeepTheBoardBranchesBookmarksAndRedoChoice() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val name = "history-test-${UUID.randomUUID()}"
        val root = Sudoku().toggleCandidate(0, 0, 4)
        val first = root.setCell(0, 1, 4)
        val second = first.toggleCandidate(1, 0, 5)
        val other = root.setCell(0, 2, 8)
        suspend fun withDatabase(block: suspend (AppDatabase) -> Unit) {
            val db = Room.databaseBuilder(context, AppDatabase::class.java, name)
                .addMigrations(AppDatabase.MIGRATION_6_7).build()
            try {
                block(db)
            } finally {
                db.close()
            }
        }

        try {
            // Create a real v6 file using Room's exported schema, including its indexes.
            val schema = instrumentation.context.assets.open("${AppDatabase::class.java.name}/6.json")
                .bufferedReader().use { JSONObject(it.readText()).getJSONObject("database") }
            context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
                val entities = schema.getJSONArray("entities")
                for (index in 0 until entities.length()) {
                    val entity = entities.getJSONObject(index)
                    fun sql(template: String) = db.execSQL(template.replace("\${TABLE_NAME}", entity.getString("tableName")))
                    sql(entity.getString("createSql"))
                    val indices = entity.optJSONArray("indices") ?: continue
                    for (i in 0 until indices.length()) sql(indices.getJSONObject(i).getString("createSql"))
                }
                db.execSQL("INSERT INTO games (id,difficulty,sudoku,timeSpent,lastPlayed) VALUES (1,'EASY',?,13,1)",
                    arrayOf(Converters().fromSudoku(root)))
                db.version = 6
            }
            val oldPosition = requireNotNull(Converters().toHistoryPosition("""{"current":2,"bookmarks":[1],"generation":0}"""))
            assertEquals(setOf(1), oldPosition.bookmarks)
            assertTrue(oldPosition.branchPoints.isEmpty() && oldPosition.errors.isEmpty())
            val branch = GameHistory().record(root, first).record(first, second)
                .moveTo(0).record(root, other).toggleBookmark(2).moveTo(1).moveTo(0)
                .toggleMark(0, HistoryMark.BRANCH_POINT).toggleMark(2, HistoryMark.ERROR)
            withDatabase { db ->
                val repo = OfflineGameRepository(db.gameDao())
                val legacy = requireNotNull(repo.getGame(1))
                assertEquals(root, legacy.sudoku)
                assertEquals(13L, legacy.timeSpentSeconds)
                assertEquals(GameHistory(), legacy.history)
                repo.saveGame(legacy.copy(history = branch))
            }
            withDatabase { db ->
                val repo = OfflineGameRepository(db.gameDao())
                val loaded = requireNotNull(repo.getGame(1))
                val history = loaded.history
                assertEquals(branch, history)
                assertEquals(1, history.redo)
                assertEquals(second, history.boardAt(loaded.sudoku, 2))
                assertEquals(other, history.boardAt(loaded.sudoku, 3))
                repo.saveGame(loaded.copy(sudoku = first, history = history.moveTo(1)))
                assertEquals(2, repo.getGame(1)!!.history.redo)
                assertEquals(3, db.gameDao().lastNode(1)?.nodeId)
                val restarted = history.restart()
                repo.saveGame(loaded.copy(history = restarted.record(root, other), sudoku = other))
                assertEquals(1, db.gameDao().lastNode(1)?.nodeId)
                assertTrue(runCatching { repo.saveGame(loaded) }.isFailure)
                assertEquals(other, repo.getGame(1)!!.sudoku)
                repo.deleteGame(1)
                assertTrue(db.gameDao().historyNodes(1).isEmpty())
            }
        } finally {
            context.deleteDatabase(name)
        }
    }
}
