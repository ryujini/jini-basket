package com.jinisoft.jinibasket.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * 레벨 진행: 목표 점수 달성 → LEVEL CLEAR → 다음 레벨, 20레벨 클리어 → 전체 클리어.
 * 레벨 클리어 동안 판이 멈추는지, 남은 점수가 이월되는지, 하트를 돌려받는지도 함께 봅니다.
 */
class LevelProgressTest {

    private fun newGame(): GameEngine = GameEngine(Random(11), autoSpawn = false).apply { start() }

    private fun GameEngine.advance(seconds: Float) {
        var left = seconds
        while (left > 0f) {
            val dt = if (left < 0.02f) left else 0.02f
            update(dt)
            left -= dt
        }
    }

    /** 조건이 참이 될 때까지(또는 max 초까지) 조금씩 진행합니다. */
    private fun GameEngine.advanceUntil(maxSeconds: Float, predicate: () -> Boolean) {
        var t = 0f
        while (t < maxSeconds && !predicate()) {
            update(0.02f)
            t += 0.02f
        }
    }

    private fun GameEngine.catchChestnut(side: Side = Side.LEFT, top: Boolean = true) {
        selectSize(side, CropKind.CHESTNUT.size)
        moveBasket(side, Lane.of(side, top))
        spawnCrop(CropKind.CHESTNUT, Lane.of(side, top))
        advance(5f)
    }

    @Test
    fun startsAtLevelOneWithZeroProgress() {
        val engine = newGame()
        assertEquals(1, engine.level)
        assertEquals(0, engine.levelScore)
        assertEquals(Levels.of(1).targetScore, engine.levelTarget)
        assertEquals(0, engine.clearedLevels)
        assertEquals(0f, engine.levelProgress(), 0.001f)
        assertFalse(engine.isLevelClearing)
        assertFalse(engine.isVictory)
    }

    @Test
    fun reachingTargetClearsLevelAndStartsNext() {
        val engine = newGame()
        engine.drainEvents()
        repeat(3) { engine.catchChestnut() } // 5+5+5 = 15 = 레벨 1 목표
        assertEquals(15, engine.score)
        assertEquals(2, engine.level)
        assertEquals(1, engine.clearedLevels)
        assertEquals(0, engine.levelScore)
        assertEquals(Levels.of(2).targetScore, engine.levelTarget)

        val events = engine.drainEvents()
        val cleared = events.filterIsInstance<GameEvent.LevelCleared>()
        assertEquals(1, cleared.size)
        assertEquals(1, cleared[0].level)
        assertEquals(15, cleared[0].totalScore)
        assertTrue(events.filterIsInstance<GameEvent.LevelStarted>().any { it.level == 2 })
    }

    @Test
    fun leftoverPointsCarryIntoTheNextLevel() {
        val engine = newGame()
        // 감자 3점 + 밤 5점 × 3 = 18점 → 목표 15를 3점 넘겨 클리어
        engine.selectSize(Side.LEFT, CropKind.POTATO.size)
        engine.moveBasket(Side.LEFT, Lane.TOP_LEFT)
        engine.spawnCrop(CropKind.POTATO, Lane.TOP_LEFT)
        engine.advance(5f)
        repeat(3) { engine.catchChestnut() }

        assertEquals(18, engine.score)
        assertEquals(2, engine.level)
        assertEquals(3, engine.levelScore)
    }

    @Test
    fun playFreezesDuringClearCelebration() {
        val engine = newGame()
        engine.catchChestnut()
        engine.catchChestnut() // 10점
        engine.spawnCrop(CropKind.CHESTNUT, Lane.TOP_LEFT)
        engine.advanceUntil(4f) { engine.score >= 15 }
        assertTrue("목표를 채우면 클리어 연출이 시작되어야 합니다", engine.isLevelClearing)
        assertEquals(2, engine.level)

        val waiting = engine.spawnCrop(CropKind.POTATO, Lane.BOTTOM_LEFT)
        engine.advance(0.5f)
        assertEquals("연출 중에는 작물이 멈춰 있어야 합니다", 0f, waiting.progress, 0.0001f)

        engine.advance(GameEngine.LEVEL_CLEAR_PAUSE)
        assertFalse(engine.isLevelClearing)
        assertTrue("연출이 끝나면 다시 내려와야 합니다", waiting.progress > 0f)
    }

