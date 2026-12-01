package com.jinisoft.jinibasket.fx

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * 합성한 BGM([BgmSynth])을 실제로 들려주는 재생기.
 *
 * - 앱이 켜지면 [prepare] 로 두 테마(평소·피버)를 미리 만들어 둡니다(UI 를 막지 않게 백그라운드).
 * - 게임 중 [start], 피버가 켜지면 [setTheme] 로 변주로 바꾸고, 피버가 끝나면 다시 평소 곡으로.
 * - 화면이 가려지면 [pause], 돌아오면 [resume]. 게임오버·홈으로 나가면 [stop].
 * - 소리 토글은 [setEnabled] 로 효과음과 함께 끄고 켭니다.
 */
class BgmPlayer {

    companion object {
        private const val TAG = "JiniBgm"
        private const val BGM_VOLUME = 0.55f
    }

    private val buffers = ConcurrentHashMap<BgmSynth.Theme, ShortArray>()
    private val renderer: ExecutorService =
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "jini-bgm-synth").apply { isDaemon = true }
        }

    private val lock = Any()
    private var track: AudioTrack? = null
    private var trackTheme: BgmSynth.Theme? = null

    @Volatile private var enabled = true

    /** 게임이 돌아가고 있어 음악이 나와야 하는 상태. */
    @Volatile private var wanted = false

    /** 화면이 가려져 잠시 멈춘 상태. */
    @Volatile private var suspended = false

    @Volatile private var theme = BgmSynth.Theme.NORMAL

    @Volatile private var prepared = false

    /** 두 테마의 음원을 미리 만듭니다. 준비가 끝나면 원하는 상태에 맞춰 스스로 재생합니다. */
    fun prepare() {
        renderer.execute {
            runCatching {
                for (t in BgmSynth.Theme.entries) {
                    buffers[t] = BgmSynth.render(t)
                }
            }
            prepared = true
            synchronized(lock) {
                if (wanted && enabled && !suspended) startLocked(theme)
            }
        }
    }

    /** 효과음과 함께 배경음도 켜고 끕니다. */
    fun setEnabled(on: Boolean) {
        enabled = on
        synchronized(lock) {
            if (!on) {
                stopLocked()
            } else if (wanted && !suspended && prepared) {
                startLocked(theme)
            }
        }
    }

    /** 게임 시작: 평소 곡부터 재생합니다. */
    fun start() {
        theme = BgmSynth.Theme.NORMAL
        wanted = true
        suspended = false
        synchronized(lock) { if (enabled && prepared) startLocked(theme) }
    }

    /** 피버 ↔ 평소 곡 전환. 재생 중이 아니면 기억만 해 둡니다. */
    fun setTheme(next: BgmSynth.Theme) {
        if (theme == next) return
        theme = next
        synchronized(lock) {
            if (wanted && enabled && !suspended && prepared) startLocked(theme)
        }
    }

    /** 홈 버튼 등으로 앱이 가려질 때. */
    fun pause() {
        suspended = true
        synchronized(lock) {
            val t = track
            runCatching { if (t?.playState == AudioTrack.PLAYSTATE_PLAYING) t.pause() }
        }
    }

    /** 앱으로 돌아왔을 때. */
    fun resume() {
        suspended = false
        synchronized(lock) {
            if (!wanted || !enabled || !prepared) return
            if (trackTheme == theme) {
                runCatching { track?.play() }
            } else {
                startLocked(theme)
            }
        }
    }

    /** 게임오버·홈 이동: 음악을 정리합니다. */
    fun stop() {
        wanted = false
        suspended = false
        synchronized(lock) { stopLocked() }
    }

    fun release() {
        wanted = false
        synchronized(lock) { stopLocked() }
        runCatching { renderer.shutdownNow() }
    }

    // ---------------------------------------------------------------- 내부

    private fun startLocked(target: BgmSynth.Theme) {
        if (track != null && trackTheme == target) {
            runCatching { track?.play() }
            return
        }
        stopLocked()
        val pcm = buffers[target] ?: return
        runCatching {
            val audio = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(BgmSynth.SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build()
            val written = audio.write(pcm, 0, pcm.size)
            if (written <= 0) {
                audio.release()
                android.util.Log.w(TAG, "BGM 버퍼를 쓰지 못했습니다: $written")
                return
            }
            audio.setLoopPoints(0, pcm.size, -1)
            audio.setVolume(BGM_VOLUME)
            audio.play()
            track = audio
            trackTheme = target
        }.onFailure { error ->
            android.util.Log.w(TAG, "BGM 재생 실패", error)
        }
    }

    private fun stopLocked() {
        val t = track ?: return
        track = null
        trackTheme = null
        runCatching { t.stop() }
        runCatching { t.flush() }
        runCatching { t.release() }
    }
}
