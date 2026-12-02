package com.jinisoft.jinibasket.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * 두 바구니 규칙·크기 매칭·점수/피버(×2, 30초)·하트 차감을 검증합니다.
 * 자동 스폰을 끄고 작물을 하나씩 직접 떨어뜨려 정확한 조건에서 확인합니다.
 */
class GameEngineTest {

    private fun newGame(): GameEngine {
        val engine = GameEngine(random = Random(7), autoSpawn = false)
        engine.start()
        return engine
    }

    /** 초 단위로 게임 시간을 흘려보냅니다(프레임 20ms). */
    private fun GameEngine.advance(seconds: Float) {
        var left = seconds
        val step = 0.02f
        while (left > 0f) {
            val dt = if (left < step) left else step
            update(dt)
            left -= dt
        }
    }

    /** 작물 하나를 그 쪽 바구니 위치/크기를 맞춰 받습니다. */
    private fun GameEngine.dropAndCatch(
        kind: CropKind,
        side: Side = Side.LEFT,
        top: Boolean = true,
        neon: Boolean = false,
        basketSide: Side = side
    ) {
        selectSize(basketSide, kind.size)
        moveBasket(basketSide, Lane.of(basketSide, top))
        spawnCrop(kind, Lane.of(side, top), neon)
        advance(5f)
    }

    // ---------------------------------------------------------------- 크기 매칭

    @Test
    fun matchingLaneAndSizeCatchesCrop() {
        val engine = newGame()
        engine.dropAndCatch(CropKind.POTATO, Side.LEFT, top = true)

        assertEquals(3, engine.score)
        assertEquals(1, engine.caught)
        assertEquals(GameEngine.START_HEARTS, engine.hearts)
        assertTrue(engine.crops.isEmpty())
    }

    @Test
    fun sameLaneButWrongSizeBounces() {
        val engine = newGame()
        engine.moveBasket(Side.RIGHT, Lane.TOP_RIGHT)
        engine.selectSize(Side.RIGHT, BasketSize.MEDIUM)
        engine.spawnCrop(CropKind.WATERMELON, Lane.TOP_RIGHT) // 대 바구니가 필요
        engine.advance(5f)

        assertEquals(0, engine.score)
        assertEquals(0, engine.caught)
        assertEquals(GameEngine.START_HEARTS - 1, engine.hearts)
    }

    @Test
    fun wrongLaneMissesEvenWithRightSize() {
        val engine = newGame()
        engine.moveBasket(Side.LEFT, Lane.BOTTOM_LEFT)
        engine.selectSize(Side.LEFT, CropKind.CHESTNUT.size)
        engine.spawnCrop(CropKind.CHESTNUT, Lane.TOP_LEFT) // 같은 쪽, 다른 레인
        engine.advance(5f)

        assertEquals(0, engine.caught)
        assertEquals(GameEngine.START_HEARTS - 1, engine.hearts)
    }

    @Test
    fun noBasketAtAllLosesHeart() {
        val engine = newGame()
        assertNull(engine.basketLane(Side.LEFT))
        assertNull(engine.basketLane(Side.RIGHT))
        engine.spawnCrop(CropKind.KOREAN_MELON, Lane.BOTTOM_RIGHT)
        engine.advance(5f)

        assertEquals(GameEngine.START_HEARTS - 1, engine.hearts)
        assertEquals(0, engine.score)
    }

    @Test
    fun missReasonIsReported() {
        val engine = newGame()
        engine.spawnCrop(CropKind.POTATO, Lane.TOP_LEFT)
        engine.advance(5f)
        val miss = engine.drainEvents().filterIsInstance<GameEvent.Missed>().single()
        assertEquals(MissReason.NO_BASKET, miss.reason)

        engine.moveBasket(Side.LEFT, Lane.TOP_LEFT)
        engine.selectSize(Side.LEFT, BasketSize.SMALL)
        engine.spawnCrop(CropKind.POTATO, Lane.TOP_LEFT)
        engine.advance(5f)
        val wrongSize = engine.drainEvents().filterIsInstance<GameEvent.Missed>().single()
        assertEquals(MissReason.WRONG_SIZE, wrongSize.reason)
    }

