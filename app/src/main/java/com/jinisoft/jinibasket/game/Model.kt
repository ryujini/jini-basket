package com.jinisoft.jinibasket.game

/**
 * 바구니 크기 3종. 작물마다 "딱 맞는" 바구니 크기가 하나씩 있고,
 * 위치가 같아도 크기가 다르면 튕겨 나갑니다.
 */
enum class BasketSize(val label: String, val widthFactor: Float) {
    LARGE("대", 0.200f),
    MEDIUM("중", 0.146f),
    SMALL("소", 0.100f)
}

/**
 * 작물 5종. 크기·점수·떨어지는 속도가 모두 다릅니다.
 * radius 는 플레이 영역 너비에 대한 비율입니다.
 */
enum class CropKind(
    val size: BasketSize,
    val points: Int,
    val fallSpeed: Float,
    val radius: Float,
    val koreanName: String
) {
    WATERMELON(BasketSize.LARGE, 1, 0.62f, 0.072f, "수박"),
    POTATO(BasketSize.MEDIUM, 3, 1.00f, 0.049f, "감자"),
    SWEET_POTATO(BasketSize.MEDIUM, 3, 0.92f, 0.046f, "고구마"),
    KOREAN_MELON(BasketSize.MEDIUM, 3, 1.08f, 0.051f, "참외"),
    CHESTNUT(BasketSize.SMALL, 5, 1.65f, 0.036f, "밤");

    /** 형광(네온) 버전의 발광 색. */
    val neonColorArgb: Long
        get() = when (this) {
            WATERMELON -> 0xFF39FF14
            POTATO -> 0xFF00E5FF
            SWEET_POTATO -> 0xFFFF2FD0
            KOREAN_MELON -> 0xFFFFE500
            CHESTNUT -> 0xFFFF7A00
        }

    companion object {
        /** 대 바구니 = 수박 / 중 바구니 = 감자·고구마·참외 / 소 바구니 = 밤 */
        val bySize: Map<BasketSize, List<CropKind>> = entries.groupBy { it.size }
    }
}

/** 화면의 4개 레인: 좌상·우상·좌하·우하. */
enum class Lane(val label: String) {
    TOP_LEFT("좌상"),
    TOP_RIGHT("우상"),
    BOTTOM_LEFT("좌하"),
    BOTTOM_RIGHT("우하");

    val isTop: Boolean get() = this == TOP_LEFT || this == TOP_RIGHT
    val isLeft: Boolean get() = this == TOP_LEFT || this == BOTTOM_LEFT
}

/** 놓친 이유. */
enum class MissReason {
    NO_BASKET,   // 바구니를 두지 않아 그냥 떨어짐
    WRONG_LANE,  // 다른 위치에 바구니가 있었음
    WRONG_SIZE   // 위치는 맞지만 바구니 크기가 작물과 다름
}

/** 떨어지고 있는 작물 한 개. progress 0 = 경사로 위, 1 = 받침선 도착. */
class FallingCrop(
    val id: Long,
    val kind: CropKind,
    val lane: Lane,
    val neon: Boolean
) {
    var progress: Float = 0f
    var finished: Boolean = false
        internal set

    /** 경사로를 굴러 내려오는 구간(0~0.30), 그 뒤로는 곧게 떨어집니다. */
    val rollEnd: Float get() = ROLL_END

    companion object {
        const val ROLL_END = 0.30f
    }
}

/** 게임에서 일어난 일. 화면(진동·소리·파티클)이 이 이벤트를 보고 반응합니다. */
sealed interface GameEvent {
    data class BasketMoved(val lane: Lane) : GameEvent
    data class SizeChanged(val size: BasketSize) : GameEvent
    data class Caught(
        val kind: CropKind,
        val lane: Lane,
        val neon: Boolean,
        val points: Int,
        val combo: Int,
        val fever: Boolean
    ) : GameEvent

    data class Missed(
        val kind: CropKind,
        val lane: Lane,
        val reason: MissReason,
        val heartsLeft: Int
    ) : GameEvent

    data class FeverStarted(val seconds: Float) : GameEvent
    data object FeverEnded : GameEvent
    data object GameOver : GameEvent
}
