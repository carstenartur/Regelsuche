# Frozen protocol: fair provider reservations and selection diagnosis

Declared 2026-12-10 before the first score of this panel. The commit containing
this protocol and its runner is the frozen source version. Mechanism tests
precede this experiment; their examples are not experimental observations.

## Questions and scope

Does reserving shares for two providers improve access to useful formulas
when a preceding provider consumes a common finite allowance? How much does
the reservation hurt when useful formulas occur late in the first provider?
Can an alternative internal selector improve on the production winner when
it receives exactly the same recorded candidates?

This is a deliberately small synthetic scheduling mechanism study. Both
providers enumerate the same fixed grammar for every case; neither receives
a family name, target formula, external label, or score. The panel includes
structures early and late in that grammar to expose both starvation and
reservation costs. It is not a blind benchmark, a claim of universal
scheduling superiority, or an external symbolic-regression comparison.

## Frozen providers and arms

The `nested` provider starts from the single input and enumerates all sixteen
ordered unary compositions. The inner operation iterates through `sin`,
`cos`, `tanh`, `exp`; for each inner operation, the outer operation uses that
same order. The `powers` provider enumerates integer powers 2 through 41.
Each provider returns at most the candidate allowance in its context, and
all proposals use the common outer affine fitter. No feedback learning,
additional nested fitter, derivative estimate or integral calculation runs.

Every case runs these portfolios:

1. `baseline`: the unchanged ordinary search; no provider work.
2. `nested_only`: one provider, compared under sequential and fair modes.
3. `powers_then_nested`: potentially irrelevant work precedes the nested
   provider, compared under sequential and fair modes.
4. `nested_then_powers`: the same providers in reverse order, compared under
   sequential and fair modes.

All non-baseline arms use identical global ceilings: 32 candidate attempts,
10,000 expression-node evaluations, 63 nodes, depth 12, 12 parameters, zero
nonlinear iterations, 32 retained fits, zero generations and seed 8609. Zero
iterations still fits the outer offset and scale. The standard baseline
portfolio keeps its existing bounds and is identical across arms; it is
outside the extra-provider counters but inside reported end-to-end time.
Equal ceilings do not imply equal consumed work. Both are reported.

FAIR divides both candidate and evaluation ceilings equally between stages;
integer remainders go to lexical stage identifiers. There is no reclamation,
restart, or change in candidate selection. One provider receives the full
allowance. Two providers receive 16 attempts and 5,000 evaluations each.
The powers provider is relevant to the polynomial control and potentially
useful as an approximation elsewhere; “irrelevant” is a panel hypothesis,
not an executable routing decision. Recursive scheduling is tested in unit
regressions, not included in this performance panel.

## Data frozen before scoring

Use seeds 13007 and 41011. Each discovery input has 96 independent uniform
abscissae in [-1.4, 1.4]. Three nonlinear families each run with no noise and
with independent Gaussian observation noise of standard deviation 0.03
times that discovery sample's noise-free target standard deviation. The
three controls run once each, giving eighteen case/seed pairs.

| Family | Noise-free graph or control |
| --- | --- |
| `nested_early` | `0.3 + 1.1*cos(sin(x))` |
| `nested_middle` | `-0.2 + 0.8*cos(cos(x))` |
| `nested_late` | `0.4 + 1.3*exp(tanh(x))` |
| `affine` | `0.5 - 0.9*x` |
| `cubic` | `0.2 + 0.6*x^3` |
| `noise` | independent standard-normal observations |

Two distinct external sets contain 256 values each. Interpolation abscissae
are uniform in [-1.4, 1.4]; extrapolation abscissae have independent random
sign and absolute value uniform in [1.4, 2.1]. Input RNGs use the discovery
seed XOR `0x18a52d71` and XOR `0x46bce903`, respectively. Observation noise
uses a separate RNG with input seed XOR `0x731ad42b`. Signal external targets
are noise-free. Noise-control external targets are fresh independent noise.
No external data enter discovery, provider callbacks or executable selectors.

Primary recovery requires finite predictions and both external NMSEs at
most 1e-8. NMSE divides squared error by the external target variation.
Record both errors, both finite-prediction counts, each selected expression,
all candidate errors, and oracle coverage. The external oracle minimizes
the maximum of the two external errors over the recorded candidate set;
it is diagnosis only. A selection loss is a non-recovery with a recovering
candidate available. False recovery means meeting the same threshold on the
independent-noise control. Record every row, including losses and nulls.
Continuous wins use max(interpolation NMSE, extrapolation NMSE), with values
within `1e-12 + 1e-9 * max(abs(a), abs(b))` treated as ties.

## Selection experiment on fixed recorded candidates

`candidates.tsv` records only candidate identity, formula, complexity and
the existing internal validation quantities; `external.tsv` is separate.
The selection script first reads internal records and writes `choices.tsv`
without opening the external file. It then joins external errors for
diagnosis, without changing its choices or refitting anything. Five frozen
rules are compared on each recorded candidate set:

- `production`: the existing first-ranked result.
- `parsimonious`: the existing paired one-standard-error choice, falling
  back to production when unavailable.
- `raw_worst`: minimize the maximum of interior and edge validation NMSE.
- `fold_mean`: minimize the mean of the two internal NMSEs times
  `(1 + 0.01 * complexity)`.
- `simple_10pct`: choose minimum complexity among candidates whose worst
  internal NMSE is at most `max(1e-15, 1.10 * minimum worst NMSE)`.

Ties for numeric rules use complexity then expression; the simplicity rule
uses worst NMSE then expression after complexity. These rules access no
external errors, target formulas or family identities. Each is a finite
scan of recorded candidates; report record counts and selector runtime.
Selector alternatives remain research code. Production changes require
independent confirmation on newly declared families after this diagnosis.

## Timing, accounting and reproducibility

Warm up each allocation/portfolio combination on the affine control, seed
9079, 48 rows; do not score warmups. For each recorded portfolio, alternate
allocation order by `(seed index + portfolio index) % 2`. Report full search
milliseconds, optional core candidate attempts, refits and node evaluations,
per-provider allocations, actual provider-stage work, unused reservations,
candidate-set size and external prediction calls. Callbacks here only build
at most forty bounded trees. The public callback interface does not meter or
bound arbitrary callback computation, nested work, network I/O or time.

Run the exact panel twice without changing methods or cases. Compare every
deterministic field; preserve both time measurements. Shared-host timings are
observations, not a latency guarantee. Preserve the first measured panel
even if disappointing. Any methodological revision requires a separately
declared fresh family panel; implementation defects are fixed and explained
before drawing conclusions. Use Java 25, qualified Maven 3.x and the existing
offline dependency cache; no dependency overrides or downloads.

`run.sh OUTPUT_DIRECTORY` runs focused strict Maven qualification, compiles
the research runner with `-Xlint:all -Werror`, runs the frozen panel, then
assesses selectors. `MVN`, `MAVEN_REPO_LOCAL` and `JAVA_HOME` select the
already qualified local toolchain. The report will record exact commands,
source commit, dispositions and the complete unfiltered output files.
