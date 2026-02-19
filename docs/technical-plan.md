# Whisper Garden — Technical Plan

## Architecture
- `MainActivity`: hosts `WhisperGardenView`.
- `WhisperGardenView`: custom Canvas rendering, phase indicators, input handling, replay/next/retry controls.
- `WhisperGardenEngine`: pure Kotlin deterministic state machine for rounds, scoring, stars, progression, fairness token.
- `WhisperGardenProgressManager`: SharedPreferences for best stars per level and daily streak.

## Engine model
- `Phase`: `WATCH`, `REPLAY`, `INPUT`, `LEVEL_COMPLETE`, `FAILED`, `CAMPAIGN_COMPLETE`
- `LevelSpec`: `id`, `title`, `baseSeed`, `roundLengths`, `maxMistakes`
- Snapshot state:
  - Current level/round
  - Active phase
  - Active deterministic sequence
  - Input progress
  - Score/combo/mistakes
  - Grace replay availability and usage
  - Stars earned, campaign totals, terminal flags

## Deterministic sequence generation
- Sequence values are generated from `baseSeed + round index + length` via deterministic LCG logic.
- Output domain is flower indices `0..5`.
- Same inputs always produce identical sequences across runs.

## Round and progression flow
1. Level starts in `WATCH` phase with round sequence prepared.
2. UI animates sequence and calls engine to enter `INPUT`.
3. Player taps flowers; engine validates each tap.
4. Correct completion advances round or completes level.
5. Wrong taps increment mistakes; reaching threshold moves to `FAILED`.
6. `advanceLevel()` only works from `LEVEL_COMPLETE`.

## Fairness mechanic
- One grace replay token per level attempt.
- `useGraceReplayToken()` is valid only during `INPUT` and if token is unused.
- Token switches phase to `REPLAY` (sequence is shown again) and is consumed.

## Scoring and stars
- Score increases on correct taps and round clears.
- Score/combo penalties apply on wrong taps.
- Star grading factors:
  - Mistake count
  - Whether grace replay token was used

## Persistence
- `recordLevelClear(levelId, stars, epochDay)` updates:
  - Best stars for level
  - Daily streak
  - Last clear day
- Read methods:
  - `bestStars(levelId)`
  - `streakDays()`

## Validation and build
- Unit tests in `app/src/test` for engine invariants and progression.
- Build verification:
  - `./gradlew test assembleDebug`
