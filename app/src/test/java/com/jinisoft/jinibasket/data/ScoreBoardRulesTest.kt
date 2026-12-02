package com.jinisoft.jinibasket.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 순위표 규칙(1~5위 유지·정렬·순위 찾기)을 확인합니다. */
class ScoreBoardRulesTest {

    private fun entry(score: Int, at: Long = 0L, level: Int = 1, victory: Boolean = false) =
        ScoreEntry(
            score = score,
            level = level,
            maxCombo = 3,
            clearedLevels = level - 1,
            victory = victory,
            playedAt = at
        )

    @Test
    fun firstRecordBecomesFirstPlace() {
        val first = entry(120, at = 1_000L)
        val board = ScoreBoardRules.insert(emptyList(), first)
        assertEquals(listOf(first), board)
        assertEquals(1, ScoreBoardRules.rankOf(board, first))
    }

    @Test
    fun boardIsSortedByScoreAndKeepsOnlyFive() {
        var board = emptyList<ScoreEntry>()
        val all = mutableListOf<ScoreEntry>()
        for (i in 1..7) {
            val e = entry(i * 10, at = i.toLong() * 1_000L)
            all += e
            board = ScoreBoardRules.insert(board, e)
        }
        assertEquals(ScoreBoardRules.SIZE, board.size)
        assertEquals(listOf(70, 60, 50, 40, 30), board.map { it.score })
        assertNull("6·7위 기록은 남지 않습니다", ScoreBoardRules.rankOf(board, all[0]))
        assertEquals(5, ScoreBoardRules.rankOf(board, all[2])) // 30점
    }

    @Test
    fun sameScoreKeepsTheEarlierRecordFirst() {
        val earlier = entry(50, at = 1_000L)
        val later = entry(50, at = 5_000L)
        val board = ScoreBoardRules.insert(ScoreBoardRules.insert(emptyList(), later), earlier)
        assertEquals(listOf(earlier, later), board)
        assertEquals(1, ScoreBoardRules.rankOf(board, earlier))
        assertEquals(2, ScoreBoardRules.rankOf(board, later))
    }

    @Test
    fun rankOfFindsTheExactRunNotJustTheSameNumbers() {
        val earlier = entry(50, at = 1_000L)
        val later = entry(50, at = 1_000L) // 점수도 시각도 같은 다른 판
        val board = ScoreBoardRules.insert(ScoreBoardRules.insert(emptyList(), earlier), later)
        assertEquals(1, ScoreBoardRules.rankOf(board, earlier))
        assertEquals(2, ScoreBoardRules.rankOf(board, later))
    }

    @Test
    fun betterScorePushesTheOldestOut() {
        var board = emptyList<ScoreEntry>()
        for (i in listOf(10, 20, 30, 40, 50)) {
            board = ScoreBoardRules.insert(board, entry(i, at = i.toLong()))
        }
        val low = entry(5, at = 99L)
        board = ScoreBoardRules.insert(board, low)
        assertNull("가장 낮은 점수는 5위 안에 들지 못합니다", ScoreBoardRules.rankOf(board, low))

        val top = entry(999, at = 100L, level = 20, victory = true)
        board = ScoreBoardRules.insert(board, top)
        assertEquals(1, ScoreBoardRules.rankOf(board, top))
        assertEquals(listOf(999, 50, 40, 30, 20), board.map { it.score })
        assertEquals(20, board.first().level)
        assertEquals(true, board.first().victory)
    }

    @Test
    fun jsonRoundTripKeepsEverything() {
        val list = listOf(
            entry(123, at = 1_700_000_000_000L, level = 7, victory = false),
            entry(456, at = 1_700_000_100_000L, level = 20, victory = true)
        )
        val json = ScoreBoard.Companion.toJson(list)
        // 읽을 때는 점수 높은 순서로 정렬됩니다.
        assertEquals(list.sortedByDescending { it.score }, ScoreBoard.Companion.fromJson(json))
    }

    @Test
    fun brokenJsonDoesNotCrash() {
        assertEquals(emptyList<ScoreEntry>(), ScoreBoard.Companion.fromJson("이건 JSON 이 아니에요"))
        assertEquals(emptyList<ScoreEntry>(), ScoreBoard.Companion.fromJson("[{\"level\":3}]"))
    }

    @Test
    fun jsonIsSortedAndCappedWhenRead() {
        val json = (1..8).joinToString(prefix = "[", postfix = "]") { i ->
            "{\"score\":${i * 10},\"level\":1,\"combo\":0,\"cleared\":0,\"victory\":false,\"at\":$i}"
        }
        val board = ScoreBoard.Companion.fromJson(json)
        assertEquals(5, board.size)
        assertEquals(listOf(80, 70, 60, 50, 40), board.map { it.score })
    }
}
