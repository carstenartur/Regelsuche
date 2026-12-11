# Frozen transfer confirmation on new outer structures

Declared before the first version-3 run on 2026-12-10. No production learning
code is changed for this panel. The previous v1/v2 archives, fit feedback,
calibration families and limits remain fixed. This is a more demanding
generalization check, not a methodological revision tuned to new scores.

Source motifs are `sin(exp(a*x))`, `exp(sin(a*x))`, `tanh(exp(a*x))`, each in two
prior laws, `motif+x1` and `motif^2+x1`. The irrelevant archive retains the
previous unrelated motifs. Calibration remains the six previous development
families `1.3+2.1*motif*x1` and `0.4+1.2*motif+0.7*x1^2` at seed 83901, using
only common-fitter feedback. It does not see either new outer structure.

For each motif at coefficient 0.75 the new target parents are:

- `0.8+1.4*motif/(2.4+x1*x1)`;
- `exp(0.35*motif+0.2*x1)`.

Neither parent was a source or calibration parent. Six signal families plus
the previous affine and independent Gaussian-noise controls use seeds 3163
and 9241. Discovery: 96 observations on [-1,1]^2. External test: 256 independent
observations on [-1.25,1.25]^2, seed XOR 0x58ab37. Target labels enter only the
standard fit/validation split; external labels only the report.

Five arms: no optional provider, irrelevant fragments, frozen relevant
fragments, relevant fragments with frozen development-calibrated priorities,
and recursive direct proposals with the same optional ceilings. No online
updates across this confirmation panel. Arm order rotates by case.

Optional limits stay 128 candidates, 63 nodes, depth12, 12 parameters,
12 refinement iterations, 2,000,000 node evaluations, population16, seed7921.
The recursive direct comparator receives four generations; the fragment arms
do not evolve. Both keep the identical unchanged standard portfolio. Equal
ceilings do not imply equal consumed work. Calibration work is additional and
reported separately.

Use the ordinary selected external NMSE and the external oracle coverage
diagnostic, threshold1e-8, as before. Preserve all80 case/arm rows, costs,
regressions and null results. A negative result leaves the opt-in fragment
mechanism intact but rules out a claim of broad unseen-structure transfer on
this evidence. No tuning follows this panel in the present task.

```bash
mvn -B -o -P!product-reactor -pl regelsuche-discovery-sdk -am \
  -Dtest=ScientificLearningStudyTest -Dfragment.study=true \
  -Dfragment.study.version=3 -Dsurefire.failIfNoSpecifiedTests=false test
```
