package com.jinisoft.jinibasket.fx

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * 배경음악 합성(BgmSynth) 검증. 외부 음원 없이 코드로 만든 PCM 이
 * 제대로 된 소리인지, 피버 변주가 실제로 더 빠른지, 매번 같은 결과인지 봅니다.
 */
class BgmSynthTest {

    private fun rms(pcm: ShortArray): Double {
        var sum = 0.0
        for (s in pcm) {
            val v = s / 32768.0
            sum += v * v
        }
        return sqrt(sum / pcm.size)
    }

    private fun peak(pcm: ShortArray): Int = pcm.maxOf { abs(it.toInt()) }

    @Test
    fun bothThemesProduceAFullLoop() {
        for (theme in BgmSynth.Theme.entries) {
            val pcm = BgmSynth.render(theme)
            assertEquals(
                "${theme.label} 루프 길이가 박 수와 BPM 에 맞아야 합니다",
                BgmSynth.loopFrames(theme),
                pcm.size
            )
            assertTrue("${theme.label} 음원이 비어 있습니다", pcm.size > BgmSynth.SAMPLE_RATE)
        }
    }

    @Test
    fun loopLengthMatchesBpm() {
        assertEquals(24, BgmSynth.BEATS_PER_LOOP)
        assertEquals(12f, BgmSynth.loopSeconds(BgmSynth.Theme.NORMAL), 0.001f) // 120 BPM × 24박
        assertEquals(8.372f, BgmSynth.loopSeconds(BgmSynth.Theme.FEVER), 0.01f) // 172 BPM × 24박
    }

    @Test
    fun feverIsFasterThanNormal() {
        val normal = BgmSynth.Theme.NORMAL
        val fever = BgmSynth.Theme.FEVER
        assertTrue("피버 BPM 이 더 높아야 합니다", fever.bpm > normal.bpm)
        assertTrue(
            "같은 24박이므로 피버 루프가 더 짧아야 합니다",
            BgmSynth.loopSeconds(fever) < BgmSynth.loopSeconds(normal)
        )
        assertTrue(
            "피버는 초당 음이 더 많아야 합니다 (${BgmSynth.notesPerSecond(fever)} vs ${BgmSynth.notesPerSecond(normal)})",
            BgmSynth.notesPerSecond(fever) > BgmSynth.notesPerSecond(normal)
        )
    }

    @Test
    fun melodiesFillExactlyOneLoop() {
        for (theme in BgmSynth.Theme.entries) {
            val beats = BgmSynth.melody(theme).sumOf { it.beats.toDouble() }
            assertEquals(
                "${theme.label} 악보가 ${BgmSynth.BEATS_PER_LOOP}박과 맞아야 합니다",
                BgmSynth.BEATS_PER_LOOP.toDouble(),
                beats,
                0.001
            )
            assertTrue("${theme.label} 악보에 음이 있어야 합니다",
                BgmSynth.melody(theme).count { it.midi > 0 } > 8)
        }
    }

    @Test
    fun soundIsAudibleAndNotClipped() {
        for (theme in BgmSynth.Theme.entries) {
            val pcm = BgmSynth.render(theme)
            val level = rms(pcm)
            assertTrue("${theme.label} 소리가 너무 작습니다 (RMS=$level)", level > 0.03)
            assertTrue("${theme.label} 소리가 너무 큽니다 (RMS=$level)", level < 0.5)
            assertTrue("${theme.label} 파형이 16비트 범위를 넘으면 안 됩니다", peak(pcm) <= 32767)
        }
    }

    @Test
    fun everySectionHasSound() {
        // 한 루프를 4등분해 어느 구간도 통째로 비어 있지 않은지 봅니다(멜로디·베이스·드럼).
        for (theme in BgmSynth.Theme.entries) {
            val pcm = BgmSynth.render(theme)
            val quarter = pcm.size / 4
            for (i in 0 until 4) {
                val slice = pcm.copyOfRange(i * quarter, (i + 1) * quarter)
                assertTrue("${theme.label} ${i + 1}번째 구간이 무음입니다", rms(slice) > 0.01)
            }
        }
    }

    @Test
    fun renderIsDeterministic() {
        for (theme in BgmSynth.Theme.entries) {
            assertArrayEquals(
                "${theme.label} 는 몇 번을 만들어도 같은 소리여야 합니다",
                BgmSynth.render(theme),
                BgmSynth.render(theme)
            )
        }
    }

    @Test
    fun themesAreDifferentMusic() {
        val normal = BgmSynth.render(BgmSynth.Theme.NORMAL)
        val fever = BgmSynth.render(BgmSynth.Theme.FEVER)
        assertTrue("두 테마는 서로 다른 음악이어야 합니다", normal.size != fever.size)
        val common = minOf(normal.size, fever.size)
        var different = 0
        for (i in 0 until common) {
            if (normal[i] != fever[i]) different++
        }
        assertTrue("피버 변주가 평소 곡과 충분히 달라야 합니다", different > common / 2)
    }

    @Test
    fun loopStartsQuietlySoTheRestartIsSmooth() {
        for (theme in BgmSynth.Theme.entries) {
            val pcm = BgmSynth.render(theme)
            val head = pcm.copyOfRange(0, 64).maxOf { abs(it.toInt()) }
            val body = pcm.copyOfRange(pcm.size / 3, pcm.size / 3 + 4096).maxOf { abs(it.toInt()) }
            assertTrue("루프 첫머리는 클릭이 없게 조용히 시작해야 합니다 (${head} < ${body})", head < body)
        }
    }

    @Test
    fun masterGainKeepsHeadroom() {
        assertTrue(BgmSynth.MASTER_GAIN in 0.3f..0.8f)
        assertEquals(44100, BgmSynth.SAMPLE_RATE)
    }
}
