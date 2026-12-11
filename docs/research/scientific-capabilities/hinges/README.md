# Additive knots: a measured optional capability

## Result and scope

The paired confirmation contains 48 constructed draws per arm. Numerical
selected recovery increases **14/48 to 28/48**, available recovery **16/48 to
30/48**, at maximum interpolation/extended-box NMSE <= 1e-3. There are 14
threshold wins, zero threshold losses, 20 material continuous improvements and
zero material deteriorations under the frozen rule. Both runs reproduce all
1,440 non-time fields exactly.

The three intended additive families improve from **0/12 to 12/12** selected
recoveries. These are one knot, two knots, and additive knots in two axes with
an irrelevant third input. Each family has two seeds and clean/noisy variants;
this is three structural families, not twelve independent families. Confirmation
uses new coefficient/sample/noise draws of declared families, not a held-out
external benchmark or entirely new structural grammar.

| Family | Broad selected | With additive knots | Available, broad → new |
|---|---:|---:|---:|
| One shifted kink | 0/4 | 4/4 | 0 → 4 |
| Two distinct kinks | 0/4 | 4/4 | 0 → 4 |
| Additive kinks in two axes | 0/4 | 4/4 | 0 → 4 |
| Product of positive hinges | 0/4 | 0/4 | 0 → 0 |
| Gaussian pulse | 0/4 | 0/4 | 0 → 0 |
| Gaussian wave packet | 0/4 | 0/4 | 0 → 0 |
| Jump between affine regimes | 0/4 | 2/4 | 0 → 2 |
| Conditional root | 2/4 | 2/4 | 4 → 4 |
| Affine | 4/4 | 4/4 | 4 → 4 |
| Quadratic | 4/4 | 4/4 | 4 → 4 |
| Stationary sinusoid | 4/4 | 4/4 | 4 → 4 |
| Independent noise | 0/4 | 0/4 | 0 → 0 |

The two numerical jump successes are continuous approximations on finite test
points, **not recovered discontinuous identities**. Conditional-root selection
still misses two available good candidates. The Gaussian-pulse comparison uses
the frozen broad profile, not the separately available transient option; it
does not establish that the existing transient solver cannot fit a Gaussian.

The separate known-structure diagnostics pass all 24 applicable draws. They
are neither supplied to discovery nor counted as discovered laws. This localizes
the additive failure to generating/refining candidates rather than the ability
of the common fitter to fit those structures. The external box [-2.25,2.25]^d
contains both extrapolation and interior points; it is not a pure future block.

## Architecture and cost

`AdditiveKnotCandidates` lives in the math module and implements the existing
fit-only provider interface. It chooses quantile knots from fitting inputs,
builds an additive forward path using the existing QR profile calculation,
and emits portable expressions. The usual common fitter adjusts knot positions
and outer coefficients; independent validation chooses among all old and new
models. It is an additive subset inspired by
[Friedman's MARS](https://doi.org/10.1214/aos/1176347963), not a full MARS
implementation, branch evaluator or unrestricted spline engine.

The provider is immutable and `analyze` returns one immutable invocation result.
It caps quantile knots, terms, proposals and preprocessing work. The standard
preprocessing allowance is two million units; eight of 48 confirmation runs
reach this bound and retain only already completed valid proposals. These units
reserve dimension-dependent numerical work and are not hardware FLOPs.

The added common fitter visits 19,548,840 nodes. Provider preprocessing reserves
64,426,560 units. Equal common upper bounds do not imply equal realized work.
Complete measured times were 2.519s (broad) and 2.231s (with knots); these short
same-process measurements are affected by warmup/order noise and are **not a
speedup claim**. Raw and repeated times are in the tables and summary.

The result justifies an opt-in provider for continuous additive kinks. No
existing default or broad-search profile changes. No competitor rank is claimed.

## Reproduction and provenance

Protocol commit `797ea97`; source/runner frozen at `485e3ec` before confirmation.
The development run, both confirmation tables, summary and analysis script are
retained here. Native Java 25.0.5/Maven 3.9.16, cached dependencies, strict
scientific production and test compilation. Three targeted production tests and
the enabled study all pass with no failure/error/skip.

```bash
mvn -B -o -P!product-reactor -pl regelsuche-math-algorithms -am \
  -Dtest=AdditiveKnotCandidatesTest,AdditiveKnotStudyTest \
  -Dcapability.hinge.study=true -Dcapability.hinge.phase=confirmation \
  -Dcapability.hinge.output=/tmp/hinge-confirmation.tsv \
  -Dsurefire.failIfNoSpecifiedTests=false test
python docs/research/scientific-capabilities/hinges/analyse.py
```

The study is a test-only source; normal product JARs contain no generator,
ground-truth functions or study labels.

## Independent-review corrections

[Fix round 1](FIX-ROUND-1.md) repairs parameter-budget preflight and preserves
portable normalized coordinates when raw materialization overflows. The new
boundary evidence includes both emitted values and common refitting, with the
remaining scale/offset conditioning limits reported explicitly. A separately
named confirmation and one replay preserve all 1,440 historical non-time fields
exactly and add selected-model complexity/parameter companions. The original
protocol and TSVs above remain unchanged; this correction adds no independent
family coverage.
