package com.jinisoft.jinibasket.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Text
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.Lifecycle
import com.jinisoft.jinibasket.data.BestScore
import com.jinisoft.jinibasket.fx.Haptics
import com.jinisoft.jinibasket.fx.Sfx
import com.jinisoft.jinibasket.game.BasketSize
import com.jinisoft.jinibasket.game.CropKind
import com.jinisoft.jinibasket.game.FallingCrop
import com.jinisoft.jinibasket.game.GameEngine
import com.jinisoft.jinibasket.game.GameEvent
import com.jinisoft.jinibasket.game.Lane
import com.jinisoft.jinibasket.game.MissReason
import kotlin.math.roundToInt

private val Night = Color(0xFF080D24)
private val Accent = Color(0xFF4CF0D4)
private val Amber = Color(0xFFFFC94D)
private val NeonPink = Color(0xFFFF3FD0)
private val SoftText = Color(0xFFC7D0F0)

private enum class Phase { START, PLAYING, OVER }

private data class Hud(
    val score: Int,
    val hearts: Int,
    val combo: Int,
    val neon: Int,
    val fever: Float,
    val best: Int
)

private data class RunSummary(
    val score: Int,
    val best: Int,
    val caught: Int,
    val maxCombo: Int,
    val newRecord: Boolean
)

