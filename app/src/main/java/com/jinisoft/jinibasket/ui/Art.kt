package com.jinisoft.jinibasket.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import com.jinisoft.jinibasket.game.CropKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

/*
 * 지니바구니의 그래픽. Compose Canvas 로 직접 그립니다.
 * 모든 좌표는 0~1 비율로 받아 화면 크기에 맞춰 늘립니다.
 */

private val WoodLight = Color(0xFF9A6A38)
private val WoodMid = Color(0xFF7A4E28)
private val WoodDark = Color(0xFF452C15)
private val WoodEdge = Color(0xFFCB9A6B)
private val PadColor = Color(0xFF37E8C8)

private fun pseudo(i: Int): Float {
    val v = sin(i * 12.9898f) * 43758.5453f
    return v - floor(v)
}

private fun hsv(h: Float, s: Float, v: Float, alpha: Float = 1f): Color =
    Color(android.graphics.Color.HSVToColor((alpha * 255).toInt(), floatArrayOf(h % 360f, s, v)))

/** 밤하늘 + 별 + (피버일 때) 무지개 임팩트 배경. */
fun DrawScope.drawBackdrop(time: Float, feverLevel: Float) {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(listOf(Color(0xFF080D24), Color(0xFF15204C), Color(0xFF2A1140))))

    val glowCenter = Offset(w * 0.5f, h * 0.22f)
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0x3338E1FF), Color(0x1422B6FF), Color.Transparent),
            center = glowCenter,
            radius = w * 0.95f
        ),
        radius = w * 0.95f,
        center = glowCenter
    )

    // 별
    for (i in 0 until 78) {
        val fx = pseudo(i * 3 + 1)
        val fy = pseudo(i * 7 + 5)
        val twinkle = 0.5f + 0.5f * sin(time * (1.1f + fx * 2.2f) + fy * (PI.toFloat() * 2f))
        val radius = (0.7f + fx * 2.0f) * density
        drawCircle(
            color = Color.White.copy(alpha = 0.10f + 0.55f * twinkle),
            radius = radius,
            center = Offset(fx * w, fy * h)
        )
    }

    // 아래쪽 안개
    drawRect(
        Brush.verticalGradient(
            listOf(Color.Transparent, Color(0x3322E0FF), Color(0x5538B6FF)),
            startY = h * 0.55f,
            endY = h
        )
    )

    if (feverLevel > 0.01f) {
        val hue = (time * 55f) % 360f
        val rainbow = List(6) { i -> hsv(hue + i * 60f, 0.9f, 1f, 0.16f * feverLevel) }
        drawRect(Brush.verticalGradient(rainbow))
        drawRect(Brush.linearGradient(rainbow.reversed()))

        val pivot = Offset(w * 0.5f, h * 0.45f)
        rotate(degrees = time * 18f, pivot = pivot) {
            for (i in 0 until 14) {
                rotate(degrees = i * (360f / 14f), pivot = pivot) {
                    drawRect(
                        color = Color.White.copy(alpha = 0.045f * feverLevel),
                        topLeft = Offset(w * 0.5f - w * 0.03f, -h),
                        size = Size(w * 0.06f, h * 2.2f)
                    )
                }
            }
        }
        drawCircle(
            brush = Brush.radialGradient(
                listOf(hsv(hue + 180f, 0.8f, 1f, 0.30f * feverLevel), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.5f),
                radius = w * 0.9f
            ),
            radius = w * 0.9f,
            center = Offset(w * 0.5f, h * 0.5f),
            blendMode = BlendMode.Plus
        )
    }

    // 비네트
    drawRect(
        Brush.radialGradient(
            listOf(Color.Transparent, Color(0x99050210)),
            center = Offset(w * 0.5f, h * 0.5f),
            radius = maxOf(w, h) * 0.78f
        )
    )
}