    @Test
    fun eachSizeMatchesOnlyItsCrops() {
        assertEquals(BasketSize.LARGE, CropKind.WATERMELON.size)
        assertEquals(BasketSize.LARGE, CropKind.KOREAN_MELON.size)
        assertEquals(
            setOf(CropKind.POTATO, CropKind.SWEET_POTATO, CropKind.PEAR, CropKind.PEACH, CropKind.COCONUT),
            CropKind.bySize[BasketSize.MEDIUM]!!.toSet()
        )
        assertEquals(
            setOf(CropKind.CHESTNUT, CropKind.GRAPE, CropKind.CHERRY, CropKind.PLUM, CropKind.TANGERINE, CropKind.APPLE),
            CropKind.bySize[BasketSize.SMALL]!!.toSet()
        )
    }

    // ---------------------------------------------------------------- 두 바구니 독립

    @Test
    fun bothBasketsCatchAtTheSameMoment() {
        val engine = newGame()
        engine.selectSize(Side.LEFT, BasketSize.MEDIUM)
        engine.selectSize(Side.RIGHT, BasketSize.MEDIUM)
        engine.moveBasket(Side.LEFT, Lane.TOP_LEFT)
        engine.moveBasket(Side.RIGHT, Lane.BOTTOM_RIGHT)
        engine.spawnCrop(CropKind.POTATO, Lane.TOP_LEFT)
        engine.spawnCrop(CropKind.SWEET_POTATO, Lane.BOTTOM_RIGHT)
        engine.advance(5f)

        assertEquals(6, engine.score) // 3 + 3
        assertEquals(2, engine.caught)
        assertEquals(GameEngine.START_HEARTS, engine.hearts)
        assertEquals(2, engine.combo)
    }

    @Test
    fun leftBasketDoesNotCatchRightLane() {
        val engine = newGame()
        engine.selectSize(Side.LEFT, BasketSize.MEDIUM)
        engine.moveBasket(Side.LEFT, Lane.TOP_LEFT)
        engine.spawnCrop(CropKind.POTATO, Lane.TOP_RIGHT) // 오른쪽 바구니가 없음
        engine.advance(5f)

        assertEquals(0, engine.caught)
        assertEquals(GameEngine.START_HEARTS - 1, engine.hearts)
        val miss = engine.drainEvents().filterIsInstance<GameEvent.Missed>().single()
        assertEquals(MissReason.NO_BASKET, miss.reason)
        assertEquals(Side.RIGHT, miss.lane.side)
    }

    @Test
    fun sizesAreIndependentPerBasket() {
        val engine = newGame()
        engine.selectSize(Side.LEFT, BasketSize.SMALL)
        assertEquals(BasketSize.SMALL, engine.basketSize(Side.LEFT))
        assertEquals(BasketSize.MEDIUM, engine.basketSize(Side.RIGHT))

        engine.selectSize(Side.RIGHT, BasketSize.LARGE)
        engine.selectSize(Side.RIGHT, BasketSize.LARGE) // 같은 값은 이벤트 없음
        assertEquals(BasketSize.LARGE, engine.basketSize(Side.RIGHT))
        assertEquals(BasketSize.SMALL, engine.basketSize(Side.LEFT))

        val changes = engine.drainEvents().filterIsInstance<GameEvent.SizeChanged>()
        assertEquals(2, changes.size)
        assertEquals(Side.LEFT, changes[0].side)
        assertEquals(Side.RIGHT, changes[1].side)
    }