@Composable
fun JiniBasketApp() {
    val context = LocalContext.current
    val haptics = remember { Haptics(context) }
    val sfx = remember { Sfx() }
    val store = remember { BestScore(context) }
    val engine = remember { GameEngine() }
    val fx = remember { FxState() }

    var phase by remember { mutableStateOf(Phase.START) }
    var hud by remember { mutableStateOf(Hud(0, GameEngine.START_HEARTS, 0, 0, 0f, store.best)) }
    var summary by remember { mutableStateOf<RunSummary?>(null) }
    var hapticOn by remember { mutableStateOf(true) }
    var soundOn by remember { mutableStateOf(true) }
    var paused by remember { mutableStateOf(false) }
    var countdown by remember { mutableStateOf(0f) }
    val frame = remember { mutableIntStateOf(0) }

    LaunchedEffect(hapticOn) { haptics.enabled = hapticOn }
    LaunchedEffect(soundOn) { sfx.enabled = soundOn }

    fun refreshHud() {
        val next = Hud(
            score = engine.score,
            hearts = engine.hearts,
            combo = engine.combo,
            neon = engine.neonCollected,
            fever = engine.feverRemaining,
            best = maxOf(store.best, engine.score)
        )
        val rounded = next.copy(fever = (next.fever * 10f).roundToInt() / 10f)
        if (rounded != hud) hud = rounded
    }

    fun lanePoint(lane: Lane): Offset = Arena.catchPoint(lane)

    fun handle(event: GameEvent) {
        when (event) {
            is GameEvent.BasketMoved -> {
                haptics.basketMove()
                sfx.move()
                fx.flashBasket()
                val p = lanePoint(event.lane)
                fx.burst(p.x, p.y, Accent, 7, 0.5f)
            }

            is GameEvent.SizeChanged -> {
                haptics.sizeSwitch()
                sfx.sizeSwitch()
            }

            is GameEvent.Caught -> {
                if (event.neon) {
                    haptics.catchNeon()
                    sfx.catchNeon()
                } else {
                    when (event.kind.size) {
                        BasketSize.LARGE -> { haptics.catchLarge(); sfx.catchLarge() }
                        BasketSize.MEDIUM -> { haptics.catchMedium(); sfx.catchMedium() }
                        BasketSize.SMALL -> { haptics.catchSmall(); sfx.catchSmall() }
                    }
                }
                val p = lanePoint(event.lane)
                val color = when {
                    event.neon -> Color(event.kind.neonColorArgb)
                    event.fever -> Amber
                    else -> Color.White
                }
                fx.burst(p.x, p.y - 0.02f, color, if (event.neon) 26 else 16, if (event.neon) 1.4f else 1f)
                fx.popup(
                    x = p.x,
                    y = p.y - 0.06f,
                    text = "+${event.points}",
                    color = color,
                    ttl = 0.95f,
                    scale = if (event.fever) 1.25f else 1f
                )
                if (event.combo >= 3) {
                    fx.popup(
                        x = p.x,
                        y = p.y - 0.13f,
                        text = "${event.combo} COMBO",
                        color = Amber,
                        ttl = 0.8f,
                        scale = 0.8f
                    )
                }
            }

            is GameEvent.Missed -> {
                haptics.miss()
                sfx.miss()
                fx.shake(0.022f, 0.4f)
                val p = lanePoint(event.lane)
                fx.burst(p.x, p.y, Color(0xFFFF5C7A), 20, 1.2f)
                val label = when (event.reason) {
                    MissReason.NO_BASKET -> "놓쳤다!"
                    MissReason.WRONG_LANE -> "다른 자리!"
                    MissReason.WRONG_SIZE -> "크기 안 맞아!"
                }
                fx.popup(p.x, p.y - 0.05f, label, Color(0xFFFF8095), 0.9f, 0.9f)
            }

            is GameEvent.FeverStarted -> {
                haptics.fever()
                sfx.fever()
                fx.flashFever()
                fx.shake(0.012f, 0.5f)
                repeat(3) { i ->
                    fx.burst(0.20f + i * 0.30f, 0.35f + i * 0.12f, NeonPink, 22, 1.5f)
                }
                fx.popup(0.5f, 0.38f, "FEVER ×2!", Color(0xFFFFEB3B), 1.5f, 1.9f)
            }

            GameEvent.FeverEnded -> {
                fx.popup(0.5f, 0.34f, "피버 끝", SoftText, 1.0f, 1.2f)
            }

            GameEvent.GameOver -> {
                haptics.gameOver()
                sfx.gameOver()
                fx.shake(0.035f, 0.6f)
                val isRecord = store.record(engine.score, engine.maxCombo)
                summary = RunSummary(
                    score = engine.score,
                    best = store.best,
                    caught = engine.caught,
                    maxCombo = engine.maxCombo,
                    newRecord = isRecord
                )
                refreshHud()
                phase = Phase.OVER
            }
        }
        refreshHud()
    }

    fun startGame() {
        engine.start()
        fx.clear()
        summary = null
        paused = false
        countdown = 3f
        phase = Phase.PLAYING
        hud = Hud(0, GameEngine.START_HEARTS, 0, 0, 0f, store.best)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { paused = true }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { paused = false }

    // 하나의 프레임 루프: 배경 애니메이션은 항상, 게임 규칙은 놀이 중에만.
    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
            last = now
            fx.update(dt)
            if (phase == Phase.PLAYING && !paused) {
                if (countdown > 0f) {
                    // 시작 전 3·2·1: 이 동안에는 작물이 떨어지지 않습니다.
                    countdown = (countdown - dt).coerceAtLeast(0f)
                } else {
                    engine.update(dt)
                    val events = engine.drainEvents()
                    for (e in events) handle(e)
                    refreshHud()
                }
            }
            frame.intValue++
        }
    }

    val frameTick: () -> Int = { frame.intValue }

    Box(Modifier.fillMaxSize().background(Night)) {
        Canvas(Modifier.fillMaxSize()) {
            frameTick()
            val feverLevel =
                ((if (engine.isFeverActive) 0.9f else 0f) + fx.feverFlash * 0.7f).coerceIn(0f, 1f)
            drawBackdrop(fx.time, feverLevel)
        }

        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            if (phase != Phase.START) {
                HudBar(
                    hud = hud,
                    hapticOn = hapticOn,
                    soundOn = soundOn,
                    onToggleHaptic = { hapticOn = !hapticOn; haptics.button() },
                    onToggleSound = { soundOn = !soundOn; sfx.button() }
                )
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (phase == Phase.PLAYING || phase == Phase.OVER) {
                    Playfield(
                        engine = engine,
                        fx = fx,
                        frameTick = frameTick,
                        onLaneTap = { lane -> engine.moveBasket(lane) }
                    )
                    if (paused && phase == Phase.PLAYING) {
                        PausedOverlay(onResume = { paused = false })
                    } else if (countdown > 0f) {
                        CountdownOverlay(countdown)
                    }
                }
            }
            if (phase == Phase.PLAYING) {
                BasketBar(
                    selected = engine.basketSize,
                    onSelect = { engine.selectSize(it); haptics.button(); sfx.button() }
                )
            } else {
                Spacer(Modifier.height(16.dp))
            }
        }

        if (phase == Phase.START) {
            StartOverlay(
                best = store.best,
                hapticOn = hapticOn,
                soundOn = soundOn,
                onToggleHaptic = { hapticOn = !hapticOn; haptics.button() },
                onToggleSound = { soundOn = !soundOn; sfx.button() },
                onStart = { haptics.button(); sfx.button(); startGame() }
            )
        }
        if (phase == Phase.OVER) {
            summary?.let { s ->
                GameOverOverlay(
                    summary = s,
                    onRetry = { haptics.button(); sfx.button(); startGame() },
                    onHome = {
                        haptics.button()
                        sfx.button()
                        phase = Phase.START
                        fx.clear()
                        engine.stop()
                    }
                )
            }
        }
    }
}

