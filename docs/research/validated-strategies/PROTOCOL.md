# Frozen independent calculus comparison

Declared 2026-12-10 before any scored calculus-provider run. Implementation unit
examples and bug reproduction are development data. This panel is controlled by
the integration owner; its labels are never passed to a provider or selector.
It is a synthetic capability study, not a competition leaderboard.

## Questions and arms

Does reconstructing the original response from simpler derivative laws add
useful candidates? Does fitting integrals or weak moments avoid the losses of
pointwise derivative estimates? Does a sign-consistent logarithmic transform
help positive multiplicative responses?

Every arm retains the unchanged standard equation portfolio and its internal
fitting/interior/edge split. Arms are:

1. `baseline`: standard portfolio, no added provider.
2. `direct`: bounded recursive proposals on original responses.
3. `derivative_1`, `derivative_2`, `log_derivative`: local-polynomial estimates,
   bounded formula proposals and symbolic reconstruction.
4. `integral_1`, `integral_2`: integrated proposals fitted to original responses.
5. `weak_1`, `weak_2`: compact weak moments used to rank/reconstruct proposals.
6. `log_integral`: integral reconstruction of a sign-consistent log response,
   if the implementation supports it honestly.

Unsupported modes remain recorded as unsupported; no substitute gets the same
arm name. No task-specific formula is supplied as a proposal. All fitting uses
only the fitting fold. Both original validation folds remain selection-only.

## Limits and cost

The direct arm has at most 4,000,000 charged formula-node evaluations, 256
candidates, 95 nodes, depth 16, 20 parameters, 16 refinement iterations, 32
retained structures and four generations. All use seed 6817.

Each calculus arm has at most 2,000,000 inner charged formula-node evaluations
and at most 2,000,000 outer common-fitter evaluations, 128 outer candidates,
95 nodes, depth 16, 20 parameters, 16 outer refinement iterations and 32
retained structures. Its finite settings also cap local windows, grammar
structures, primitive visits and QR solves; the exact public settings are
recorded before the scored run. These other operations are reported separately
and are not misrepresented as formula-node evaluations. A callback is not
sandboxed by the common fitter's budget. All 96 observed rows are allowed.

The unchanged baseline's work is outside these additional allowances and is
present in every arm. Equal upper limits do not imply equal consumed work or
equal time. Report both consumed inner/outer work and end-to-end wall time.
No end-to-end superiority claim follows merely from a higher work allowance.

## Fixed data

Observation interval: [-0.8, 1.2], 96 rows. Seeds: 2657 and 7919. The first seed
uses an evenly spaced grid; the second uses a sorted grid with interior jitter
of at most 0.35 grid spacings. Endpoints are retained. For each of the ten
deterministic response families below, use zero noise and independent Gaussian
noise with standard deviation 0.02 times the clean observation standard
deviation. This gives 40 signal/control cases. Add two pure independent Gaussian
noise cases, one per grid seed, for 42 total cases.

| ID | Response |
|---|---|
| log_trend | 1.7*log(x+2.6)-0.8*x+0.35 |
| exp_trend | 0.9*exp(0.65*x)+1.3*x-0.4 |
| fractional_trend | 0.65*(x+2.3)^2.5-0.75*x+0.6 |
| sine_trend | 1.2*sin(1.7*x+0.3)+0.4*x-0.2 |
| reciprocal_trend | 0.8/(x+2.7)+0.55*x+0.9 |
| xlog_trend | 0.6*(x+2.4)*log(x+2.4)-0.25*x+0.8 |
| exp_quadratic | 1.1*exp(0.18*x*x+0.25*x) |
| power_exp | 0.7*(x+2.4)^1.4*exp(-0.35*x) |
| affine_control | 1.4*x-0.3 |
| absolute_control | 0.8*abs(x-0.17)+0.2 |
| noise_control | independent standard Gaussian noise |

External interpolation uses 201 equally spaced interior midpoints in
[-0.8,1.2]. External extrapolation uses 100 midpoints in [-1.4,-0.8] and 101
midpoints in [1.2,1.8]. These are clean responses except for the independent
noise control. All functions are finite on these domains. External labels
are used only after the method returns. A separate seed stream generates
noise; neither grid randomness nor external scoring consumes the observation
noise stream. The run order rotates the arms by case index.

Before recording scores, warm up each arm once on the affine control at
seed1777 with the same96-row contract; no warmup row is scored or reported as
a result. This runner detail is recorded before the first scored run. Timing
fields inside detailed derivative diagnostics are marked omitted; end-to-end
time remains a separate recorded column so all other columns can replay exactly.

## Metrics and disposition

Use the ordinary `best()` selection as primary. Report its interpolation and
extrapolation NMSE, plus the same metrics for the best *external* candidate in
the retained validated portfolio. The latter is an oracle coverage diagnostic,
not an executable selector. Also record parsimonious and validation-only
alternative selection where available, model family/expression, finite
prediction counts, candidate counts, work termination, preprocessing work and
wall time. No external-score-driven selector is admissible.

A noiseless numerical recovery requires both NMSE values <= 1e-8. On noisy
observations report accuracy continuously and count both values <= 1e-3 as a
secondary prediction threshold; do not call this exact symbolic recovery.
Use the larger of interpolation/extrapolation NMSE for paired comparisons.
A material win halves that error when the reference exceeds 1e-8; a material
loss exceeds twice the reference plus 1e-8. Preserve all case-level results.

An opt-in strategy needs repeatable external accuracy or coverage gains on
independent cases, clear limits and no unexplained false noise recovery. A
gain on just one narrowly supported family is labelled as such. Mixed gains
and losses cannot justify changing the general default. No gain, excessive
cost or unreliable reconstruction means retain the experiment and omit the
mode from recommended production entry points. Reusable scalar integration
can be adopted on directly demonstrated mathematical utility independently of
a failed discovery heuristic; this is not presented as a benchmark gain.

Implementation defects may be repaired before the first scored run, using unit
examples. Any methodological revision after these scores requires preserving
this panel and declaring a new family panel. No such revision is assumed.

## Learning and competition scope

The existing learned-fragment v2 result used new samples of the same families;
it is not evidence of transfer to unseen outer structures. Any additional
transfer experiment must freeze genuinely different outer structures and
none/irrelevant-memory controls before scoring. The coverage matrix identifies
partial competitor mechanisms and missing full pipelines/resources rather
than claiming all published methods are implemented.

## Reproduction

Java 25 and the repository's Maven 3.x build:

```bash
mvn -B -o -P!product-reactor -pl regelsuche-discovery-sdk -am \
  -Dtest=CalculusStrategyStudyTest -Dcalculus.study=true \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

The report records the source commit, complete settings, command, unchanged
TSV output and environment. Shared-machine timings are descriptive.
