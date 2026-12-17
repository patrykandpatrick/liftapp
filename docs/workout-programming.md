# Workout programming

This is the reference for how LiftApp should prescribe work: how many reps, at what load, how close
to failure, how much of it, and how all of that changes from set to set, week to week, and block to
block.

It is written to be implemented, so it commits to numbers. Where the evidence does not support a
number, it says so rather than inventing one — the sections marked **Weak** are the ones where the
app should stay out of the user's way.

## What is built so far

Four phases have landed, and none of them prescribes anything yet. Together they are the
measurement, the vocabulary, the arithmetic and the accounting that everything in Part 3 depends
on.

**Reps in reserve** (`716e0ce6`, schema 13). [`ExerciseSet`][set] carries a nullable `rir` in
`0..4`, collected as a small integer set and clamped wherever it is written. Null is not zero: an
unreported set has no effort attached to it, zero means the set went to failure. `Weight`,
`Calisthenics` and `Reps` only. This is item 1 of [Part 5](#part-5--what-this-app-is-missing), and
it is what makes an [RIR-adjusted e1RM](#rir-adjusted-e1rm) possible — nothing computes one yet.

**Exercise classification and the deltoid split** (`ec711df0`, schema 14). [`Exercise`][ex] gains a
nullable `role` (primary compound / secondary compound / isolation), a `progressionPolicy` (double
progression / fixed increment / reps-only), and a `loadIncrement` in kilograms — the step "round
to the equipment" asks for. All 101 seeded exercises are classified by hand: 13 primary
compounds, 38 secondary, 39 isolation, and null for exactly the eleven `Cardio` and `Time` entries,
which have no role to give. The muscle-count heuristic this document warns about is offered as a
pre-selection in the exercise editor and never stored, because the three-way split it is asked for
is right only about 70% of the time and finds 3 of 13 primary compounds. This is items 5 and 8.

The same phase split [`Muscle`][muscle]`.Shoulders` into `FrontDelts`, `SideDelts` and `RearDelts`,
and added `Obliques` and `Serratus`. Two mis-annotations in the seeded catalog were corrected on the
way through: `Shrugs` named the shoulders where the traps belong, and the two cable hip machines
each named the group the other works.

**Estimation math** (`ed1476b5`, no schema). [`OneRepMaxCalculator`][orm] now carries all of
[Part 4](#part-4--the-math)'s arithmetic: the [weight-dependent curve](#estimated-1rm) above a
20 kg floor with Epley below it, an [RIR-adjusted estimate](#rir-adjusted-e1rm), the
[inverse](#load-for-a-target) that turns a rep and RIR target into a load, and the snap to an
exercise's `loadIncrement`. Every entry point takes a [`MassUnit`][mass_unit] and normalises to
kilograms, because the `ln w` term makes the curve unit-dependent where Epley was not. The exercise
chart reads a recorded RIR, so a set of 8 at 2 RIR plots as the 10-rep max it is; a set logged
before RIR existed is unchanged, because a null RIR is not a zero.

This is not a Part 5 item — it is the math those items call. Written before anything consumed
`loadFor` or the rounding; [the autoregulation loop](#the-autoregulation-loop) uses both now.

**Weekly volume per muscle** (no schema). `MuscleVolume` in `:domain` credits each completed set to
the muscles its exercise names, at the fractional weights in
[Volume accounting](#volume-accounting), and `GetMuscleVolumeUseCase` folds it over whatever window
the caller asks for. It is reported as whole sets and a band against the
[Part 1 landmarks](#part-1--what-actually-separates-strength-from-hypertrophy) — under 6, 6 to 10,
10 to 20, 20 and over — and it warns about none of it, because the landmarks describe a curve with
no cliff in it. The band is read off the *rounded* count so that the number and the band shown next
to it cannot contradict each other, and work too slight to round up to a set reads as under one
rather than as none. Each row draws the whole scale and marks where the muscle falls on it, rather
than filling a bar: a fill would say more is nearer to done, and the top of this range is a limit,
not a target. Every bar carries the three landmarks as dots, so a row says how far through its band
it is and not only which band it is in; what those dots are worth in sets is named once, in the
legend.

A dedicated screen shows every muscle and lets the window be changed, from the rolling seven days
out to a month. Every muscle, but not every muscle as a bar: the ones that were worked get a row
apiece, and the ones that got nothing are named together beneath them, because a dozen bars pinned
at zero say no more than the names do while burying the rows that carry a reading. The gap is the
finding, so it is shown rather than filtered out; the dashboard carries a card of the three hardest-worked muscles over the rolling
week, which is a different window from the calendar week the rest of its totals cover. Anything
longer than a week is divided down to one, because a monthly total is a number no landmark speaks
to.

Planned volume is the same fold over the targets in Part 3, restated to a week the same way — with
one difference. A logged window shorter than a week is never scaled up, because it is a count that
happened and the week it implies is a guess; a *cycle* shorter than a week is scaled up, because a
cycle repeats by construction and its weekly rate is therefore knowable. Both being weekly rates is
what lets a row read "8 of 12 sets" at all.

The same pass settled what a calisthenics set weighs. `ExerciseSet.totalWeight` is now the one
reading of the mass a set moved — body weight included — where the statistics card counted it, both
chart mappers did not, and the dashboard's tonnage did not either. An unweighted pull-up used to
plot a one-rep max of zero.

Everything Part 5 lists has shipped. Item 7, per-exercise fatigue cost, was the last, built with a
set ramp the user chooses; the roadmap records how. Part 3 has since moved progression onto load
and reps, with that ramp off by default and capped when on; the roadmap's
[load-led progression](workout-programming-roadmap.md#load-led-progression-and-a-capped-set-ramp)
records how.

## What the app actually has to decide

A prescription for one exercise in one workout is five numbers. [`SetTarget`][target] carries
four of them per set, and [`ExerciseTarget`][exercisetarget] the fifth for the exercise:

| Decision | Where it lives |
| --- | --- |
| How many sets | the length of `ExerciseTarget.sets` |
| What rep target | `SetTarget.minReps`..`maxReps` |
| How close to failure (RIR) | `SetTarget.rir`, nullable |
| What load | `SetTarget.loadPercent`, nullable, authored per set and never generated |
| How long to rest | `ExerciseTarget.restTime` |

The list is the point. The flat `Goal` this replaced said one thing about every set of an exercise,
which left the interesting parts of programming — fatigue within a session, a top set followed by
back-offs, a load that rises while reps hold — inexpressible, because they are all *differences
between sets*.

Everything below feeds two outputs the app should be able to compute:

1. **A target for the set the user is about to do**, derived from what they did last time.
2. **A weekly volume picture per muscle**, derived from the active [`Plan`][plan].

## Part 1 — What actually separates strength from hypertrophy

Three variables matter, and they matter differently for the two goals.

| | Strength | Hypertrophy |
| --- | --- | --- |
| **Load** | Decisive. Needs to be heavy. | Largely irrelevant across a wide band. |
| **Proximity to failure** | Secondary. Failure is not required and is usually a bad trade. | Decisive. The set has to be hard. |
| **Volume** | Plateaus early. | Keeps paying, with diminishing returns. |

That table is the whole document in miniature. Strength is a *load* problem; hypertrophy is an
*effort × volume* problem.

### Load and rep range

The old "1–5 strength / 6–12 size / 15+ endurance" continuum is wrong about the middle band.
Schoenfeld and Grgic's re-examination of the repetition continuum found similar whole-muscle growth
across loads from roughly 30% 1RM upward — 2–4 reps, 8–12 reps and 25–35 reps produced equivalent
gains in cross-sectional area when volume was equated ([Schoenfeld & Grgic 2021][repcont]). The 2026
ACSM position stand, an overview of 137 systematic reviews, reaches the same conclusion: hypertrophy
was not meaningfully changed by load from low to high provided effort was sufficient
([ACSM 2026][acsm]).

The load-independence has one hard condition attached: **it only holds when the set is taken to or
near failure.** The studies pooled in those reviews trained to failure, and mechanistically that is
the point — at 30% 1RM the early reps recruit almost nothing, so the stimulus lives entirely in the
last few reps. A light set stopped early is a wasted set in a way a heavy set stopped early is not.

Strength does not share that freedom. Load is the adaptation, so ≥80% 1RM is the recommendation for
maximal strength, and ACSM's strength prescription is ~80% 1RM for 2–3 sets per exercise
([ACSM 2026][acsm]).

The practical consequence for defaults is that rep range should be chosen for **fatigue economy and
measurability**, not because a range is magic:

- Heavy compounds in high rep ranges are brutally fatiguing and technically degrading. A set of 20
  squats costs far more recovery than a set of 20 leg extensions and grows the quads no better.
- Isolation work in very low rep ranges is a joint-loading problem with no upside — there is no
  strength goal on a cable lateral raise, and the load is too small for the neural adaptation to
  transfer anywhere. Keep isolation at ~5 reps and above.
- Compounds should carry most of the load-driven work; a common split is 60–70% of working sets on
  compounds, 30–40% on isolation.

### Proximity to failure (RIR)

RIR is the number of reps the user could still have done. RPE on the 1–10 scale is its inverse:
`RPE = 10 - RIR` ([Ripped Body][rpe], [MASS][mass]).

The productive band is **0–4 RIR**. Further from failure than that and the hypertrophy stimulus
falls off sharply; past failure and fatigue rises faster than stimulus. Within that band, recent
trials in trained lifters found 1–3 RIR matched training to momentary failure for hypertrophy
([Refalo et al. 2024][refalo], [Pelland/Refalo near-failure work][nearfail]).

For strength the picture inverts: proximity to failure is not what drives 1RM, and taking heavy
compounds to failure buys fatigue that costs the next session. Heavy work belongs at 1–3 RIR.

**RIR is a noisy measurement and the app must treat it as such.** Lifters underestimate by about one
rep on average. Accuracy is roughly ±1 rep when true RIR is 0–5 and degrades past ±2 reps when true
RIR is 7–10; it is better at heavy loads and low reps than at light loads and high reps
([Stronger by Science][rirsbs], Zourdos et al. found real error even at a claimed 1 RIR). Three
implementation rules follow:

1. Never ask the user for an RIR above 4 — they cannot tell, and it does not change the prescription.
2. Collect it as a small integer set (`0, 1, 2, 3, 4+`), not a decimal.
3. Weight it less when deriving load for high-rep isolation than for low-rep compounds.

### Volume

Weekly sets per muscle is the dose. The landmark vocabulary is worth adopting because it maps onto
distinct app behaviours ([RP Strength][rpvol]):

| Landmark | Value | What the app does with it |
| --- | --- | --- |
| **MV** — maintenance | ~6 sets/muscle/week | The deload target, and the floor for a muscle the user is not prioritising. |
| **MEV** — minimum effective | ~8–10 sets for most trained lifters | The least a block should hold, and where an opted-in ramp starts. |
| **MAV** — maximum adaptive | ~10–20 sets | Where a block should sit; an opted-in ramp climbs within it. |
| **MRV** — maximum recoverable | Individual; ~20+ | A ceiling to warn at, never a target to reach. |

The 2024/2025 meta-regressions by Pelland et al. are the best current dose-response data, and they
split the two goals cleanly: **strength** shows strong diminishing returns and a functional plateau
at a low weekly volume, while **hypertrophy** keeps improving with volume across the studied range
with no clear plateau ([Pelland et al., *Sports Medicine*][pelland]). ACSM's simpler summary is ~10
sets per muscle per week for hypertrophy ([ACSM 2026][acsm]).

Two caveats to encode:

- **Per session there is a soft ceiling.** The session-level dose-response is logarithmic; most of
  the available effect is captured by roughly 6–8 hard sets per muscle in one session, and ~20 sets
  per muscle per week is where returns become sharply diminishing for trained lifters. There is no
  cliff, so the app should surface this as guidance, not as a validation error. **This is the most
  contested number in the field** — do not build anything that breaks if it moves.
- **Indirect volume counts.** Pelland et al. classify every set as direct or indirect depending on
  its specificity to the measured muscle. The app already has the data for this in
  [`MuscleContainer`][mc] and should use it — see [Volume accounting](#volume-accounting).

### Frequency and rest

**Frequency**: at least 2×/week per muscle ([ACSM 2026][acsm]). For hypertrophy, frequency is a
tool for *distributing* volume under the per-session ceiling, not an independent driver — there is
strong evidence it does not meaningfully affect hypertrophy when weekly volume is equated
([Pelland et al.][pelland]). For strength it does matter independently, because heavy lifting is a
skill that benefits from practice.

**Rest**: 1–2 minutes is the floor for hypertrophy, and under 60 seconds measurably costs both
growth and reps ([Stronger by Science][rest], [Singer et al. 2024][restmeta]). Longer rest gives
small further gains in both hypertrophy and strength at a large cost in session length. Sensible
defaults:

| | Rest |
| --- | --- |
| Heavy compound (≤6 reps) | 3 min |
| Moderate compound | 2 min |
| Isolation | 90 s |
| Superset (between rounds) | 2 min |

Rest also changes the rep drop-off between sets: with 1 minute of rest reps fall from the second set
onward, with 3–5 minutes not until the third ([Singer et al. 2024][restmeta]). That interaction
belongs in the per-set fatigue model below.

### What does not matter — do not build it

The 2026 ACSM position stand explicitly found that **complex periodization did not consistently
affect outcomes** for healthy adults, and meta-analyses comparing linear against daily undulating
periodization find no meaningful difference for either strength or hypertrophy
([ACSM 2026][acsm], [Stronger by Science][per]). Equipment modality and training-to-failure likewise
did not consistently change outcomes.

So: **do not build a periodization engine.** Build progressive overload plus fatigue management, and
let users who want undulation get it by writing different routines into a [`Plan`][plan] — which the
model already supports.

Similarly, the **"effective reps" / "stimulating reps"** model — the claim that only the last ~5 reps
before failure count — is a plausible mechanism with little direct experimental support and active
methodological criticism. **Weak.** Do not make it a metric in the UI; RIR already captures the part
of it that is defensible.

## Part 2 — Defaults

Defaults have to come from somewhere the app already knows. Two axes are available:
[`ExerciseType`][type], and whether the exercise is compound or isolation — which [`Exercise`][ex]
now records as a nullable `role`. Nullable is the operative word: `Cardio` and `Time` have no role,
and neither does an exercise the user wrote and has not classified, so every default indexed by
role needs an answer for its absence.

### Rep range and RIR by exercise role

| Role | Strength intent | Hypertrophy intent | Both |
| --- | --- | --- | --- |
| **Primary compound** (squat, bench, deadlift, overhead press, weighted pull-up) | 3–5 reps, 1–2 RIR | 6–10 reps, 1–2 RIR | 4–6 reps, 1–2 RIR |
| **Secondary compound** (row, leg press, dip, lunge, RDL) | 5–8 reps, 1–2 RIR | 8–12 reps, 0–2 RIR | 6–10 reps, 1–2 RIR |
| **Isolation** (curl, extension, raise, calf, fly) | — | 10–15 reps, 0–1 RIR | 10–15 reps, 0–1 RIR |
| **Bodyweight-limited** (`Calisthenics`, `Reps`) | Add load, then 5–8 | 8–20 reps, 0–1 RIR | 8–15 reps, 0–1 RIR |

The pattern to notice: **RIR gets tighter as load gets lighter.** That is not arbitrary — it is the
condition attached to load-independence. A heavy triple at 2 RIR is already a near-maximal
recruitment event; a set of 15 lateral raises at 2 RIR is not.

Deadlifts deserve a note: the fatigue cost per set is the highest of any common lift, so they belong
at the low-rep, low-set end regardless of intent. This is exercise-specific knowledge the app cannot
derive from muscle lists, and is the argument for the per-exercise fatigue cost the app now
carries.

### Where RIR does not apply

`Cardio` sets have no meaningful RIR, and `Time` sets have a degenerate one. Programming in the sense
of this document covers `Weight`, `Calisthenics` and `Reps`. Any RIR field must be nullable and any
progression policy must be skippable for the other two types.

## Part 3 — Progression on three timescales

These are three different mechanisms and the app should implement them as three different things.
Doing all three at once in the same week is the classic way to stall.

### Within a workout: set-to-set

At a fixed load and a fixed target, reps fall. The best estimate comes from Nuzzo's meta-analysis of
29 studies of ≥4 sets to failure at a fixed load ([Stronger by Science][repsets]):

| Set | Reps, as % of set 1 |
| --- | --- |
| 1 | 100% |
| 2 | ~70% |
| 3 | ~55% |
| 4 | ~50% |
| 5+ | ~45%, then flat |

Those are sets to failure with limited rest, so they are an upper bound on drop-off, not a
prescription. The point for the app is structural: **a flat prescription of `4 × 8 @ 2 RIR` at one
load is not internally consistent.** Either the reps fall, or the load falls, or the RIR falls. Pick
one and be explicit — the three choices are established practice ([RTS fatigue percents][rts]):

| Pattern | Load | Reps | Effect | Use for |
| --- | --- | --- | --- | --- |
| **Straight sets** | fixed | fixed | RIR drifts down across sets | Simple, fine for moderate RIR starts |
| **Load drop** (back-offs) | falls ~5%/set | fixed | RIR held | More total volume; hypertrophy |
| **Rep drop** | fixed | falls | RIR held | Fewer, harder sets; strength |

The honest default is **straight sets with a declared starting RIR**, plus a note in the UI that the
last set will be closer to failure than the first. That matches what users actually do and does not
pretend to more precision than the data supports.

### Week to week: overload

**Double progression** is the right default: fill the rep range at the current load, then add load
and drop back to the bottom of the range ([Ripped Body][prog]).

```
Goal: 8–12 reps, 3 sets, 2 RIR
  W1  60 kg × 8, 8, 8
  W2  60 kg × 10, 9, 9
  W3  60 kg × 12, 11, 11   ← top of range on set 1
  W4  65 kg × 8, 8, 7      ← load up, reps reset
```

Increment sizes and cadence depend on the lifter and the equipment:

| | Load increment | Cadence |
| --- | --- | --- |
| Beginner, barbell compound | 2.5–5 kg | Every session |
| Intermediate, barbell compound | 2.5 kg | Every 2–4 weeks |
| Advanced | 1.25 kg or reps only | Multiple mesocycles |
| Dumbbells | Whatever the rack forces, often 2 kg | Every 2–3 weeks |
| Machines / cables | One pin | Every 1–3 weeks |

The equipment row matters more than it looks. A 2 kg dumbbell jump on a 10 kg lateral raise is a 20%
load increase — a full rep range's worth. **On small-load exercises the app must progress reps, not
load**, and should refuse to suggest a load increment that exceeds ~10% of current load.

**Load and reps are the engine; the set count holds.** Within a block, an exercise keeps the set
count it starts with, and progress comes from the policy above — load, or reps where the load step
is too coarse — together with the RIR ramp below. That is enough overload for the block, and it
needs none of the recovery judgement that adding volume does.

Adding sets is the alternative RP describes: 1–3 sets a week from MEV toward MRV, gated on recovery
— 2–3 if recovery was good, 1 if moderate, none if the user is struggling ([RP Strength][rpvol]).
The app offers it as an opt-in and does not default to it, for three reasons:

- **The evidence is for higher volume, not for rising volume.** Pelland et al. show more weekly
  sets growing more muscle across lifters; that is not a finding that adding sets week by week
  beats holding a sound volume. Trained men who kept their usual weekly sets gained muscle and
  strength, and raising those sets by 30% or 60% did not clearly add to it — a small trial, 29
  finishers, but the most direct test there is ([Barsuhn et al. 2025][barsuhn]).
- **The app cannot gate it on recovery.** It has no recovery signal, so a ramp it writes is a
  schedule, which is the version RP does not describe.
- **Sets compound where load does not.** RP's rate is per muscle; a set added to each
  exercise is several per muscle, since most muscles are trained by more than one exercise more
  than once a week. Every added set also lengthens the session.

**When sets are added, they are capped.** An exercise gains at most two sets over its starting
count in a block, however many cycles the block has. A set is not added to a session where it
would take one of the exercise's main muscles past eight sets — the top of the
[per-session soft ceiling](#volume). The cap only ever withholds sets the ramp would add; it never
removes ones the user wrote.

**Progress load *or* volume in a given week, not both.** In a cycle where the plan gives an
exercise more sets than the cycle before, its load is not raised: the suggestion holds or backs
off, and says the extra set is why. With the ramp capped, that holds the load for at most two weeks
of a block. This is the cost of choosing the ramp, and it is meant to be visible.

### Block to block: the mesocycle

A block is 4–6 weeks of accumulation followed by a deload. Effort ramps across it by default, and
volume only when the user chooses:

**RIR ramps down.** Start at 3–4 RIR and finish at 0–1, dropping about 1 RIR every 1–2 weeks
([RP Strength][rpprog]). This is fatigue management: early weeks buy volume cheaply, the last week
extracts maximum stimulus right before the reset.

```
W1  3 RIR    W2  2 RIR    W3  1 RIR    W4  0–1 RIR    W5  deload
```

**Volume holds, unless the user ramps it.** By default every accumulating week asks for the same
sets, so the block's growing difficulty comes from the falling RIR and the rising load. A user who
opts in gets the capped ramp from [Week to week](#week-to-week-overload): one to three sets per
cycle, at most two over the start, with a warning where a muscle's weekly sets reach 20. RP's
worked example climbs further — 10 → 13 → 16 → 20 sets over four weeks, then a deload at ~6 — and
assumes a coach judging recovery each week, which the app cannot do.

**The deload.** Surveyed strength and physique athletes deload for 6.4 ± 1.7 days every 5.6 ± 2.3
weeks ([Bell et al. 2024][deloadsurvey]), which rounds to *about a week every 4–6*. The composition
that matters:

- **Cut sets by roughly half.** Volume reduction does most of the work.
- **Keep frequency.** Same days, less on each.
- **Reduce load moderately and raise RIR** (e.g. +2–3 RIR) rather than stopping.
- **Do not stop entirely.** Reduced training preserves adaptation better than cessation
  ([Coleman et al.][deloadpract]).

Note that [`Plan`][plan] has no week dimension — it is a repeating cycle of routines and rest days.
**Mesocycle-level progression is not expressible in the current model** and needs a cycle/week index
to hang off. This is the second big gap after per-set targets.

## Part 4 — The math

### Estimated 1RM

Everything load-related keys off an e1RM, and the app can compute one from any near-failure logged
set. [`OneRepMaxCalculator`][orm] used to be Epley alone:

```
1RM = w × (1 + r / 30)
```

Epley has a known defect that matters here: at `r = 1` it returns 96.8% of the load, not 100%. It
also applies one fixed conversion factor to every exercise and every load, which is where the error
concentrates — the rep-to-1RM relationship is genuinely different for a 20 kg lateral raise and a
200 kg deadlift.

A recent large-scale derivation from 303,494 near-failure sets across 388 exercises lets the
conversion factor vary with the load lifted ([arXiv 2603.17495][arxiv]):

```
1RM = w × (1 + (r - 1)^0.85 / (-2.55 + 4.58 × ln(w)))
```

It reduced internal inconsistency by 17–22% against four classical formulas, improved on every one
of the 183 exercises with enough data, and is exact at `r = 1` by construction. **This is what the
app uses**, above a load floor. Three things were settled on the way in:

- **`w` is in kilograms.** The `ln(w)` term makes the formula unit-dependent, and the paper does not
  say so in its abstract. Reading `w` as kg reproduces every cell of the table below to the rounded
  percentage point, which settles it. Every entry point takes a [`MassUnit`][mass_unit] and
  normalises. Epley is scale-invariant, so there was no unit bug to inherit — the `ln(w)` term
  introduces one, and the callers were all passing the user's preferred unit.
- **It collapses at light loads.** The divisor reaches zero at `w ≈ 1.745 kg` and is unreliable well
  above that. A 10 kg lateral raise for 12 reps comes out at 51% of one-rep max against the 69% in
  the table below — precisely the light, high-rep isolation work Part 2 puts at 10–15 reps. Below
  **20 kg** the app falls back to Epley.
- **The two curves do not meet.** They cross near 100 kg, so the floor is a step rather than a seam.
  The step is upward at every rep count, so the estimate still rises with the load across it, and
  the inverse below returns the floor for the narrow band of one-rep maxes no load reaches. 20 kg is
  an equipment landmark, not a fitted value: the curve degrades continuously, and the constraint
  that fixes the ceiling is that the table below — whose lightest cell is 53 kg — has to stay on the
  weight-dependent curve.

### RIR-adjusted e1RM

This is the piece that makes autoregulation possible, and it is one line:

```kotlin
fun estimatedOneRepMax(weight: Double, reps: Int, rir: Int): Double =
    oneRepMax(weight, reps + rir)
```

A set of 8 at 2 RIR is a 10-rep max. Both halves of this are now in place — the field on
[`ExerciseSet`][set] and the function — and `rir` is deliberately **not** nullable here, though the
field is. An unrecorded RIR is not a zero, so the caller has to decide what an unreported set means
rather than have the arithmetic quietly assume failure. The exercise chart decides it the only way
available: read the reps logged as the reps that were there, which is what it always did.

### Load for a target

Invert the same curve to get a working load for a rep target and RIR. Each cell is the load that
solves the weight-dependent formula for a **100 kg e1RM**, as a percentage of it — the inverse, not
the percentage a 100 kg *set* implies. The distinction is not cosmetic: because the curve is
weight-dependent, the load being solved for is not 100 kg, and reading the table forwards misses by
up to 3.3 points at 20 reps. Taken as the inverse, all 36 cells reproduce exactly.

| Reps | 0 RIR | 1 RIR | 2 RIR | 3 RIR |
| --- | --- | --- | --- | --- |
| 1 | 100% | 95% | 91% | 88% |
| 3 | 91% | 88% | 85% | 82% |
| 5 | 85% | 82% | 79% | 77% |
| 6 | 82% | 79% | 77% | 75% |
| 8 | 77% | 75% | 73% | 71% |
| 10 | 73% | 71% | 69% | 67% |
| 12 | 69% | 67% | 65% | 64% |
| 15 | 64% | 62% | 61% | 59% |
| 20 | 57% | 55% | 54% | 53% |

Read the RIR columns as a shift along the rep axis: 8 reps at 1 RIR is the 9-rep-max load. Because
the formula is weight-dependent these percentages move — the same cells sit ~2–3 points lower at
60 kg and ~2–3 points higher at 200 kg — which is exactly the effect the classical formulas miss.

Two derived rules the UI can use directly:

- **One rep ≈ 3% of load** in the 5–12 rep band, ~4% in the 2–4 band, ~5% at 1 rep. So a user who
  missed their rep target by 2 reps should drop ~6%, not "a plate".
- **Round to the equipment.** Compute a target, then snap it to what the user can actually load. A
  suggestion of 62.4 kg is worse than 62.5 kg even though it is more precise. `roundToIncrement`
  does this against the exercise's `loadIncrement`, and leaves the load alone where no step has been
  recorded rather than inventing one.

The inverse is `loadFor`, and the table above is its acceptance test: the curve has no closed-form
inverse, so it is solved by iteration.

### Volume accounting

[`Exercise`][ex] already carries `primaryMuscles`, `secondaryMuscles` and `tertiaryMuscles`. A set
is credited to the muscles that move the load, discounted by how much of the movement each does:

```kotlin
// Fractional weights are a convention, not a measured quantity.
// Counting only primary muscles badly underestimates biceps, triceps, and rear delts.
private const val DIRECT = 1.0
private const val INDIRECT = 0.5
```

A **main** muscle is one the exercise trains, a **secondary** one helps move the load, and a
**tertiary** one only holds or steadies — the lats in a deadlift, the forearms in a pull-up. A
tertiary muscle earns no volume; the tier exists so the body diagram can still draw it. It used to
earn a quarter, which across a whole week added up to muscles reading as heavily trained that had
done little but brace.

Sum `sets × weight` per muscle and compare against the landmarks in Part 1. Present it as a band,
not a number — the input precision does not justify one decimal place. `MuscleVolume` is that fold,
and it takes sets from wherever they come: **logged** volume is a week of finished workouts, which
is what the dashboard shows today, and **planned** volume will be the same fold over the active
[`Plan`][plan]'s targets, normalised to a week by the cycle length. Building both the same way is
what makes them comparable.

A muscle named in two tiers of the same exercise is credited once, at the highest tier it appears
in. The lists are hand-authored and a repeat is an authoring slip, not a claim that the muscle does
the work one and a half times.

The tiers predate this fold. They were authored for the body diagram, where a bench press highlights
chest *and* triceps because both are visibly worked — true of a picture, wrong as volume credit,
which read a pressing day's triceps at a full set apiece and put twelve sets of pressing in the
adaptive band on an arm that had done six. The seven bench variants and the two chin-up variants now
name only the prime mover and take the assistant at `INDIRECT`. Dips, diamond push-ups, the squat,
the deadlifts and the rows still name two or three, because those movements genuinely share the
work; **main is for a muscle the exercise trains, not one it merely uses.**

Schema 18 applied the same rule one tier down, across 41 of the seeded exercises: grips, braces and
muscles held at a fixed length moved to tertiary, and the biceps and rear delts in the rows moved
from main to secondary. `Migration17To18` carries it to existing installs, rewriting only a built-in
exercise whose lists still match something the app shipped.

Cardio is excluded. The landmarks count working sets of resistance training, and a five-kilometre
run is not one set of quadriceps — counting it as one would put every runner over the ceiling on
the legs. A held position is a set, so `Time` exercises count.

The shoulder row used to be the least trustworthy in that table, because [`Muscle`][muscle] had a
single `Shoulders` entry while front delts receive heavy indirect volume from every press and side
and rear delts receive almost none. The enum now names the three heads separately, so those rows
mean something. One residue: a muscle list written before the split resolves `Shoulders` to
`FrontDelts` alone, which under-claims the other two heads on purpose, so an exercise the user has
not revisited reads as front-delt work.

## Part 5 — What this app is missing

In rough dependency order. Everything here is now done — see
[What is built so far](#what-is-built-so-far). The list stays as written so the numbering the rest
of this document uses still holds.

1. **RIR on [`ExerciseSet`][set].** *Done, schema 13.* Nullable `Int`, valid `0..4`, meaningless for
   `Cardio`/`Time`. Nothing autoregulates without it. The backup format is schema-driven and derives
   its header from the table, so a new column travels for free — but it is still a Room migration.

2. **Per-set targets instead of a flat `Goal`.** *Done, schema 15.* Prescription is a
   [`SetTarget`][target] list hung off `(plan, cycle, day, exercise)`. The set count is the length
   of that list, which is what makes a volume ramp across weeks authorable at all.

3. **A target load or `%e1RM`.** *Done, no schema.* [`SuggestLoadUseCase`][suggest] computes a load
   from what the last sessions did, and the workout shows it. A set can also be given a percentage
   of one-rep max in the plan, [`SetTarget.loadPercent`][target], which the workout turns into a
   load against the best one-rep max the recent sessions show. The editor offers the percentage the
   set's reps and effort call for, read off this document's own table.

4. **Training intent.** *Done, no schema.* Strength / hypertrophy / both, chosen per plan rather
   than per routine or exercise — it is a property of the block. Every default table in Part 2 is
   indexed by it, through `TargetPrescriptions`.

5. **Compound vs isolation classification.** *Done, schema 14, as a nullable three-way `role`.*
   `primaryMuscles.size` is a tempting proxy and a bad one — a barbell curl has one primary muscle
   and a cable fly has one too. It is an explicit field on [`Exercise`][ex], authored per seeded
   exercise.

6. **A week/cycle index on [`Plan`][plan].** *Done, schema 15.* Not on the plan itself, which is
   still a repeating list of days: the cycle is a column on the target and on the scheduled day, so
   a plan can prescribe differently in week five than in week one without the routines changing.
   The RIR ramp, the volume ramp and the scheduled deload all hang off it.

7. **Per-exercise fatigue cost.** *Done, schema 17.* Low, moderate or high, defaulting from the
   role, so only seventeen of the 101 seeded exercises needed a call. A high-cost lift gains sets
   at half the rate, is never generated above ten reps — no 5 sets of 15 deadlifts — and a day
   stacking more than ten high-cost sets is warned about.

8. **A progression policy per exercise.** *Done, schema 14, alongside a per-exercise load
   increment.* Double progression, fixed load increment, or reps-only. Small-load exercises default
   to reps-only, as does everything that records no external load at all.

### The autoregulation loop

*Built, as [`SuggestLoadUseCase`][suggest].* The prescription it compares against — `minReps`,
`maxReps` and a target RIR per set — arrived with per-set targets, and the math it calls was
already there: `oneRepMax` and `loadFor` on [`OneRepMaxCalculator`][orm], and `snapToEquipment`
under the name `roundToIncrement`.

```
on completing a set:
    record weight, reps, rir
    e1RM ← oneRepMax(weight, reps + rir)

when suggesting the next session's first set:
    best ← highest e1RM for this exercise in the last N sessions
    if last session hit maxReps at ≥ target RIR on set 1:
        load ← loadFor(best, minReps, targetRir)          // double progression: load up
    else if last session missed minReps or came in under target RIR:
        load ← lastLoad × (1 - 0.03 × repsShort)          // back off ~3% per missing rep
    else:
        load ← lastLoad                                    // hold, chase reps
    load ← snapToEquipment(load, exercise)
```

Guard it with three rules:

- **Never suggest a jump over ~10% of current load**, whatever the arithmetic says.
- **Require two data points before acting.** One bad session is noise.
- **Show the reason.** "Same weight — you got 9 of 12 last time" is a coaching cue. A number that
  changes silently is a bug report.

The reason travels as a `SuggestionReason` carrying the numbers rather than as a finished sentence,
because the domain has no resources to build one from and "9 of 12 reps" needs a plural form the
locale picks. A suggestion cannot be constructed without one, so the guard holds by construction
rather than by remembering. `:core` builds the sentence, and the workout shows it under the
suggested weight in the first set's target card.

Two things the loop settled that this document did not say. A **regression is not a stall** — going
backwards already has an answer in the back-off, and treating it as one escalates over what a single
back-off handles. And the **ten-percent guard fires on honest arithmetic, not only on outliers**:
dropping from twelve reps to eight at the same effort is worth more than a tenth of the bar by
itself, so a double progression across a wide range meets the cap every time. That is the guard
working; what it costs is that the suggestion has to say it was capped, or three identical +10%
weeks look like the loop is stuck.

### Stalls

Two sessions without progress on reps or load at the target RIR is a stall. Escalate in this order,
which is cheapest-first: check the RIR was honest → deload the exercise ~10% and rebuild → reduce
volume elsewhere for that muscle → change the exercise. Do not suggest changing the exercise first;
users read it as the app giving up.

## Rules of thumb worth encoding

- Effort is the non-negotiable input for hypertrophy. Load is not.
- Load is the non-negotiable input for strength. Effort is not.
- One variable progresses at a time.
- RIR is a ±1 rep measurement. Never display it as if it were exact.
- Volume ceilings are soft. Warn, never block.
- The best program is the one the user follows. Complexity that does not change the prescription is
  cost without benefit — which is also the 2026 ACSM position stand's headline finding.

[target]: ../domain/src/main/kotlin/com/patrykandpatrick/liftapp/domain/target/SetTarget.kt
[exercisetarget]: ../domain/src/main/kotlin/com/patrykandpatrick/liftapp/domain/target/ExerciseTarget.kt
[plan]: ../domain/src/main/kotlin/com/patrykandpatrick/liftapp/domain/plan/Plan.kt
[set]: ../domain/src/main/kotlin/com/patrykandpatrick/liftapp/domain/workout/ExerciseSet.kt
[orm]: ../domain/src/main/kotlin/com/patrykandpatrick/liftapp/domain/exerciseset/OneRepMaxCalculator.kt
[suggest]: ../domain/src/main/kotlin/com/patrykandpatrick/liftapp/domain/progression/SuggestLoadUseCase.kt
[ex]: ../domain/src/main/kotlin/com/patrykandpatrick/liftapp/domain/exercise/Exercise.kt
[type]: ../domain/src/main/kotlin/com/patrykandpatrick/liftapp/domain/exercise/ExerciseType.kt
[mc]: ../domain/src/main/kotlin/com/patrykandpatrick/liftapp/domain/muscle/MuscleContainer.kt
[muscle]: ../domain/src/main/kotlin/com/patrykandpatrick/liftapp/domain/muscle/Muscle.kt
[mass_unit]: ../domain/src/main/kotlin/com/patrykandpatrick/liftapp/domain/unit/MassUnit.kt

[acsm]: https://acsm.org/resistance-training-guidelines-update-2026/
[repcont]: https://www.mdpi.com/2075-4663/9/2/32
[pelland]: https://link.springer.com/article/10.1007/s40279-025-02344-w
[refalo]: https://www.tandfonline.com/doi/full/10.1080/02640414.2024.2321021
[nearfail]: https://pmc.ncbi.nlm.nih.gov/articles/PMC10161210/
[rpvol]: https://rpstrength.com/blogs/articles/training-volume-landmarks-muscle-growth
[rpprog]: https://rpstrength.com/blogs/articles/progressing-for-hypertrophy
[barsuhn]: https://pubmed.ncbi.nlm.nih.gov/39665246/
[rpe]: https://rippedbody.com/rpe/
[mass]: https://massresearchreview.com/2023/05/22/rpe-and-rir-the-complete-guide/
[rirsbs]: https://www.strongerbyscience.com/reps-in-reserve/
[repsets]: https://www.strongerbyscience.com/reps-sets/
[rest]: https://www.strongerbyscience.com/rest-times-for-muscle-growth/
[restmeta]: https://www.frontiersin.org/journals/sports-and-active-living/articles/10.3389/fspor.2024.1429789/full
[per]: https://www.strongerbyscience.com/periodization-data/
[prog]: https://rippedbody.com/progression/
[rts]: https://store.reactivetrainingsystems.com/blogs/advanced-concepts/fatigue-percents-revisited
[deloadsurvey]: https://link.springer.com/article/10.1186/s40798-024-00691-y
[deloadpract]: https://doras.dcu.ie/31501/1/a_practical_approach_to_deloading__recommendations.203%282%29.pdf
[arxiv]: https://arxiv.org/abs/2603.17495
