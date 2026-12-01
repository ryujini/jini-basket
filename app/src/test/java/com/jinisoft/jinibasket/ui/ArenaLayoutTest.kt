package com.jinisoft.jinibasket.ui

import com.jinisoft.jinibasket.game.BasketSize
import com.jinisoft.jinibasket.game.CropKind
import com.jinisoft.jinibasket.game.Lane
import com.jinisoft.jinibasket.game.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 화면 배치가 겹치거나 화면 밖으로 나가지 않는지, 왼쪽·오른쪽 구역이
 * 제대로 나뉘어 터치를 각 바구니로 보내는지 확인합니다.
 */
class ArenaLayoutTest {

    @Test
    fun everyLaneHasShape() {
        assertEquals(Lane.entries.toSet(), Arena.shapes.keys)
    }

    @Test
    fun eachSideOwnsTwoLanes() {
        assertEquals(listOf(Lane.TOP_LEFT, Lane.BOTTOM_LEFT), Side.LEFT.lanes)
        assertEquals(listOf(Lane.TOP_RIGHT, Lane.BOTTOM_RIGHT), Side.RIGHT.lanes)
        for (lane in Lane.entries) {
            assertTrue("${lane.label} 레인은 그 쪽 바구니에 속해야 합니다", lane in lane.side.lanes)
        }
    }

    @Test
    fun sidebarSplitIsAtTheMiddle() {
        assertEquals(Side.LEFT, Arena.sideAt(0.0f))
        assertEquals(Side.LEFT, Arena.sideAt(0.49f))
        assertEquals(Side.RIGHT, Arena.sideAt(0.5f))
        assertEquals(Side.RIGHT, Arena.sideAt(0.99f))
        assertEquals(Arena.CENTER_X, 0.5f, 0.0001f)
    }

    @Test
    fun topAndBottomRowsAreSeparated() {
        val top = listOf(Lane.TOP_LEFT, Lane.TOP_RIGHT).map { Arena.shape(it) }
        val bottom = listOf(Lane.BOTTOM_LEFT, Lane.BOTTOM_RIGHT).map { Arena.shape(it) }
        assertTrue(
            "위쪽 받침선은 아래쪽 경사로보다 위에 있어야 합니다",
            top.maxOf { it.catchY } < bottom.minOf { it.rampFromY }
        )
        assertTrue(
            "위쪽 경사로는 위쪽 받침선보다 위에 있어야 합니다",
            top.maxOf { it.rampToY } < top.minOf { it.catchY }
        )
    }

    @Test
    fun leftAndRightLanesAreSeparated() {
        val left = listOf(Lane.TOP_LEFT, Lane.BOTTOM_LEFT).map { Arena.shape(it) }
        val right = listOf(Lane.TOP_RIGHT, Lane.BOTTOM_RIGHT).map { Arena.shape(it) }
        assertTrue(left.maxOf { it.catchX } < right.minOf { it.catchX })
        assertTrue(
            "바구니가 화면 좌우로 넘치지 않아야 합니다",
            left.minOf { it.catchX } - BasketSize.LARGE.widthFactor / 2f > 0f
        )
        assertTrue(right.maxOf { it.catchX } + BasketSize.LARGE.widthFactor / 2f < 1f)
    }

    @Test
    fun biggestBasketFitsUnderItsPad() {
        val biggest = BasketSize.LARGE.widthFactor
        for (lane in Lane.entries) {
            val shape = Arena.shape(lane)
            // 바구니 높이는 폭의 0.60배
            val bottom = shape.catchY + biggest * 0.60f * 0.72f // 세로/가로 비율 보정(세로로 긴 폰 기준)
            assertTrue("$lane 바구니가 아래로 넘치면 안 됩니다 (bottom=$bottom)", bottom <= 0.995f)
        }
    }

    @Test
    fun tapQuadrantsMatchLaneCenters() {
        for (lane in Lane.entries) {
            val p = Arena.catchPoint(lane)
            // 받침점이 속한 구역을 터치하면 그 레인이어야 합니다
            assertEquals(lane, Arena.laneAt(p.x, p.y))
        }
    }

    @Test
    fun touchingLeftHalfNeverMovesRightLane() {
        for (y in listOf(0.1f, 0.3f, 0.7f, 0.95f)) {
            val lane = Arena.laneAt(0.25f, y)
            assertEquals(Side.LEFT, lane.side)
        }
        for (y in listOf(0.1f, 0.3f, 0.7f, 0.95f)) {
            val lane = Arena.laneAt(0.75f, y)
            assertEquals(Side.RIGHT, lane.side)
        }
    }

    @Test
    fun padsDoNotOverlapHorizontally() {
        val halfPad = 0.130f
        val left = Arena.shape(Lane.TOP_LEFT).catchX
        val right = Arena.shape(Lane.TOP_RIGHT).catchX
        assertTrue(left + halfPad < right - halfPad)
    }

    @Test
    fun everyCropKindFitsItsBasket() {
        for (size in BasketSize.entries) {
            val crops = CropKind.bySize[size] ?: emptyList()
            assertTrue("$size 바구니에 맞는 작물이 있어야 합니다", crops.isNotEmpty())
            for (crop in crops) {
                assertEquals(size, crop.size)
                assertTrue(
                    "${crop.koreanName} 지름이 ${size.label} 바구니 폭보다 커야 합니다",
                    crop.radius * 2f < size.widthFactor
                )
            }
        }
    }
}