/** 작물이 굴러 내려오는 나무 경사로. */
fun DrawScope.drawRamp(from: Offset, to: Offset, highlight: Float = 0f) {
    val dx = to.x - from.x
    val dy = to.y - from.y
    val len = hypot(dx, dy)
    if (len <= 0.01f) return
    val ux = dx / len
    val uy = dy / len
    val nx = -uy
    val ny = ux
    val half = size.width * 0.047f

    val a = Offset(from.x + nx * half, from.y + ny * half)
    val b = Offset(to.x + nx * half, to.y + ny * half)
    val c = Offset(to.x - nx * half, to.y - ny * half)
    val d = Offset(from.x - nx * half, from.y - ny * half)

    val plank = Path().apply {
        moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close()
    }
    drawPath(plank, Brush.linearGradient(listOf(WoodLight, WoodMid, WoodDark), start = from, end = to))

    // 윗면 밝은 선
    drawLine(WoodEdge.copy(alpha = 0.65f), a, b, strokeWidth = half * 0.26f, cap = StrokeCap.Round)
    // 아래쪽 그늘
    drawLine(WoodDark, c, d, strokeWidth = half * 0.35f, cap = StrokeCap.Round)

    // 나무결
    for (k in 1..2) {
        val t = k / 3f
        val s = from + Offset(ux * len * t, uy * len * t)
        drawLine(
            WoodDark.copy(alpha = 0.35f),
            Offset(s.x + nx * half * 0.25f, s.y + ny * half * 0.25f),
            Offset(s.x + nx * half * 0.75f, s.y + ny * half * 0.75f),
            strokeWidth = half * 0.12f,
            cap = StrokeCap.Round
        )
    }

    // 놋쇠 못
    val rivet = from + Offset(ux * len * 0.12f, uy * len * 0.12f)
    drawCircle(Color(0xFFE9C98F), half * 0.16f, rivet)
    val rivet2 = to - Offset(ux * len * 0.12f, uy * len * 0.12f)
    drawCircle(Color(0xFFE9C98F), half * 0.16f, rivet2)

    // 굴러가는 방향 표시
    if (highlight > 0f) {
        drawLine(
            PadColor.copy(alpha = 0.55f * highlight),
            Offset(a.x, a.y), Offset(b.x, b.y),
            strokeWidth = half * 0.30f,
            cap = StrokeCap.Round
        )
    }
}

/** 받침대(작물이 떨어지는 목표)와 점선 안내선. */
fun DrawScope.drawPad(center: Offset, halfWidth: Float, active: Boolean, time: Float, dropFrom: Offset) {
    val pulse = 0.5f + 0.5f * sin(time * 5f)
    val color = if (active) PadColor else Color(0xFF6FD9FF)
    val strength = if (active) 1f else 0.62f

    // 떨어질 자리 점선
    drawLine(
        color = color.copy(alpha = if (active) 0.60f else 0.26f),
        start = dropFrom,
        end = Offset(center.x, center.y),
        strokeWidth = size.width * 0.007f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 14f), 0f)
    )

    val plateW = halfWidth * 2.15f
    val plateH = halfWidth * 0.60f

    // 바닥 받침판
    drawOval(
        color = Color(0xFF071026).copy(alpha = 0.60f),
        topLeft = Offset(center.x - plateW / 2f, center.y - plateH * 0.10f),
        size = Size(plateW, plateH)
    )
    drawOval(
        brush = Brush.radialGradient(
            listOf(
                color.copy(alpha = 0.30f * strength + 0.16f * strength * pulse),
                color.copy(alpha = 0.14f * strength),
                Color.Transparent
            ),
            center = Offset(center.x, center.y + plateH * 0.35f),
            radius = plateW * 0.62f
        ),
        topLeft = Offset(center.x - plateW / 2f, center.y - plateH * 0.10f),
        size = Size(plateW, plateH)
    )
    drawOval(
        color = color.copy(alpha = (if (active) 0.95f else 0.55f)),
        topLeft = Offset(center.x - plateW / 2f, center.y - plateH * 0.10f),
        size = Size(plateW, plateH),
        style = Stroke(width = size.width * (if (active) 0.008f else 0.005f))
    )
    if (active) {
        drawOval(
            color = PadColor.copy(alpha = 0.18f + 0.22f * pulse),
            topLeft = Offset(center.x - plateW * 0.60f, center.y - plateH * 0.45f),
            size = Size(plateW * 1.20f, plateH * 1.75f),
            style = Stroke(width = size.width * 0.005f)
        )
    }

    // 떨어지는 방향 표시(작은 갈매기)
    val chevY = center.y - halfWidth * 0.62f
    val chevW = halfWidth * 0.34f
    val chevH = halfWidth * 0.22f
    val chevColor = color.copy(alpha = (if (active) 0.75f else 0.30f) + 0.15f * pulse)
    for (k in 0..1) {
        val y = chevY - k * chevH * 1.5f
        drawLine(
            chevColor,
            Offset(center.x - chevW, y),
            Offset(center.x, y + chevH),
            strokeWidth = size.width * 0.007f,
            cap = StrokeCap.Round
        )
        drawLine(
            chevColor,
            Offset(center.x, y + chevH),
            Offset(center.x + chevW, y),
            strokeWidth = size.width * 0.007f,
            cap = StrokeCap.Round
        )
    }
}

