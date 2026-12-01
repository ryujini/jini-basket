package com.jinisoft.jinibasket.fx

import android.media.AudioManager
import android.media.ToneGenerator

/**
 * 효과음 담당. 별도 음원 파일 없이 안드로이드 기본 톤(ToneGenerator)으로
 * 바구니 이동·크기 전환·받기·형광·피버·실패 소리를 냅니다.
 */
class Sfx {

    private var tone: ToneGenerator? = null

    var enabled: Boolean = true

    private fun gen(): ToneGenerator? {
        tone?.let { return it }
        val created = runCatching {
            ToneGenerator(AudioManager.STREAM_MUSIC, 72)
        }.getOrNull()
        tone = created
        return created
    }

    private fun play(type: Int, millis: Int) {
        if (!enabled) return
        runCatching { gen()?.startTone(type, millis) }
    }

    fun move() = play(ToneGenerator.TONE_PROP_BEEP, 40)

    fun sizeSwitch() = play(ToneGenerator.TONE_DTMF_5, 35)

    fun catchLarge() = play(ToneGenerator.TONE_PROP_ACK, 130)

    fun catchMedium() = play(ToneGenerator.TONE_DTMF_9, 70)

    fun catchSmall() = play(ToneGenerator.TONE_DTMF_1, 45)

    fun catchNeon() = play(ToneGenerator.TONE_CDMA_PIP, 90)

    fun fever() = play(ToneGenerator.TONE_PROP_ACK, 260)

    fun miss() = play(ToneGenerator.TONE_PROP_NACK, 220)

    /** 레벨 클리어: 맑게 올라가는 확인음 */
    fun levelClear() = play(ToneGenerator.TONE_PROP_PROMPT, 180)

    /** 전체 클리어: 길게 울리는 축하음 */
    fun victory() = play(ToneGenerator.TONE_PROP_ACK, 420)

    fun gameOver() = play(ToneGenerator.TONE_PROP_NACK, 380)

    fun button() = play(ToneGenerator.TONE_PROP_BEEP2, 30)

    fun dispose() {
        runCatching { tone?.release() }
        tone = null
    }
}
