# Whisper Garden — Product Spec (Plan Mode)

## Product framing
- Genre: Memory-rhythm tapping game with cozy nature theme
- Platform: Android phones, portrait, one-hand play, minSdk 24
- Core loop: Watch flower bloom sequence, replay from memory, progress through rounds, earn stars

## Structured discovery Q&A
1. Question: What is the 10-second player hook?
Answer: "I can remember and play back a flower rhythm pattern in under 10 seconds, then chase a cleaner run."
2. Question: What skill does the game test?
Answer: Short-term sequence memory with calm rhythm timing and error recovery discipline.
3. Question: What is one session length target?
Answer: 45-120 seconds for one full level (multiple rounds).
4. Question: What creates replay value?
Answer: Higher star goals, cleaner no-replay clears, and streak continuity.
5. Question: How is fairness preserved?
Answer: One grace replay token per level attempt lets the player re-watch sequence once without ending the run.
6. Question: How does difficulty ramp?
Answer: Rounds increase sequence length and level count, while mistake tolerance stays explicit.
7. Question: What keeps the MVP technically safe?
Answer: Deterministic pure Kotlin engine + Canvas view + lightweight persistence.
8. Question: What is intentionally out of scope for MVP?
Answer: Audio pipeline, content packs, cloud sync, and monetization systems.

## Explicit assumptions
- Players tolerate deterministic sequence patterns if rounds scale clearly.
- Six tappable flowers are enough for early mastery without clutter.
- One grace replay per level is sufficient fairness for MVP retention.
- No backend is required; local-only progression is acceptable.
- Canvas-based custom UI is acceptable without Jetpack Compose for MVP speed.

## USP
Whisper Garden turns memory drills into a cozy bloom ritual: watch, replay, and perform under light rhythm pressure with one meaningful fairness token.

## Differentiators (3)
1. Deterministic seeded sequence generation for predictable balancing and reproducible tests.
2. One-token grace replay mechanic that is explicit, limited, and strategically meaningful.
3. Round-based bloom progression that combines memory, rhythm pacing, and star mastery.

## Retention hooks (3)
1. Best stars per level (persistent mastery ladder).
2. Daily clear streak tracking (light habit loop).
3. Clean-run challenge: complete levels with zero mistakes and no grace replay usage.

## Quality bars (3)
1. Readability: players always understand current phase (Watch / Replay / Input).
2. Feedback: every tap gives immediate clear outcome (correct, wrong, fail, clear).
3. Fairness: token behavior, fail thresholds, and score/stars are transparent and deterministic.

## MVP scope
- Included:
  - 3 handcrafted levels
  - Deterministic sequence engine with round progression
  - One grace replay token per level attempt
  - Score + star rating + campaign progression
  - Persistent best stars and streak
  - Custom Canvas UI with phase indicators and action buttons
- Excluded:
  - Sound/haptics pipeline
  - Cosmetic themes/content packs
  - Cloud saves, login, multiplayer, monetization

## Test strategy
- Unit tests must cover:
  - Deterministic sequence generation
  - Input validation and phase locking
  - Grace replay behavior and single-use constraint
  - Fail conditions after mistake threshold
  - Round/level progression and campaign advance
  - Retry/reset behavior
- Build verification command:
  - `./gradlew test assembleDebug`