    @Test
    fun movingOneBasketLeavesTheOtherAlone() {
        val engine = newGame()
        engine.moveBasket(Side.LEFT, Lane.TOP_LEFT)
        engine.moveBasket(Side.RIGHT, Lane.BOTTOM_RIGHT)
        assertEquals(Lane.TOP_LEFT, engine.basketLane(Side.LEFT))
        assertEquals(Lane.BOTTOM_RIGHT, engine.basketLane(Side.RIGHT))

        // 왼쪽을 반대 레인으로 옮겨도 오른쪽은 그대로
        engine.moveBasket(Side.LEFT, Lane.BOTTOM_LEFT)
        assertEquals(Lane.BOTTOM_LEFT, engine.basketLane(Side.LEFT))
        assertEquals(Lane.BOTTOM_RIGHT, engine.basketLane(Side.RIGHT))
    }

    @Test
    fun movingBasketIgnoresTheOtherSideLane() {
        val engine = newGame()
        engine.moveBasket(Side.LEFT, Lane.TOP_RIGHT) // 왼쪽 바구니로 오른쪽 레인은 못 감
        assertNull(engine.basketLane(Side.LEFT))
        assertEquals(0, engine.totalMoves)
    }

    // ---------------------------------------------------------------- 터치

    @Test
    fun touchOnLeftHalfMovesOnlyLeftBasket() {
        val engine = newGame()
        engine.touch(0.2f, 0.2f) // 왼쪽 위
        assertEquals(Lane.TOP_LEFT, engine.basketLane(Side.LEFT))
        assertNull(engine.basketLane(Side.RIGHT))

        engine.touch(0.8f, 0.8f) // 오른쪽 아래
        assertEquals(Lane.BOTTOM_RIGHT, engine.basketLane(Side.RIGHT))
        assertEquals(Lane.TOP_LEFT, engine.basketLane(Side.LEFT))
    }

    @Test
    fun touchOnEachHalfAtOnceWorksLikeTwoFingers() {
        val engine = newGame()
        // 두 손가락이 동시에: 왼쪽 아래, 오른쪽 위
        engine.touch(0.1f, 0.9f)
        engine.touch(0.9f, 0.1f)
        assertEquals(Lane.BOTTOM_LEFT, engine.basketLane(Side.LEFT))
        assertEquals(Lane.TOP_RIGHT, engine.basketLane(Side.RIGHT))
        assertEquals(2, engine.totalMoves)
    }

    // ---------------------------------------------------------------- 점수

    @Test
    fun pointsFollowCropTable() {
        val engine = newGame()
        engine.dropAndCatch(CropKind.WATERMELON, Side.LEFT, top = true) // 1점
        assertEquals(1, engine.score)
        engine.dropAndCatch(CropKind.POTATO, Side.RIGHT, top = true) // 3점
        assertEquals(4, engine.score)
        engine.dropAndCatch(CropKind.SWEET_POTATO, Side.LEFT, top = false)
        assertEquals(7, engine.score)
        engine.dropAndCatch(CropKind.KOREAN_MELON, Side.RIGHT, top = false) // 참외도 대 바구니 = 1점
        assertEquals(8, engine.score)
        engine.dropAndCatch(CropKind.PEAR, Side.LEFT, top = true) // 3점
        assertEquals(11, engine.score)
        engine.dropAndCatch(CropKind.CHESTNUT, Side.LEFT, top = true) // 5점
        assertEquals(16, engine.score)
        assertEquals(6, engine.caught)
    }

    // ---------------------------------------------------------------- 피버