/** 대/중/소 바구니. rimCenter 가 바구니 아가리 중심입니다. */
fun DrawScope.drawBasket(rimCenter: Offset, widthPx: Float, flash: Float, time: Float) {
    val h = widthPx * 0.60f
    val cx = rimCenter.x
    val cy = rimCenter.y
    val half = widthPx / 2f

    // 바닥 그림자
    drawOval(
        color = Color(0x77000000),
        topLeft = Offset(cx - half * 0.92f, cy + h * 0.82f),
        size = Size(widthPx * 0.92f, h * 0.30f)
    )

    // 몸통
    val body = Path().apply {
        moveTo(cx - half, cy)
        lineTo(cx + half, cy)
        cubicTo(cx + half * 0.98f, cy + h * 0.55f, cx + half * 0.70f, cy + h, cx + half * 0.62f, cy + h)
        lineTo(cx - half * 0.62f, cy + h)
        cubicTo(cx - half * 0.70f, cy + h, cx - half * 0.98f, cy + h * 0.55f, cx - half, cy)
        close()
    }
    drawPath(
        body,
        Brush.verticalGradient(
            listOf(Color(0xFFF0C070), Color(0xFFC98B3A), Color(0xFF8E5C1E)),
            startY = cy,
            endY = cy + h
        )
    )

    clipPath(body) {
        var x = cx - widthPx * 0.62f
        while (x < cx + widthPx * 0.62f) {
            drawLine(
                Color(0x33401F06),
                Offset(x, cy - h * 0.2f), Offset(x + h * 1.2f, cy + h * 1.2f),
                strokeWidth = widthPx * 0.022f
            )
            drawLine(
                Color(0x33401F06),
                Offset(x, cy - h * 0.2f), Offset(x - h * 1.2f, cy + h * 1.2f),
                strokeWidth = widthPx * 0.022f
            )
            x += widthPx * 0.15f
        }
        // 가로 테
        drawRect(
            color = Color(0x662F1A05),
            topLeft = Offset(cx - widthPx * 0.7f, cy + h * 0.58f),
            size = Size(widthPx * 1.4f, h * 0.12f)
        )
        // 왼쪽 하이라이트
        drawRect(
            color = Color(0x33FFF3D0),
            topLeft = Offset(cx - half * 0.92f, cy),
            size = Size(widthPx * 0.12f, h)
        )
    }

    // 아가리 테두리
    val rimRect = Rect(Offset(cx - half * 1.04f, cy - h * 0.16f), Size(widthPx * 1.04f, h * 0.30f))
    drawOval(
        brush = Brush.horizontalGradient(
            listOf(Color(0xFF9A6520), Color(0xFFEBB969), Color(0xFFB87C2E), Color(0xFFEBB969), Color(0xFF8C5A18)),
            startX = cx - half, endX = cx + half
        ),
        topLeft = rimRect.topLeft,
        size = rimRect.size
    )
    drawOval(
        color = Color(0xFF5C3A10),
        topLeft = Offset(cx - half * 0.80f, cy - h * 0.02f),
        size = Size(widthPx * 0.80f, h * 0.16f)
    )
    drawOval(
        color = Color(0xFFF7DCA6).copy(alpha = 0.75f),
        topLeft = Offset(cx - half * 0.97f, cy - h * 0.15f),
        size = Size(widthPx * 0.94f, h * 0.10f),
        style = Stroke(width = widthPx * 0.012f)
    )

    if (flash > 0.01f) {
        val pulse = 0.6f + 0.4f * sin(time * 12f)
        drawOval(
            color = PadColor.copy(alpha = 0.55f * flash * pulse),
            topLeft = Offset(cx - half * 1.12f, cy - h * 0.28f),
            size = Size(widthPx * 1.12f, h * 1.42f),
            style = Stroke(width = widthPx * 0.045f)
        )
    }
}

/** 작물 하나. rotation 은 굴러가는 각도(도). */
fun DrawScope.drawCrop(kind: CropKind, center: Offset, radius: Float, rotation: Float, neon: Boolean, time: Float) {
    if (neon) drawNeonHalo(kind, center, radius, time)
    rotate(degrees = rotation, pivot = center) {
        when (kind) {
            CropKind.WATERMELON -> drawWatermelon(center, radius, time)
            CropKind.POTATO -> drawPotato(center, radius)
            CropKind.SWEET_POTATO -> drawSweetPotato(center, radius)
            CropKind.KOREAN_MELON -> drawKoreanMelon(center, radius)
            CropKind.CHESTNUT -> drawChestnut(center, radius)
        }
    }
    if (neon) drawNeonRing(kind, center, radius, time, rotation)
}

