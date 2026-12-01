package com.jinisoft.jinibasket.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * 사람 대신 완벽하게 받는 로봇으로 3분을 돌려, 판이 실제로 굴러가는지 확인합니다.
 * (자동 스폰·속도·피버·난이도가 함께 움직이는지 보는 통합 검사)
 */
class PlaythroughTest {

    private data class Result(
        val score: Int,
        val caught: Int,
        val hearts: Int,
        val fevers: Int,
        val misses: Int,
        val difficulty: Float
    )

    private fun play(seed: Int, seconds: Int): Result {
        val engine = GameEngine(Random(seed), autoSpawn = true)
        engine.start()
        var fevers = 0
        val frame = 1f / 60f
        repeat(60 * seconds) {
            val next = engine.crops
                .filter { it.progress > 0.05f }
                .maxByOrNull { it.progress }
            if (next != null) {
                engine.selectSize(next.kind.size)
                engine.moveBasket(next.lane)
            }
            engine.update(frame)
            for (e in engine.drainEvents()) {
                if (e is GameEvent.FeverStarted) fevers++
            }
        }
        return Result(engine.score, engine.caught, engine.hearts, fevers, engine.totalMisses, engine.difficulty())
    }

    @Test
    fun perfectPlayerKeepsHeartsAndScoresWell() {
        val result = play(seed = 2, seconds = 120)
        assertEquals("완벽하게 받는 로봇은 하트를 잃지 않아야 합니다", GameEngine.START_HEARTS, result.hearts)
        assertTrue("2분에 400점 이상은 나와야 합니다 (실제 ${result.score})", result.score >= 400)
        assertTrue("2분에 피버가 두 번 이상 와야 합니다 (실제 ${result.fevers})", result.fevers >= 2)
        assertTrue(result.caught >= 80)
    }

    @Test
    fun gameSlowsDownEnoughToBePlayable() {
        val result = play(seed = 3, seconds = 180)
        // 3분 동안 받는 작물이 너무 많으면 사람이 따라갈 수 없습니다.
        assertTrue("3분에 받는 작물이 240개를 넘으면 너무 빠릅니다 (실제 ${result.caught})", result.caught <= 240)
        assertTrue("3분에 90개보다 적으면 너무 느립니다 (실제 ${result.caught})", result.caught >= 90)
        assertTrue("난이도는 상한(1.75)을 넘지 않아야 합니다 (실제 ${result.difficulty})", result.difficulty <= 1.751f)
        assertTrue("완벽한 로봇도 3분에 2개 넘게 놓치면 안 됩니다 (실제 ${result.misses})", result.misses <= 2)
    }

    @Test
    fun humanMissingSomeCropsStillSeesGameOver() {
        // 아무것도 하지 않는 플레이어는 첫 몇 개에서 하트를 모두 잃고 게임오버가 됩니다.
        val engine = GameEngine(Random(9), autoSpawn = true)
        engine.start()
        var frames = 0
        while (engine.isRunning && frames < 60 * 60) {
            engine.update(1f / 60f)
            engine.drainEvents()
            frames++
        }
        assertTrue("1분 안에 게임오버가 되어야 합니다", engine.isGameOver)
        assertEquals(0, engine.hearts)
        assertTrue("게임오버까지 3개 이상 놓칩니다", engine.totalMisses >= 3)
    }
}
