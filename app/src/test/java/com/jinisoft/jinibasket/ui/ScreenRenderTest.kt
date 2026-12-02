package com.jinisoft.jinibasket.ui

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.content.Context
import android.media.AudioManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.jinisoft.jinibasket.data.ScoreEntry
import com.jinisoft.jinibasket.game.BasketSize
import com.jinisoft.jinibasket.game.Lane
import com.jinisoft.jinibasket.game.CropKind
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * 실기기 없이 화면을 실제로 그려 PNG 로 저장합니다(로보렉트릭 + Compose).
 * 배치가 겹치거나 잘리는지 눈으로 확인하는 용도입니다.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenRenderTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val outDir = File("build/preview").apply { mkdirs() }

    private fun save(name: String) {
        val view = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(
            view.width.coerceAtLeast(1),
            view.height.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        view.draw(AndroidCanvas(bitmap))
        File(outDir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("saved ${File(outDir, name).absolutePath} ${bitmap.width}x${bitmap.height}")
    }

    @Test
    fun renderStartAndPlay() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MaterialTheme { JiniBasketApp() }
        }
        repeat(12) { rule.mainClock.advanceTimeByFrame() }
        save("01-start.png")

        rule.onNodeWithText("시작하기").performClick()
        // 3초 카운트다운이 끝나고 작물이 내려오는 장면까지
        repeat(330) { rule.mainClock.advanceTimeByFrame() }
        save("02-play.png")
    }

    @Test
    fun renderGameOver() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MaterialTheme { JiniBasketApp() }
        }
        repeat(6) { rule.mainClock.advanceTimeByFrame() }
        rule.onNodeWithText("시작하기").performClick()
        // 아무것도 받지 않고 계속 놓쳐 게임오버까지
        repeat(60 * 40) { rule.mainClock.advanceTimeByFrame() }
        save("03-gameover.png")
    }

    @Test
    fun renderStartInSilentMode() {
        // 폰이 무음 모드일 때 시작 화면: 소리·진동이 나지 않는다는 안내가 보이는지 확인합니다.
        val context = ApplicationProvider.getApplicationContext<Context>()
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT

        rule.mainClock.autoAdvance = false
        rule.setContent {
            MaterialTheme { JiniBasketApp() }
        }
        repeat(12) { rule.mainClock.advanceTimeByFrame() }
        save("06-start-silent.png")

        // 게임 화면 HUD 에도 '폰 무음' 표시가 들어가는지 확인합니다.
        rule.onNodeWithText("시작하기").performClick()
        repeat(30) { rule.mainClock.advanceTimeByFrame() }
        save("07-play-silent.png")
    }

    @Test
    fun renderArenaWithBasket() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Canvas(Modifier.fillMaxSize()) {
                drawBackdrop(1.5f, 0f)
                val w = size.width
                val h = size.height
                for (lane in Lane.entries) {
                    val shape = Arena.shape(lane)
                    drawPad(
                        center = Offset(shape.catchX * w, shape.catchY * h),
                        halfWidth = w * 0.130f,
                        active = lane == Lane.TOP_LEFT,
                        time = 1.5f,
                        dropFrom = Offset(shape.rampToX * w, shape.rampToY * h)
                    )
                    drawRamp(
                        from = Offset(shape.rampFromX * w, shape.rampFromY * h),
                        to = Offset(shape.rampToX * w, shape.rampToY * h),
                        highlight = if (lane == Lane.TOP_LEFT) 0.7f else 0f
                    )
                }
                val tl = Arena.shape(Lane.TOP_LEFT)
                drawBasket(
                    rimCenter = Offset(tl.catchX * w, tl.catchY * h),
                    widthPx = BasketSize.MEDIUM.widthFactor * w,
                    flash = 0.9f,
                    time = 1.5f
                )
                // 오른쪽 바구니(대)도 함께 그려 두 바구니 배치를 확인합니다.
                val br = Arena.shape(Lane.BOTTOM_RIGHT)
                drawBasket(
                    rimCenter = Offset(br.catchX * w, br.catchY * h),
                    widthPx = BasketSize.LARGE.widthFactor * w,
                    flash = 0f,
                    time = 1.5f
                )
                // 받침선에 막 닿은 참외(이제 대 바구니)
                drawCrop(
                    kind = CropKind.KOREAN_MELON,
                    center = Offset(tl.catchX * w, tl.catchY * h - w * 0.03f),
                    radius = w * CropKind.KOREAN_MELON.radius,
                    rotation = 40f,
                    neon = false,
                    time = 1.5f
                )
                // 굴러 내려오는 수박(대 바구니가 필요)
                val tr = Arena.shape(Lane.TOP_RIGHT)
                drawCrop(
                    kind = CropKind.WATERMELON,
                    center = Offset(
                        (tr.rampFromX + (tr.rampToX - tr.rampFromX) * 0.75f) * w,
                        (tr.rampFromY + (tr.rampToY - tr.rampFromY) * 0.75f) * h - w * 0.03f
                    ),
                    radius = w * CropKind.WATERMELON.radius,
                    rotation = 300f,
                    neon = false,
                    time = 1.5f
                )
                // 형광 밤이 떨어지는 중
                val bl = Arena.shape(Lane.BOTTOM_LEFT)
                drawCrop(
                    kind = CropKind.CHESTNUT,
                    center = Offset(bl.catchX * w, (bl.rampToY + (bl.catchY - bl.rampToY) * 0.45f) * h),
                    radius = w * CropKind.CHESTNUT.radius,
                    rotation = 60f,
                    neon = true,
                    time = 1.5f
                )
            }
        }
        repeat(6) { rule.mainClock.advanceTimeByFrame() }
        save("05-arena.png")
    }

