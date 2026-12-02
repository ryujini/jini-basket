package com.jinisoft.jinibasket.fx

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * 앱이 켜져 있는 동안 폰의 벨소리 모드가 바뀌면 바로 알아채는지(방송 수신) 확인합니다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class RingerModeWatcherTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val audioManager: AudioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    @Test
    fun `무음_모드로_바뀌면_바뀐_모드를_알려_준다`() {
        val seen = mutableListOf<Int>()
        val watcher = RingerModeWatcher(context) { seen += it }
        watcher.start()
        try {
            audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT
            context.sendBroadcast(Intent(AudioManager.RINGER_MODE_CHANGED_ACTION))
            shadowOf(Looper.getMainLooper()).idle()

            assertEquals(listOf(AudioManager.RINGER_MODE_SILENT), seen)
        } finally {
            watcher.stop()
        }
    }

    @Test
    fun `일반_모드로_돌아오면_다시_알려_준다`() {
        val seen = mutableListOf<Int>()
        val watcher = RingerModeWatcher(context) { seen += it }
        watcher.start()
        try {
            audioManager.ringerMode = AudioManager.RINGER_MODE_VIBRATE
            context.sendBroadcast(Intent(AudioManager.RINGER_MODE_CHANGED_ACTION))
            shadowOf(Looper.getMainLooper()).idle()

            audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
            context.sendBroadcast(Intent(AudioManager.RINGER_MODE_CHANGED_ACTION))
            shadowOf(Looper.getMainLooper()).idle()

            assertEquals(
                listOf(AudioManager.RINGER_MODE_VIBRATE, AudioManager.RINGER_MODE_NORMAL),
                seen
            )
        } finally {
            watcher.stop()
        }
    }

    @Test
    fun `지금_모드를_읽어_온다`() {
        audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT
        assertEquals(AudioManager.RINGER_MODE_SILENT, currentRingerMode(context))
    }

    @Test
    fun `멈춘_뒤에는_모드가_바뀌어도_알리지_않는다`() {
        val seen = mutableListOf<Int>()
        val watcher = RingerModeWatcher(context) { seen += it }
        watcher.start()
        watcher.stop()

        audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT
        context.sendBroadcast(Intent(AudioManager.RINGER_MODE_CHANGED_ACTION))
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(emptyList<Int>(), seen)
    }
}
