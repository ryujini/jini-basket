package com.jinisoft.jinibasket.ui

import androidx.compose.ui.geometry.Offset
import com.jinisoft.jinibasket.game.Lane

/** 레인 하나의 경사로와 받침 위치(모두 0~1 비율). */
data class LaneShape(
    val rampFromX: Float,
    val rampFromY: Float,
    val rampToX: Float,
    val rampToY: Float,
    val catchX: Float,
    val catchY: Float
) {
    val rampFrom: Offset get() = Offset(rampFromX, rampFromY)
    val rampTo: Offset get() = Offset(rampToX, rampToY)
    val catchPoint: Offset get() = Offset(catchX, catchY)
}

/**
 * 놀이 영역 좌표계. 위 2개(좌상·우상)와 아래 2개(좌하·우하) 경사로가 있고,
 * 작물은 경사로를 굴러 내려와 받침선(catchY)에서 바구니와 만납니다.
 */
object Arena {

    val shapes: Map<Lane, LaneShape> = mapOf(
        Lane.TOP_LEFT to LaneShape(
            rampFromX = 0.095f, rampFromY = 0.020f,
            rampToX = 0.285f, rampToY = 0.180f,
            catchX = 0.285f, catchY = 0.445f
        ),
        Lane.TOP_RIGHT to LaneShape(
            rampFromX = 0.905f, rampFromY = 0.020f,
            rampToX = 0.715f, rampToY = 0.180f,
            catchX = 0.715f, catchY = 0.445f
        ),
        Lane.BOTTOM_LEFT to LaneShape(
            rampFromX = 0.095f, rampFromY = 0.505f,
            rampToX = 0.285f, rampToY = 0.665f,
            catchX = 0.285f, catchY = 0.895f
        ),
        Lane.BOTTOM_RIGHT to LaneShape(
            rampFromX = 0.905f, rampFromY = 0.505f,
            rampToX = 0.715f, rampToY = 0.665f,
            catchX = 0.715f, catchY = 0.895f
        )
    )

    fun shape(lane: Lane): LaneShape = shapes.getValue(lane)

    /** 화면을 터치한 자리가 어느 레인인지 (좌상·우상·좌하·우하). */
    fun laneAt(x: Float, y: Float): Lane = when {
        y < 0.5f && x < 0.5f -> Lane.TOP_LEFT
        y < 0.5f -> Lane.TOP_RIGHT
        x < 0.5f -> Lane.BOTTOM_LEFT
        else -> Lane.BOTTOM_RIGHT
    }

    /** 작물이 받침선에 닿는 순간의 화면 위치(0~1). */
    fun catchPoint(lane: Lane): Offset = shape(lane).catchPoint
}