@Test
    fun renderSettingsAndRanking() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MaterialTheme {
                SettingsPanel(
                    version = "1.2.0",
                    internetAllowed = true,
                    onToggleInternet = {},
                    hapticOn = true,
                    soundOn = false,
                    ringerMode = android.media.AudioManager.RINGER_MODE_NORMAL,
                    onToggleHaptic = {},
                    onToggleSound = {},
                    onOpenUpdate = {},
                    onClose = {}
                )
            }
        }
        repeat(6) { rule.mainClock.advanceTimeByFrame() }
        save("12-settings.png")
    }

    @Test
    fun renderRanking() {
        rule.mainClock.autoAdvance = false
        val now = 1_764_700_000_000L // 2025-11-xx
        val entries = listOf(
            ScoreEntry(412, level = 14, maxCombo = 22, clearedLevels = 13, victory = false, playedAt = now),
            ScoreEntry(388, level = 20, maxCombo = 17, clearedLevels = 20, victory = true, playedAt = now - 86_400_000L),
            ScoreEntry(305, level = 11, maxCombo = 14, clearedLevels = 10, victory = false, playedAt = now - 2 * 86_400_000L),
            ScoreEntry(271, level = 9, maxCombo = 11, clearedLevels = 8, victory = false, playedAt = now - 3 * 86_400_000L),
            ScoreEntry(190, level = 6, maxCombo = 9, clearedLevels = 5, victory = false, playedAt = now - 4 * 86_400_000L)
        )
        rule.setContent {
            MaterialTheme {
                RankingPanel(entries = entries, onClose = {})
            }
        }
        repeat(6) { rule.mainClock.advanceTimeByFrame() }
        save("13-ranking.png")
    }

    @Test
    fun renderArtGallery() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Canvas(Modifier.fillMaxSize()) {
                drawBackdrop(3.2f, 1f) // 피버 중 배경
                // 과일 13종을 격자로 (5열)
                val columns = 5
                val cellW = size.width / columns
                val cellH = size.height * 0.125f
                CropKind.entries.forEachIndexed { i, kind ->
                    val col = i % columns
                    val row = i / columns
                    drawCrop(
                        kind = kind,
                        center = Offset(
                            cellW * (col + 0.5f),
                            size.height * 0.08f + cellH * row
                        ),
                        radius = size.width * 0.072f,
                        rotation = if (row % 2 == 0) 0f else 25f,
                        neon = i % 4 == 0,
                        time = 3.2f
                    )
                }
                BasketSize.entries.forEachIndexed { i, size2 ->
                    drawBasket(
                        rimCenter = Offset(size.width * (0.2f + i * 0.3f), size.height * 0.66f),
                        widthPx = size2.widthFactor * size.width,
                        flash = if (i == 1) 1f else 0f,
                        time = 3.2f
                    )
                }
                drawRamp(
                    from = Offset(size.width * 0.1f, size.height * 0.80f),
                    to = Offset(size.width * 0.45f, size.height * 0.92f),
                    highlight = 0.7f
                )
            }
        }
        repeat(6) { rule.mainClock.advanceTimeByFrame() }
        save("04-art.png")
    }
}
