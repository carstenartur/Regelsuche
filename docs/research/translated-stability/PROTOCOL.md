# Isolated translated + stable-candidate diagnostic study

Status at protocol creation: **no fits in this study have run**. This protocol and the
driver sources are hashed into `evidence/freeze.json` before the first fit. Date: 2026-12-12.

## Question and scope

Does enabling the existing `withStableFormulaCandidates()` option, with all other search and
selection settings fixed, remove avoidable numerical failures? A **2×2 ablation** also measures
the separately developed forward-exponential underflow repair. No formula rule, guard,
selection heuristic, default, or training budget is changed. The original implementation and
underflow repair use separately hashed classpaths. No prediction is clipped, filled, or rewritten
after selection. Genuine logarithm boundaries and poles remain observable.

This is a deliberately enriched **development diagnostic**, followed by new constructed
mechanism controls. The 768 original ERBench draws and their scores were already inspected.
Neither the selected subset nor newly generated samples of the motivating formula structure
are an untouched competition test. Old records are read only and never replaced. There is no
official leaderboard claim, generalization estimate, or speed claim.

## Frozen implementation

Production source: `d6187057d41058ffcc3994156e245424524ca775`. The math-algorithms, discovery,
and discovery-sdk production trees were compared byte for byte with current main
`dad307a37ccc36ccc7e904ea98b4241779931c9e` and are identical. Use the retained compiled
classpath from the original runtime freeze, whose file SHA-256 is
`0e3cb6bc72c78ebc657b49266f200b93bceb7b48e0ba1415df528bb51f576b5b`.
Record hashes of every classpath entry, Java version, driver source and compiled classes.

All four arms start with broad search, joint coordinate pairs and diagnostics, then enable
recombined responses, expanded and projected coordinate laws, short decimal coefficients,
nested coordinate laws, inner coordinate coefficients, shared subexpressions, and translated
responses. `translated-stable` and `underflow-stable` add `withStableFormulaCandidates()`.
`translated` and `translated-stable` use the preserved original classes; `underflow` and
`underflow-stable` replace only the math-algorithms classes with the isolated forward
exp/negative-exp repair. All other classpath entries remain the same original files. A
preflight freeze using the complete current checkout was rejected before any fit because
it included three unrelated search-memory source differences. Its records are retained
separately as `preflight-rejected-runtime-20261212`; this protocol binds the final isolated run.
The latter source and classpath hashes are recorded before any study fit. The inverse
log transform still requires a positive finite value. All arms select
`result.parsimonious().or(result::best)` after the unchanged fit/validation split.
No external provider is configured. Stable proposals pass the existing fitting-row
compatibility check and normal internal validation; the original candidates remain available.

## Development-panel membership

Read `native-results.tsv` from the preserved 2026-12-12 confirmation. Include all translated
rows with `extreme=1` (41 draws, containing all 24 nonfinite draws) plus the three previously
lost numerical hits: `bc57a709763e8fe3fee99123`, `bcefe9bca08eb723d801fef4`, and
`e1b60fdd6edc0e8ac4f9ec6c`. Two overlap, producing 42 mandatory cases.

Of the remaining rows, choose 27 numerical successes and 27 nonextreme numerical failures
by ascending SHA-256 of UTF-8 `stable-formulas-diagnostic-20261212:` followed by the anonymous
ID, using the ID as a secondary tie-break. Thus there are **96 development cases**. Record
IDs, the public task names, membership reasons, original results and exact input hashes before
fitting. These controls are unaffected in the historical result, not previously unseen data.

## Newly constructed discovery cases

Generate four families at seeds 2026121211, 2026121212 and 2026121213 (12 draws), using Python's
`random.Random(seed)`. Training has 128 rows; external evaluation has 192 new rows. Independent
RNGs use `seed+100000` for external observations. All distributions and formulas below are
fixed before generation; no failed family or seed may be replaced.

1. `log-product`: `(v + log(sin(u))) / v`. Training: `u` uniform [0.23,2.4], signed `v`
   with magnitude uniform [2,50]; external: the same `u` range, signed `v` with magnitude
   uniform [760,1200]. The sign is equally likely and drawn after the magnitude.
2. `root-ratio`: `sqrt(log(u))/abs(v)`. Training: `u=exp(t)`, `t` uniform [0.2,2], signed
   `v` with magnitude uniform [0.5,4]. External: the same `t`, signed `v=10^q`, with
   `q` equally sampled from uniform [-200,-160] and uniform [160,200].