    @Test
    fun feverStartsOnThirdNeonCatch() {
        val engine = newGame()
        engine.dropAndCatch(CropKind.POTATO, Side.LEFT, top = true, neon = true)
        engine.dropAndCatch(CropKind.POTATO, Side.RIGHT, top = true, neon = true)
        assertEquals(2, engine.neonCollected)
        assertFalse(engine.isFeverActive)

        engine.dropAndCatch(CropKind.POTATO, Side.LEFT, top = true, neon = true)
        assertTrue(engine.isFeverActive)
        assertTrue(
            "피버는 30초이고, 받은 뒤 남은 시간만큼만 줄어 있어야 합니다",
            engine.feverRemaining > GameEngine.FEVER_SECONDS - 5.1f
        )
        assertTrue(engine.feverRemaining <= GameEngine.FEVER_SECONDS)
        assertEquals(0, engine.neonCollected) // 다음 피버를 위해 초기화
    }

    @Test
    fun feverDoublesEveryPoint() {
        val engine = newGame()
        engine.dropAndCatch(CropKind.POTATO, Side.LEFT, top = true, neon = true)
        engine.dropAndCatch(CropKind.POTATO, Side.RIGHT, top = true, neon = true)
        engine.dropAndCatch(CropKind.POTATO, Side.LEFT, top = true, neon = true) // 9점, 피버 시작
        val before = engine.score
        assertEquals(9, before)

        engine.dropAndCatch(CropKind.CHESTNUT, Side.RIGHT, top = true) // 5 × 2 = 10
        assertEquals(before + 10, engine.score)

        engine.dropAndCatch(CropKind.WATERMELON, Side.LEFT, top = false) // 1 × 2 = 2
        assertEquals(before + 12, engine.score)
    }

    @Test
    fun feverLastsThirtySecondsThenExpires() {
        val engine = newGame()
        engine.dropAndCatch(CropKind.POTATO, Side.LEFT, top = true, neon = true)
        engine.dropAndCatch(CropKind.POTATO, Side.RIGHT, top = true, neon = true)
        engine.dropAndCatch(CropKind.POTATO, Side.LEFT, top = true, neon = true)
        assertTrue(engine.isFeverActive)
        val remaining = engine.feverRemaining
        assertTrue(remaining <= GameEngine.FEVER_SECONDS)

        engine.advance(remaining - 0.2f)
        assertTrue("피버 30초가 끝나기 전에는 아직 피버여야 합니다", engine.isFeverActive)

        engine.advance(0.3f)
        assertFalse("피버 30초가 지나면 피버가 끝나야 합니다", engine.isFeverActive)

        val scoreBefore = engine.score
        engine.dropAndCatch(CropKind.CHESTNUT, Side.RIGHT, top = false) // 다시 5점
        assertEquals(scoreBefore + 5, engine.score)
    }

    @Test
    fun feverEndEventIsEmitted() {
        val engine = newGame()
        engine.dropAndCatch(CropKind.POTATO, Side.LEFT, top = true, neon = true)
        engine.dropAndCatch(CropKind.POTATO, Side.RIGHT, top = true, neon = true)
        engine.dropAndCatch(CropKind.POTATO, Side.LEFT, top = true, neon = true)
        engine.drainEvents()
        engine.advance(31f)
        assertTrue(engine.drainEvents().any { it is GameEvent.FeverEnded })
    }

    @Test
    fun neonDuringFeverDoesNotStackTowardNextFever() {
        val engine = newGame()
        engine.dropAndCatch(CropKind.POTATO, Side.LEFT, top = true, neon = true)
        engine.dropAndCatch(CropKind.POTATO, Side.RIGHT, top = true, neon = true)
        engine.dropAndCatch(CropKind.POTATO, Side.LEFT, top = true, neon = true)
        assertTrue(engine.isFeverActive)

        engine.dropAndCatch(CropKind.POTATO, Side.RIGHT, top = true, neon = true)
        assertEquals(0, engine.neonCollected)
        assertTrue(engine.isFeverActive)
    }

    @Test
    fun neonCountRestartsAfterFever() {
        val engine = newGame()
        engine.dropAndCatch(CropKind.POTATO, Side.LEFT, top = true, neon = true)
        engine.dropAndCatch(CropKind.POTATO, Side.RIGHT, top = true, neon = true)
        engine.dropAndCatch(CropKind.POTATO, Side.LEFT, top = true, neon = true)
        engine.advance(31f)
        assertFalse(engine.isFeverActive)

        engine.dropAndCatch(CropKind.POTATO, Side.RIGHT, top = true, neon = true)
        assertEquals(1, engine.neonCollected)
    }

