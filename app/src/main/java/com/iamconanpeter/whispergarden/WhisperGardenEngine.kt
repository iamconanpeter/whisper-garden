package com.iamconanpeter.whispergarden

class WhisperGardenEngine(
    private val levels: List<LevelSpec> = defaultLevels(),
    private val flowerCount: Int = DEFAULT_FLOWER_COUNT
) {
    enum class Phase {
        WATCH,
        REPLAY,
        INPUT,
        LEVEL_COMPLETE,
        FAILED,
        CAMPAIGN_COMPLETE
    }

    enum class TapResult {
        CORRECT,
        ROUND_COMPLETE,
        LEVEL_COMPLETE,
        WRONG_FLOWER,
        INVALID_FLOWER,
        NOT_ACCEPTING_INPUT,
        LEVEL_FAILED,
        LOCKED,
        CAMPAIGN_COMPLETE
    }

    data class LevelSpec(
        val id: String,
        val title: String,
        val baseSeed: Long,
        val roundLengths: List<Int>,
        val maxMistakes: Int
    )

    data class Snapshot(
        val levelIndex: Int,
        val levelTitle: String,
        val roundIndex: Int,
        val roundNumber: Int,
        val totalRounds: Int,
        val phase: Phase,
        val sequence: List<Int>,
        val inputProgress: Int,
        val score: Int,
        val combo: Int,
        val bestCombo: Int,
        val mistakes: Int,
        val maxMistakes: Int,
        val graceReplayAvailable: Boolean,
        val graceReplayUsed: Boolean,
        val starsEarned: Int,
        val totalStars: Int,
        val levelComplete: Boolean,
        val failed: Boolean,
        val campaignComplete: Boolean
    )

    private var levelIndex = 0
    private var roundIndex = 0
    private var phase = Phase.WATCH
    private var activeSequence: List<Int> = emptyList()
    private var inputProgress = 0

    private var score = 0
    private var combo = 0
    private var bestCombo = 0
    private var mistakes = 0
    private var graceReplayAvailable = true
    private var graceReplayUsed = false

    private var starsEarned = 0
    private var totalStars = 0
    private var campaignComplete = false

    init {
        require(levels.isNotEmpty()) { "At least one level is required" }
        require(flowerCount > 1) { "Flower count must be > 1" }
        loadLevel(0)
    }

    fun beginInputPhase(): Boolean {
        if (campaignComplete) return false
        if (phase != Phase.WATCH && phase != Phase.REPLAY) return false
        phase = Phase.INPUT
        inputProgress = 0
        return true
    }

    fun tapFlower(flowerIndex: Int): TapResult {
        if (campaignComplete) return TapResult.CAMPAIGN_COMPLETE
        if (phase == Phase.LEVEL_COMPLETE || phase == Phase.FAILED) return TapResult.LOCKED
        if (phase != Phase.INPUT) return TapResult.NOT_ACCEPTING_INPUT
        if (flowerIndex !in 0 until flowerCount) return TapResult.INVALID_FLOWER

        val expected = activeSequence[inputProgress]
        if (flowerIndex == expected) {
            inputProgress += 1
            combo += 1
            bestCombo = maxOf(bestCombo, combo)
            score += BASE_TAP_SCORE + combo * COMBO_BONUS

            if (inputProgress == activeSequence.size) {
                score += ROUND_CLEAR_BONUS * (roundIndex + 1)
                combo = 0
                return if (roundIndex == currentLevel().roundLengths.lastIndex) {
                    phase = Phase.LEVEL_COMPLETE
                    starsEarned = calculateStars()
                    totalStars += starsEarned
                    TapResult.LEVEL_COMPLETE
                } else {
                    roundIndex += 1
                    prepareRoundSequence()
                    phase = Phase.WATCH
                    inputProgress = 0
                    TapResult.ROUND_COMPLETE
                }
            }

            return TapResult.CORRECT
        }

        mistakes += 1
        combo = 0
        inputProgress = 0
        score = maxOf(0, score - WRONG_TAP_PENALTY)

        if (mistakes >= currentLevel().maxMistakes) {
            phase = Phase.FAILED
            return TapResult.LEVEL_FAILED
        }
        return TapResult.WRONG_FLOWER
    }

    fun useGraceReplayToken(): Boolean {
        if (campaignComplete) return false
        if (phase != Phase.INPUT) return false
        if (!graceReplayAvailable) return false

        graceReplayAvailable = false
        graceReplayUsed = true
        inputProgress = 0
        combo = 0
        phase = Phase.REPLAY
        return true
    }

    fun retryLevel() {
        loadLevel(levelIndex)
    }

    fun advanceLevel(): Boolean {
        if (campaignComplete || phase != Phase.LEVEL_COMPLETE) return false
        if (levelIndex == levels.lastIndex) {
            phase = Phase.CAMPAIGN_COMPLETE
            campaignComplete = true
            return false
        }
        loadLevel(levelIndex + 1)
        return true
    }

    fun resetCampaign() {
        totalStars = 0
        loadLevel(0)
    }

    fun currentLevel(): LevelSpec = levels[levelIndex]

    fun flowerSlots(): Int = flowerCount

    fun snapshot(): Snapshot = Snapshot(
        levelIndex = levelIndex,
        levelTitle = currentLevel().title,
        roundIndex = roundIndex,
        roundNumber = roundIndex + 1,
        totalRounds = currentLevel().roundLengths.size,
        phase = phase,
        sequence = activeSequence.toList(),
        inputProgress = inputProgress,
        score = score,
        combo = combo,
        bestCombo = bestCombo,
        mistakes = mistakes,
        maxMistakes = currentLevel().maxMistakes,
        graceReplayAvailable = graceReplayAvailable,
        graceReplayUsed = graceReplayUsed,
        starsEarned = starsEarned,
        totalStars = totalStars,
        levelComplete = phase == Phase.LEVEL_COMPLETE,
        failed = phase == Phase.FAILED,
        campaignComplete = campaignComplete
    )

    private fun calculateStars(): Int = when {
        mistakes == 0 && !graceReplayUsed -> 3
        mistakes <= 1 -> 2
        else -> 1
    }

    private fun loadLevel(index: Int) {
        levelIndex = index
        roundIndex = 0
        phase = Phase.WATCH
        inputProgress = 0

        score = 0
        combo = 0
        bestCombo = 0
        mistakes = 0
        graceReplayAvailable = true
        graceReplayUsed = false

        starsEarned = 0
        campaignComplete = false

        prepareRoundSequence()
    }

    private fun prepareRoundSequence() {
        val level = currentLevel()
        val length = level.roundLengths[roundIndex]
        val seed = level.baseSeed + (roundIndex + 1L) * ROUND_SEED_MIX + length
        activeSequence = generateSequence(length, flowerCount, seed)
    }

    companion object {
        private const val BASE_TAP_SCORE = 12
        private const val COMBO_BONUS = 2
        private const val ROUND_CLEAR_BONUS = 20
        private const val WRONG_TAP_PENALTY = 8
        private const val ROUND_SEED_MIX = 1_000_003L
        const val DEFAULT_FLOWER_COUNT = 6

        fun generateSequence(length: Int, flowerCount: Int, seed: Long): List<Int> {
            require(length > 0) { "length must be > 0" }
            require(flowerCount > 1) { "flowerCount must be > 1" }

            var state = seed xor -7046029254386353131L
            val result = ArrayList<Int>(length)

            repeat(length) {
                state = state * 6364136223846793005L + 1442695040888963407L
                val positive = state ushr 1
                result += (positive % flowerCount.toLong()).toInt()
            }

            return result
        }

        fun defaultLevels(): List<LevelSpec> = listOf(
            LevelSpec(
                id = "dawn_petal_path",
                title = "Dawn Petal Path",
                baseSeed = 4_201L,
                roundLengths = listOf(3, 4, 5),
                maxMistakes = 2
            ),
            LevelSpec(
                id = "mist_bloom_lane",
                title = "Mist Bloom Lane",
                baseSeed = 9_907L,
                roundLengths = listOf(4, 5, 6),
                maxMistakes = 2
            ),
            LevelSpec(
                id = "moonlit_canopy",
                title = "Moonlit Canopy",
                baseSeed = 15_137L,
                roundLengths = listOf(5, 6, 7),
                maxMistakes = 2
            )
        )
    }
}
