# Sparse two-axis knot interactions

## Measured result

The current, review-corrected replay of the frozen confirmation improves selected
and best-available numerical recovery from **18/48 to 24/48** under the same
common fitting ceiling and the same total preprocessing allowance. There are
**eight gains and two losses**. Positive and absolute knot products each improve
from 0/4 to 4/4. The lost cases are additive
knots when their preprocessing allowance is halved to make room for the second
provider. Consequently the new provider is opt-in; replacing the ordinary
additive allocation is not uniformly better.

| Constructed family | Additive baseline selected | Additive + interactions selected |
| --- | ---: | ---: |
| Product of positive hinges | 0/4 | 4/4 |
| Product of absolute knots | 0/4 | 4/4 |
| Affine factor times an absolute knot | 0/4 | 0/4 |
| Sum of opposite hinge products | 0/4 | 0/4 |
| Additive knots with an irrelevant axis | 2/4 | 0/4 |
| One absolute knot | 4/4 | 4/4 |
| Affine | 4/4 | 4/4 |
| Quadratic/bilinear | 4/4 | 4/4 |
| Gaussian pulse | 0/4 | 0/4 |
| Oscillation of an input product | 4/4 | 4/4 |
| Independent noise | 0/4 | 0/4 |
| Three-axis hinge product | 0/4 | 0/4 |

Best-available counts match selected counts in this panel. Every selected model
has finite predictions on all scored points. Each family has two coefficient
and sample draws, each clean and noisy: these are twelve exposed structural
families, not 48 independent kinds of problem. No competition test data were
read or evaluated. The threshold is maximum interpolation/external-box NMSE
at most 1e-3. The extended box contains interior points as well as extrapolation.
It does not establish arbitrary extrapolation or symbolic identity recovery.

The original, uncorrected confirmation gave 18/48 to 32/48 and its replay
matched all **1,920 non-time fields**. Review then found uncharged structural
prechecks. Charging them under the same tight cap reduces the current result
to 24/48. The original 32/48 is not the current qualified result. The initial
development comparison also gave 18/48 to 32/48, with two losses on a different
additive draw. [Protocol](PROTOCOL.md), [development](development.tsv),
[confirmation](confirmation.tsv), [replay](confirmation-replay.tsv) and
[summary](confirmation-summary.json) retain the full observations and formulas.
Review corrections, their separate evidence and the current qualification are
recorded in [FIX-ROUND-1.md](FIX-ROUND-1.md), with the
[corrected table](reviewed-confirmation.tsv) and
[corrected replay](reviewed-replay.tsv), whose 1,920 non-time fields also agree.
Original files remain unchanged.

## What was implemented

`KnotInteractionCandidates` belongs to the mathematical core and implements
the existing fitting-only provider contract. It chooses training quantile knots,
builds affine, absolute and directed hinge features, screens products on distinct
axes by residual correlation, and fits a short greedy path with the existing
QR implementation. The ordinary portable fitter adjusts constants and the two
ordinary internal holdouts choose among native and proposed models.

The idea of separable features with explicit complexity limits comes from
[Saiapin and Batselier's TNKM paper](https://arxiv.org/html/2608.07043v1) and
the [authors' framework](https://github.com/AlbMLpy/tnkm). This implementation
is a sparse sum of two-axis feature products. It is not a full CP/TT model,
ALS optimizer, arbitrary-rank tensor framework, neural state encoder or dynamic
system model. No implementation code from that framework was copied.

Standard local limits: six quantile knots per axis, four product terms, eight
shortlisted QR candidates per step, eight proposals and two million estimated
preprocessing units. The provider needs at least two nonconstant axes and
enough observations. An incomplete product scan emits no new prefix, avoiding
an input-order advantage when the work limit interrupts the scan. Already
completed prefixes survive later exhaustion. Cancellation is cooperative.
Repeated literal occurrences are independent parameters in the common fitter;
portable expressions do not assert tied knots or full tensor rank constraints.

Use the central SDK factory `RegelsucheDiscovery.knotInteractionCandidateProvider`
or the typed `EquationProviderPortfolio.KnotInteractions` entry. The registered
name `knot-interactions` works with configured search, repeated CV, CLI and
the Python adapters. The existing five-entry `portfolio` shortcut is unchanged.
No native profile enables this provider implicitly.

## Cost and limits

The primary comparison gives the baseline additive provider two million local
units. The candidate splits the same allowance: one million for additive
knots and one million for interaction products. Both arms share the same total
common candidate and fitting caps, with the established FAIR allocation.

Current corrected replay totals across all 48 cases:

| Work measure | Additive | Additive + interactions |
| --- | ---: | ---: |
| Common evaluated fit nodes | 15,549,120 | 20,112,912 |
| Additive preprocessing units | 92,187,648 | 46,808,064 |
| Interaction preprocessing units | 0 | 43,942,160 |
| QR fits | 2,432 | 1,436 + 332 |
| Short same-process elapsed seconds | 4.589 | 4.163 |

Equal ceilings are not equal realized work: the additional fitting consumes
more common nodes. The preprocessing units are dimension-based
estimates, not calibrated FLOPs, and differ from common fit-node evaluations.
Short elapsed measurements include warmup and order noise and are not a speedup
claim. Formula structures and parameters remain subject to the common limits.
Smooth localized pulses and three-axis products remain unsolved here. The
corrected tight allocation also misses affine-times-knot and opposite-product
families that the original undercounted implementation reached.

## Reproduction and provenance

Base `cab9955`; protocol `c60d1ef`; source/generator `64457e2`; confirmation
freeze `10c9ff4`. [Source manifest](source-manifest.json) binds the original
implementation, driver, direct dependencies and protocol. Java 25.0.5 and Maven
3.9.16, local cached dependencies. The normal strict scientific-source and
test gates compile the provider and study; the study is test-only and opt-in.

```bash
mvn -B -P!product-reactor -pl regelsuche-math-algorithms -am \
  -Dtest=KnotInteractionCandidatesTest,KnotInteractionStudyTest \
  -Dcapability.interaction.study=true -Dcapability.interaction.phase=confirmation \
  -Dcapability.interaction.output=/tmp/knot-interactions.tsv \
  -Dsurefire.failIfNoSpecifiedTests=false test
python docs/research/knot-interactions-20261212/analyze.py /tmp/knot-interactions.tsv
```

The initial unit run compared distinct immutable formula objects by object
identity. [Its failure log](unit-initial.log) is preserved. The test now compares
portable expression identities and all diagnostics; no mathematical code was
changed for that test correction. The numerical product controls already passed
in the initial run. Subsequent targeted tests and the study pass.