3. `affine-control`: `-1.375*x+2.25`; training `x` uniform [-3,3], external uniform [-8,8].
4. `noise-control`: two independent uniform [-2,2] inputs and an independent uniform [-1,1]
   target in each split. No signal is expected.

These are new draws with unchanged, explicitly motivated structures. They test end-to-end
discovery on designed cases, not transfer to unrelated unknown laws.

## Constructed component controls

The separate Java component driver supplies a source formula to the existing proposal
generator. This is **not law discovery**. Six patterns crossed with eight coefficient pairs
(`a` in {-2.25,-0.75,0.375,1.625}, `b` in {-0.625,0.875}) give 48 cases:

1. `log(exp(a*x+b))`;
2. `log(exp(a*v+b)*sin(u))/v`;
3. `log(cos(u)/exp(a*v+b))/v`;
4. `sqrt((a*x+b)*(a*x+b))`;
5. `sqrt(log(c*u)/(v*v))`, where `c=abs(a)+abs(b)+0.25`;
6. `sqrt(((a*u+b)*(a*u+b))/(v*v))`.

Each uses 64 fresh fitting rows from Java `SplittableRandom(20261212000 + 100*pattern + pair)`
and 128 predetermined external stress rows. Patterns 1–3 force the explicit exponential
argument alternately to ±(760+4*i). Pattern 4 uses signed `x=10^(160+i)` for i=0..127.
Patterns 5–6 use signed `v=10^q`, cycling q=-200,-180,180,200. Training targets and expected
external values use the corresponding analytical stable expression. Require finite revised
predictions and relative error `abs(prediction-target)/max(1e-300,abs(target)) <= 5e-13`.
Count raw and revised nonfinite values and finite disagreements separately. Positive/negative
zero poles and invalid logarithm/root arguments are checked separately, with no numerical
success credit for an undefined target. A safe candidate must remain nonfinite at these points.

Eight ineligible source structures, each at three fixed coefficients, form 24 rejection
controls: a generic logarithmic product; exp(log(x)); log(exp(x)+y); tanh(log(exp(x)/y));
log(exp(x))/(1/y); a generic outer root containing a rewritten log; a noninteger power
containing that log; and sqrt(x*x*y). Their expected result is no new stable variant.
The exact formulas and points are fixed in `StableMechanismStudy.java` before execution.

## Execution and separation

Fresh fits are necessary: frozen ranked portfolios are already validated and cannot reproduce
the original pre-validation candidate-addition stage faithfully. Each arm gets its own JVM,
one processor and at most 768 MiB heap. At most two independent cases run concurrently.
Reverse the within-pair arm order on odd case indices, and keep the original and underflow
pairs separately identifiable. The supervisor grants 30 seconds for JVM
readiness, **45 seconds for fitting and selection freeze**, and 30 seconds for native prediction.
Timeout, error, abstention and missing output count as failures; no selective retry is allowed.

The worker receives only the anonymous training matrix and output directory for fitting.
It freezes the selected model, complete ranked metadata, training prediction fingerprint,
both validation errors and timings before announcing `FIT_FROZEN`. Only then does the
supervisor provide a matrix containing **external inputs without targets**. Predictions come
from the same actual model objects retained in the JVM, including opaque evaluators. A
separate Python scorer opens external targets after all SDK fits have ended. It scores the
selected predictor and all ranked stable proposals for diagnostic availability. The scorer
cannot change selection. No string parsing, native replay refit or implicit evaluator swap is used.

## Endpoints and decision rule

Primary diagnostic endpoints on the 96 cases: selected nonfinite-draw count, total nonfinite
prediction points, and extreme-draw count. Extreme means nonfinite scaled RMSE or scaled RMSE
greater than 1e6. Scaling uses max(1e-12, maximum absolute deviation of training y from its
median), with the original overflow-safe half-scale rule. Strict numerical success requires
every external point to satisfy `abs(prediction-target) <= 1e-8 + 1e-6*abs(target)`.
Use the original scaled sum-of-squares algorithm. Report paired gains and losses, selected
expression changes, stable-candidate availability, timings, and baseline concordance with
the preserved selection and training prediction hashes. Report both single interventions
and their combination against the same translated baseline, plus the stable effect within
each implementation. The 12 constructed discovery cases and 72 component cases are reported
separately. Run the component controls on both classpaths as a separate mechanism check.

A positive development result requires fewer extreme or nonfinite draws, no lost strict
numerical success on the panel, and no new finite value at a tested genuine domain violation.
It supports documentation of the existing optional composition only. Defaults and official
qualification remain unchanged; broader independent evaluation is still required. If no such
benefit is observed, publish the negative result and retain the existing optional mechanism.
