package com.jinisoft.jinibasket.game

import kotlin.math.min
import kotlin.random.Random

/**
 * 지니바구니의 핵심 규칙. 안드로이드에 기대지 않는 순수 Kotlin 이라 단위 테스트로 그대로 검증합니다.
 *
 * 규칙
 *  - 화면에는 레인 4개(좌상·우상·좌하·우하)가 있고, 작물이 굴러떨어집니다.
 *  - 플레이어가 레인을 터치하면 바구니가 그 레인으로 옮겨 갑니다.
 *  - 받침선에 도착한 순간 **레인이 같고 바구니 크기가 작물과 딱 맞을 때만** 성공입니다.
 *  - 실패(크기 다름·다른 레인·바구니 없음)는 하트 1개가 줄고 콤보가 끊깁니다.
 *  - 하트 3개가 모두 없어지면 게임오버입니다.
 *  - 형광 작물을 3개 받으면 30초 피버: 그동안 모든 점수가 2배입니다.
 */
class GameEngine(
    private val random: Random = Random.Default,
    private val autoSpawn: Boolean = true
) {

    companion object {
        const val START_HEARTS = 3
        const val NEON_REQUIRED = 3
        const val FEVER_SECONDS = 30f
        /** fallSpeed 1.0 인 작물이 경사로부터 받침선까지 내려오는 기준 시간(초). */
        const val BASE_FALL_SECONDS = 2.35f
        const val MAX_CROPS_ON_SCREEN = 5

        private const val BASE_SPAWN_INTERVAL = 1.85f
        private const val MIN_SPAWN_INTERVAL = 1.00f
        private const val NEON_CHANCE = 0.20f
        private const val NEON_GUARANTEE_AFTER = 7.5f
        private const val FIRST_SPAWN_DELAY = 1.2f
        /** 곧 받침선에 닿을 작물이 있는 레인은 새 작물을 떨어뜨리지 않습니다(피할 수 없는 실패 방지). */
        private const val LANE_BUSY_SECONDS = 1.1f

        /** 레인별 등장 확률(합 1.0). 수박이 조금 적게 나옵니다. */
        private val SPAWN_WEIGHTS = mapOf(
            CropKind.WATERMELON to 0.19f,
            CropKind.POTATO to 0.24f,
            CropKind.SWEET_POTATO to 0.20f,
            CropKind.KOREAN_MELON to 0.21f,
            CropKind.CHESTNUT to 0.16f
        )
    }

    var score = 0
        private set
    var hearts = START_HEARTS
        private set
    var combo = 0
        private set
    var maxCombo = 0
        private set

    /** 받은 작물 수 */
    var caught = 0
        private set

    /** 이번 피버까지 모은 형광 작물 수 (0~3) */
    var neonCollected = 0
        private set

    /** 남은 피버 시간(초). 0 이면 피버 아님. */
    var feverRemaining = 0f
        private set

    var elapsed = 0f
        private set

    var basketLane: Lane? = null
        private set
    var basketSize: BasketSize = BasketSize.MEDIUM
        private set

    var isGameOver = false
        private set
    var isRunning = false
        private set

    var totalMoves = 0
        private set
    var totalMisses = 0
        private set

    val crops = mutableListOf<FallingCrop>()

    val isFeverActive: Boolean get() = feverRemaining > 0f

    private val events = mutableListOf<GameEvent>()
    private var spawnTimer = FIRST_SPAWN_DELAY
    private var sinceNeon = 0f
    private var idCounter = 0L

    fun start() {
        score = 0
        hearts = START_HEARTS
        combo = 0
        maxCombo = 0
        caught = 0
        neonCollected = 0
        feverRemaining = 0f
        elapsed = 0f
        basketLane = null
        basketSize = BasketSize.MEDIUM
        isGameOver = false
        isRunning = true
        totalMoves = 0
        totalMisses = 0
        crops.clear()
        events.clear()
        spawnTimer = FIRST_SPAWN_DELAY
        sinceNeon = 0f
    }

    fun stop() {
        isRunning = false
    }

    /** 화면이 가져가면 비워집니다. */
    fun drainEvents(): List<GameEvent> {
        if (events.isEmpty()) return emptyList()
        val copy = events.toList()
        events.clear()
        return copy
    }

    fun moveBasket(lane: Lane) {
        if (!isRunning || isGameOver) return
        if (basketLane == lane) return
        basketLane = lane
        totalMoves++
        events += GameEvent.BasketMoved(lane)
    }

    fun selectSize(size: BasketSize) {
        if (!isRunning || isGameOver) return
        if (basketSize == size) return
        basketSize = size
        events += GameEvent.SizeChanged(size)
    }

    /** 시간이 지나면 작물이 조금씩 빨라집니다. */
    fun difficulty(): Float {
        val byTime = elapsed / 150f
        val byCaught = caught * 0.012f
        return 1f + min(0.75f, byTime + byCaught)
    }

    fun update(dt: Float) {
        if (!isRunning || isGameOver) return
        if (dt <= 0f) return
        val step = dt
        elapsed += step

        if (feverRemaining > 0f) {
            feverRemaining -= step
            if (feverRemaining <= 0f) {
                feverRemaining = 0f
                events += GameEvent.FeverEnded
            }
        }

        val rate = difficulty()
        for (crop in crops) {
            if (!crop.finished) {
                crop.progress += crop.kind.fallSpeed * rate * step / BASE_FALL_SECONDS
            }
        }

        // 받침선에 닿은 작물부터 정산합니다.
        for (crop in crops.toList()) {
            if (!crop.finished && crop.progress >= 1f) {
                crop.progress = 1f
                crop.finished = true
                resolve(crop)
            }
        }
        crops.removeAll { it.finished }

        if (isGameOver) return

        if (autoSpawn) {
            spawnTimer -= step
            sinceNeon += step
            if (spawnTimer <= 0f && crops.size < MAX_CROPS_ON_SCREEN) {
                spawnAuto()
                spawnTimer = nextSpawnInterval()
            } else if (spawnTimer <= 0f) {
                spawnTimer = 0.25f
            }
        }
    }

    /** 테스트·연출용: 작물을 직접 하나 떨어뜨립니다. */
    fun spawnCrop(kind: CropKind, lane: Lane, neon: Boolean = false): FallingCrop {
        idCounter += 1
        val crop = FallingCrop(idCounter, kind, lane, neon)
        crops += crop
        return crop
    }

    private fun nextSpawnInterval(): Float {
        val base = (BASE_SPAWN_INTERVAL - caught * 0.015f).coerceAtLeast(MIN_SPAWN_INTERVAL)
        return base * (0.85f + random.nextFloat() * 0.3f)
    }

    private fun spawnAuto() {
        val kind = pickKind()
        val lane = pickLane()
        val neon = if (sinceNeon >= NEON_GUARANTEE_AFTER) true else random.nextFloat() < NEON_CHANCE
        if (neon) sinceNeon = 0f
        spawnCrop(kind, lane, neon)
    }

    private fun pickKind(): CropKind {
        val total = SPAWN_WEIGHTS.values.sum()
        var roll = random.nextFloat() * total
        for ((kind, weight) in SPAWN_WEIGHTS) {
            roll -= weight
            if (roll <= 0f) return kind
        }
        return CropKind.POTATO
    }

    private fun pickLane(): Lane {
        // 방금 떨어진 작물과, 곧 받침선에 닿을 작물이 있는 레인은 피합니다.
        val rate = difficulty()
        val busy = crops.filter { crop ->
            val remaining = (1f - crop.progress) * BASE_FALL_SECONDS / (crop.kind.fallSpeed * rate)
            crop.progress < 0.15f || remaining < LANE_BUSY_SECONDS
        }.map { it.lane }.toSet()
        val candidates = Lane.entries.filterNot { it in busy }
        val pool = if (candidates.isEmpty()) Lane.entries else candidates
        return pool[random.nextInt(pool.size)]
    }

    private fun resolve(crop: FallingCrop) {
        val laneHit = basketLane == crop.lane
        val sizeHit = basketSize == crop.kind.size
        if (laneHit && sizeHit) {
            val fever = isFeverActive
            val points = crop.kind.points * if (fever) 2 else 1
            score += points
            combo += 1
            if (combo > maxCombo) maxCombo = combo
            caught += 1
            if (crop.neon && !fever) {
                neonCollected += 1
            }
            events += GameEvent.Caught(
                kind = crop.kind,
                lane = crop.lane,
                neon = crop.neon,
                points = points,
                combo = combo,
                fever = fever
            )
            if (neonCollected >= NEON_REQUIRED) {
                neonCollected = 0
                feverRemaining = FEVER_SECONDS
                sinceNeon = 0f
                events += GameEvent.FeverStarted(FEVER_SECONDS)
            }
        } else {
            val reason = when {
                basketLane == null -> MissReason.NO_BASKET
                !laneHit -> MissReason.WRONG_LANE
                else -> MissReason.WRONG_SIZE
            }
            hearts -= 1
            if (hearts < 0) hearts = 0
            combo = 0
            totalMisses += 1
            events += GameEvent.Missed(crop.kind, crop.lane, reason, hearts)
            if (hearts == 0) {
                isGameOver = true
                isRunning = false
                events += GameEvent.GameOver
            }
        }
    }
}
