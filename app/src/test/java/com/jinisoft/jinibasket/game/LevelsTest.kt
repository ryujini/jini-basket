package com.jinisoft.jinibasket.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 레벨 1~20 표가 실제로 "점점 어려워지고 목표가 커지는" 모양인지 검사합니다.
 */
class LevelsTest {

    @Test
    fun hasTwentyLevelsNumberedOneToTwenty() {
        assertEquals(20, Levels.MAX_LEVEL)
        assertEquals(20, Levels.all.size)
        assertEquals((1..20).toList(), Levels.all.map { it.level })
    }

    @Test
    fun targetScoreGrowsEveryLevel() {
        for (i in 1 until Levels.all.size) {
            val prev = Levels.all[i - 1]
            val next = Levels.all[i]
            assertTrue(
                "LV.${next.level} 목표(${next.targetScore})는 LV.${prev.level}(${prev.targetScore})보다 커야 합니다",
                next.targetScore > prev.targetScore
            )
        }
    }

    @Test
    fun spawnGetsFasterEveryLevel() {
        for (i in 1 until Levels.all.size) {
            val prev = Levels.all[i - 1]
            val next = Levels.all[i]
            assertTrue(
                "LV.${next.level} 출현 간격(${next.spawnInterval})은 LV.${prev.level}(${prev.spawnInterval})보다 짧아야 합니다",
                next.spawnInterval < prev.spawnInterval
            )
        }
    }

    @Test
    fun fallingSpeedGrowsEveryLevel() {
        for (i in 1 until Levels.all.size) {
            val prev = Levels.all[i - 1]
            val next = Levels.all[i]
            assertTrue(
                "LV.${next.level} 속도(${next.speedFactor})는 LV.${prev.level}(${prev.speedFactor})보다 빨라야 합니다",
                next.speedFactor > prev.speedFactor
            )
        }
    }

    @Test
    fun neonChanceStaysReasonableAndRises() {
        for (i in 1 until Levels.all.size) {
            val prev = Levels.all[i - 1]
            val next = Levels.all[i]
            assertTrue(next.neonChance >= prev.neonChance)
        }
        for (config in Levels.all) {
            assertTrue(
                "LV.${config.level} 형광 확률(${config.neonChance})이 너무 높거나 낮습니다",
                config.neonChance in 0.10f..0.40f
            )
        }
    }

    @Test
    fun levelOneIsGentleForBeginners() {
        val first = Levels.of(1)
        assertTrue("레벨 1 목표는 10~20점 사이여야 합니다 (실제 ${first.targetScore})",
            first.targetScore in 10..20)
        assertTrue("레벨 1은 느리게 시작해야 합니다", first.speedFactor <= 0.95f)
        assertTrue("레벨 1은 간격이 넉넉해야 합니다", first.spawnInterval >= 2.2f)
    }

    @Test
    fun levelTwentyIsTheHardest() {
        val last = Levels.of(20)
        assertTrue("레벨 20 목표는 150점 이상이어야 합니다 (실제 ${last.targetScore})", last.targetScore >= 150)
        assertTrue("레벨 20 속도는 1.9배 이상이어야 합니다", last.speedFactor >= 1.9f)
        assertTrue("레벨 20 간격은 1초 아래여야 합니다", last.spawnInterval <= 1.0f)
    }

    @Test
    fun difficultyRangeIsPlayable() {
        // 20레벨 전체에서 속도가 3배를 넘지 않아야 사람이 따라갈 수 있습니다.
        val range = Levels.of(20).speedFactor / Levels.of(1).speedFactor
        assertTrue("속도 상승 폭이 너무 큽니다 (실제 ${range}배)", range in 1.5f..3.0f)
        // 한 판에 필요한 총점(목표 합계)은 2000점을 넘지 않게.
        val total = Levels.all.sumOf { it.targetScore }
        assertTrue("전체 목표 합계가 너무 큽니다 (실제 $total)", total in 500..2000)
    }

    @Test
    fun ofClampsOutOfRange() {
        assertEquals(1, Levels.of(0).level)
        assertEquals(1, Levels.of(-7).level)
        assertEquals(20, Levels.of(21).level)
        assertEquals(20, Levels.of(999).level)
    }

    @Test
    fun lastLevelIsTwentyOnly() {
        assertTrue(Levels.isLast(20))
        assertTrue(!Levels.isLast(19))
        assertTrue(!Levels.isLast(1))
    }
}