// ------------------------------------------------------------------ 놀이 화면

@Composable
private fun Playfield(
    engine: GameEngine,
    fx: FxState,
    frameTick: () -> Int,
    onLaneTap: (Lane) -> Unit
) {
    val laneTap by rememberUpdatedState(onLaneTap)
    val textPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                val w = size.width.toFloat().coerceAtLeast(1f)
                val h = size.height.toFloat().coerceAtLeast(1f)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    laneTap(Arena.laneAt(down.position.x / w, down.position.y / h))
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        if (change.positionChanged()) {
                            laneTap(Arena.laneAt(change.position.x / w, change.position.y / h))
                            change.consume()
                        }
                    }
                }
            }
    ) {
        frameTick() // 매 프레임 다시 그리기
        val w = size.width
        val h = size.height
        val (sx, sy) = fx.shakeOffset()

        withTransform({
            translate(sx * w, sy * h)
        }) {
            // 받침대 + 경사로
            for (lane in Lane.entries) {
                val shape = Arena.shape(lane)
                val catchPoint = Offset(shape.catchX * w, shape.catchY * h)
                val rampEnd = Offset(shape.rampToX * w, shape.rampToY * h)
                val active = engine.basketLane == lane
                drawPad(
                    center = catchPoint,
                    halfWidth = w * 0.130f,
                    active = active,
                    time = fx.time,
                    dropFrom = rampEnd
                )
                drawRamp(
                    from = Offset(shape.rampFromX * w, shape.rampFromY * h),
                    to = rampEnd,
                    highlight = if (active) 0.7f else 0f
                )
            }

            // 바구니
            engine.basketLane?.let { lane ->
                val shape = Arena.shape(lane)
                drawBasket(
                    rimCenter = Offset(shape.catchX * w, shape.catchY * h),
                    widthPx = engine.basketSize.widthFactor * w,
                    flash = fx.basketFlash,
                    time = fx.time
                )
            }

            // 떨어지는 작물
            for (crop in engine.crops) {
                val shape = Arena.shape(crop.lane)
                val rampFrom = Offset(shape.rampFromX * w, shape.rampFromY * h)
                val rampEnd = Offset(shape.rampToX * w, shape.rampToY * h)
                val catchPoint = Offset(shape.catchX * w, shape.catchY * h)
                val radius = crop.kind.radius * w
                val p = crop.progress
                val pos: Offset
                val rotation: Float
                if (p < FallingCrop.ROLL_END) {
                    val u = (p / FallingCrop.ROLL_END).coerceIn(0f, 1f)
                    pos = Offset(
                        rampFrom.x + (rampEnd.x - rampFrom.x) * u,
                        rampFrom.y + (rampEnd.y - rampFrom.y) * u - radius * 0.35f
                    )
                    rotation = u * 520f
                } else {
                    val u = ((p - FallingCrop.ROLL_END) /
                        (1f - FallingCrop.ROLL_END)).coerceIn(0f, 1f)
                    pos = Offset(catchPoint.x, rampEnd.y + (catchPoint.y - rampEnd.y) * u * u)
                    rotation = 520f + u * 90f
                }
                // 그림자
                drawOval(
                    color = Color(0x55000000),
                    topLeft = Offset(catchPoint.x - radius * 0.9f, catchPoint.y + radius * 0.55f),
                    size = androidx.compose.ui.geometry.Size(radius * 1.8f, radius * 0.45f)
                )
                drawCrop(
                    kind = crop.kind,
                    center = pos,
                    radius = radius,
                    rotation = rotation,
                    neon = crop.neon,
                    time = fx.time
                )
            }

            // 파티클
            for (p in fx.particles) {
                val a = (p.life / p.ttl).coerceIn(0f, 1f)
                drawCircle(
                    color = p.color.copy(alpha = p.color.alpha * a),
                    radius = p.size * w,
                    center = Offset(p.x * w, p.y * h)
                )
            }

            // 점수 팝업
            for (pop in fx.popups) {
                val a = (pop.life / pop.ttl).coerceIn(0f, 1f)
                val grow = 1f + (1f - a) * 0.25f
                textPaint.textSize = w * 0.066f * pop.scale * grow
                textPaint.style = Paint.Style.STROKE
                textPaint.strokeWidth = w * 0.008f
                textPaint.color = android.graphics.Color.argb((a * 220).toInt(), 6, 4, 20)
                drawContext.canvas.nativeCanvas.drawText(pop.text, pop.x * w, pop.y * h, textPaint)
                textPaint.style = Paint.Style.FILL
                textPaint.color = pop.color.copy(alpha = a).toArgb()
                drawContext.canvas.nativeCanvas.drawText(pop.text, pop.x * w, pop.y * h, textPaint)
            }
        }
    }
}