    // ---------------------------------------------------------------- 하트·게임오버

    @Test
    fun threeMissesEndsTheGame() {
        val engine = newGame()
        repeat(2) {
            engine.spawnCrop(CropKind.POTATO, Lane.TOP_LEFT)
            engine.advance(5f)
        }
        assertEquals(1, engine.hearts)
        assertFalse(engine.isGameOver)

        engine.spawnCrop(CropKind.POTATO, Lane.TOP_LEFT)
        engine.advance(5f)

        assertEquals(0, engine.hearts)
        assertTrue(engine.isGameOver)
        assertFalse(engine.isRunning)
    }

    @Test
    fun gameOverStopsFurtherPlay() {
        val engine = newGame()
        repeat(3) {
            engine.spawnCrop(CropKind.POTATO, Lane.TOP_LEFT)
            engine.advance(5f)
        }
        assertTrue(engine.isGameOver)

        engine.spawnCrop(CropKind.WATERMELON, Lane.TOP_LEFT)
        engine.advance(5f)
        assertEquals(0, engine.hearts)
        assertEquals(0, engine.score)
    }

    @Test
    fun heartsNeverGoBelowZero() {
        val engine = newGame()
        repeat(5) {
            engine.spawnCrop(CropKind.POTATO, Lane.TOP_LEFT)
            engine.advance(5f)
        }
        assertEquals(0, engine.hearts)
    }

    @Test
    fun gameOverEventIsEmittedOnce() {
        val engine = newGame()
        repeat(3) {
            engine.spawnCrop(CropKind.POTATO, Lane.TOP_LEFT)
            engine.advance(5f)
        }
        val events = engine.drainEvents()
        assertEquals(1, events.count { it is GameEvent.GameOver })
        assertFalse("패배는 전체 클리어가 아닙니다", engine.isVictory)
    }

    // ---------------------------------------------------------------- 콤보

    @Test
    fun comboGrowsAndResetsOnMiss() {
        val engine = newGame()
        repeat(3) {
            engine.dropAndCatch(CropKind.POTATO, Side.LEFT, top = true)
        }
        assertEquals(3, engine.combo)
        assertEquals(3, engine.maxCombo)

        engine.spawnCrop(CropKind.POTATO, Lane.BOTTOM_RIGHT)
        engine.advance(5f)
        assertEquals(0, engine.combo)
        assertEquals(3, engine.maxCombo)

        engine.dropAndCatch(CropKind.POTATO, Side.LEFT, top = true)
        assertEquals(1, engine.combo)
        assertEquals(3, engine.maxCombo)
    }

    // ---------------------------------------------------------------- 정산·난이도

    @Test
    fun caughtCropIsRemovedAndScoredOnce() {
        val engine = newGame()
        engine.dropAndCatch(CropKind.CHESTNUT, Side.LEFT, top = true)
        assertEquals(5, engine.score)
        assertEquals(0, engine.crops.size)
        engine.advance(2f)
        assertEquals(5, engine.score)
    }

    @Test
    fun speedFactorFollowsTheLevel() {
        val engine = newGame()
        assertEquals(Levels.of(1).speedFactor, engine.speedFactor(), 0.001f)

        engine.dropAndCatch(CropKind.CHESTNUT, Side.LEFT, top = true)
        assertEquals(1, engine.level)
    }

