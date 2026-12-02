package com.jinisoft.jinibasket.fx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BGM 이 폰의 무음·진동 모드와 앱 소리 토글을 어떻게 따라가는지 검사합니다.
 *
 * 실제 소리 장치([BgmOutput])와 음원 합성을 가짜로 바꿔, "언제 울리고 언제 멈추는지"만 봅니다.
 */
class BgmPlayerTest {

    private class FakeOutput : BgmOutput {
        var plays = 0
        var stops = 0
        var pauses = 0
        var resumes = 0
        var playing = false
        var lastPcm: ShortArray? = null

        override fun play(pcm: ShortArray) {
            plays++
            lastPcm = pcm
            playing = true
        }

        override fun pause() {
            pauses++
            playing = false
        }

        override fun resume() {
            resumes++
            playing = true
        }

        override fun stop() {
            stops++
            playing = false
        }

        override fun isPlaying(): Boolean = playing
    }

    private val normalPcm = ShortArray(64) { 7 }
    private val feverPcm = ShortArray(64) { 11 }

    private fun fakeSynth(theme: BgmSynth.Theme): ShortArray =
        if (theme == BgmSynth.Theme.NORMAL) normalPcm else feverPcm

    private fun player(out: FakeOutput, prepare: Boolean = true): BgmPlayer {
        val bgm = BgmPlayer(synth = ::fakeSynth, output = out)
        if (prepare) bgm.prepareNow()
        return bgm
    }

    @Test
    fun `게임을_시작하면_배경음이_난다`() {
        val out = FakeOutput()
        val bgm = player(out)
        bgm.start()
        assertTrue(out.playing)
        assertEquals(1, out.plays)
        assertSame(normalPcm, out.lastPcm)
    }

    @Test
    fun `폰이_무음_모드로_바뀌면_곧바로_멈춘다`() {
        val out = FakeOutput()
        val bgm = player(out)
        bgm.start()
        assertTrue(out.playing)

        bgm.setRingerNormal(false)

        assertFalse(out.playing)
        assertEquals(1, out.stops)
    }

    @Test
    fun `폰이_진동_모드여도_소리는_나지_않는다`() {
        // GameScreen 은 진동 모드도 ringerNormal=false 로 넘깁니다.
        val out = FakeOutput()
        val bgm = player(out)
        bgm.start()
        bgm.setRingerNormal(false)
        assertFalse(out.playing)
        // 진동 모드에서 피버로 바뀌어도 조용합니다.
        bgm.setTheme(BgmSynth.Theme.FEVER)
        assertFalse(out.playing)
        assertEquals(1, out.plays)
    }

    @Test
    fun `무음_모드에서_일반_모드로_돌아오면_게임_중이면_다시_난다`() {
        val out = FakeOutput()
        val bgm = player(out)
        bgm.start()
        bgm.setRingerNormal(false)
        assertFalse(out.playing)

        bgm.setRingerNormal(true)

        assertTrue(out.playing)
        assertEquals(2, out.plays)
    }

    @Test
    fun `무음_모드에서_게임을_시작해도_조용하고_돌아오면_난다`() {
        val out = FakeOutput()
        val bgm = player(out)
        bgm.setRingerNormal(false)

        bgm.start()
        assertFalse(out.playing)

        bgm.setRingerNormal(true)
        assertTrue(out.playing)
    }

    @Test
    fun `소리_토글이_꺼져_있으면_일반_모드여도_조용하다`() {
        val out = FakeOutput()
        val bgm = player(out)
        bgm.setEnabled(false)
        bgm.start()
        assertFalse(out.playing)

        // 무음 → 일반 모드 왕복으로도 소리가 나지 않아야 합니다(토글이 꺼져 있으므로).
        bgm.setRingerNormal(false)
        bgm.setRingerNormal(true)
        assertFalse(out.playing)
    }

    @Test
    fun `무음_모드에서_소리_토글을_켜도_조용하다`() {
        val out = FakeOutput()
        val bgm = player(out)
        bgm.setRingerNormal(false)
        bgm.start()
        bgm.setEnabled(true)
        assertFalse(out.playing)

        bgm.setRingerNormal(true)
        assertTrue(out.playing)
    }

    @Test
    fun `화면이_가려진_동안_일반_모드로_돌아와도_재생하지_않는다`() {
        val out = FakeOutput()
        val bgm = player(out)
        bgm.start()
        bgm.pause()
        bgm.setRingerNormal(false)
        bgm.setRingerNormal(true)
        assertFalse(out.playing)

        bgm.resume()
        assertTrue(out.playing)
    }

    @Test
    fun `게임오버_뒤에는_모드가_바뀌어도_다시_틀지_않는다`() {
        val out = FakeOutput()
        val bgm = player(out)
        bgm.start()
        bgm.stop()
        assertFalse(out.playing)

        bgm.setRingerNormal(false)
        bgm.setRingerNormal(true)
        assertFalse(out.playing)
        assertEquals(1, out.plays)
    }

    @Test
    fun `무음_모드에서_바뀐_피버_변주가_일반_모드에서_재생된다`() {
        val out = FakeOutput()
        val bgm = player(out)
        bgm.start()
        bgm.setRingerNormal(false)
        bgm.setTheme(BgmSynth.Theme.FEVER)
        assertFalse(out.playing)

        bgm.setRingerNormal(true)

        assertTrue(out.playing)
        assertSame(feverPcm, out.lastPcm)
    }

    @Test
    fun `음원_합성이_끝나기_전에는_재생하지_않는다`() {
        val out = FakeOutput()
        val bgm = player(out, prepare = false)
        bgm.start()
        assertFalse(out.playing)

        bgm.prepareNow()
        assertTrue(out.playing)
    }

    @Test
    fun `효과음만_끄고_켜도_벨소리_모드_규칙은_그대로다`() {
        val out = FakeOutput()
        val bgm = player(out)
        bgm.setRingerNormal(false)
        bgm.setEnabled(false)
        bgm.setEnabled(true)
        assertFalse(out.playing)
    }
}
