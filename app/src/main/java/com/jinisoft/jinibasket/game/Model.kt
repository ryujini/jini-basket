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
    WATERMELON(BasketSize.LARGE, 1, 0.62f, 0.086f, "수박"),
    POTATO(BasketSize.MEDIUM, 3, 1.00f, 0.058f, "감자"),
    SWEET_POTATO(BasketSize.MEDIUM, 3, 0.92f, 0.055f, "고구마"),
    KOREAN_MELON(BasketSize.MEDIUM, 3, 1.08f, 0.060f, "참외"),
    CHESTNUT(BasketSize.SMALL, 5, 1.65f, 0.043f, "밤");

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

/**
 * 바구니가 담당하는 화면 쪽. 왼쪽 바구니는 좌상·좌하, 오른쪽 바구니는 우상·우하 레인을 맡습니다.
 * 손가락 두 개로 양쪽 바구니를 동시에 움직일 수 있습니다.
 */
enum class Side(val label: String) {
    LEFT("왼쪽"),
    RIGHT("오른쪽");

    val other: Side get() = if (this == LEFT) RIGHT else LEFT

    /** 이 쪽에 속한 두 레인(위·아래). */
    val lanes: List<Lane> get() = Lane.entries.filter { it.side == this }
}

/** 화면의 4개 레인: 좌상·우상·좌하·우하. */
enum class Lane(val label: String) {
    TOP_LEFT("좌상"),
    TOP_RIGHT("우상"),
    BOTTOM_LEFT("좌하"),
    BOTTOM_RIGHT("우하");

    val isTop: Boolean get() = this == TOP_LEFT || this == TOP_RIGHT
    val isLeft: Boolean get() = this == TOP_LEFT || this == BOTTOM_LEFT

    /** 이 레인을 맡는 바구니. */
    val side: Side get() = if (isLeft) Side.LEFT else Side.RIGHT

    companion object {
        /** 쪽과 위/아래로 레인을 고릅니다. */
        fun of(side: Side, top: Boolean): Lane = when (side) {
            Side.LEFT -> if (top) TOP_LEFT else BOTTOM_LEFT
            Side.RIGHT -> if (top) TOP_RIGHT else BOTTOM_RIGHT
        }
    }
}

/** 한쪽 바구니의 상태: 어느 레인에 있고 크기가 무엇인지. */
class Basket(val side: Side) {
    var lane: Lane? = null
        internal set
    var size: BasketSize = BasketSize.MEDIUM
        internal set
}

/** 놓친 이유. */
enum class MissReason {
    NO_BASKET,   // 바구니를 두지 않아 그냥 떨어짐
    WRONG_LANE,  // 같은 쪽의 다른 레인에 바구니가 있었음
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
    data class BasketMoved(val side: Side, val lane: Lane) : GameEvent
    data class SizeChanged(val side: Side, val size: BasketSize) : GameEvent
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

    /** 한 레벨을 깼습니다. 잠깐 멈추고 축하 연출을 합니다. */
    data class LevelCleared(
        val level: Int,
        val totalScore: Int,
        val heartsLeft: Int,
        val heartBonus: Boolean
    ) : GameEvent

    /** 다음 레벨이 시작됐습니다. */
    data class LevelStarted(val level: Int, val targetScore: Int) : GameEvent

    /** 레벨 20까지 모두 깼습니다. */
    data class Victory(val totalScore: Int, val maxLevel: Int) : GameEvent

    data object GameOver : GameEvent
}