    @Test
    fun fasterCropsFallFaster() {
        val engine = newGame()
        val chestnut = engine.spawnCrop(CropKind.CHESTNUT, Lane.TOP_LEFT)
        val watermelon = engine.spawnCrop(CropKind.WATERMELON, Lane.TOP_RIGHT)
        engine.advance(0.5f)
        assertTrue(
            "밤이 수박보다 빨리 내려와야 합니다",
            chestnut.progress > watermelon.progress
        )
        assertTrue(chestnut.kind.fallSpeed > watermelon.kind.fallSpeed)
    }

    @Test
    fun movingBasketIsCountedOncePerLane() {
        val engine = newGame()
        engine.moveBasket(Side.LEFT, Lane.TOP_LEFT)
        engine.moveBasket(Side.LEFT, Lane.TOP_LEFT)
        engine.moveBasket(Side.RIGHT, Lane.BOTTOM_RIGHT)
        assertEquals(2, engine.totalMoves)
        val moves = engine.drainEvents().filterIsInstance<GameEvent.BasketMoved>()
        assertEquals(
            listOf(Lane.TOP_LEFT, Lane.BOTTOM_RIGHT),
            moves.map { it.lane }
        )
        assertEquals(listOf(Side.LEFT, Side.RIGHT), moves.map { it.side })
    }

    @Test
    fun sizeChangeEmitsEventWithSide() {
        val engine = newGame()
        engine.selectSize(Side.LEFT, BasketSize.SMALL)
        engine.selectSize(Side.LEFT, BasketSize.SMALL)
        engine.selectSize(Side.LEFT, BasketSize.LARGE)
        assertEquals(BasketSize.LARGE, engine.basketSize(Side.LEFT))
        val changes = engine.drainEvents().filterIsInstance<GameEvent.SizeChanged>()
        assertEquals(listOf(BasketSize.SMALL, BasketSize.LARGE), changes.map { it.size })
    }

    @Test
    fun startResetsEverything() {
        val engine = newGame()
        engine.dropAndCatch(CropKind.CHESTNUT, Side.LEFT, top = true, neon = true)
        engine.spawnCrop(CropKind.POTATO, Lane.BOTTOM_RIGHT)
        engine.advance(5f) // 한 번 놓침

        engine.start()
        assertEquals(0, engine.score)
        assertEquals(0, engine.levelScore)
        assertEquals(1, engine.level)
        assertEquals(0, engine.clearedLevels)
        assertEquals(0, engine.caught)
        assertEquals(0, engine.neonCollected)
        assertEquals(0f, engine.feverRemaining, 0.001f)
        assertEquals(GameEngine.START_HEARTS, engine.hearts)
        assertEquals(0, engine.combo)
        assertEquals(0, engine.maxCombo)
        assertNull(engine.basketLane(Side.LEFT))
        assertNull(engine.basketLane(Side.RIGHT))
        assertEquals(BasketSize.MEDIUM, engine.basketSize(Side.LEFT))
        assertEquals(BasketSize.MEDIUM, engine.basketSize(Side.RIGHT))
        assertFalse(engine.isGameOver)
        assertFalse(engine.isVictory)
        assertTrue(engine.isRunning)
        assertTrue(engine.crops.isEmpty())
    }

    @Test
    fun autoSpawnProducesCropsOverTime() {
        val engine = GameEngine(random = Random(3), autoSpawn = true)
        engine.start()
        engine.update(0.02f)
        assertTrue("시작 직후에는 비어 있어야 합니다", engine.crops.isEmpty())
        var sawCrop = false
        repeat(150) {
            engine.update(0.02f)
            if (engine.crops.isNotEmpty()) sawCrop = true
        }
        assertTrue("시간이 지나면 작물이 떨어져야 합니다", sawCrop)
    }

    @Test
    fun autoSpawnStaysWithinScreenLimit() {
        val engine = GameEngine(random = Random(5), autoSpawn = true)
        engine.start()
        repeat(600) { engine.update(0.02f) } // 12초, 하나도 못 받음 → 게임오버
        assertTrue(engine.crops.size <= GameEngine.MAX_CROPS_ON_SCREEN)
    }

}
