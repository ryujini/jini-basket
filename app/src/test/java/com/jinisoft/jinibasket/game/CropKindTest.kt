package com.jinisoft.jinibasket.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 과일 13종(대 2 · 중 5 · 소 6)의 크기·점수·속도 균형을 확인합니다.
 * 새 과일을 넣을 때 기존 바구니 밸런스에서 벗어나지 않았는지 보는 검사입니다.
 */
class CropKindTest {

    @Test
    fun thirteenKindsWithUniqueKoreanNames() {
        assertEquals(13, CropKind.entries.size)
        val names = CropKind.entries.map { it.koreanName }
        assertEquals("과일 이름이 겹치면 화면에서 구분할 수 없습니다", names.size, names.toSet().size)
    }

    @Test
    fun everyBasketSizeHasCrops() {
        for (size in BasketSize.entries) {
            val crops = CropKind.bySize[size]
            assertTrue("${size.label} 바구니에 맞는 과일이 있어야 합니다", !crops.isNullOrEmpty())
        }
        assertEquals(2, CropKind.bySize[BasketSize.LARGE]!!.size) // 수박·참외
        assertEquals(5, CropKind.bySize[BasketSize.MEDIUM]!!.size) // 감자·고구마·배·복숭아·코코넛
        assertEquals(6, CropKind.bySize[BasketSize.SMALL]!!.size) // 밤·포도·체리·자두·귤·사과
    }

    @Test
    fun pointsDependOnlyOnBasketSize() {
        // 같은 바구니로 받는 과일은 점수가 같아야 공평합니다.
        assertEquals(1, CropKind.bySize[BasketSize.LARGE]!!.map { it.points }.toSet().single())
        assertEquals(3, CropKind.bySize[BasketSize.MEDIUM]!!.map { it.points }.toSet().single())
        assertEquals(5, CropKind.bySize[BasketSize.SMALL]!!.map { it.points }.toSet().single())
    }

    @Test
    fun smallerFruitsFallFaster() {
        val slowestSmall = CropKind.bySize[BasketSize.SMALL]!!.minOf { it.fallSpeed }
        val fastestLarge = CropKind.bySize[BasketSize.LARGE]!!.maxOf { it.fallSpeed }
        assertTrue(
            "소 바구니 과일은 대 바구니 과일보다 빨리 떨어져야 합니다 ($slowestSmall vs $fastestLarge)",
            slowestSmall > fastestLarge
        )
    }

    @Test
    fun fruitFitsInsideItsBasket() {
        for (size in BasketSize.entries) {
            for (crop in CropKind.bySize[size]!!) {
                assertTrue(
                    "${crop.koreanName} 지름이 ${size.label} 바구니 폭보다 커야 합니다",
                    crop.radius * 2f < size.widthFactor
                )
            }
        }
    }

    @Test
    fun spawnWeightsCoverEveryKindAndSumToOne() {
        val weights = GameEngine.SPAWN_WEIGHTS
        assertEquals(
            "모든 과일이 나올 수 있어야 합니다",
            CropKind.entries.toSet(),
            weights.keys
        )
        val sum = weights.values.sum()
        assertEquals("등장 확률의 합은 1이어야 합니다", 1f, sum, 0.0001f)
        for ((kind, weight) in weights) {
            assertTrue("${kind.koreanName} 등장 확률이 너무 낮습니다", weight >= 0.03f)
        }
    }

    @Test
    fun spawnWeightsKeepTheBasketMixBalanced() {
        // 대·중·소 바구니가 모두 20~50% 사이로 고르게 나와야 한 크기만 연습하는 게임이 되지 않습니다.
        val bySize = BasketSize.entries.associateWith { size ->
            CropKind.bySize[size]!!.sumOf { (GameEngine.SPAWN_WEIGHTS[it] ?: 0f).toDouble() }.toFloat()
        }
        assertTrue("대 바구니 과일 비중 ${bySize[BasketSize.LARGE]}", bySize[BasketSize.LARGE]!! in 0.15f..0.30f)
        assertTrue("중 바구니 과일 비중 ${bySize[BasketSize.MEDIUM]}", bySize[BasketSize.MEDIUM]!! in 0.35f..0.60f)
        assertTrue("소 바구니 과일 비중 ${bySize[BasketSize.SMALL]}", bySize[BasketSize.SMALL]!! in 0.20f..0.45f)
    }

    @Test
    fun expectedScorePerCropStaysNearTheOldBalance() {
        // 예전(과일 5종) 기대 점수는 약 2.9점이었습니다. 과일을 늘리면서도 난이도가 크게 흔들리지 않게.
        val expected = CropKind.entries.sumOf {
            ((GameEngine.SPAWN_WEIGHTS[it] ?: 0f) * it.points).toDouble()
        }.toFloat()
        assertTrue(
            "한 작물당 기대 점수가 너무 높거나 낮습니다 (실제 $expected)",
            expected in 2.8f..3.6f
        )
    }

    @Test
    fun namesForListsEachSize() {
        assertEquals("수박·참외", CropKind.namesFor(BasketSize.LARGE))
        assertEquals("감자·고구마·배·복숭아·코코넛", CropKind.namesFor(BasketSize.MEDIUM))
        assertEquals("밤·포도·체리·자두·귤·사과", CropKind.namesFor(BasketSize.SMALL))
    }
}
