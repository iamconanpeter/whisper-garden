package com.iamconanpeter.whispergarden

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WhisperGardenEngineTest {

    @Test
    fun `sequence generation is deterministic and bounded`() {
        val first = WhisperGardenEngine.generateSequence(length = 12, flowerCount = 6, seed = 42L)
        val second = WhisperGardenEngine.generateSequence(length = 12, flowerCount = 6, seed = 42L)
        val different = WhisperGardenEngine.generateSequence(length = 12, flowerCount = 6, seed = 99L)

        assertEquals(first, second)
        assertNotEquals(first, different)
        assertTrue(first.all { it in 0..5 })
    }

    @Test
    fun `input validation rejects out of phase and invalid indices`() {
        val engine = WhisperGardenEngine(levels = listOf(singleRoundLevel("validation")))

        assertEquals(WhisperGardenEngine.TapResult.NOT_ACCEPTING_INPUT, engine.tapFlower(0))
        assertTrue(engine.beginInputPhase())
        assertEquals(WhisperGardenEngine.TapResult.INVALID_FLOWER, engine.tapFlower(-1))
        assertEquals(WhisperGardenEngine.TapResult.INVALID_FLOWER, engine.tapFlower(99))
    }

    @Test
    fun `grace replay token is single use and affects stars`() {
        val engine = WhisperGardenEngine(levels = listOf(singleRoundLevel("grace")))

        assertTrue(engine.beginInputPhase())
        assertTrue(engine.useGraceReplayToken())
        assertFalse(engine.useGraceReplayToken())

        var snapshot = engine.snapshot()
        assertEquals(WhisperGardenEngine.Phase.REPLAY, snapshot.phase)
        assertFalse(snapshot.graceReplayAvailable)

        assertTrue(engine.beginInputPhase())
        val expected = engine.snapshot().sequence.first()
        val result = engine.tapFlower(expected)

        assertEquals(WhisperGardenEngine.TapResult.LEVEL_COMPLETE, result)
        snapshot = engine.snapshot()
        assertEquals(2, snapshot.starsEarned)
    }

    @Test
    fun `level fails when max mistakes threshold is reached`() {
        val level = WhisperGardenEngine.LevelSpec(
            id = "fail_fast",
            title = "Fail Fast",
            baseSeed = 123L,
            roundLengths = listOf(2),
            maxMistakes = 1
        )
        val engine = WhisperGardenEngine(levels = listOf(level))

        assertTrue(engine.beginInputPhase())
        val expected = engine.snapshot().sequence.first()
        val wrong = (expected + 1) % 6

        val result = engine.tapFlower(wrong)

        assertEquals(WhisperGardenEngine.TapResult.LEVEL_FAILED, result)
        assertTrue(engine.snapshot().failed)
    }

    @Test
    fun `round progression moves to watch phase for next sequence`() {
        val level = WhisperGardenEngine.LevelSpec(
            id = "two_rounds",
            title = "Two Rounds",
            baseSeed = 77L,
            roundLengths = listOf(1, 2),
            maxMistakes = 2
        )
        val engine = WhisperGardenEngine(levels = listOf(level))

        assertTrue(engine.beginInputPhase())
        val firstRoundResult = playCurrentSequence(engine)

        assertEquals(WhisperGardenEngine.TapResult.ROUND_COMPLETE, firstRoundResult)
        val afterRoundOne = engine.snapshot()
        assertEquals(2, afterRoundOne.roundNumber)
        assertEquals(WhisperGardenEngine.Phase.WATCH, afterRoundOne.phase)

        assertTrue(engine.beginInputPhase())
        val secondRoundResult = playCurrentSequence(engine)
        assertEquals(WhisperGardenEngine.TapResult.LEVEL_COMPLETE, secondRoundResult)
    }

    @Test
    fun `advance and reset campaign restore initial state`() {
        val levels = listOf(singleRoundLevel("l1"), singleRoundLevel("l2"))
        val engine = WhisperGardenEngine(levels = levels)

        assertTrue(engine.beginInputPhase())
        assertEquals(WhisperGardenEngine.TapResult.LEVEL_COMPLETE, playCurrentSequence(engine))
        assertTrue(engine.advanceLevel())
        assertEquals(1, engine.snapshot().levelIndex)

        assertTrue(engine.beginInputPhase())
        assertEquals(WhisperGardenEngine.TapResult.LEVEL_COMPLETE, playCurrentSequence(engine))
        assertFalse(engine.advanceLevel())
        assertTrue(engine.snapshot().campaignComplete)

        engine.resetCampaign()
        val reset = engine.snapshot()
        assertEquals(0, reset.levelIndex)
        assertEquals(1, reset.roundNumber)
        assertEquals(0, reset.totalStars)
        assertEquals(WhisperGardenEngine.Phase.WATCH, reset.phase)
    }

    private fun playCurrentSequence(engine: WhisperGardenEngine): WhisperGardenEngine.TapResult {
        val sequence = engine.snapshot().sequence
        var result = WhisperGardenEngine.TapResult.CORRECT
        sequence.forEach { flower ->
            result = engine.tapFlower(flower)
        }
        return result
    }

    private fun singleRoundLevel(id: String): WhisperGardenEngine.LevelSpec = WhisperGardenEngine.LevelSpec(
        id = id,
        title = id,
        baseSeed = 5L,
        roundLengths = listOf(1),
        maxMistakes = 2
    )
}
