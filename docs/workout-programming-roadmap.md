# Workout programming — implementation roadmap, phases 2–7

## Status

**Every phase has shipped.** The loop is closed: classified exercises, estimation math, volume
per muscle both logged and planned, prescription authored in the plan per set and shown during the
workout, mesocycles with deloads, load suggestions with their reasons, and a set ramp the user
chooses, slowed for the lifts that cost most to recover from.

Since then, [load-led progression and a capped set ramp](#load-led-progression-and-a-capped-set-ramp)
has turned the set ramp off by default and capped it when on.

| Phase | State |
| --- | --- |
| 2 — Classification, progression metadata, shoulder split | **Done**, `538c0069`, schema 14 |
| 3 — Estimation math | **Done**, `ed1476b5`, no schema |
| 4 — Weekly volume per muscle (actual) | **Done**, `972f2dc6`, no schema |
| 5a — Data model swap | **Done**, `8d812eae`, schema 15 |
| 5b — Authoring and generation | **Done**, `a5bbfe47` and `e24df891`, no schema |
| 5c — Show the target during the workout | **Done**, `957d1561`, schema 16 |
| 6 — Mesocycle, deloads, planned volume | **Done**, `6b485429` and `cabbb2b6`, no schema |
| 7 — Autoregulation and stalls | **Done**, `3d188c36`, no schema |
| The load suggestion on screen | **Done**, `5bd1c573`, no schema |
| Per-set targets, and a load as a share of 1RM | **Done**, `d4a2ded9`, no schema |
| Fatigue cost and a chosen set ramp | **Done**, `2c7426a9`, schema 17 |
| Early version-1 development databases | **Done**, `Migration1To12`, no schema |
| Muscle tiers and volume credit | **Done**, `Migration17To18`, schema 18 |
| Load-led progression and a capped set ramp | **Done**, no schema |

Each shipped phase keeps its section below, with what actually happened recorded at the top of it
and the follow-up fixes named there. The plan is left as written underneath: where the two
disagree, the note is what is true.

## Still open

Everything Part 5 of the reference asks for exists, and the finishing items below are fixed except
the question in the first: whether the default warnings are too eager. They are listed in rough
order of what a user would notice first.

1. **Nearly every screen built since Phase 7 has now been seen, on an emulator.** The load
   suggestion and its reason, the target card, the per-set targets editor with a percentage, the
   planned rows on the volume screen, the configurator's warnings, the recovery-cost picker, and
   the rebuild checkbox all behaved: a cost set to High persisted and slowed that lift's ramp to
   half pace (5 sets at cycle 3 against 7 for a Low one, +2 a cycle), and a rebuild discarded a
   hand-set 79% while a save without it kept it. A later pass saw the deload week, the second
   block and every step of the stall ladder, by moving the emulator's clock and seeding history.
   The default settings
   also trigger the heavy-volume warning at once (twelve muscles, lats at 61 sets a week) and
   still warn at +0 sets a cycle. Part of that was inflated muscle credit, fixed since: re-tiering
   the catalog and counting nothing for a tertiary muscle took that plan from 12 muscles to 10 at
   its peak and from 7 to 4 in its first cycle, with lats going from 61 sets a week to 42. What is
   left mostly follows from eight-exercise routines ramping from 3 sets to 6, each run 2.3 times a
   week. Decided since: the ramp, not the thresholds, is what is too eager, and
   [load-led progression](#load-led-progression-and-a-capped-set-ramp) turns it off by default and
   caps it when on.

2. **Fixed: a development database from before the routine-item rework crashed on upgrade.**
   Version 1 held two shapes over the rewrite's early life. `Migration1To12` assumed the later one,
   so an install still holding `exercise_with_routine`, `workout_with_exercise` and a (plan,
   routine) `plan_item` key failed on `no such table: exercise_with_routine_item`. It now detects the
   early shape and converts it: routine items, workout items, `routine_order_index`,
   `exercise_set_notes`, the `plan_item` key and the `routine_with_exercise_names` view. Tested by
   `Migration1To12Test` against the schema of a real device, and by upgrading that device, which
   reached version 17 with every row intact. The numbering uses a correlated `COUNT` because the
   minimum SDK's SQLite has no window functions.

3. **Fixed: targets edited by hand were never checked.** The targets editor now shows the same
   warnings as the configurator, read off the targets the plan holds — across every cycle and day,
   so a muscle taken to forty sets a week, or a day stacked with high-cost lifts, is named as soon
   as the edit is saved. `CheckPlanVolumeUseCase.check` takes any list of targets;
   `GetPlanTargetsContract` reads them.

4. **Fixed: the configurator forgot what a plan was generated with.** Reopening it showed the
   defaults, so with gap-filling a day added since was prescribed from them, and the warnings
   described them rather than the plan. Starting a plan now stores its settings by plan ID
   (`PlanSettings`, DataStore JSON, so backups carry it with the other settings), and the
   configurator opens on them. A plan started before this keeps only its length and deload from
   `ActivePlan`. The start date is not restored, since the configurator refuses a past one. What is
   stored is what was last saved: change the intent without rebuilding and the old targets stay,
   while the configurator shows the new intent.

5. **Fixed: too little volume was not warned about.** A muscle some exercise trains as its main
   one, which the plan leaves under 6 sets a week even at its heaviest, now gets a card in both
   places. A muscle that only ever assists is not named, since a plan owes it nothing.

6. **Fixed: the ten-percent guard could be overshot by rounding.** A capped load is now snapped to
   the equipment's step on the side of the last load: off 104 kg the cap allows 114.4 kg, which
   becomes 112.5 kg rather than 115 kg.

7. **Fixed: the configurator's check read the whole plan when there were no deloads.** A plan with
   no deloads only ever adds sets, so its last cycle is its heaviest, and that is the only one
   written out. A plan with blocks is still checked through its first.

Also fixed: tapping the rebuild checkbox's label now toggles it, as the box does.

Found on the emulator and fixed: a muscle with under one whole set logged read "Under 1 set" and
dropped the plan's figure beside it, so lats planned at 32 sets showed no plan at all. It now reads
"Under 1 of 32 sets". Also found there: the recovery-cost field of an exercise left to follow its
role rendered blank instead of "From role (Moderate)", because the single-select `ListTextField`
skipped its text for a null selection; fixed.

### Next

Checked on an emulator:

- [x] **A deload week, and the first week of a second block.** The configurator refuses a past
      start date, so the plan was started today and the clock moved with
      `adb shell cmd alarm set-time`. Under the defaults over ten cycles, the plan screen labels
      cycle 5 a deload, Push bench drops from 6 sets at 1 RIR to 3 at 4+, and cycle 6 restarts at
      3 sets and 3 RIR. Planned lats read 30 a week in the deload and 32 in the week after: with
      the peak at double the base, half the peak is about the base.
- [x] **A stall.** All four steps read and lay out correctly: check the effort (2 sessions),
      10% lighter (3), reduce volume elsewhere (4), change the exercise (5). The third named the
      wrong muscle, fixed below.
- [x] **The "Under 1 of N sets" row**, on the emulator only; not looked at on the phone.
- [x] **The role field of an unclassified exercise.** The editor opens with the suggested role
      filled in and stores nothing until saved; choosing Unclassified shows that word.

Found there and fixed:

- [x] **The volume advice could blame the wrong muscle.** The exercise to cut is any other in the
      workout sharing *a* main muscle, but the sentence named the lift's *first* one, so a bench
      stall blamed the chest and said to cut French presses. The advice now carries the shared
      muscle along with the exercise.

To decide:

- [x] **Are the heavy-volume warnings too eager?** The defaults flag twelve muscles. Measure what
      a plain Push/Pull plan really delivers before touching the 20-set ceiling. The generator
      credits a full set to each top-tier muscle and scales a 3-day cycle by 7/3, either of which
      could overcount. If the numbers are right, lower the default starting sets or sets added;
      if they are inflated, fix the accounting. *Decided: the accounting was partly inflated and
      is fixed; the rest is the per-exercise ramp, so the sets added go to none by default and
      are capped — see [load-led progression](#load-led-progression-and-a-capped-set-ramp). The
      20-set ceiling stays.*

To build, in the order a user would meet them:

- [ ] Remember what a plan was generated with (item 4), so reopening the configurator stops
      resetting it. It also stops the warnings describing the defaults.
- [ ] Warn on hand-edited targets (item 3), reusing the configurator's fold over stored targets.
- [ ] Warn on too little volume (item 5).
- [ ] Round a capped load towards the last one (item 6).
- [ ] Make the "Rebuild every target" label toggle its checkbox.
- [ ] Item 7 last; nothing at an ordinary plan length notices it.

### Accepted, and recorded where they were decided

- Taking the stall ladder's deload resets it, so a lifter who climbs back to the same plateau is
  asked about effort again ([Phase 7](#phase-7--autoregulation-and-stalls)).
- The exercise a stall says to cut volume from is looked for in the same workout only.
- A percentage of one-rep max overrides the progression policy and is not capped, and a bodyweight
  lift is never offered one.
- The generator never writes a percentage: a load is authored, or suggested from history.
- The set ramp is per exercise. It sees two exercises sharing a muscle only within one session,
  through the [session cap](#load-led-progression-and-a-capped-set-ramp); across the week the
  configurator warns where that adds up, rather than the generator moving sets between exercises.
- A set added during a workout has no target.
- Ten high-cost sets in a session is a judgement call rather than a landmark, which is why it only
  warns.

## Context

[workout-programming.md](workout-programming.md) is the reference for how LiftApp should prescribe
work. Its Part 5 lists eight gaps "in rough dependency order"; **items 1, 5 and 8 have shipped**, in
`716e0ce6` (on `main`) and `538c0069`. This roadmap covers everything left: the math in Part 4
(shipped as Phase 3, and not itself a Part 5 item), the progression mechanics in Part 3, and items
2, 3, 4, 6 and 7.

One decision reshapes the rest. The reference assumes `Goal` stays where it is and grows fields.
Instead, **prescription moves into the plan**: exercises stop carrying goals, and targets are
authored per set × per exercise × per plan cycle. That makes the mesocycle (Part 3's RIR ramp and
volume ramp) *authored data* rather than a derived function, which is both simpler and fully
user-editable — and it deletes the `exercise_goal` column that today gives all 101 seeded exercises
the same meaningless `8–12 reps × 3 sets`.

### Decisions already taken

| Question | Decision |
| --- | --- |
| Per-exercise metadata | Role **and** progression policy + load increment, classified first (Phase 2) |
| `Muscle.Shoulders` | Split into front/side/rear delts in Phase 2 |
| e1RM formula | Hybrid: weight-dependent above a load floor, Epley below (Phase 3) |
| Where targets live | The plan is the **only** source. Drop `exercise.exercise_goal` **and** the `goal` table |
| Target grain | Per set × per exercise × per plan cycle (week), user-editable |
| Materialisation | Generate and store every target at plan creation; identity as columns, the per-set list as one JSON payload |
| Training intent | A plan-generation parameter, not a column on `Routine` |

**Deferred, then built:** per-exercise fatigue cost (item 7). It was deferred as needing 101
judgement calls for a warning; it was built once the set ramp gave it something to decide, and the
role supplied a default that left seventeen calls to make. See
[Fatigue cost and a chosen set ramp](#fatigue-cost-and-a-chosen-set-ramp).

---

## Phase 2 — Exercise classification, progression metadata, and the shoulder split

> **Shipped** in `538c0069` as schema 14, as planned. All 101 seeded exercises were classified by
> hand — 13 primary compounds, 38 secondary, 39 isolation, null for the eleven `Cardio` and `Time`
> entries. The split also added `Obliques` and `Serratus`, which the plan below does not mention,
> and corrected two mis-annotations beyond the `Shrugs` one anticipated here: the two cable hip
> machines each named the group the other works.

**Schema 13 → 14.** Items 5 and 8, plus the `Muscle.Shoulders` split from Part 4. First because it
has the longest lead time — ~250 authored defaults — and because Phase 5's target generator and
Phase 7's load guards both depend on it.

All three land together: they touch the same table, the same authoring pass over
`DefaultExercises.kt`, and the same data migration. Splitting them would pay that cost three times.

### Fields

Add to [`Exercise`](../domain/src/main/kotlin/com/patrykandpatrick/liftapp/domain/exercise/Exercise.kt)
and `ExerciseEntity`:

| Field | Values | Notes |
| --- | --- | --- |
| `role` | `PrimaryCompound` / `SecondaryCompound` / `Isolation`, **nullable** | Indexes the Part 2 rep-range and RIR tables |
| `progressionPolicy` | `DoubleProgression` / `FixedIncrement` / `RepsOnly` | Small-load exercises must default to `RepsOnly` — a 2 kg jump on a 10 kg lateral raise is a 20% increase |
| `loadIncrement` | nullable number | The equipment step, feeding `roundToIncrement` and the "refuse a jump over ~10% of current load" guard |

**Role is orthogonal to `ExerciseType`, not derived from it.** Part 2's table has a fourth row,
"Bodyweight-limited (`Calisthenics`, `Reps`)", which is selected by type at lookup time rather than
stored — but a weighted pull-up is `Calisthenics` *and* a primary compound, so the two axes must stay
independent. Storing three roles and letting `ExerciseType` supply the bodyweight-limited row avoids
encoding the same fact twice.

**Role is nullable** because `Cardio` and `Time` exercises genuinely have none, and because null is
the honest value for a user-created exercise nobody has classified. This follows the precedent Phase
1 set with `rir`: null means "not applicable or not stated", never a silent default. Everything
downstream must degrade gracefully on null rather than assume a role.

### Can muscle lists infer role? — as a suggestion, not as a value

Measured against the 101 seeded exercises (90 load-bearing, hand-labelled). Total muscle count across
all three tiers gets **isolation vs compound right 84%** of the time — clearly better than the
`primaryMuscles.size` proxy the reference rejects by name, which manages 67%.

But the three-way split we need scores **70%, and identifies only 3 of 15 primary compounds** — the
class driving the most consequential prescriptions (3–5 reps, 1–2 RIR, 3 min rest). The failure is
systematic, not random:

| Exercise | Total muscles | Guess | Actual |
| --- | --- | --- | --- |
| `GoodMornings` | 1 | Isolation | Secondary compound |
| `LegPress` | 2 | Isolation | Secondary compound |
| `LatPulldown` | 3 | Isolation | Secondary compound |
| `BarbellRows` | 4 | Compound ✓ | Secondary compound |
| `LegRaise` | 6 | Compound | Isolation |

`LatPulldown` and `BarbellRows` are the same movement pattern; the heuristic separates them on **how
thoroughly each was annotated**. Those lists were authored to drive the muscle diagram, not to
classify load, so their granularity tracks the author's thoroughness. The four ab exercises fail in
reverse — six muscles each, because ab work recruits stabilisers.

So use it for **pre-selection, never persistence**:

- Pre-select the guess in the editor picker, so classifying a new exercise is one tap of confirmation.
- Run it as a first pass over the seeded 101, turning the authoring job into "review and correct
  ~16 of 90" rather than "decide 90 from scratch".
- Offer it as a suggestion in the Unclassified bucket, never write it silently.

Persisting a 70%-accurate guess would have the app confidently prescribe 3–5 reps at 2 RIR for a
lateral raise, and would erase the difference between "we guessed" and "the user said" — the same
reasoning that made `rir` nullable in Phase 1.

### The seeded catalog

`DefaultExercises.kt` is 911 lines of 101 `Exercise.Insert(...)` entries. Type distribution is
Weight 73, Reps 13, Time 8, Calisthenics 4, Cardio 3 — so roughly 90 entries need a genuine role
judgement, and the 11 `Cardio`/`Time` entries get null. Progression policy and load increment fall
out of type and equipment for most entries. Giving all three fields Kotlin defaults on
`Exercise.Insert` means the file compiles untouched and each entry gains named arguments in place.

Four things to get right:

1. **`DefaultExercises.kt` is append-only.** IDs 1–101 match the published app and the legacy
   migration relies on that correspondence. Add named arguments per entry; never reorder or insert
   into the middle.
2. **A `DEFAULT` in the migration only covers existing rows with a single value.** The 101 seeded
   rows on an upgrading device were inserted at v12 and would all collapse to that default. Give
   upgraders the real values with a data migration that `UPDATE`s rows 1–101 by ID, generated from
   the same list `DefaultExercises` uses. This is larger than the schema change and is the easy part
   to miss.
3. **In `Migration11To12.seedDefaults`, the frozen part is the *column list*, not the values.** It
   calls `json.encodeToString(exercise.mainMuscles)` over `DefaultExercises` at compile time, so
   editing the seed file changes what that migration writes. Keep its seven-column INSERT exactly as
   is — `runMigrationsAndValidate` at v12 depends on it — but expect it to start emitting the new
   muscle constants, and check `Migration11To12Test`'s assertions. The same applies to
   `LegacyDatabaseWriter.restoreExercise`. **The consequence: the new migration must be idempotent**,
   because a fresh 11 → 12 → 13 → 14 chain will present rows that already hold the new values.
4. Store enums as TEXT via Room's built-in converter, matching every other enum column
   (`exercise_type`, `routine_item_type`, …). **Constant names become the persisted format** —
   renaming one is a silent data break.

### User-created exercises

The seeded 101 are only half the problem.

- **New ones** — add role and progression policy pickers to `NewExerciseScreen`. Two more
  `ListTextField` call sites (~8 lines each) following the `UpdateExerciseType` action template,
  plus `prettyName`/`nameRes` extensions matching `ExerciseTypeResources.kt`. Pre-select the
  muscle-count guess (above), refined by `ExerciseType`, so the common case is a confirmation.
- **Existing ones on upgrade** — they stay `NULL`. The guess is good enough to offer and not good
  enough to store; a name-substring heuristic ("curl", "fly", "raise") is worse still, being fragile
  and English-only.
- **Getting them classified** — add `Role` to `GroupBy` in the exercises tab. The chip row already
  iterates `GroupBy.entries`, so this is a `when` branch and a string, and it surfaces an
  "Unclassified" bucket the user can work through at their own pace, each row pre-filled with the
  suggestion. Cheaper and less annoying than a prompt, and it doubles as the audit view for the
  seeded defaults.

### Splitting `Muscle.Shoulders`

Part 4: "Front delts receive heavy indirect volume from every press while side and rear delts receive
almost none, so aggregate shoulder volume is the least trustworthy row in that table." Replace
`Shoulders` with `FrontDelts`, `SideDelts`, `RearDelts`.

**53 of the 101 seeded exercises touch `Shoulders`** — 16 at primary tier, 26 secondary, 11 tertiary.
The primary-tier ones are mostly unambiguous (`OHP` → front, `SideArmRaise` → side,
`RearDeltRaise`/`FacePull` → rear), and the pass will surface a few mis-annotations worth fixing —
`Shrugs` currently lists shoulders as primary where traps would be right.

Three compatibility surfaces, only one of them dangerous:

1. **Rows already in the database** — the migration rewrites the three JSON columns on `exercise`:
   rows 1–101 from the hand-authored mapping, everything else `Shoulders` → `FrontDelts`. Must be
   idempotent, per the note above.
2. **Old `.lfa` archives restored *after* the upgrade — the real hazard.** `SqliteCsv` replays raw
   strings into the column at any later date, so the migration can never reach them, and
   `DomainModule.provideJson` sets neither `ignoreUnknownKeys` nor `coerceInputValues` — decoding
   `"Shoulders"` **throws**. That is a crash, not a degradation. Fix it with a tolerant `List<Muscle>`
   serializer in `JsonConverters` (the single place these columns are (de)serialized): decode through
   a legacy alias table, drop genuinely unknown names with a Timber warning rather than throwing, and
   only ever encode current names.
3. **The bitmap cache** — bump `NameInfo.VERSION`, which invalidates every cached image by design.
   New drawables land in `ResourceBitmapProviderImpl`'s `frontDrawableRes` / `rearDrawableRes`, and
   `RearDelts` must join `Muscle.isRearMuscle` in `MuscleBitmapGeneratorImpl` — those accessors
   `error(...)` for the wrong side, so a missing entry is a crash.

`Shoulders` decodes to **`FrontDelts`**: every press loads front delts, so it is the
highest-probability single answer, and it under-claims side and rear — the direction Part 4 wants.
Mapping to all three would triple the volume and rebuild the exact lump the split exists to remove.

Also needed: `muscle_front_delts` / `_side_delts` / `_rear_delts` strings plus their
`_list_continuation` forms, and the `MuscleModel` / `MuscleTypeResources` mappings.

**Fix `Exercise.Update` while in there.** It has no `exerciseType`, so the edit screen shows a type
dropdown whose value is silently dropped on save. Any new editable field must reach `Exercise.Update`,
`ExerciseEntity.Update` and `StateToExerciseUpdateMapper` — you will walk past this bug on the way.

**Verify:** `Migration13To14Test` copying `Migration12To13Test`. Assert an upgraded database has
per-exercise values rather than a uniform default; that a user-created row is left unclassified; that
`Shoulders` became the right delt per exercise; and that **running the migration twice is a no-op**.
Round-trip a `.lfa` exported before the change — restore silently drops unknown *columns*, and the
tolerant serializer must absorb the unknown *values*, so confirm an old archive imports without
throwing and lands on `FrontDelts`. Check the muscle diagram renders for an exercise of each delt.

---

## Phase 3 — Estimation math

> **Shipped** in `ed1476b5`, no schema. Four things worth carrying forward, three of which this plan
> did not anticipate:
>
> - **Part 4's percentage table is the *inverse* curve** — each cell is `loadFor` against a 100 kg
>   e1RM, not the percentage a 100 kg set implies. Read forwards it misses by up to 3.3 points at
>   20 reps; read as the inverse all 36 cells reproduce exactly. It is now the acceptance test, and
>   the reference says which direction it runs in.
> - **The floor is 20 kg**, and it is a judgement call rather than a derived value. This plan's
>   "plausible band" figures (~47 kg at 10 reps, ~87 kg at 12) would have left the new curve
>   applying to almost nothing; 53 kg is a hard ceiling, being the table's lightest cell, which has
>   to stay on the weight-dependent curve for the acceptance test to mean anything. The curve
>   degrades continuously, so there is no boundary to find — 20 kg is an equipment landmark that
>   catches the 10 kg lateral raise this plan names.
> - **The two curves do not meet**, crossing near 100 kg, so the floor is a step and not a seam. The
>   step is upward at every rep count, so the estimate stays monotonic in load; `loadFor` returns
>   the floor for the band of one-rep maxes that no load reaches. Both are asserted.
> - **`./gradlew testDebug` was not running `:domain`'s tests at all.** A JVM module's test task is
>   `test`, so the name CI uses — and that [AGENTS.md](../AGENTS.md) calls "all unit tests" —
>   matched nothing in the module this phase lives in. Aliased in the root build; see
>   [Cross-cutting](#cross-cutting).
>
> Beyond the plan: the exercise chart now folds in a recorded RIR, so a set of 8 at 2 RIR plots as a
> 10-rep max. A null RIR keeps the old reading, so sets logged before Phase 1 are untouched. The
> mapper had no test and now has one.

**No schema. Pure `:domain`.** Independent of Phase 2; either order works.

[`OneRepMaxCalculator`](../domain/src/main/kotlin/com/patrykandpatrick/liftapp/domain/exerciseset/OneRepMaxCalculator.kt)
is 11 lines of Epley with three callers and **no dedicated test** — the one existing test asserts
against the calculator itself, so it cannot catch a formula change. Write that test first.

Add, all in the same object:

- `estimatedOneRepMax(weight, reps, rir)` — Part 4's one-liner, `oneRepMax(weight, reps + rir)`.
- `loadFor(oneRepMax, reps, rir)` — the inverse. Nothing in the repo inverts today.
- `roundToIncrement(load, increment)` — "a suggestion of 62.4 kg is worse than 62.5 kg". Takes the
  per-exercise `loadIncrement` from Phase 2.

**On the formula.** The paper ([arXiv 2603.17495][arxiv]) exists and its equation matches Part 4. Two
findings the reference does not record:

- **`w` is in kilograms.** Reproducing Part 4's own table gives 1.13 pts mean error reading `w` as kg
  versus 3.76 pts as lb, and its "~2–3 points lower at 60 kg, ~2–3 higher at 200 kg" claim reproduces
  exactly (−2.7 / +2.9). Epley is scale-invariant, so there is **no unit bug today** — the `ln(w)`
  term introduces one. Callers currently pass `unitConverter.convertToPreferredUnit(...)` output,
  i.e. the *user's* unit. Normalise to kg inside the calculator and convert back, or take the unit as
  a parameter.
- **It collapses at light loads.** The divisor `-2.55 + 4.58·ln(w)` reaches zero at w ≈ 1.745 kg and
  is unreliable well above that. A 10 kg lateral raise for 12 reps implies the 12RM is 51% of 1RM
  against Part 4's own table value of 69%; the estimate only enters a plausible band above ~47 kg at
  10 reps and ~87 kg at 12. That is precisely the light-load, high-rep isolation work Part 2 says
  belongs at 10–15 reps.

So: **normalise to kg, apply the weight-dependent formula above a load floor, fall back to Epley
below it.** Make Part 4's percentage table the acceptance test, and assert the floor behaviour
explicitly — including that the estimate is never below the load itself.

**Verify:** new `OneRepMaxCalculatorTest` in `domain/src/test/`, table-driven against Part 4; check
the three existing call sites still compile and that the 1RM calculator screen and the exercise
details chart still render.

---

## Phase 4 — Weekly volume per muscle (actual)

> **Shipped** in `972f2dc6`, with the body-weight fix in `8d4ea012` and the re-tier in `e1027b4d`,
> no schema. Eight things worth carrying forward; the sixth and seventh move it off the dashboard
> the plan below puts it on:
>
> - **The accumulator is `MuscleVolume` in `:domain`**, not a `Map<Muscle, Double>` on the
>   statistics. Phase 6 has to fold planned volume the same way for the two to be comparable, and a
>   bare map would have meant reimplementing the fractional credits next to the plan. It also owns
>   the rounding: `bandOf` reads the *rounded* set count, so the number on screen and the band
>   beside it can never disagree — 5.75 sets reads as six sets at maintenance, not as six sets
>   below it. Work too slight to round up to one reads as *under 1 set* rather than as none.
> - **A muscle named in two tiers is credited once, at the highest.** Not anticipated here, and it
>   matters: the annotations are hand-authored and a few name the same muscle twice. Summing them
>   would have paid 1.5× for an authoring slip.
> - **The seeded tiers were authored for a body diagram, not for volume credit**, and reusing them
>   doubled what a pressing day read as. 23 of the 101 defaults named two or three muscles at the
>   top tier, where a main muscle takes a whole set: twelve sets of bench credited the triceps
>   twelve rather than six. Nine were re-tiered — every bench variant and both chin-ups — and twelve
>   were left because a squat, a deadlift, a dip, a row and a muscle-up genuinely share the work.
>   Two were neither, `DeclinePushUps` and `IsometricWipers`, and were re-tiered the same way as
>   the bench variants in `d4a2ded9` — before release, so the `Migration13To14` replay carries them.
> - **Cardio is excluded from the set count.** The landmarks count working sets of resistance
>   training; a five-kilometre run is not one set of quadriceps, and counting it as one would put
>   every runner over the ceiling on the legs. `Time` exercises are counted — a plank is a set.
> - **The adaptive band starts at 10 sets, not 8.** MEV is a range (~8–10) rather than a line, so
>   the band boundary takes its top: a muscle only reads as productive once it clearly is, and 10 is
>   also ACSM's summary figure. Four bands on three boundaries — 6 / 10 / 20 — and every one of
>   them is a landmark the reference names, none invented to make the bands even.
> - **The calisthenics fix was wider than "volume".** Both chart mappers read the added weight
>   alone, so an unweighted pull-up plotted a one-rep max of zero while the statistics card above it
>   showed the body weight it moved. `ExerciseSet.totalWeight` is now the single reading, and the
>   dashboard's tonnage — a third layer, which this plan does not mention — was counting the added
>   weight alone too.
> - **It did not stay in the dashboard fold, and the dashboard is not where it lives.** The window
>   is the rolling seven days, not the calendar week the rest of the dashboard totals cover: a
>   Monday morning would otherwise report an almost empty week, and Sunday's work would drop out
>   overnight. Two windows means two queries, so the fold is `GetMuscleVolumeUseCase` in `:domain`,
>   the table is `:feature:musclevolume` — where the window is selectable, following
>   `:feature:exercisedetails` — and the dashboard keeps a card of the three hardest-worked
>   muscles, which is a way in rather than the picture. The row and the legend live in `:core`, so
>   the card and the screen draw the same thing.
> - **A window longer than a week is divided down to one.** Every landmark is stated per week, so a
>   month's total is a number nothing can be compared against. `MuscleVolume.perWeek` restates it
>   as a weekly average and the caption says which of the two is on show. There is no yearly
>   option: a year averaged to a week smooths away every block, deload and layoff that made it.
>
> - **A scale with a thumb, not a bar to fill.** A filled bar is a claim about direction: more is
>   nearer to done, and full is the goal. That is the wrong shape for this quantity — the
>   productive band is in the middle and the top of the range is a limit — so `LiftAppScaleBar`
>   draws the whole scale as a muted gradient and only the thumb moves. It also makes the
>   landmarks visible, where the old bar left them to the legend. The track runs a quarter past
>   MRV so the top band has width instead of being a point every over-reaching muscle pins to,
>   each boundary crossfades over one set rather than a knife edge, and the track is drawn well
>   back so a column of rows is not fifteen rainbows and the thumb is not lost on its own colour.
>   The landmarks — 6, 10 and 20 — are dots on every bar rather than labels on a strip above the
>   column: a strip is only beside the first row or two, and by the tenth the reader is sighting up
>   an imaginary line or has scrolled it away. A dot is a position, and a position only needs
>   naming once, so the set counts live in the key beside the band names — above the rows rather
>   than below them, since a key that follows what it decodes is one the reader meets too late.
>   The card carries the counts without the names, on one line: the names do not fit across a
>   card's narrower measure without being cut, and a card is only being asked what the colours are
>   worth. That the key holds a fixed number of entries to a row is not cosmetic — a card sizes
>   itself on what its content says it needs, and a freely wrapping flow answers that question
>   differently depending on the width it is asked about, which left the card a line short and its
>   button squeezed to nothing. Those counts are
>   written over whole sets — 6–9, 10–19, 20+ — because whole sets are what the rows show, and
>   "6–10" would put a row reading ten sets in two bands at once.
>
> Beyond the plan: `TotalVolumeExerciseSetSummaryMapper` had no test and now has one.
>
> **Two follow-ups.** The screen first listed only the muscles that were worked; `87bbfe35` names
> the rest beneath the rows, since a muscle at zero is the finding a lifter acts on. And the
> dedicated screen folded every set on the main thread, again on every database change and every
> minute the date ticked; `0bd39984` moved the fold onto the default dispatcher the dashboard
> already used.
>
> **The bands do not use the theme's semantic colors.** Read in band order, grey / yellow / green /
> red reverses direction around the color wheel twice, so a gradient between them crosses the middle
> of the wheel where there is no color left, and the crossfades come out olive and brown. The scale
> sweeps slate → sky → emerald → amber instead, which only ever turns one way, and it is drawn by
> rotating hue at held chroma rather than cutting straight across — worth up to half again as much
> chroma at the midpoint of a blend. Two things fell out of getting that right: the track is muted
> by taking its chroma away rather than its alpha, because backing a color off toward a dark
> background turns the warm end brown (a dark amber *is* brown), and it is opaque, so a row looks
> the same on the dashboard's card as on the screen behind it.

**No schema.** Part 4's volume accounting applied to *logged* work. Planned volume needs the targets
from Phase 5 and lands in Phase 6.

[`GetDashboardStatisticsUseCase`](../feature/home/src/main/kotlin/com/patrykandpatrick/liftapp/feature/dashboard/model/GetDashboardStatisticsUseCase.kt)
is the only time-windowed aggregation in the app: it takes `today.atStartOfWeek(firstDayOfWeek)`,
queries `GetPastWorkoutsInRangeContract`, and folds `workout.exercises → sets.filter { isCompleted }`.
The exercise and its muscle lists are in scope at the accumulation point, so the change is
`Double` → `Map<Muscle, Double>` plus Part 4's fractional weights (`DIRECT 1.0`, `INDIRECT 0.5`,
`MINOR 0.25`, since dropped: a tertiary muscle now earns nothing).

Three traps:

- **Do not route this through `ExerciseSummaryType` / the `@IntoMap` multibinding.** That pipeline is
  single-exercise by construction — `ExerciseSetGroup` carries no muscle data and there is no
  cross-exercise variant of `GetExerciseSetsUseCase`.
- **Do not reuse `RoutineMapper.flattenMuscles`.** It is set-union with tier precedence and
  deliberately discards counts — the exact opposite of what volume needs.
- `Workout.Exercise` is **not** a `MuscleContainer` and names its first list `mainMuscles`, not
  `primaryMuscles`.

Present as bands against MV ~6 / MEV ~8–10 / MAV 10–20 / MRV ~20+ sets per muscle per week, never a
decimal. Warn, never block. Because Phase 2 split the deltoids, this is the first version of the
table whose shoulder rows are trustworthy — Part 4's caveat about them no longer applies, except for
exercises a user has not yet reclassified.

Fix while here: calisthenics volume disagrees between layers today —
`GetExerciseStatisticsUseCase` uses `weight + bodyWeight`, the chart mappers use `weight` alone.

**Verify:** unit-test the fold following `GetDashboardStatisticsUseCaseTest`'s fun-interface fake
pattern; check a week of logged sets produces sane per-muscle counts on the emulator. Note nothing in
`core/chart` draws a horizontal threshold band, and `colorScheme.chartColors` has four entries
against 15 muscles — a landmark visual is new work, so consider a list or bar-per-muscle before
reaching for Vico.

---

## Phase 5 — Prescription moves into the plan

> **5a landed in `8d812eae`, schema 15.** `SetTarget` and `ExerciseTarget` in `:domain`, an
> `exercise_target` table keyed by `(plan, cycle, day, exercise)` with the per-set list as JSON, and
> `Goal` — both domain types minus `Workout.Goal`, the `goal` table, `exercise.exercise_goal`, and
> `:feature:exercisegoal` — gone. The routine screen no longer shows a prescription, which is the
> one visible change 5a makes.
>
> Three things the plan below did not anticipate:
>
> - **The legacy migration had to be frozen first.** `Migration11To12` writes the version 12 schema,
>   which *has* `goal` and `exercise_goal`, so it cannot follow a domain type that no longer exists.
>   `LegacyGoal` in the migration package is that shape pinned, and it is what `Migration14To15`
>   reads back. A migration that tracks the live domain rewrites history every time the domain moves.
> - **`plan_item_schedule` grew `cycle_index` and `item_order_index`.** Targets are keyed by where a
>   day falls in the plan, so starting a workout has to turn "today" into that key. Deriving it from
>   the active plan's start date would have made prescription depend on a preference the schedule
>   rows do not; storing it on the row it describes does not.
> - **`workout_goal` is still flat, so the snapshot loses per-set differences.** It takes the widest
>   range any set asks for. That is invisible while 5a generates uniform sets and stops being true
>   the moment 5b ramps them — 5c is where per-set targets reach the screen and the snapshot has to
>   grow with them.
>
> `SupersetConfig` no longer overrides a per-exercise prescription, because there is none on a
> routine to override: it stays the superset's own set count and rest time. `UpsertGoalSetsUseCase`
> was left alone — it edits `Workout.Goal`, which survives.

**Schema 14 → 15. The big one — split into three landings.**

`Goal` is referenced by **29 files**, has two domain types (`Goal`, `Workout.Goal`) and three storage
sites (`exercise.exercise_goal` JSON, the `goal` table, the `workout_goal` snapshot). Several writers
are hand-written positional SQL: `WorkoutDao.copyRoutineGoalsToWorkoutGoals`,
`LegacyDatabaseWriter.goalValues`, `RoomWorkoutRepository.upsertWorkoutGoal`.

### New model

```
Plan → cycle (week) → plan item (day) → exercise → [SetTarget, SetTarget, …]
```

One row per `(plan, cycleIndex, planItemOrderIndex, exercise)`, ~250 rows for a 6-cycle plan:

| Column | Why |
| --- | --- |
| `plan_id`, `cycle_index`, `plan_item_order_index`, `exercise_id` | Identity — real columns so they are queryable and foreign-keyed |
| `targets` | `List<SetTarget>` as JSON: `minReps`, `maxReps`, `rir`, `duration`, `distance`, `calories`, optional `loadPercent` |
| `rest_time_millis` | Per exercise, not per set |

Identity-as-columns + JSON payload is exactly how `exercise_goal` works today, and `JsonConverters`
already handles `Name`, `Goal`, `List<Muscle>`. Targets are always read and written whole — never
"set 3 across all exercises" — which is the signal that JSON is the right call here. The one
trade-off: set-level fields cannot be aggregated in SQL, so planned-volume folds happen in Kotlin
over ~250 rows. That is fine.

**Set count becomes implicit** — it is the length of the list. That is what makes the volume ramp
(10 → 13 → 16 → 20 sets across weeks) expressible at all.

### 5a — Data model swap, behaviour unchanged

Introduce the target table and `SetTarget`/`ExerciseTarget`; drop `exercise.exercise_goal` and the
`goal` table; retire `:feature:exercisegoal`. Migrate existing plans by generating targets from the
goals being deleted, so nothing regresses visibly. `workout_goal` stays as the per-workout snapshot
but is sourced from the plan. Add app-level defaults for workouts started outside a plan, derived
from Phase 2's role and progression policy — with the `goal` table gone, routines are ordered
exercise lists and the routine screen no longer shows a per-exercise prescription.

Watch: `SupersetConfig` overrides sets and rest time for a whole superset and now overlaps the target
list; `UpsertGoalSetsUseCase` (the ±1 set buttons in the workout) must edit the target instead; and
`Goal.setRange` is used by `SupersetViewModel`.

### 5b — Authoring and generation

> **Landed in two parts, `a5bbfe47` and `e24df891`; this note covers both.** `TrainingIntent`,
> `TargetPrescriptions` — the Part 2 tables as one lookup, read by both the generator and the
> out-of-plan defaults so the two cannot disagree — and `TargetGenerator`, which writes one target
> per (cycle, day, exercise). Activation runs it: `SetActivePlanUseCase` now takes
> `GenerationParameters` and re-authors the whole plan, and `PlanConfiguratorScreen` grew the intent
> picker and the starting-RIR input. 23 unit tests.
>
> Two ramps, per Phase 6's note that both are generator defaults rather than new data. **RIR** goes
> evenly from the declared start down to the floor of the role's band, so four cycles from 3 read
> 3, 2, 2, 1; a start already at or below the floor is left alone rather than raised to give the
> ramp somewhere to fall from. **Set count** climbed linearly to roughly double by the last cycle;
> it now climbs by what the user chooses, see
> [Fatigue cost and a chosen set ramp](#fatigue-cost-and-a-chosen-set-ramp).
>
> The volume ramp is the one place the translation is lossy. The reference states MEV → MRV *per
> muscle*; the generator applies it per exercise, so it cannot notice two exercises sharing one.
> The volume check in the configurator is what does.
>
> **The editor** is `PlanTargetsScreen`, keyed by (plan, cycle, day) and reached from a Targets
> button on every day of `ActivePlanScreen` — every day, not just today's, because authoring per
> cycle is for changing what a day will ask for before it arrives. It lists each exercise with its
> sets spelled out rather than summarised, and a sheet edits the set count, the rep range, the RIR
> and the rest time.
>
> **It edits a set, or every set at once.** It first edited the exercise only, levelling any
> difference between its sets on save. Since `d4a2ded9` it has a row of set chips: All sets edits
> every set, changing only the field touched, so levelling the reps leaves ramped loads alone; a
> numbered set edits that one. The set count and the rest stay the exercise's. Lowering the count
> hides sets rather than dropping them, because a count typed digit by digit — from 3 to 12 through
> 1 — would otherwise destroy every set it passed.
>
> **Review found eight defects in it.** `0e16f4ce` fixed the query, which joined `routine_item`
> without tying it to the item holding the exercise, so every target came back once per item in
> its routine and the list threw on the repeated key. `25b75b75` fixed the other seven: the
> set-count stepper had no floor and saving reached `List(-1)`; Save was never disabled, so a
> target of no sets could be stored and the workout built no rows for it; `getPlanPosition` matched
> a routine and a date but not a plan; every open built four text fields whose saved-state keys
> were written and never read; only the current cycle could be reached; and two smaller ones, a
> missing test and one string resource doing two jobs.
>
> **Activation no longer re-authors by default.** It fills gaps only, so a plan reconfigured to
> start on a different date keeps every edited target, and a plan that gained a day or an exercise
> still gets a prescription for it. A checkbox on the configurator asks for the full rebuild that
> changing the intent or the starting RIR implies. A silent rebuild is indistinguishable from having
> lost the edits to a bug, which is why this is a question rather than a default.
>
> `TrainingIntent` is deliberately *not* on `ActivePlan`: the targets are materialised, so nothing
> downstream needs it, and leaving it off keeps the DataStore JSON — which
> `LegacySharedPreferencesMigrationTest` asserts exactly — untouched.

Plan creation grows target authoring. The generator takes intent (strength / hypertrophy / both) plus
a starting RIR and ramps, and indexes the Part 2 tables by **(role × intent)** — role from Phase 2,
intent from the plan. Generating every row then storing it mirrors how `addPlanItemsSchedule` already
materialises one `plan_item_schedule` row per date. Every generated cell is editable afterwards, and
a partially-edited plan needs no merge logic.

Exercises with a null role fall back to `ExerciseType`-only defaults — correct but blunter, which is
the incentive for the "Unclassified" bucket in Phase 2.

`PlanCreatorScreen` is today a flat, unsegmented day list (`DayIndicator`, "1 / Day", "2 / Day") — it
has to grow a cycle dimension. `PlanConfiguratorScreen` already speaks in weeks (`lengthWeeks`,
`lengthRemainingDays`) and is the natural home for the generator parameters.

### 5c — Show the target during the workout

> **Landed in `957d1561`, schema 16.** The snapshot got the shape the target already had.
> `workout_goal` held one rep range and a count; it now holds a `List<SetTarget>`, and
> `Workout.Goal` reads its set count, rep range and duration off that list so the two can never
> disagree. The sheet that logs a set shows what that set was asked for, above the fields recording
> what it was.
>
> Part 3's note — that the last set lands closer to failure than the first — is shown only for
> straight sets, where every target is identical. That is the one shape where it is true: a ramped
> or backed-off prescription has already accounted for the drift, and saying it there would be
> wrong.
>
> Two things worth knowing:
>
> - **The column was renamed, not just retyped.** `workout_goal_sets` held a count; the new one is
>   `workout_goal_set_targets`. A restore matches archive columns to table columns by name and skips
>   what it does not recognise, so keeping the name would have fed a pre-16 archive's `3` to a JSON
>   parser. Renamed, the stale column is ignored and the new one takes its `'[]'` default — the old
>   session keeps its logged sets and loses only the target it was measured against.
> - **A set added mid-session has no target**, and the card is absent rather than empty: a blank
>   target card reads as a prescription of zero.

`:feature:workout` consumes the goal only as behaviour — `goal.restTime` for the timer, `goal.sets`
for how many empty rows. **`minReps`/`maxReps` never reach the screen.** So this is new UI, not
edited formatting: show the target next to the set being logged, plus Part 3's note that the last set
will be closer to failure than the first.

**Verify:** migration test asserting existing goals became equivalent targets; a plan round-trip
(create → activate → edit a cell → start a workout → confirm the target shown matches); `.lfa` export
and restore.

---

## Phase 6 — Mesocycle, deloads, planned volume

> **Done in `6b485429`, `b9308634` and `cabbb2b6`, no schema.** The schedule table now holds the
> days of the plan being run and nothing else: activation replaces it rather than appending, and
> both readers name the plan they want, because a restored archive arrives without passing through
> activation. `PlanSchedule` answers every cycle-position question that was written out three times,
> and says a date outside the plan has no position rather than an extrapolated one.
>
> Deloads are a block length on the plan. The ramps read the block rather than the whole plan, so a
> second block starts over at the top of the RIR range instead of continuing down from where the
> first ended — the gap 5b left. The deload halves the volume the week before it carried and backs
> RIR well off failure, keeping the days. Note the reference disagrees with itself here: the stated
> rule is "cut sets by roughly half", while its worked example ramps 10 → 20 and deloads to about 6
> rather than 10. The rule won.
>
> **Planned volume** is the same per-muscle accumulator as logged volume, folded over the active
> plan's targets for the cycle a date falls in, and shown beside the actual figure on the volume
> screen. It needed one thing logged volume does not have: `perWeekOfCycle` scales *up* as well as
> down, because a five-day cycle run back to back really does deliver its sets seven-fifths as
> often as a week. `perWeek` refuses to scale up for exactly the opposite reason — a short window
> of logged work is a count that happened.
>
> **The comparison first stopped short of the case that matters most.** It was added to the rows of
> muscles with logged work, so a muscle the plan asked twelve sets of and that got nothing sat in
> the "Nothing this period" line with no number beside it. Since `d4a2ded9` such muscles get rows,
> under *Planned, but nothing logged*, reading "0 of 12 sets"; only muscles neither planned nor
> trained are left to the line.
>
> One thing found while verifying this phase and fixed separately in `afdca431`: **CI was running
> 161 of the repo's 382 tests.** An Android module has no `testDebug` task, only
> `testDebugUnitTest`; Gradle abbreviates a qualified task name so `:module:testDebug` resolved and
> hid it, while the unqualified `./gradlew testDebug` that CI runs matched only the JVM alias.
>
> **Moved ahead of autoregulation.** This was Phase 7 and is now Phase 6, because two of its items
> are foundations the other phase would build on rather than follow. Cycle-position arithmetic is
> written three times already and autoregulation adds a fourth reader of it. The two plan bugs are
> worse: `getPlanPosition` in Phase 5 had to be scoped to a plan precisely because
> `insertPlanItemSchedule` appends overlapping schedule rows, and that workaround should come out
> with the cause rather than be joined by more of its kind. Doing this first also means planned
> volume exists before anything starts suggesting changes to it.

With per-cycle targets authored in Phase 5, the RIR ramp (3 → 2 → 1 → 0–1) and the volume ramp are
**generator defaults**, not new data. What remains:

- **Deload weeks** — cut sets roughly in half, keep frequency, reduce load moderately and raise RIR
  by 2–3, never stop entirely. A flag on the cycle, driving generation.
- **Planned volume per muscle** — the Part 4 fold over the active plan's targets, reusing Phase 4's
  per-muscle accumulator so planned and actual are directly comparable.
- **Unify cycle-position arithmetic.** `daysBetween / itemCount` and `% itemCount` are implemented
  **three times** — `GetPlanStateUseCase`, `DashboardViewModel.getNextRoutineID`, and
  `PlanState.getAllCycleDates`. Collapse into one `:domain` helper before adding a second dimension.
  Phase 7 reads the same arithmetic to place a session in its block, so this lands first.
- **Two pre-existing plan bugs that get worse**, and should be fixed before or with this phase:
  `insertPlanItemSchedule` is a bare `@Insert` with no prior delete, so re-activating or switching
  plans appends overlapping rows; and `getScheduledRoutine` filters by date without
  `plan_item_schedule_plan_id`, so the mapper then picks arbitrarily among them. `TargetDao
  .getPlanPosition` takes a plan for the same reason and can stop doing so once the duplicate rows
  cannot exist.

`ActivePlan` is JSON in DataStore, so anything added there needs **no migration** — but
`LegacySharedPreferencesMigrationTest` asserts its exact JSON string and will need updating.

---

## Phase 7 — Autoregulation and stalls

> **Done in `3d188c36`, no schema.** `SuggestLoadUseCase` is the reference's loop, and the three
> guards are enforced inside it rather than left to callers — a caller cannot obtain a suggestion
> without its reason, because `LoadSuggestion` cannot be built without one.
>
> **The reason is a type, not a string.** The plan asks for a reason *string* and the verification
> line for a populated one; what shipped is a sealed `SuggestionReason` carrying the numbers —
> `Hold(achievedReps = 9, maxReps = 12)` rather than `"Same weight — you got 9 of 12 last time"`.
> `:domain` has no resources and no `Context`, so building the sentence there would either hard-code
> English or drag a `StringProvider` into the loop, and "9 of 12 reps" needs a plural form that only
> `pluralStringResource` can pick. It is the same split `VolumeBandResources` and
> `SetTargetResources` already use: the domain holds the fact, `:core` says it in a language. The
> guard is met more strictly than asked as a result — a reason is not merely always populated, it is
> unrepresentable to have a suggestion without one.
>
> Two things the plan did not say, both found by the tests:
>
> - **A regression is not a stall.** Going backwards has an answer already — the back-off — and
>   treating it as a stall escalated to questioning the effort and then deloading over what one
>   back-off handles. A stall is standing *still*, and only that.
> - **An ordinary double progression over a wide rep range meets the ten-percent guard every time.**
>   Dropping from twelve reps to eight at the same effort is worth more than a tenth of the bar on
>   its own, so over 8–12 the guard fires on the honest arithmetic rather than only on an outlier.
>   That is the guard working, and it is why the capped reason carries what was asked for: a user
>   who sees the same +10% three weeks running deserves to know the loop wanted more. Since the
>   suggestion reached a screen, a cap is reported only where snapping to the equipment's step
>   leaves one: off 100 kg the arithmetic asks for about 110.2 kg, which rounds to the 110 kg the
>   cap allows anyway.
>
> Stall escalation needs no stored state — the step is read off how many sessions the stall has
> persisted, so cheapest-first falls out of the history rather than out of a counter someone has to
> keep. Changing the exercise is reachable only after the three cheaper answers.
>
> **Load and volume may progress in the same week**, against the plan below. The loop first shipped
> with a flag that held the load whenever the plan had added sets that cycle; nothing ever set it,
> and it was removed rather than wired. The generator ramps sets linearly from the base to double
> across a block's accumulating weeks — under the defaults, a set more every week — so the rule
> would have frozen the load for all but the first week of every block. That ramp is scheduled, not
> a response to how a session went, and so is not the choice the rule is about.
>
> *Superseded by [load-led progression](#load-led-progression-and-a-capped-set-ramp), which
> restores the rule: with the ramp off by default and capped at two sets, holding the load in a
> week that adds one costs at most two weeks of a block.*
>
> **A load can also be authored.** Since `d4a2ded9`, `SetTarget.loadPercent` is set per set in the
> targets editor, as a percentage of one-rep max, on loaded exercises only — on a bodyweight lift it
> would be a share of the whole mass moved, not what the user sets. The editor offers the percentage
> the set's reps and effort call for, read off the reference's own table at 100 kg. In the workout a
> set with a percentage takes its load from the best one-rep max of the recent sessions instead of
> from the loop, and one session is enough to estimate from: the author chose the figure, so it
> overrides the progression policy and is neither capped nor made to wait. The generator still
> writes none.
>
> **Shown in the workout** since `5bd1c573`. The suggestion fills the first set's weight and sits in
> that set's target card as a weight line, with its reason beneath; later sets inherit the weight
> the way any weight carries from set to set. It fills the field rather than sitting beside it
> because the field was already pre-filled with last session's weight, and a suggestion next to a
> field saying something else loses to habit. Only a workout still in progress gets one. With one
> session of history the card says one more is needed; with none, or on a reps-only exercise, it
> says nothing.
>
> Putting it on screen surfaced four things the tests had not caught:
>
> - **The effort check read RIR backwards.** A set stopped with reps to spare was backed off, as if
>   it had been too hard — the opposite of the reference's own pseudocode. The loop now judges the
>   reps a set would have reached at the target effort, and the reason says when the effort rather
>   than the rep count decided it.
> - **Pound users rounded to kilogram steps.** `loadIncrement` is in kilograms, and a pound gym
>   steps in round pounds, so the step becomes the nearest 2.5 lb.
> - **A bodyweight lift's reason spoke in total mass** while its load spoke in added weight. Every
>   weight a reason carries now goes through the same conversion as the load, and a lift with
>   nothing hung off it is never told to take weight off.
> - **The workout loaded one previous session**, and the loop needs two and reads up to eight. The
>   history now comes from its own query, which ends where the workout began so logging its sets
>   cannot move the suggestion made for them.
>
> **Deload weeks are the plan's, not the loop's.** In one, the suggestion is a tenth under the last
> normal week; outside one, deload sessions are read past, so the week after progresses from the
> week before rather than from the rest. The stall ladder keeps no state, so taking its deload
> resets it: a lifter who climbs back to the same plateau is asked about effort again rather than
> told to cut volume elsewhere. Accepted for now.
>
> **Moved behind the mesocycle work**, which was Phase 6 — see the note there. Its inputs were all
> in place from Phase 5 onward; it waited on the other only for the cycle arithmetic and the plan
> bugs it would otherwise have inherited.

**Little or no schema.** The loop from Part 5, now that RIR, e1RM, role, increments and targets all
exist. `Workout.Exercise.lastSets` is already populated and surfaced as `previousWorkoutSets` — that
is the feed for "best e1RM in the last N sessions".

Implement the reference's pseudocode, with its three guards non-negotiable:

- Never suggest a jump over ~10% of current load, whatever the arithmetic says.
- Require two data points before acting — one bad session is noise.
- **Show the reason.** "Same weight — you got 9 of 12 last time" is a coaching cue; a number that
  changes silently is a bug report.

Respect the per-exercise progression policy: `RepsOnly` exercises never get a load suggestion, and
every suggested load is snapped with `roundToIncrement`.

Stall detection is two sessions without progress at target RIR, escalating cheapest-first: check the
RIR was honest → deload the exercise ~10% → reduce volume elsewhere for that muscle → change the
exercise. Never suggest changing the exercise first.

Progress load **or** volume in a given week, never both.

**Verify:** table-driven unit tests over synthetic session histories covering load-up, hold, back-off,
and both guard rejections; confirm the reason string is always populated.

---

## Explicitly out of scope

The reference is emphatic about both, and so is this roadmap:

- **No periodization engine.** The 2026 ACSM position stand found complex periodization did not
  consistently affect outcomes. Users who want undulation write different routines into a plan —
  which the model already supports, and Phase 5 makes per-week.
- **No "effective reps" metric.** A plausible mechanism with little direct support; RIR already
  captures the defensible part.

Per-exercise fatigue cost, the one deferred item, has since been built.

## Fatigue cost and a chosen set ramp

> **Done in `2c7426a9`, schema 17.** Built together, because the ramp is where a fatigue cost earns its place.

**The set ramp is the user's.** The generator doubled every exercise across a block whatever it
trained, which took a muscle hit by three exercises twice a week from 18 sets to 36 and left one
hit once a week below maintenance. The configurator now asks how many sets each exercise gains per
accumulating cycle, none to three — the reference's "one to three sets a week" — and the starting
count, which was fixed at three. One a cycle is the default, which for a four-week block is exactly
what the doubling ramp produced. *The default becomes none, and the ramp is capped, in
[load-led progression](#load-led-progression-and-a-capped-set-ramp).*

**It warns past what most lifters recover from.** The configurator runs the generator on the
values as they stand and folds the heaviest week the same way planned volume is folded. A muscle
whose weekly sets reach the top band, 20 and up, is named with its count, and so is a day asking
more than ten sets of high-cost lifts in one session. Warn, never block; ten is a judgement call
rather than a landmark, and recorded as one. A plan with deloads is checked through its first block,
since every block repeats it.

**Fatigue cost is three levels on the exercise, defaulting from the role**: primary compound high,
secondary moderate, isolation low. `exercise.exercise_fatigue_cost` stores only an override, so a
reclassified exercise takes its new role's cost; seventeen of the 101 seeded entries carry one —
the heavy hinges high, the presses and pulls classed primary moderate, machine and cable compounds
and push-up variants low — and `Migration16To17` replays them. The exercise editor offers it with
"From role" first, which stores nothing.

It changes three things, and never whether an exercise is allowed:

- A high-cost lift gains sets at half the chosen rate, so a block's extra sets land where recovery
  can afford them.
- A high-cost lift is never generated above ten reps: five sets of fifteen deadlifts is the case
  the reference names.
- When a stall's answer is to reduce volume elsewhere, the advice names the highest-cost other
  exercise in the same workout that shares a main muscle. Only that workout is read, so a lift on
  another day is never named.

## Load-led progression and a capped set ramp

> **Done, no schema.** Decided after the volume warnings kept firing on default plans: the
> reference's [Week to week](workout-programming.md#week-to-week-overload) and
> [mesocycle](workout-programming.md#block-to-block-the-mesocycle) sections now say what is below.
>
> Built as planned, with three differences. The configurator labels the zero option "None"
> rather than "No added sets"; it was already first. `SetsAdded` is a reason of its own, carrying
> the sets added, rather than a `Hold` carrying it: the load it gives is the last one, as a hold's
> is, and the sentence needs the count for its plural. And an assisting lift's added set counts
> against the session limit too, at half a set, so two lifts sharing a muscle reach it sooner than
> the main lift's own sets alone would suggest. The session limit is
> `TargetGenerator.SESSION_SETS_PER_MUSCLE`, the per-block cap
> `GenerationParameters.MAX_SETS_ADDED_PER_BLOCK`.
>
> **Seen on the emulator**, on the Push/Pull test plan (two eight-exercise routines and a rest day,
> so each routine runs 7/3 times a week, five-cycle blocks):
>
> - The configurator opens on "None". With +1 a cycle the generated counts stop at +2 (Leg raise
>   3, 4, 5, 5), the deload halves them (5 → 3, 3 → 2), the second block restarts at 3, and Squat
>   and Deadlift climb at half the pace. The five Push presses and the three Pull rows hold at 3
>   throughout: chest, front delts, triceps and lats already pass 8 sets in those sessions.
> - With +1 and +3 the heaviest week is the same, front delts at 29 — the cap, not the rate, sets
>   the peak. Before this change the same plan reached lats at 42.
> - Two seeded overhead press sessions at the top of the range: on the Pull day of cycle 2, where
>   the press goes from 3 sets to 4, the first set is pre-filled at the same 40 kg with "Same
>   weight — the plan adds a set this week". On cycle 4, where it stays at 5, the same history
>   gives 42.5 kg and the usual load-up reason.
>
> Found there and fixed: the configurator's note still said every exercise gains the sets added
> each cycle, and the heavy-volume card told a plan adding none to "add fewer sets each cycle".
> Both now depend on the option: the note says the weight does the progressing, or names the cap
> and the held weight; the card drops the ramp from its advice when there is none. The targets
> editor's card uses the neutral wording.
>
> Re-measured, and still open: **the test plan warns with no sets added at all** — front delts 25,
> chest, lats and triceps 21. That is the routines, not the ramp: three presses on Push plus an
> overhead press on Pull, each day run more than twice a week. The warning is now right about
> them, which is what it was for. Two smaller things the emulator showed:
>
> - With a ramp, the extra sets land wherever a session has room, which on this plan is Leg raise,
>   Flutter kick and the Pull day's overhead press, taking abs to 23 a week. The cap keeps that
>   bounded, but it is not where a lifter would choose to grow; ramping only the muscles the user
>   prioritises would fix it.
> - The session limit checks only the main muscles of the lift gaining a set. Its half-set credit to
>   an assisting muscle is counted toward later checks, but never itself refused, so an assisting
>   muscle can drift a little past 8.

**Why the ramp had to change.** The reference states the climb per muscle, "one to three sets a
week"; the generator adds it per exercise. A muscle trained by three exercises twice a week gains
six sets a week per cycle at the default of one, and nothing stops it: a block ramps until its
deload, and a plan without deloads is one block, so a twelve-week plan takes every exercise from 3
sets to 14. The default plan's peak — ten muscles at 20 sets or more, lats at 42, eight-exercise
sessions going from 24 sets to 48 — follows from that, not from the thresholds. Adding sets week to
week is also the weakest-supported part of the model: the evidence is for more volume, not rising
volume, and RP gates each addition on recovery, which the app cannot see.

What changes:

1. **Sets hold by default.** `GenerationParameters.DEFAULT_SETS_ADDED_PER_CYCLE` becomes 0, and the
   configurator lists "None" first. The 0–3 choice stays. A block's difficulty comes from
   the RIR ramp and the load suggestion, both already built. A plan that was started earlier keeps
   the `setsAddedPerCycle` stored in its `PlanSettings`; only a new plan takes the new default.

2. **The ramp is capped at two sets over the start, per block.** `setCountFor` adds
   `min(added, MAX_SETS_ADDED_PER_BLOCK)`, with the cap at 2. It applies after a high-cost lift's
   halving, so such a lift reaches it more slowly rather than less far. This bounds a plan without
   deloads as well as one with them. The deload still halves the last accumulating week's count.

3. **An added set is withheld where it would crowd one session.** The generator works one
   (cycle, day) at a time and hands out the day's added sets one round at a time, in routine order.
   It skips an exercise when one more set would credit any of its main muscles past 8 sets in that
   session, counted with the same tiered credit `MuscleVolume` uses. The base sets are never
   touched, even when they alone pass 8: the cap withholds what the ramp would add, never what the
   user wrote. The 8 is the top of the reference's 6–8 per-session range, and like it, it is a
   judgement call rather than a landmark.

4. **Load or volume in a week, not both.** `SuggestLoadUseCase` takes whether the plan gives the
   exercise more sets in this session than on the same day of the cycle before. If it does, a
   `LoadUp` becomes a new `SuggestionReason.SetsAdded`, which holds the load and reads "Same
   weight — the plan adds a set this week". A back-off and every stall step are unaffected, because
   neither raises the load. The first week of a block is never an addition, since it follows a
   deload. With the cap, the load is held for at most two weeks of a block, and only for a user who
   chose the ramp. This reverses the Phase 7 note that load and volume may progress together: that
   note was right about an uncapped ramp that added sets almost every week, and is wrong about
   this one. `GetLoadAdviceUseCase` already places the session in its cycle through
   `PlanSchedule.positionOf` for the deload flag; it needs one more read, the stored target for the
   same day and exercise one cycle earlier. A count edited by hand counts like a generated one.

5. **The volume check reads the capped generator.** Nothing changes in `CheckPlanVolumeUseCase`,
   which runs the generator and folds its heaviest week, but its test fixtures assume the uncapped
   ramp and need new numbers. Re-measure the default plan afterwards; the expectation is that the
   heavy-volume card fires on none, or nearly none, of its muscles.

6. **Stale KDoc goes with the code.** `TargetGenerator`'s class comment ("Set count ramps up"),
   `setCountFor`, `DEFAULT_SETS_ADDED_PER_CYCLE` ("the bottom of the reference's one to three") and
   `SuggestLoadUseCase.invoke` ("A plan adding sets this cycle does not hold the load back") all
   describe the old rule.

**Verify:** generator tests for the default holding the count flat across a block, the cap at
+2 in a long block and a no-deload plan, the high-cost halving under the cap, the session cap
withholding a set but never removing a base set, and the deload halving the capped count;
suggestion tests for `LoadUp` becoming `SetsAdded` only in an adding week, and a back-off passing
through. On the emulator, the default plan's targets read flat from week to week, and with +1 a
cycle the second and third weeks show the held load and its reason.

Not in this change, and worth weighing after it: ramping per muscle rather than per exercise, and
starting the next block a set higher when the last one went well. Both answer "how should volume
grow" better than a capped per-exercise ramp, but each is a larger piece of work.

## Cross-cutting

Every schema phase needs a version bump, a migration, an exported JSON, and a migration test
([AGENTS.md](../AGENTS.md)). Backup travels for free — `SqliteCsv` derives headers from the table —
but restoring an older archive writes new columns at their SQL default, so prefer defaults that are
honest about being unknown. Run `./gradlew testDebug ktfmtCheck detektCheck` per phase, and
`./gradlew -p build-logic :convention:ktfmtCheck` if a convention plugin is touched.

**The app is released, so a correction to the seeded catalog needs a version and a migration of its
own.** `Migration13To14` and `Migration16To17` replay the live `DefaultExercises`, which only reaches
an install that has yet to pass them. `Migration17To18` is the pattern for the rest: frozen before
and after lists, applied only to a row the user has not edited. Two limits: an edit that happens to
equal a list the app once shipped is overwritten, and restoring an archive made before the migration
brings its old lists back.

`detektCheck` was red on this branch from `0e16f4ce` to `2cfa71c5`: two DAO tests gave their
teardown an expression body returning `Unit`, which `ImplicitUnitReturnType` rejects. Worth
knowing when reading a lint run from that range.

`testDebug` now reaches the JVM modules too. It did not before Phase 3 — the root build registers it
as an alias for `test` there — so a test added to `:domain` before that commit was never run by CI.
Worth knowing when reading a green run from further back.

[arxiv]: https://arxiv.org/abs/2603.17495