private fun DrawScope.drawNeonHalo(kind: CropKind, c: Offset, r: Float, time: Float) {
    val color = Color(kind.neonColorArgb)
    val pulse = 0.65f + 0.35f * sin(time * 7f)
    drawCircle(
        brush = Brush.radialGradient(
            listOf(color.copy(alpha = 0.42f * pulse), color.copy(alpha = 0.13f * pulse), Color.Transparent),
            center = c,
            radius = r * 2.7f
        ),
        radius = r * 2.7f,
        center = c,
        blendMode = BlendMode.Plus
    )
}

private fun DrawScope.drawNeonRing(kind: CropKind, c: Offset, r: Float, time: Float, rotation: Float) {
    val color = Color(kind.neonColorArgb)
    val pulse = 0.65f + 0.35f * sin(time * 7f)
    drawCircle(
        color = color.copy(alpha = 0.85f * pulse),
        radius = r * 1.28f,
        center = c,
        style = Stroke(width = r * 0.10f)
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.35f * pulse),
        radius = r * 1.28f,
        center = c,
        style = Stroke(width = r * 0.035f)
    )
    for (i in 0 until 3) {
        val a = time * 2.6f + i * 2.09f
        val d = r * 1.62f
        drawCircle(
            color = Color.White.copy(alpha = 0.8f * pulse),
            radius = r * 0.075f,
            center = Offset(c.x + cos(a) * d, c.y + sin(a) * d * 0.82f)
        )
    }
    if (abs(rotation) > 1f) {
        // 회전 중에도 반짝임이 묻히지 않게
        drawCircle(Color.White.copy(alpha = 0.10f), r * 1.1f, c)
    }
}

private fun DrawScope.drawFace(center: Offset, r: Float, dark: Color = Color(0xFF2B1A0E), cheeks: Boolean = true) {
    val eyeR = r * 0.105f
    val eyeY = center.y - r * 0.06f
    val dx = r * 0.30f
    drawCircle(dark, eyeR, Offset(center.x - dx, eyeY))
    drawCircle(dark, eyeR, Offset(center.x + dx, eyeY))
    drawCircle(Color.White.copy(alpha = 0.9f), eyeR * 0.40f, Offset(center.x - dx + eyeR * 0.30f, eyeY - eyeR * 0.35f))
    drawCircle(Color.White.copy(alpha = 0.9f), eyeR * 0.40f, Offset(center.x + dx + eyeR * 0.30f, eyeY - eyeR * 0.35f))
    drawArc(
        color = dark,
        startAngle = 18f,
        sweepAngle = 144f,
        useCenter = false,
        topLeft = Offset(center.x - r * 0.20f, center.y + r * 0.03f),
        size = Size(r * 0.40f, r * 0.26f),
        style = Stroke(width = r * 0.075f, cap = StrokeCap.Round)
    )
    if (cheeks) {
        drawCircle(Color(0x66FF6B8A), r * 0.13f, Offset(center.x - r * 0.52f, center.y + r * 0.16f))
        drawCircle(Color(0x66FF6B8A), r * 0.13f, Offset(center.x + r * 0.52f, center.y + r * 0.16f))
    }
}

private fun DrawScope.drawWatermelon(c: Offset, r: Float, time: Float) {
    val w = r * 2.05f
    val h = r * 1.90f
    val topLeft = Offset(c.x - w / 2f, c.y - h / 2f)
    drawOval(Color(0xFF37B95B), topLeft, Size(w, h))

    val oval = Path().apply { addOval(Rect(topLeft, Size(w, h))) }
    clipPath(oval) {
        for (i in -2..2) {
            val sx = c.x + i * w * 0.232f
            drawOval(
                color = Color(0xFF17682E).copy(alpha = 0.92f),
                topLeft = Offset(sx - w * 0.052f, c.y - h * 0.68f),
                size = Size(w * 0.104f, h * 1.36f)
            )
        }
        drawOval(
            color = Color(0xFFA6EFB0).copy(alpha = 0.45f),
            topLeft = Offset(c.x - w * 0.36f, c.y - h * 0.42f),
            size = Size(w * 0.40f, h * 0.26f)
        )
        drawOval(
            color = Color(0xFF063716).copy(alpha = 0.35f),
            topLeft = Offset(c.x + w * 0.10f, c.y + h * 0.12f),
            size = Size(w * 0.42f, h * 0.36f)
        )
    }
    drawPath(oval, Color(0xFF0F5C26), style = Stroke(width = r * 0.055f))
    // 꼭지
    drawLine(
        Color(0xFF2E7A32),
        Offset(c.x + w * 0.26f, c.y - h * 0.42f),
        Offset(c.x + w * 0.40f, c.y - h * 0.62f),
        strokeWidth = r * 0.11f,
        cap = StrokeCap.Round
    )
    // 반짝이는 하이라이트
    val shine = 0.35f + 0.25f * sin(time * 2.2f)
    drawCircle(Color.White.copy(alpha = shine * 0.5f), r * 0.09f, Offset(c.x - w * 0.28f, c.y - h * 0.22f))
    drawFace(Offset(c.x, c.y + h * 0.10f), r, Color(0xFF123B1A))
}