// ------------------------------------------------------------------ HUD

@Composable
private fun HudBar(
    hud: Hud,
    hapticOn: Boolean,
    soundOn: Boolean,
    onToggleHaptic: () -> Unit,
    onToggleSound: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0x33101942))
            .border(1.dp, Color(0x334CF0D4), RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1.1f)) {
                Text(
                    text = "SCORE",
                    color = Accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp
                )
                Text(
                    text = "${hud.score}",
                    color = Color.White,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    style = TextStyle(shadow = Shadow(Color(0xAA4CF0D4), Offset(0f, 0f), 16f))
                )
                if (hud.combo >= 2) {
                    Text(
                        text = "${hud.combo} COMBO",
                        color = Amber,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Column(Modifier.weight(1.3f), horizontalAlignment = Alignment.CenterHorizontally) {
                Row {
                    repeat(GameEngine.START_HEARTS) { i ->
                        Text(
                            text = if (i < hud.hearts) "❤\uFE0F" else "\uD83E\uDD0D",
                            fontSize = 20.sp
                        )
                        Spacer(Modifier.width(2.dp))
                    }
                }
                Spacer(Modifier.height(4.dp))
                NeonDots(hud.neon)
            }
            Row(Modifier.weight(0.9f), horizontalArrangement = Arrangement.End) {
                ToggleChip(if (hapticOn) "📳" else "📴", hapticOn, onToggleHaptic)
                Spacer(Modifier.width(6.dp))
                ToggleChip(if (soundOn) "🔊" else "🔇", soundOn, onToggleSound)
            }
        }
        if (hud.fever > 0f) {
            Spacer(Modifier.height(8.dp))
            FeverGauge(hud.fever)
        } else {
            Spacer(Modifier.height(2.dp))
            Text(
                text = "형광 작물 ${GameEngine.NEON_REQUIRED - hud.neon}개 더 받으면 피버!",
                color = Color(0xFF7E8CC4),
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun NeonDots(collected: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        repeat(GameEngine.NEON_REQUIRED) { i ->
            val filled = i < collected
            Box(
                Modifier
                    .size(if (filled) 10.dp else 8.dp)
                    .clip(CircleShape)
                    .background(if (filled) NeonPink else Color(0x33FFFFFF))
                    .border(1.dp, if (filled) Color(0xFFFFA8EE) else Color(0x33FFFFFF), CircleShape)
            )
            Spacer(Modifier.width(4.dp))
        }
        if (collected > 0) {
            Text("×${collected}", color = NeonPink, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun FeverGauge(remaining: Float) {
    val fraction = (remaining / GameEngine.FEVER_SECONDS).coerceIn(0f, 1f)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "FEVER ×2",
            color = Color(0xFFFFEB3B),
            fontSize = 12.sp,
            fontWeight = FontWeight.Black,
            style = TextStyle(shadow = Shadow(Color(0xCCFF3FD0), Offset(0f, 0f), 14f))
        )
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .weight(1f)
                .height(10.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0x33FFFFFF))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF39E6FF), Color(0xFFFFEB3B), Color(0xFFFF3FD0))
                        )
                    )
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = "${remaining.roundToInt()}초",
            color = Color(0xFFFFEB3B),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ToggleChip(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (on) Color(0x334CF0D4) else Color(0x22FFFFFF))
            .border(1.dp, if (on) Accent.copy(alpha = 0.7f) else Color(0x33FFFFFF), CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 14.sp)
    }
}

