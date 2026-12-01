package com.jinisoft.jinibasket.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.jinisoft.jinibasket.update.UpdateBus
import com.jinisoft.jinibasket.update.UpdateChecker
import com.jinisoft.jinibasket.update.UpdatePhase
import com.jinisoft.jinibasket.update.UpdateState
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * 업데이트 화면이 실기기 없이도 제대로 그려지는지 눈으로 확인합니다(로보렉트릭).
 * CI 에서는 `*ScreenRenderTest*` 제외 규칙으로 건너뜁니다.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class UpdatePanelScreenRenderTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val outDir = File("build/preview").apply { mkdirs() }

    @After
    fun reset() {
        UpdateBus.set(UpdateState())
    }

    private fun save(name: String) {
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(
            view.width.coerceAtLeast(1),
            view.height.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        view.draw(android.graphics.Canvas(bitmap))
        File(outDir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("saved ${File(outDir, name).absolutePath} ${bitmap.width}x${bitmap.height}")
    }

    @Test
    fun renderUpdatePanelWithNewVersion() {
        UpdateBus.set(
            UpdateState(
                phase = UpdatePhase.AVAILABLE,
                status = "새 버전 v1.1.1이 있어요.",
                info = UpdateChecker.Info(
                    tag = "v1.1.1",
                    version = "1.1.1",
                    pageUrl = "https://github.com/ryujini/jini-basket/releases/tag/v1.1.1",
                    notes = "백그라운드 업데이트 추가\n- 앱을 켜면 새 버전을 미리 받아 둡니다.\n- 다 받으면 '지금 바로 업데이트할까요?' 를 물어봅니다.",
                    publishedAt = "2026-12-02T00:00:00Z",
                    apk = UpdateChecker.Apk(
                        name = "jini-basket-v1.1.1.apk",
                        url = "https://example.com/jini-basket-v1.1.1.apk",
                        sizeBytes = 5_452_595L,
                    ),
                ),
            )
        )
        rule.setContent {
            MaterialTheme {
                UpdatePanel(onClose = {})
            }
        }
        repeat(6) { rule.mainClock.advanceTimeByFrame() }
        save("10-update-panel.png")
    }

    @Test
    fun renderUpdatePanelDownloading() {
        UpdateBus.set(
            UpdateState(
                phase = UpdatePhase.DOWNLOADING,
                status = "내려받는 중 42% (2.2 MB / 5.2 MB)",
                percent = 0.42f,
                info = UpdateChecker.Info(
                    tag = "v1.1.1",
                    version = "1.1.1",
                    pageUrl = "",
                    notes = "",
                    publishedAt = "",
                    apk = null,
                ),
            )
        )
        rule.setContent {
            MaterialTheme {
                UpdatePanel(onClose = {})
            }
        }
        repeat(6) { rule.mainClock.advanceTimeByFrame() }
        save("11-update-downloading.png")
    }
}