private fun DrawScope.drawPotato(c: Offset, r: Float) {
    val body = Path().apply {
        moveTo(c.x - r * 0.95f, c.y + r * 0.10f)
        cubicTo(c.x - r * 1.02f, c.y - r * 0.72f, c.x - r * 0.30f, c.y - r * 1.00f, c.x + r * 0.35f, c.y - r * 0.88f)
        cubicTo(c.x + r * 1.12f, c.y - r * 0.72f, c.x + r * 1.02f, c.y + r * 0.42f, c.x + r * 0.42f, c.y + r * 0.86f)
        cubicTo(c.x - r * 0.22f, c.y + r * 1.14f, c.x - r * 0.98f, c.y + r * 0.80f, c.x - r * 0.95f, c.y + r * 0.10f)
        close()
    }
    drawPath(body, Brush.radialGradient(
        listOf(Color(0xFFE0BA7C), Color(0xFFC79A5C), Color(0xFF9E7038)),
        center = Offset(c.x - r * 0.3f, c.y - r * 0.35f),
        radius = r * 1.5f
    ))
    drawPath(body, Color(0xFF7A5526), style = Stroke(width = r * 0.055f))
    // 흙 묻은 자국
    drawOval(Color(0x4D6E4A20), Offset(c.x - r * 0.55f, c.y + r * 0.28f), Size(r * 0.44f, r * 0.24f))
    drawOval(Color(0x4D6E4A20), Offset(c.x + r * 0.30f, c.y - r * 0.52f), Size(r * 0.36f, r * 0.20f))
    // 감자 눈
    val spots = listOf(
        Offset(-0.62f, -0.20f), Offset(0.10f, -0.62f), Offset(-0.10f, 0.58f),
        Offset(0.62f, 0.14f), Offset(-0.42f, 0.30f)
    )
    for (s in spots) {
        drawCircle(Color(0xFF7C5A2A).copy(alpha = 0.85f), r * 0.055f, Offset(c.x + s.x * r, c.y + s.y * r))
    }
    drawFace(Offset(c.x - r * 0.02f, c.y + r * 0.02f), r, Color(0xFF3A250E))
}

private fun DrawScope.drawSweetPotato(c: Offset, r: Float) {
    rotate(degrees = -24f, pivot = c) {
        val body = Path().apply {
            moveTo(c.x - r * 1.30f, c.y + r * 0.06f)
            cubicTo(c.x - r * 1.22f, c.y - r * 0.50f, c.x - r * 0.30f, c.y - r * 0.68f, c.x + r * 0.40f, c.y - r * 0.58f)
            cubicTo(c.x + r * 1.02f, c.y - r * 0.48f, c.x + r * 1.30f, c.y + r * 0.02f, c.x + r * 1.10f, c.y + r * 0.34f)
            cubicTo(c.x + r * 0.80f, c.y + r * 0.78f, c.x - r * 0.45f, c.y + r * 0.80f, c.x - r * 0.95f, c.y + r * 0.52f)
            cubicTo(c.x - r * 1.20f, c.y + r * 0.36f, c.x - r * 1.32f, c.y + r * 0.24f, c.x - r * 1.30f, c.y + r * 0.06f)
            close()
        }
        drawPath(body, Brush.linearGradient(
            listOf(Color(0xFFA26BB8), Color(0xFF7E4B8E), Color(0xFF552E64)),
            start = Offset(c.x - r, c.y - r * 0.7f),
            end = Offset(c.x + r, c.y + r * 0.7f)
        ))
        drawPath(body, Color(0xFF4A2456), style = Stroke(width = r * 0.055f))
        // 속살이 비치는 밝은 부분
        drawOval(Color(0x55E7C4F2), Offset(c.x - r * 0.55f, c.y - r * 0.26f), Size(r * 0.70f, r * 0.20f))
        // 뿌리 자국
        drawCircle(Color(0xFF4A2B52).copy(alpha = 0.55f), r * 0.04f, Offset(c.x + r * 1.02f, c.y - r * 0.10f))
        drawCircle(Color(0xFF4A2B52).copy(alpha = 0.55f), r * 0.04f, Offset(c.x - r * 1.14f, c.y + r * 0.16f))
        drawCircle(Color(0xFF4A2B52).copy(alpha = 0.50f), r * 0.035f, Offset(c.x + r * 0.16f, c.y + r * 0.58f))
        drawFace(Offset(c.x - r * 0.05f, c.y + r * 0.02f), r * 0.86f, Color(0xFF2C1430))
    }
}

