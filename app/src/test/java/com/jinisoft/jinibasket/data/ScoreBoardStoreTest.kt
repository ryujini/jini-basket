package com.jinisoft.jinibasket.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 폰에 저장되는 1~5위 순위표가 다시 앱을 켜도 남아 있는지 확인합니다. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class ScoreBoardStoreTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(ScoreBoard.PREFS, Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun entry(score: Int, at: Long = 1L, level: Int = 1, victory: Boolean = false) =
        ScoreEntry(score, level, maxCombo = 2, clearedLevels = level - 1, victory = victory, playedAt = at)

    @Test
    fun emptyBoardWhenNothingSaved() {
        assertEquals(emptyList<ScoreEntry>(), ScoreBoard(context).top)
    }

    @Test
    fun recordIsSavedAndSurvivesRestart() {
        val first = entry(100, at = 10L, level = 4)
        val board = ScoreBoard(context)
        assertEquals(1, board.record(first))

        // 앱을 다시 켠 것처럼 새 객체로 읽어도 남아 있어야 합니다.
        val reopened = ScoreBoard(context)
        assertEquals(listOf(first), reopened.top)
    }

    @Test
    fun onlyBestFiveAreKept() {
        val board = ScoreBoard(context)
        val ranks = mutableListOf<Int?>()
        // 점점 낮은 점수: 처음 다섯 판은 들어가고, 그 뒤는 5위 안에 못 듭니다.
        for (score in listOf(70, 60, 50, 40, 30, 20, 10)) {
            ranks += board.record(entry(score, at = score.toLong()))
        }
        assertEquals(listOf(1, 2, 3, 4, 5, null, null), ranks)
        assertEquals(listOf(70, 60, 50, 40, 30), ScoreBoard(context).top.map { it.score })
    }

    @Test
    fun lowScoreDoesNotEnterTheBoard() {
        val board = ScoreBoard(context)
        for (i in listOf(50, 40, 30, 20, 10)) board.record(entry(i, at = i.toLong()))
        assertNull(board.record(entry(5, at = 99L)))
        assertEquals(5, board.top.size)
    }

    @Test
    fun zeroScoreIsNotRecorded() {
        val board = ScoreBoard(context)
        assertNull("아무것도 받지 못한 판은 순위에 남기지 않습니다", board.record(entry(0, at = 1L)))
        assertEquals(emptyList<ScoreEntry>(), board.top)
    }

    @Test
    fun clearWipesTheBoard() {
        val board = ScoreBoard(context)
        board.record(entry(100, at = 1L))
        assertNotNull(ScoreBoard(context).top.firstOrNull())
        board.clear()
        assertEquals(emptyList<ScoreEntry>(), ScoreBoard(context).top)
    }
}
