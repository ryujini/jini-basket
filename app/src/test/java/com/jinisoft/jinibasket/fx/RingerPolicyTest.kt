package com.jinisoft.jinibasket.fx

import android.media.AudioManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 폰의 벨소리 모드(일반·진동·무음)에 따라 소리·진동을 내도 되는지 판단하는 규칙 검사.
 *
 * 미디어 볼륨이 0보다 커도 무음·진동 모드에서는 소리가 나지 않아야 합니다(v1.1.1 수정).
 */
class RingerPolicyTest {

    private val normal = AudioManager.RINGER_MODE_NORMAL
    private val vibrate = AudioManager.RINGER_MODE_VIBRATE
    private val silent = AudioManager.RINGER_MODE_SILENT

    @Test
    fun `일반_모드에서만_일반_모드로_본다`() {
        assertTrue(RingerPolicy.isRingerNormal(normal))
        assertFalse(RingerPolicy.isRingerNormal(vibrate))
        assertFalse(RingerPolicy.isRingerNormal(silent))
        assertFalse(RingerPolicy.isRingerNormal(-1))
    }

    @Test
    fun `무음_모드만_무음으로_본다`() {
        assertFalse(RingerPolicy.isSilent(normal))
        assertFalse(RingerPolicy.isSilent(vibrate))
        assertTrue(RingerPolicy.isSilent(silent))
    }

    @Test
    fun `소리는_토글이_켜지고_폰이_일반_모드일_때만_난다`() {
        assertTrue(RingerPolicy.soundAllowed(true, normal))
    }

    @Test
    fun `진동_모드에서는_토글이_켜져도_소리가_나지_않는다`() {
        assertFalse(RingerPolicy.soundAllowed(true, vibrate))
    }

    @Test
    fun `무음_모드에서는_토글이_켜져도_소리가_나지_않습니다`() {
        assertFalse(RingerPolicy.soundAllowed(true, silent))
    }

    @Test
    fun `앱_소리_토글이_꺼져_있으면_일반_모드여도_소리가_나지_않는다`() {
        assertFalse(RingerPolicy.soundAllowed(false, normal))
        assertFalse(RingerPolicy.soundAllowed(false, vibrate))
        assertFalse(RingerPolicy.soundAllowed(false, silent))
    }

    @Test
    fun `진동은_일반_모드와_진동_모드에서_울린다`() {
        assertTrue(RingerPolicy.hapticsAllowed(true, normal))
        assertTrue(RingerPolicy.hapticsAllowed(true, vibrate))
    }

    @Test
    fun `무음_모드에서는_진동도_울리지_않는다`() {
        assertFalse(RingerPolicy.hapticsAllowed(true, silent))
    }

    @Test
    fun `진동_토글이_꺼져_있으면_어느_모드에서도_울리지_않는다`() {
        assertFalse(RingerPolicy.hapticsAllowed(false, normal))
        assertFalse(RingerPolicy.hapticsAllowed(false, vibrate))
        assertFalse(RingerPolicy.hapticsAllowed(false, silent))
    }

    @Test
    fun `벨소리_모드_값을_알_수_없어도_일반_모드로_본다`() {
        // 실제 앱에서는 읽지 못하면 currentRingerMode() 가 일반 모드를 돌려줍니다.
        assertTrue(RingerPolicy.soundAllowed(true, AudioManager.RINGER_MODE_NORMAL))
    }
}
