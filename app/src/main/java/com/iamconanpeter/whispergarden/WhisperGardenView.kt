package com.iamconanpeter.whispergarden

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class WhisperGardenView(context: Context) : View(context) {
    private val engine = WhisperGardenEngine()
    private val progress = WhisperGardenProgressManager(
        context.getSharedPreferences("whisper_garden_progress", Context.MODE_PRIVATE)
    )

    private val density = resources.displayMetrics.density

    private fun dp(value: Float): Float = value * density

    private val backgroundPaint = Paint()
    private val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#10291D")
    }
    private val cardStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1.5f)
        color = Color.parseColor("#4D7A66")
    }
    private val flowerPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val flowerStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(3f)
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F5F5EC")
        textSize = dp(24f)
    }
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#D8E8DA")
        textSize = dp(14f)
    }
    private val chipTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E9F2E8")
        textSize = dp(13f)
    }
    private val flowerLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1B3127")
        textSize = dp(22f)
        textAlign = Paint.Align.CENTER
    }
    private val buttonTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#ECF2EA")
        textSize = dp(13f)
        textAlign = Paint.Align.CENTER
    }

    private var feedbackText = "Watch the petals, then tap in rhythm."
    private var feedbackColor = Color.parseColor("#A7D7BD")

    private val flowerRects = mutableMapOf<Int, RectF>()

    private val replayButtonRect = RectF()
    private val retryButtonRect = RectF()
    private val nextButtonRect = RectF()

    private var highlightedFlower: Int? = null
    private var tappedFlower: Int? = null
    private var watchAnimationToken = 0
    private var watchAnimating = false

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        backgroundPaint.shader = LinearGradient(
            0f,
            0f,
            0f,
            h.toFloat(),
            Color.parseColor("#07140F"),
            Color.parseColor("#183526"),
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), backgroundPaint)

        val snapshot = engine.snapshot()
        drawHeader(canvas, snapshot)
        drawPhaseIndicators(canvas, snapshot)
        drawButtons(canvas, snapshot)
        drawFlowerField(canvas)
        drawFeedback(canvas, snapshot)

        if (snapshot.phase == WhisperGardenEngine.Phase.WATCH || snapshot.phase == WhisperGardenEngine.Phase.REPLAY) {
            startWatchAnimationIfNeeded(snapshot)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_DOWN) return super.onTouchEvent(event)

        val x = event.x
        val y = event.y

        if (replayButtonRect.contains(x, y)) {
            handleReplayTap()
            return true
        }

        if (retryButtonRect.contains(x, y)) {
            handleRetryTap()
            return true
        }

        if (nextButtonRect.contains(x, y)) {
            handleNextTap()
            return true
        }

        val tapped = flowerRects.entries.firstOrNull { it.value.contains(x, y) }?.key
        if (tapped != null) {
            handleFlowerTap(tapped)
            return true
        }

        return super.onTouchEvent(event)
    }

    private fun handleReplayTap() {
        val canReplay = engine.useGraceReplayToken()
        if (canReplay) {
            feedbackText = "Grace replay used. Watch once more."
            feedbackColor = Color.parseColor("#F4D47A")
        } else {
            feedbackText = "Replay unavailable right now."
            feedbackColor = Color.parseColor("#F2AFA7")
        }
        invalidate()
    }

    private fun handleRetryTap() {
        cancelWatchAnimation()
        engine.retryLevel()
        tappedFlower = null
        feedbackText = "Level restarted."
        feedbackColor = Color.parseColor("#A7D7BD")
        invalidate()
    }

    private fun handleNextTap() {
        cancelWatchAnimation()
        val moved = engine.advanceLevel()
        val snapshot = engine.snapshot()

        if (moved) {
            tappedFlower = null
            feedbackText = "Next level unlocked."
            feedbackColor = Color.parseColor("#8DCFB0")
        } else {
            feedbackText = if (snapshot.campaignComplete) {
                "Garden complete. Tap Retry to play again."
            } else {
                "Finish this level first."
            }
            feedbackColor = Color.parseColor("#F2AFA7")
        }
        invalidate()
    }

    private fun handleFlowerTap(flowerIndex: Int) {
        tappedFlower = flowerIndex
        postDelayed(
            {
                tappedFlower = null
                invalidate()
            },
            TAP_FLASH_MS
        )

        val result = engine.tapFlower(flowerIndex)
        val snapshot = engine.snapshot()

        when (result) {
            WhisperGardenEngine.TapResult.CORRECT -> {
                feedbackText = "Good rhythm ${snapshot.inputProgress}/${snapshot.sequence.size}."
                feedbackColor = Color.parseColor("#9BD8AC")
            }

            WhisperGardenEngine.TapResult.ROUND_COMPLETE -> {
                feedbackText = "Round clear. Watch the next bloom pattern."
                feedbackColor = Color.parseColor("#A7D7BD")
            }

            WhisperGardenEngine.TapResult.LEVEL_COMPLETE -> {
                val progressSnapshot = progress.recordLevelClear(engine.currentLevel().id, snapshot.starsEarned)
                feedbackText = "Level clear ${snapshot.starsEarned} stars. Streak ${progressSnapshot.streakDays}."
                feedbackColor = Color.parseColor("#7DC6FF")
            }

            WhisperGardenEngine.TapResult.WRONG_FLOWER -> {
                feedbackText = "Wrong flower. Sequence input reset."
                feedbackColor = Color.parseColor("#F4B2A9")
            }

            WhisperGardenEngine.TapResult.LEVEL_FAILED -> {
                feedbackText = "Too many misses. Tap Retry."
                feedbackColor = Color.parseColor("#F08E86")
            }

            WhisperGardenEngine.TapResult.INVALID_FLOWER,
            WhisperGardenEngine.TapResult.NOT_ACCEPTING_INPUT,
            WhisperGardenEngine.TapResult.LOCKED,
            WhisperGardenEngine.TapResult.CAMPAIGN_COMPLETE -> {
                feedbackText = when (result) {
                    WhisperGardenEngine.TapResult.NOT_ACCEPTING_INPUT -> "Watch phase active. Wait for input phase."
                    WhisperGardenEngine.TapResult.CAMPAIGN_COMPLETE -> "Campaign complete."
                    else -> "Action unavailable."
                }
                feedbackColor = Color.parseColor("#F2C6A7")
            }
        }

        invalidate()
    }

    private fun drawHeader(canvas: Canvas, snapshot: WhisperGardenEngine.Snapshot) {
        val left = dp(18f)
        canvas.drawText("Whisper Garden", left, dp(36f), textPaint)
        canvas.drawText(
            "${snapshot.levelTitle}  L${snapshot.levelIndex + 1}/3  R${snapshot.roundNumber}/${snapshot.totalRounds}",
            left,
            dp(58f),
            bodyPaint
        )
        canvas.drawText(
            "Score ${snapshot.score}  Combo ${snapshot.combo}  Best Combo ${snapshot.bestCombo}",
            left,
            dp(80f),
            bodyPaint
        )
        canvas.drawText(
            "Mistakes ${snapshot.mistakes}/${snapshot.maxMistakes}  Replay ${if (snapshot.graceReplayAvailable) 1 else 0}",
            left,
            dp(102f),
            bodyPaint
        )
        canvas.drawText(
            "Best Stars ${progress.bestStars(engine.currentLevel().id)}  Streak ${progress.streakDays()}",
            left,
            dp(124f),
            bodyPaint
        )
    }

    private fun drawPhaseIndicators(canvas: Canvas, snapshot: WhisperGardenEngine.Snapshot) {
        val labels = listOf("Watch", "Replay", "Input")
        val activeLabel = when (snapshot.phase) {
            WhisperGardenEngine.Phase.WATCH -> "Watch"
            WhisperGardenEngine.Phase.REPLAY -> "Replay"
            WhisperGardenEngine.Phase.INPUT -> "Input"
            WhisperGardenEngine.Phase.LEVEL_COMPLETE,
            WhisperGardenEngine.Phase.FAILED,
            WhisperGardenEngine.Phase.CAMPAIGN_COMPLETE -> "Input"
        }

        val top = dp(142f)
        val chipHeight = dp(34f)
        val gap = dp(8f)
        val chipWidth = (width - dp(36f) * 2f - gap * 2f) / 3f

        labels.forEachIndexed { index, label ->
            val left = dp(36f) + index * (chipWidth + gap)
            val rect = RectF(left, top, left + chipWidth, top + chipHeight)

            val active = label == activeLabel
            cardPaint.color = if (active) Color.parseColor("#2A5A44") else Color.parseColor("#173527")
            canvas.drawRoundRect(rect, dp(12f), dp(12f), cardPaint)
            canvas.drawRoundRect(rect, dp(12f), dp(12f), cardStrokePaint)
            canvas.drawText(label, rect.left + dp(14f), rect.centerY() + dp(4f), chipTextPaint)
        }
    }

    private fun drawButtons(canvas: Canvas, snapshot: WhisperGardenEngine.Snapshot) {
        val top = dp(188f)
        val buttonHeight = dp(42f)
        val gap = dp(8f)
        val buttonWidth = (width - dp(24f) * 2f - gap * 2f) / 3f

        replayButtonRect.set(dp(24f), top, dp(24f) + buttonWidth, top + buttonHeight)
        retryButtonRect.set(replayButtonRect.right + gap, top, replayButtonRect.right + gap + buttonWidth, top + buttonHeight)
        nextButtonRect.set(retryButtonRect.right + gap, top, retryButtonRect.right + gap + buttonWidth, top + buttonHeight)

        val replayEnabled = snapshot.phase == WhisperGardenEngine.Phase.INPUT && snapshot.graceReplayAvailable
        drawButton(canvas, replayButtonRect, if (snapshot.graceReplayAvailable) "Replay (1)" else "Replay (0)", replayEnabled)
        drawButton(canvas, retryButtonRect, "Retry", true)
        drawButton(canvas, nextButtonRect, "Next", snapshot.levelComplete)
    }

    private fun drawButton(canvas: Canvas, rect: RectF, label: String, enabled: Boolean) {
        cardPaint.color = if (enabled) Color.parseColor("#305B46") else Color.parseColor("#2A3F34")
        canvas.drawRoundRect(rect, dp(12f), dp(12f), cardPaint)
        canvas.drawRoundRect(rect, dp(12f), dp(12f), cardStrokePaint)
        buttonTextPaint.color = if (enabled) Color.parseColor("#E9F4E8") else Color.parseColor("#8FA899")
        canvas.drawText(label, rect.centerX(), rect.centerY() + dp(4f), buttonTextPaint)
    }

    private fun drawFlowerField(canvas: Canvas) {
        flowerRects.clear()

        val count = engine.flowerSlots()
        val centerX = width / 2f
        val centerY = height * 0.64f
        val orbit = min(width, height) * 0.24f
        val flowerRadius = min(width, height) * 0.08f

        repeat(count) { index ->
            val angle = Math.toRadians((360.0 / count) * index - 90.0)
            val cx = centerX + (cos(angle) * orbit).toFloat()
            val cy = centerY + (sin(angle) * orbit).toFloat()

            flowerPaint.color = flowerColor(index)
            canvas.drawCircle(cx, cy, flowerRadius, flowerPaint)

            val ringVisible = highlightedFlower == index || tappedFlower == index
            if (ringVisible) {
                flowerStrokePaint.color = if (highlightedFlower == index) Color.parseColor("#F5F2C8") else Color.parseColor("#E9F7E3")
                canvas.drawCircle(cx, cy, flowerRadius + dp(6f), flowerStrokePaint)
            }

            val label = ('A'.code + index).toChar().toString()
            canvas.drawText(label, cx, cy + dp(8f), flowerLabelPaint)
            flowerRects[index] = RectF(cx - flowerRadius, cy - flowerRadius, cx + flowerRadius, cy + flowerRadius)
        }
    }

    private fun drawFeedback(canvas: Canvas, snapshot: WhisperGardenEngine.Snapshot) {
        val infoTop = height - dp(106f)
        val infoRect = RectF(dp(18f), infoTop, width - dp(18f), height - dp(18f))

        cardPaint.color = Color.parseColor("#0F261B")
        canvas.drawRoundRect(infoRect, dp(16f), dp(16f), cardPaint)
        canvas.drawRoundRect(infoRect, dp(16f), dp(16f), cardStrokePaint)

        bodyPaint.color = feedbackColor
        canvas.drawText(feedbackText, infoRect.left + dp(14f), infoRect.top + dp(28f), bodyPaint)

        bodyPaint.color = Color.parseColor("#D8E8DA")
        val phaseText = when (snapshot.phase) {
            WhisperGardenEngine.Phase.WATCH -> "Phase: Watch"
            WhisperGardenEngine.Phase.REPLAY -> "Phase: Replay"
            WhisperGardenEngine.Phase.INPUT -> "Phase: Input"
            WhisperGardenEngine.Phase.LEVEL_COMPLETE -> "Phase: Level Complete"
            WhisperGardenEngine.Phase.FAILED -> "Phase: Failed"
            WhisperGardenEngine.Phase.CAMPAIGN_COMPLETE -> "Phase: Campaign Complete"
        }
        canvas.drawText(
            "$phaseText  Progress ${snapshot.inputProgress}/${snapshot.sequence.size}",
            infoRect.left + dp(14f),
            infoRect.top + dp(52f),
            bodyPaint
        )
    }

    private fun startWatchAnimationIfNeeded(snapshot: WhisperGardenEngine.Snapshot) {
        if (watchAnimating || snapshot.sequence.isEmpty()) return

        watchAnimating = true
        val replayMode = snapshot.phase == WhisperGardenEngine.Phase.REPLAY
        val sequence = snapshot.sequence
        val token = ++watchAnimationToken

        fun runStep(step: Int) {
            if (token != watchAnimationToken) return

            if (step >= sequence.size) {
                highlightedFlower = null
                watchAnimating = false
                engine.beginInputPhase()
                feedbackText = if (replayMode) {
                    "Replay finished. Tap the full sequence."
                } else {
                    "Input phase. Tap the pattern in order."
                }
                feedbackColor = Color.parseColor("#A7D7BD")
                invalidate()
                return
            }

            highlightedFlower = sequence[step]
            feedbackText = if (replayMode) {
                "Replay ${step + 1}/${sequence.size}"
            } else {
                "Watch ${step + 1}/${sequence.size}"
            }
            feedbackColor = Color.parseColor("#D2E6A5")
            invalidate()

            postDelayed(
                {
                    if (token != watchAnimationToken) return@postDelayed
                    highlightedFlower = null
                    invalidate()
                    postDelayed({ runStep(step + 1) }, WATCH_GAP_MS)
                },
                WATCH_HOLD_MS
            )
        }

        runStep(0)
    }

    private fun cancelWatchAnimation() {
        watchAnimationToken += 1
        watchAnimating = false
        highlightedFlower = null
    }

    private fun flowerColor(index: Int): Int = when (index % 6) {
        0 -> Color.parseColor("#F6C98D")
        1 -> Color.parseColor("#E39CA5")
        2 -> Color.parseColor("#BFD988")
        3 -> Color.parseColor("#7CBFA7")
        4 -> Color.parseColor("#80BFD3")
        else -> Color.parseColor("#B9A4D7")
    }

    companion object {
        private const val WATCH_HOLD_MS = 330L
        private const val WATCH_GAP_MS = 110L
        private const val TAP_FLASH_MS = 120L
    }
}
