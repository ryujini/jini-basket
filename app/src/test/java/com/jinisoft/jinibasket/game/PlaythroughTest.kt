package com.jinisoft.jinibasket.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * 사람 대신 양손으로 완벽하게 받는 로봇을 돌려, 판이 실제로 굴러가는지 확인합니다.
 * 자동 스폰·속도·피버·레벨 진행이 함께 움직이는지 보는 통합 검사입니다.
 */
class PlaythroughTest {

    private data class Result(
        val score: Int,
        val caught: Int,
        val hearts: Int,
        val fevers: Int,
        val misses: Int,
        val level: Int,
        val clearedLevels: Int,
        val victory: Boolean,
        val closedLandingGaps: Int
    )

    /**
     * 양쪽 바구니를 따로 움직이는 로봇. 각 쪽에서 가장 급한 작물에 그 쪽 바구니를 맞춥니다.
     * `checkFairness` 를 켜면 같은 쪽에 작물이 너무 가까이 연달아 떨어지는지(= 받을 수 없는 배치)를 셉니다.
     */
    private fun play(seed: Int, seconds: Int, checkFairness: Boolean = false): Result {
        val engine = GameEngine(Random(seed), autoSpawn = true)
        engine.start()
        var fevers = 0
        var frames = 0
        var closedGaps = 0
        val lastLanding = mutableMapOf<Side, Float>()

        /** 실제로 받침선에 닿은 시각을 기록해, 같은 쪽 앞 작물과 1초 안쪽이면 셉니다. */
        fun land(lane: Lane, at: Float) {
            val previous = lastLanding[lane.side]
            if (previous != null && at - previous < 1.0f) closedGaps++
            lastLanding[lane.side] = at
        }

        while (frames < 60 * seconds && engine.isRunning) {
            for (side in Side.entries) {
                val next = engine.crops
                    .filter { it.lane.side == side && it.progress > 0.02f }
                    .maxByOrNull { it.progress }
                if (next != null) {
                    engine.selectSize(side, next.kind.size)
                    engine.moveBasket(side, next.lane)
                }
            }
            engine.update(1f / 60f)
            for (event in engine.drainEvents()) {
                when (event) {
                    is GameEvent.FeverStarted -> fevers++
                    is GameEvent.Caught -> if (checkFairness) land(event.lane, engine.elapsed)
                    is GameEvent.Missed -> if (checkFairness) land(event.lane, engine.elapsed)
                    else -> Unit
                }
            }
            frames++
        }
        return Result(
            score = engine.score,
            caught = engine.caught,
            hearts = engine.hearts,
            fevers = fevers,
            misses = engine.totalMisses,
            level = engine.level,
            clearedLevels = engine.clearedLevels,
            victory = engine.isVictory,
            closedLandingGaps = closedGaps
        )
    }

    @Test
    fun perfectTwoHandedPlayerKeepsHeartsAndLevelsUp() {
        val result = play(seed = 2, seconds = 120)
        assertEquals("완벽하게 받는 로봇은 하트를 잃지 않아야 합니다", GameEngine.START_HEARTS, result.hearts)
        assertEquals("받을 수 있는 작물은 모두 받아야 합니다", 0, result.misses)
        assertTrue("2분에 레벨 3 이상은 가야 합니다 (실제 LV.${result.level})", result.level >= 3)
        assertTrue("2분에 100점 이상은 나와야 합니다 (실제 ${result.score})", result.score >= 100)
        assertTrue("2분에 피버가 한 번 이상 와야 합니다 (실제 ${result.fevers})", result.fevers >= 1)
    }

    @Test
    fun neverDropsTwoCropsTooCloseOnOneSide() {
        // 한쪽 바구니는 한 레인만 지킬 수 있으므로, 같은 쪽에 1초 안에 두 개가 떨어지면
        // 사람은 받을 수 없습니다. 스폰이 그런 배치를 만들지 않는지 3분간 확인합니다.
        val result = play(seed = 3, seconds = 180, checkFairness = true)
        assertEquals("같은 쪽에 너무 가까운 작물이 떨어지면 안 됩니다", 0, result.closedLandingGaps)
        assertEquals("공정한 배치라면 로봇은 하나도 놓치지 않습니다", 0, result.misses)
    }

    @Test
    fun gameGetsBusierAsLevelsGoUp() {
        val first = play(seed = 5, seconds = 40)
        val later = play(seed = 5, seconds = 180)
        assertTrue(
            "레벨이 오르면 같은 시간에 더 많은 작물을 받아야 합니다 (${first.caught} → ${later.caught})",
            later.caught > first.caught
        )
        assertTrue("레벨이 오르면 목표 점수도 커집니다", Levels.of(later.level).targetScore > Levels.of(1).targetScore)
    }

    @Test
    fun twentyLevelsAreClearableByAPerfectPlayer() {
        val result = play(seed = 7, seconds = 900)
        assertTrue("완벽한 플레이로 레벨 20까지 깰 수 있어야 합니다 (LV.${result.level})", result.victory)
        assertEquals(Levels.MAX_LEVEL, result.clearedLevels)
        assertEquals(0, result.misses)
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
        assertEquals("레벨 1에서 끝납니다", 1, engine.level)
    }
}