    @Test
    fun heartComesBackOnLevelClear() {
        val engine = newGame()
        engine.spawnCrop(CropKind.POTATO, Lane.TOP_LEFT) // 바구니 없음 → 하트 -1
        engine.advance(5f)
        assertEquals(GameEngine.START_HEARTS - 1, engine.hearts)

        repeat(3) { engine.catchChestnut() }
        assertEquals(2, engine.level)
        assertEquals("레벨을 깨면 하트를 1개 돌려받습니다", GameEngine.START_HEARTS, engine.hearts)
    }

    @Test
    fun heartBonusNeverGoesOverThree() {
        val engine = newGame()
        repeat(3) { engine.catchChestnut() }
        assertEquals(GameEngine.START_HEARTS, engine.hearts)
        val cleared = engine.drainEvents().filterIsInstance<GameEvent.LevelCleared>().first()
        assertFalse("가득 찬 하트는 더 늘지 않습니다", cleared.heartBonus)
    }

    @Test
    fun twentyLevelsCanBeClearedInOneRun() {
        val engine = newGame()
        var guard = 0
        while (!engine.isVictory && guard < 400) {
            val side = if (guard % 2 == 0) Side.LEFT else Side.RIGHT
            val top = guard % 3 != 0
            engine.selectSize(side, CropKind.CHESTNUT.size)
            engine.moveBasket(side, Lane.of(side, top))
            engine.spawnCrop(CropKind.CHESTNUT, Lane.of(side, top))
            engine.advance(5f)
            guard++
        }

        assertTrue("레벨 20까지 깰 수 있어야 합니다 (닿은 레벨 ${engine.level})", engine.isVictory)
        assertEquals(Levels.MAX_LEVEL, engine.level)
        assertEquals(Levels.MAX_LEVEL, engine.clearedLevels)
        assertEquals(GameEngine.START_HEARTS, engine.hearts)
        assertTrue(engine.isGameOver)
        assertFalse(engine.isRunning)
        assertTrue(
            "총점은 20레벨 목표 합계 이상이어야 합니다 (실제 ${engine.score})",
            engine.score >= Levels.all.sumOf { it.targetScore }
        )
    }

    @Test
    fun victoryEventIsEmittedOnceAtLevelTwenty() {
        val engine = newGame()
        var guard = 0
        while (!engine.isVictory && guard < 400) {
            engine.selectSize(Side.LEFT, CropKind.CHESTNUT.size)
            engine.moveBasket(Side.LEFT, Lane.TOP_LEFT)
            engine.spawnCrop(CropKind.CHESTNUT, Lane.TOP_LEFT)
            engine.advance(5f)
            guard++
        }
        val events = engine.drainEvents()
        assertEquals(1, events.count { it is GameEvent.Victory })
        val victory = events.filterIsInstance<GameEvent.Victory>().first()
        assertEquals(Levels.MAX_LEVEL, victory.maxLevel)
        assertEquals(engine.score, victory.totalScore)
        // 20레벨 클리어도 한 번 기록됩니다.
        assertEquals(1, events.count { it is GameEvent.LevelCleared && it.level == 20 })
        assertEquals(0, events.count { it is GameEvent.GameOver })
    }

    @Test
    fun levelProgressIsAFractionOfTheTarget() {
        val engine = newGame()
        engine.selectSize(Side.LEFT, CropKind.POTATO.size)
        engine.moveBasket(Side.LEFT, Lane.TOP_LEFT)
        engine.spawnCrop(CropKind.POTATO, Lane.TOP_LEFT)
        engine.advance(5f)
        assertEquals(3f / 15f, engine.levelProgress(), 0.0001f)
    }

    @Test
    fun progressIsClampedToFullBar() {
        val engine = newGame()
        repeat(3) { engine.catchChestnut() }
        // 클리어 직후 다음 레벨은 0부터 다시 시작합니다.
        assertTrue(engine.levelProgress() in 0f..1f)
    }
}