private fun DrawScope.drawKoreanMelon(c: Offset, r: Float) {
    val w = r * 2.00f
    val h = r * 1.86f
    val topLeft = Offset(c.x - w / 2f, c.y - h / 2f)
    drawOval(Color(0xFFF6CE46), topLeft, Size(w, h))
    val oval = Path().apply { addOval(Rect(topLeft, Size(w, h))) }
    clipPath(oval) {
        for (i in -3..3) {
            val sx = c.x + i * w * 0.155f
            drawOval(
                color = Color(0xFFFFF6D0).copy(alpha = 0.85f),
                topLeft = Offset(sx - w * 0.028f, c.y - h * 0.66f),
                size = Size(w * 0.056f, h * 1.32f)
            )
        }
        drawOval(
            color = Color(0xFFFFFBE6).copy(alpha = 0.35f),
            topLeft = Offset(c.x - w * 0.34f, c.y - h * 0.38f),
            size = Size(w * 0.34f, h * 0.22f)
        )
        drawOval(
            color = Color(0x33A8790F),
            topLeft = Offset(c.x + w * 0.12f, c.y + h * 0.10f),
            size = Size(w * 0.36f, h * 0.32f)
        )
    }
    drawPath(oval, Color(0xFFAE7F0E), style = Stroke(width = r * 0.055f))
    drawCircle(Color(0xFF4E7A2C), r * 0.13f, Offset(c.x + w * 0.20f, c.y - h * 0.46f))
    drawFace(Offset(c.x, c.y + h * 0.10f), r, Color(0xFF5A4308))
}

private fun DrawScope.drawChestnut(c: Offset, r: Float) {
    val body = Path().apply {
        moveTo(c.x + r * 0.05f, c.y - r * 1.12f)
        cubicTo(c.x + r * 0.85f, c.y - r * 0.80f, c.x + r * 1.02f, c.y + r * 0.50f, c.x + r * 0.10f, c.y + r * 0.96f)
        cubicTo(c.x - r * 0.82f, c.y + r * 0.92f, c.x - r * 1.00f, c.y - r * 0.55f, c.x + r * 0.05f, c.y - r * 1.12f)
        close()
    }
    drawPath(body, Brush.radialGradient(
        listOf(Color(0xFFB47A45), Color(0xFF7C4522), Color(0xFF4F2A10)),
        center = Offset(c.x - r * 0.25f, c.y - r * 0.40f),
        radius = r * 1.7f
    ))
    // 밑동의 밝은 면
    clipPath(body) {
        drawOval(
            color = Color(0xFFD9AE78).copy(alpha = 0.85f),
            topLeft = Offset(c.x - r * 0.62f, c.y + r * 0.32f),
            size = Size(r * 1.24f, r * 0.70f)
        )
        drawOval(
            color = Color(0x66FFF0D0),
            topLeft = Offset(c.x - r * 0.48f, c.y - r * 0.62f),
            size = Size(r * 0.36f, r * 0.26f)
        )
    }
    drawPath(body, Color(0xFF3A1F0B), style = Stroke(width = r * 0.06f))
    // 꼭지
    drawLine(
        Color(0xFF3E2B14),
        Offset(c.x + r * 0.05f, c.y - r * 1.10f),
        Offset(c.x + r * 0.16f, c.y - r * 1.34f),
        strokeWidth = r * 0.09f,
        cap = StrokeCap.Round
    )
    drawFace(Offset(c.x, c.y + r * 0.12f), r * 0.92f, Color(0xFF2A1606))
}
