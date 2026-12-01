package com.jinisoft.jinibasket.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * 크기 매칭·점수/피버(×2, 30초)·하트 차감·난이도 상승을 검증합니다.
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

    /** 작물 하나를 바구니 위치/크기를 맞춰 받습니다. */
    private fun GameEngine.dropAndCatch(
        kind: CropKind,
        lane: Lane,
        neon: Boolean = false,
        basketLane: Lane? = lane
    ) {
        if (basketLane != null) moveBasket(basketLane)
        selectSize(kind.size)
        spawnCrop(kind, lane, neon)
        advance(4f)
    }

    // ---------------------------------------------------------------- 크기 매칭

    @Test
    fun matchingLaneAndSizeCatchesCrop() {
        val engine = newGame()
        engine.selectSize(BasketSize.MEDIUM)
        engine.moveBasket(Lane.TOP_LEFT)
        engine.spawnCrop(CropKind.POTATO, Lane.TOP_LEFT)
        engine.advance(4f)

        assertEquals(3, engine.score)
        assertEquals(1, engine.caught)
        assertEquals(GameEngine.START_HEARTS, engine.hearts)
        assertTrue(engine.crops.isEmpty())
    }

    @Test
    fun sameLaneButWrongSizeBounces() {
        val engine = newGame()
        engine.moveBasket(Lane.TOP_RIGHT)
        engine.selectSize(BasketSize.MEDIUM)
        engine.spawnCrop(CropKind.WATERMELON, Lane.TOP_RIGHT) // 대 바구니가 필요
        engine.advance(4f)

        assertEquals(0, engine.score)
        assertEquals(0, engine.caught)
        assertEquals(GameEngine.START_HEARTS - 1, engine.hearts)
    }

    @Test
    fun wrongLaneMissesEvenWithRightSize() {
        val engine = newGame()
        engine.moveBasket(Lane.BOTTOM_LEFT)
        engine.selectSize(CropKind.CHESTNUT.size)
        engine.spawnCrop(CropKind.CHESTNUT, Lane.BOTTOM_RIGHT)
        engine.advance(4f)

        assertEquals(0, engine.caught)
        assertEquals(GameEngine.START_HEARTS - 1, engine.hearts)
    }

    @Test
    fun noBasketAtAllLosesHeart() {
        val engine = newGame()
        assertNull(engine.basketLane)
        engine.spawnCrop(CropKind.KOREAN_MELON, Lane.BOTTOM_RIGHT)
        engine.advance(4f)

        assertEquals(GameEngine.START_HEARTS - 1, engine.hearts)
        assertEquals(0, engine.score)
    }

    @Test
    fun missReasonIsReported() {
        val engine = newGame()
        engine.spawnCrop(CropKind.POTATO, Lane.TOP_LEFT)
        engine.advance(4f)
        val miss = engine.drainEvents().filterIsInstance<GameEvent.Missed>().single()
        assertEquals(MissReason.NO_BASKET, miss.reason)

        engine.moveBasket(Lane.TOP_LEFT)
        engine.selectSize(BasketSize.SMALL)
        engine.spawnCrop(CropKind.POTATO, Lane.TOP_LEFT)
        engine.advance(4f)
        val wrongSize = engine.drainEvents().filterIsInstance<GameEvent.Missed>().single()
        assertEquals(MissReason.WRONG_SIZE, wrongSize.reason)
    }

    @Test
    fun eachSizeMatchesOnlyItsCrops() {
        assertEquals(BasketSize.LARGE, CropKind.WATERMELON.size)
        assertEquals(
            setOf(CropKind.POTATO, CropKind.SWEET_POTATO, CropKind.KOREAN_MELON),
            CropKind.bySize[BasketSize.MEDIUM]!!.toSet()
        )
        assertEquals(listOf(CropKind.CHESTNUT), CropKind.bySize[BasketSize.SMALL])
    }

    // ---------------------------------------------------------------- 점수

    @Test
    fun pointsFollowCropTable() {
        val engine = newGame()
        engine.dropAndCatch(CropKind.WATERMELON, Lane.TOP_LEFT)   // 1점
        assertEquals(1, engine.score)
        engine.dropAndCatch(CropKind.POTATO, Lane.TOP_RIGHT)      // 3점
        assertEquals(4, engine.score)
        engine.dropAndCatch(CropKind.SWEET_POTATO, Lane.BOTTOM_LEFT)
        assertEquals(7, engine.score)
        engine.dropAndCatch(CropKind.KOREAN_MELON, Lane.BOTTOM_RIGHT)
        assertEquals(10, engine.score)
        engine.dropAndCatch(CropKind.CHESTNUT, Lane.TOP_LEFT)     // 5점
        assertEquals(15, engine.score)
        assertEquals(5, engine.caught)
    }

    // ---------------------------------------------------------------- 피버

    @Test
    fun feverStartsOnThirdNeonCatch() {
        val engine = newGame()
        engine.dropAndCatch(CropKind.POTATO, Lane.TOP_LEFT, neon = true)
        engine.dropAndCatch(CropKind.POTATO, Lane.TOP_RIGHT, neon = true)
        assertEquals(2, engine.neonCollected)
        assertFalse(engine.isFeverActive)

        engine.dropAndCatch(CropKind.POTATO, Lane.BOTTOM_LEFT, neon = true)
        assertTrue(engine.isFeverActive)
        assertTrue(
            "피버는 30초이고, 받은 뒤 남은 시간만큼만 줄어 있어야 합니다",
            engine.feverRemaining > GameEngine.FEVER_SECONDS - 4.1f
        )
        assertTrue(engine.feverRemaining <= GameEngine.FEVER_SECONDS)
        assertEquals(0, engine.neonCollected) // 다음 피버를 위해 초기화
    }

    @Test
    fun feverDoublesEveryPoint() {
        val engine = newGame()
        engine.dropAndCatch(CropKind.POTATO, Lane.TOP_LEFT, neon = true)
        engine.dropAndCatch(CropKind.POTATO, Lane.TOP_RIGHT, neon = true)
        engine.dropAndCatch(CropKind.POTATO, Lane.BOTTOM_LEFT, neon = true) // 9점, 피버 시작
        val before = engine.score
        assertEquals(9, before)

        engine.dropAndCatch(CropKind.CHESTNUT, Lane.TOP_LEFT) // 5 × 2 = 10
        assertEquals(before + 10, engine.score)

        engine.dropAndCatch(CropKind.WATERMELON, Lane.BOTTOM_RIGHT) // 1 × 2 = 2
        assertEquals(before + 12, engine.score)
    }

    @Test
    fun feverLastsThirtySecondsThenExpires() {
        val engine = newGame()
        engine.dropAndCatch(CropKind.POTATO, Lane.TOP_LEFT, neon = true)
        engine.dropAndCatch(CropKind.POTATO, Lane.TOP_RIGHT, neon = true)
        engine.dropAndCatch(CropKind.POTATO, Lane.BOTTOM_LEFT, neon = true)
        assertTrue(engine.isFeverActive)
        val remaining = engine.feverRemaining
        assertTrue(remaining <= GameEngine.FEVER_SECONDS)

        engine.advance(remaining - 0.2f)
        assertTrue("피버 30초가 끝나기 전에는 아직 피버여야 합니다", engine.isFeverActive)

        engine.advance(0.3f)
        assertFalse("피버 30초가 지나면 피버가 끝나야 합니다", engine.isFeverActive)

        val scoreBefore = engine.score
        engine.dropAndCatch(CropKind.CHESTNUT, Lane.TOP_LEFT) // 다시 5점
        assertEquals(scoreBefore + 5, engine.score)
    }

    @Test
    fun feverEndEventIsEmitted() {
        val engine = newGame()
        engine.dropAndCatch(CropKind.POTATO, Lane.TOP_LEFT, neon = true)
        engine.dropAndCatch(CropKind.POTATO, Lane.TOP_RIGHT, neon = true)
        engine.dropAndCatch(CropKind.POTATO, Lane.BOTTOM_LEFT, neon = true)
        engine.drainEvents()
        engine.advance(30.5f)
        assertTrue(engine.drainEvents().any { it is GameEvent.FeverEnded })
    }

    @Test
    fun neonDuringFeverDoesNotStackTowardNextFever() {
        val engine = newGame()
        engine.dropAndCatch(CropKind.POTATO, Lane.TOP_LEFT, neon = true)
        engine.dropAndCatch(CropKind.POTATO, Lane.TOP_RIGHT, neon = true)
        engine.dropAndCatch(CropKind.POTATO, Lane.BOTTOM_LEFT, neon = true)
        assertTrue(engine.isFeverActive)

        engine.dropAndCatch(CropKind.POTATO, Lane.TOP_LEFT, neon = true)
        assertEquals(0, engine.neonCollected)
        assertTrue(engine.isFeverActive)
    }

    @Test
    fun neonCountRestartsAfterFever() {
        val engine = newGame()
        engine.dropAndCatch(CropKind.POTATO, Lane.TOP_LEFT, neon = true)
        engine.dropAndCatch(CropKind.POTATO, Lane.TOP_RIGHT, neon = true)
        engine.dropAndCatch(CropKind.POTATO, Lane.BOTTOM_LEFT, neon = true)
        engine.advance(30.5f)
        assertFalse(engine.isFeverActive)

        engine.dropAndCatch(CropKind.POTATO, Lane.BOTTOM_RIGHT, neon = true)
        assertEquals(1, engine.neonCollected)
    }

    // ---------------------------------------------------------------- 하트·게임오버

    @Test
    fun threeMissesEndsTheGame() {
        val engine = newGame()
        repeat(2) {
            engine.spawnCrop(CropKind.POTATO, Lane.TOP_LEFT)
            engine.advance(4f)
        }
        assertEquals(1, engine.hearts)
        assertFalse(engine.isGameOver)

        engine.spawnCrop(CropKind.POTATO, Lane.TOP_LEFT)
        engine.advance(4f)

        assertEquals(0, engine.hearts)
        assertTrue(engine.isGameOver)
        assertFalse(engine.isRunning)
    }

    @Test
    fun gameOverStopsFurtherPlay() {
        val engine = newGame()
        repeat(3) {
            engine.spawnCrop(CropKind.POTATO, Lane.TOP_LEFT)
            engine.advance(4f)
        }
        assertTrue(engine.isGameOver)

        engine.spawnCrop(CropKind.WATERMELON, Lane.TOP_LEFT)
        engine.advance(4f)
        assertEquals(0, engine.hearts)
        assertEquals(0, engine.score)
    }

    @Test
    fun heartsNeverGoBelowZero() {
        val engine = newGame()
        repeat(5) {
            engine.spawnCrop(CropKind.POTATO, Lane.TOP_LEFT)
            engine.advance(4f)
        }
        assertEquals(0, engine.hearts)
    }

    @Test
    fun gameOverEventIsEmittedOnce() {
        val engine = newGame()
        repeat(3) {
            engine.spawnCrop(CropKind.POTATO, Lane.TOP_LEFT)
            engine.advance(4f)
        }
        val events = engine.drainEvents()
        assertEquals(1, events.count { it is GameEvent.GameOver })
    }

    // ---------------------------------------------------------------- 콤보

    @Test
    fun comboGrowsAndResetsOnMiss() {
        val engine = newGame()
        repeat(3) {
            engine.dropAndCatch(CropKind.POTATO, Lane.TOP_LEFT)
        }
        assertEquals(3, engine.combo)
        assertEquals(3, engine.maxCombo)

        engine.spawnCrop(CropKind.POTATO, Lane.BOTTOM_RIGHT)
        engine.advance(4f)
        assertEquals(0, engine.combo)
        assertEquals(3, engine.maxCombo)

        engine.dropAndCatch(CropKind.POTATO, Lane.TOP_LEFT)
        assertEquals(1, engine.combo)
        assertEquals(3, engine.maxCombo)
    }

    // ---------------------------------------------------------------- 정산·난이도

    @Test
    fun caughtCropIsRemovedAndScoredOnce() {
        val engine = newGame()
        engine.dropAndCatch(CropKind.CHESTNUT, Lane.TOP_LEFT)
        assertEquals(5, engine.score)
        assertEquals(0, engine.crops.size)
        engine.advance(2f)
        assertEquals(5, engine.score)
    }

    @Test
    fun difficultyRisesWithTimeAndCatches() {
        val engine = newGame()
        assertEquals(1f, engine.difficulty(), 0.001f)
        repeat(10) { engine.dropAndCatch(CropKind.POTATO, Lane.TOP_LEFT) }
        val afterCatches = engine.difficulty()
        assertTrue(afterCatches > 1f)

        engine.advance(300f)
        assertTrue(engine.difficulty() > afterCatches)
        assertTrue("난이도 상승에 상한이 있어야 합니다", engine.difficulty() <= 1.76f)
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
        engine.moveBasket(Lane.TOP_LEFT)
        engine.moveBasket(Lane.TOP_LEFT)
        engine.moveBasket(Lane.BOTTOM_RIGHT)
        assertEquals(Lane.BOTTOM_RIGHT, engine.basketLane)
        assertEquals(2, engine.totalMoves)
        val moves = engine.drainEvents().filterIsInstance<GameEvent.BasketMoved>()
        assertEquals(listOf(Lane.TOP_LEFT, Lane.BOTTOM_RIGHT), moves.map { it.lane })
    }

    @Test
    fun sizeChangeEmitsEvent() {
        val engine = newGame()
        engine.selectSize(BasketSize.SMALL)
        engine.selectSize(BasketSize.SMALL)
        engine.selectSize(BasketSize.LARGE)
        assertEquals(BasketSize.LARGE, engine.basketSize)
        val changes = engine.drainEvents().filterIsInstance<GameEvent.SizeChanged>()
        assertEquals(listOf(BasketSize.SMALL, BasketSize.LARGE), changes.map { it.size })
    }

    @Test
    fun startResetsEverything() {
        val engine = newGame()
        engine.dropAndCatch(CropKind.CHESTNUT, Lane.TOP_LEFT, neon = true)
        engine.spawnCrop(CropKind.POTATO, Lane.BOTTOM_LEFT)
        engine.advance(4f) // 한 번 놓침

        engine.start()
        assertEquals(0, engine.score)
        assertEquals(0, engine.caught)
        assertEquals(0, engine.neonCollected)
        assertEquals(0f, engine.feverRemaining, 0.001f)
        assertEquals(GameEngine.START_HEARTS, engine.hearts)
        assertEquals(0, engine.combo)
        assertEquals(0, engine.maxCombo)
        assertNull(engine.basketLane)
        assertEquals(BasketSize.MEDIUM, engine.basketSize)
        assertFalse(engine.isGameOver)
        assertTrue(engine.isRunning)
        assertTrue(engine.crops.isEmpty())
    }

    @Test
    fun autoSpawnProducesCropsOverTime() {
        val engine = GameEngine(random = Random(3), autoSpawn = true)
        engine.start()
        engine.update(0.02f)
        assertTrue("시작 직후에는 비어 있어야 합니다", engine.crops.isEmpty())
        engine.advance(3f)
        assertTrue("시간이 지나면 작물이 떨어져야 합니다", engine.crops.isNotEmpty())
    }

    @Test
    fun autoSpawnStaysWithinScreenLimit() {
        val engine = GameEngine(random = Random(5), autoSpawn = true)
        engine.start()
        repeat(600) { engine.update(0.02f) } // 12초, 하나도 못 받음 → 게임오버
        assertTrue(engine.crops.size <= GameEngine.MAX_CROPS_ON_SCREEN)
    }
}