// ------------------------------------------------------------------ 바구니 선택

@Composable
private fun BasketBar(selected: BasketSize, onSelect: (BasketSize) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (basketSize in BasketSize.entries) {
            BasketButton(
                basketSize = basketSize,
                selected = basketSize == selected,
                modifier = Modifier.weight(1f),
                onClick = { onSelect(basketSize) }
            )
        }
    }
}

@Composable
private fun BasketButton(
    basketSize: BasketSize,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val tint = when (basketSize) {
        BasketSize.LARGE -> Color(0xFF6FE38A)
        BasketSize.MEDIUM -> Amber
        BasketSize.SMALL -> Color(0xFF7FD8FF)
    }
    val crops = CropKind.bySize[basketSize] ?: emptyList()
    Column(
        modifier
            .scale(if (selected) 1.03f else 0.97f)
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (selected) {
                    Brush.verticalGradient(listOf(tint.copy(alpha = 0.34f), Color(0x33FFFFFF)))
                } else {
                    Brush.verticalGradient(listOf(Color(0x22FFFFFF), Color(0x0DFFFFFF)))
                }
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) tint else Color(0x33FFFFFF),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable { onClick() }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(Modifier.size(52.dp, 38.dp)) {
            drawBasket(
                rimCenter = Offset(size.width / 2f, size.height * 0.16f),
                widthPx = size.width * 0.84f,
                flash = 0f,
                time = 0f
            )
        }
        Text(
            text = basketSize.label,
            color = if (selected) tint else Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black
        )
        Text(
            text = crops.joinToString("·") { it.koreanName },
            color = SoftText,
            fontSize = 9.sp,
            maxLines = 1
        )
        Text(
            text = "${crops.firstOrNull()?.points ?: 0}점",
            color = tint,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

// ------------------------------------------------------------------ 오버레이

@Composable
private fun StartOverlay(
    best: Int,
    hapticOn: Boolean,
    soundOn: Boolean,
    onToggleHaptic: () -> Unit,
    onToggleSound: () -> Unit,
    onStart: () -> Unit
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xD90A1024))
            .padding(22.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("🧺", fontSize = 58.sp)
            Text(
                text = "지니바구니",
                color = Color.White,
                fontSize = 44.sp,
                fontWeight = FontWeight.Black,
                style = TextStyle(
                    shadow = Shadow(Color(0xCC4CF0D4), Offset(0f, 2f), 26f)
                )
            )
            Text(
                text = "굴러오는 작물을 딱 맞는 바구니로 받아라!",
                color = Accent,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(18.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0x33222C55))
                    .border(1.dp, Color(0x334CF0D4), RoundedCornerShape(20.dp))
                    .padding(16.dp)
            ) {
                RuleLine("👆", "좌상·우상·좌하·우하 4곳을 터치하면 바구니가 그 자리로 이동해요.")
                Spacer(Modifier.height(10.dp))
                RuleLine("🧺", "아래 대·중·소 버튼으로 크기를 바꿔요. 수박=대, 감자·고구마·참외=중, 밤=소")
                Spacer(Modifier.height(10.dp))
                RuleLine("⭐", "형광 작물 3개를 받으면 30초 피버! 그동안 점수 2배")
                Spacer(Modifier.height(10.dp))
                RuleLine("❤", "하트 3개. 놓치거나 크기가 다르면 하나씩 줄어요.")
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "최고 기록  $best 점",
                color = Amber,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(16.dp))
            BigButton("시작하기", onStart)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ToggleChip(if (hapticOn) "📳" else "📴", hapticOn, onToggleHaptic)
                Spacer(Modifier.width(8.dp))
                Text("진동", color = SoftText, fontSize = 11.sp)
                Spacer(Modifier.width(16.dp))
                ToggleChip(if (soundOn) "🔊" else "🔇", soundOn, onToggleSound)
                Spacer(Modifier.width(8.dp))
                Text("소리", color = SoftText, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun RuleLine(icon: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(icon, fontSize = 15.sp)
        Spacer(Modifier.width(10.dp))
        Text(text, color = Color(0xFFDCE4FF), fontSize = 12.sp, lineHeight = 17.sp)
    }
}

@Composable
private fun GameOverOverlay(summary: RunSummary, onRetry: () -> Unit, onHome: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xE60A1024))
            .padding(22.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF1B2450), Color(0xFF0E1433))))
                .border(2.dp, if (summary.newRecord) Amber else Accent.copy(alpha = 0.6f), RoundedCornerShape(26.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (summary.newRecord) "🎉 신기록!" else "게임 오버",
                color = if (summary.newRecord) Amber else Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "${summary.score}",
                color = Color.White,
                fontSize = 58.sp,
                fontWeight = FontWeight.Black,
                style = TextStyle(shadow = Shadow(Color(0xAA4CF0D4), Offset(0f, 0f), 30f))
            )
            Text("최종 점수", color = SoftText, fontSize = 11.sp)
            Spacer(Modifier.height(16.dp))
            StatRow("받은 작물", "${summary.caught}개")
            StatRow("최대 콤보", "${summary.maxCombo} 콤보")
            StatRow("최고 기록", "${summary.best} 점")
            Spacer(Modifier.height(18.dp))
            BigButton("다시 하기", onRetry)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "홈으로",
                color = SoftText,
                fontSize = 13.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onHome() }
                    .padding(horizontal = 18.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = SoftText, fontSize = 13.sp)
        Text(value, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun CountdownOverlay(countdown: Float) {
    val number = kotlin.math.ceil(countdown).toInt().coerceIn(1, 3)
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x73051028)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "준비!",
                color = Accent,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                text = "$number",
                color = Color.White,
                fontSize = 92.sp,
                fontWeight = FontWeight.Black,
                style = TextStyle(shadow = Shadow(Color(0xCC4CF0D4), Offset(0f, 0f), 32f))
            )
            Text(
                text = "바구니를 옮기고 크기를 골라 두세요",
                color = SoftText,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun PausedOverlay(onResume: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xCC0A1024)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("일시정지", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(12.dp))
            BigButton("계속하기", onResume)
        }
    }
}

@Composable
private fun BigButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF2BE2C4), Color(0xFF37A8FF))
                )
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color(0xFF06203A),
            fontSize = 20.sp,
            fontWeight = FontWeight.Black
        )
    }
}
