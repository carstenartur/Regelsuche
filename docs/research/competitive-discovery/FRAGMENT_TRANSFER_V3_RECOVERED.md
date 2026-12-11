# Reconstructed frozen fragment-transfer confirmation v3

## Result and provenance

**The reconstructed v3 panel establishes no transfer advantage on its new
outer structures.** Every arm achieves 0/12 ordinary selected signal recoveries
and 0/12 oracle signal coverage at external NMSE ≤1e-8. All arms retain 2/2
affine recoveries and 0/2 independent Gaussian-noise recoveries. Both complete
executions reproduce every emitted non-timing field. The relevant frozen and
calibrated fragment arms each consume 31,999,911 optional node evaluations
per panel, with no signal improvement over the no-provider arm.

The producing source/protocol commit, made **before either reconstruction
measurement**, is `85627a13e3378e721143e763b5157950e2e8f56b`. It starts from
`577c4f8b7af29e6432cdd36f355c666924abbc97`. No production search, learning,
fitting, selection or default configuration changed. The only executable
change is the explicitly selected v3 branch in
[`ScientificLearningStudyTest.java`](../../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificLearningStudyTest.java).
The v1/v2 archives, source formulas, calibration families, limits and threshold
are preserved.

The original v3 source edits and case-level output were lost with the previous
executor. The original [frozen protocol](FRAGMENT_PROTOCOL_V3.md) was recovered
and copied byte for byte; its SHA-256 is
`1477ac999959dd05176283383bc52030a85e13bf9023eb951b39b6f27d9e007d`.
The [premeasurement reconstruction record](FRAGMENT_V3_RECONSTRUCTION.md)
explains the reconstruction choices and identity limitation. The historical
negative aggregate was already known. The new measurements agree with those
aggregates at their recorded precision, but agreement does **not** establish
source identity or row-for-row reproduction of the lost run. These are two
replays of the committed reconstruction, not two independent new-family
confirmation panels. No tuning followed either run.

## Fixed design

Three motifs, `sin(exp(a*x0))`, `exp(sin(a*x0))` and `tanh(exp(a*x0))`, are
learned from six prior laws. Each occurs in `motif+x1` at `a=0.6` and
`motif^2+x1` at `a=0.9`. The irrelevant archive retains `cos(cos(a*x0))`,
`sin(tanh(a*x0))` and `exp(tanh(a*x0))` in those same parents. The relevant
archive and the irrelevant archive are the unchanged v1/v2 constructions.

Calibration uses the previous six development families
`1.3+2.1*motif*x1` and `0.4+1.2*motif+0.7*x1^2`, at coefficient `a=0.75`,
seed 83901, and only common-fitter feedback. It does not use either new v3
outer parent. Its action snapshot is frozen before v3 tasks are constructed.
All five confirmation arms disable online memory updates; the runner asserts
that each task leaves its supplied action memory unchanged.

| Family | Motif at `a=0.75` | New target parent or control |
| --- | --- | --- |
| 0 | `sin(exp(a*x0))` | `0.8+1.4*motif/(2.4+x1*x1)` |
| 1 | `sin(exp(a*x0))` | `exp(0.35*motif+0.2*x1)` |
| 2 | `exp(sin(a*x0))` | `0.8+1.4*motif/(2.4+x1*x1)` |
| 3 | `exp(sin(a*x0))` | `exp(0.35*motif+0.2*x1)` |
| 4 | `tanh(exp(a*x0))` | `0.8+1.4*motif/(2.4+x1*x1)` |
| 5 | `tanh(exp(a*x0))` | `exp(0.35*motif+0.2*x1)` |
| 6 | — | `0.7+1.4*x0-0.3*x1` |
| 7 | — | Independent Gaussian noise |

Each family uses seeds 3163 and 9241. Discovery receives 96 observations on
`[-1,1]^2`. External evaluation receives 256 independently drawn observations
on `[-1.25,1.25]^2`, with seed XOR `0x58ab37`. The ordinary common fitter and
held-out selector process the discovery data. External labels only score the
already selected output and the separately reported oracle diagnostic.

The five arms are `none`, `irrelevant`, `frozen`, `calibrated` and `direct`.
They share the unchanged standard portfolio. Arm execution order rotates by
case, retaining the existing v1/v2 ordering rule. Each optional provider has
ceilings of 128 candidates, 63 nodes, depth 12, 12 parameters, 12 refinement
iterations, 2,000,000 node evaluations, population 16 and seed 7921.
`RecursiveFormulaSearch` receives an allowance of four generations; fragment
arms do not evolve. All 64 provider case/arm rows terminate at
`EVALUATION_LIMIT`, so this allowance does not assert four completed
generations. The 16 no-provider rows terminate `COMPLETED`.

NMSE is squared prediction error divided by the external target's centered
sum of squares. A recovery is NMSE ≤1e-8; it is not a proof of symbolic
equivalence. Oracle coverage takes the minimum external NMSE among the
ranked models and never participates in output selection.

## All-arm results and costs

The table summarizes the [first reconstructed run](fragment-results-v3-reconstructed.tsv)
and the [unchanged replay](fragment-results-v3-replay.tsv). Work and outcome
counts are identical between runs. Costs sum all 16 datasets per arm,
including controls. The reported call time includes the unchanged portfolio;
the work columns count only the optional provider pipeline.

| Arm | Selected signal recovery | Oracle signal coverage | Affine | Noise | Candidates | Refits | Optional node evaluations | Call time run 1 | Call time run 2 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| No optional provider | 0/12 | 0/12 | 2/2 | 0/2 | 0 | 0 | 0 | 220.446 ms | 196.283 ms |
| Irrelevant frozen fragments | 0/12 | 0/12 | 2/2 | 0/2 | 1,622 | 1,622 | 31,999,916 | 621.482 ms | 630.488 ms |
| Relevant frozen fragments | 0/12 | 0/12 | 2/2 | 0/2 | 1,659 | 1,659 | 31,999,911 | 605.001 ms | 593.511 ms |
| Relevant calibrated frozen fragments | 0/12 | 0/12 | 2/2 | 0/2 | 1,659 | 1,659 | 31,999,911 | 614.991 ms | 619.939 ms |
| Recursive direct proposals | 0/12 | 0/12 | 2/2 | 0/2 | 844 | 843 | 31,999,897 | 475.864 ms | 446.579 ms |

Every arm has the same median selected signal NMSE,
**0.0002202422598855**, and the same median oracle signal NMSE,
**0.0001846998434295**. All twelve signal selected errors, selected expressions
and oracle errors match the no-provider arm. The selected signal errors range
from `6.48209987555e-06` to `0.00454491183262`; even the best is above the
predeclared recovery threshold. The two noise selected NMSE values remain
`1.04831850286` and `1.16763518514` in every arm.

For each provider arm versus no provider, the ordinary selected metric has
**2 numerical improvements, 14 ties and 0 regressions** across all 16 cases.
The two improvements occur only in the already recovered affine controls,
from errors around `1e-31` to errors around `1e-32`, with no change in success
classification. Their fitted expressions can differ. Oracle values also
improve only on these two affine controls. There is no signal, noise-control
or calibration-priority gain hidden by the aggregate recovery counts.

Optional accounting explicitly sums both `provider_learned_fragments` and
`recursive_formula` diagnostic stages. The direct comparator therefore carries
its actual optional fitting work. Equal ceilings do not mean equal consumed
work: `none` leaves its optional allowance unused, and provider candidate and
refit counts differ. The maximum observed candidates per case is 108; no case
exceeds the declared evaluation ceiling.

[Calibration work and snapshots](fragment-calibration-v3.tsv) are preserved
separately. Each repetition fits the six previous development datasets and
consumes **11,999,977** additional node evaluations. Calibration call time is
961.038 ms in run 1 and 957.113 ms in run 2. The resulting 613 action attempts,
quality sums and evaluation counts are identical between repetitions.
Calibration is additional to the arm table and is not included in the
no-provider, irrelevant, frozen or direct arm costs. Across the four optional
arms, each panel consumes 127,999,635 counted evaluations, or 139,999,612 with
its one calibration pass. These are provider/common-fit work counts, not a
complete machine-instruction account of the ordinary portfolio, archive
extraction, validation or external reporting. Timings are local observations
and do not support a portable speed ranking.

## Replay and local qualification

Both offline Maven invocations completed successfully with Java
Temurin 25.0.5+8 and Maven 3.9.16, using the supplied qualified runtime and
cache with a 512 MiB Java heap. Each invocation ran **one JUnit study test**,
with zero failures, errors or skips, and produced **80 case/arm rows**.
The reactor built 12 modules. First-build elapsed time was 33.901 s; the
second invocation took 14.612 s. These build times include compilation and
are distinct from the per-call timings above. The v1/v2 panels were not
rerun as part of this v3 confirmation.

The [per-row replay check](fragment-replay-check-v3.tsv) verifies 80/80 rows
in the original execution order and all **880/880 non-timing fields**:
family, seed, arm, selected NMSE, oracle NMSE, hit flag, candidate count,
refit count, evaluation count, termination and selected expression.
Only `milliseconds` is excluded. Calibration family count, evaluation count
and complete action-statistic text also match exactly. This establishes
agreement at the emitted precision (`%.12g` for NMSE, full printed expressions),
not a binary dump of every internal floating-point value.

For reproduction, use the publicly available source at commit
[`5454b0f9fdfed8be5265e5cd0d4518872a9a838e`](https://github.com/carstenartur/Regelsuche/commit/5454b0f9fdfed8be5265e5cd0d4518872a9a838e).
The [published study runner](https://github.com/carstenartur/Regelsuche/blob/5454b0f9fdfed8be5265e5cd0d4518872a9a838e/regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificLearningStudyTest.java)
has SHA-256
`1d02878ff90441502345804a652c67639602b15e6ea21551549902565ef3134b`.
The execution commit `85627a13e3378e721143e763b5157950e2e8f56b`
above remains historical local provenance; retrieving that local commit is
not required to reproduce the published reconstruction. The raw outputs and
reconstruction record remain unchanged.

From that published source, with an equivalent local toolchain:

```bash
mvn -B -o '-P!product-reactor' -pl regelsuche-discovery-sdk -am \
  -Dtest=ScientificLearningStudyTest -Dfragment.study=true \
  -Dfragment.study.version=3 -Dsurefire.failIfNoSpecifiedTests=false test
```

The actual two invocations used
`/workspace/scratch/d2add24f6e2d-recovery/runtime/run-maven.sh` in place of
`mvn -B`; that wrapper supplies the qualified Java/Maven paths, local cache
and environment. The study version is explicit. Capture each run separately;
strip only the `FRAGMENT_STUDY` prefix to obtain the case TSV, and preserve
`FRAGMENT_CALIBRATION` separately. The following comparison can be run at the
repository root against the committed raw outputs:

```python
import csv
from pathlib import Path

folder = Path("docs/research/competitive-discovery")
a = list(csv.DictReader((folder / "fragment-results-v3-reconstructed.tsv").open(), delimiter="\t"))
b = list(csv.DictReader((folder / "fragment-results-v3-replay.tsv").open(), delimiter="\t"))
expected = {(str(f), str(s), arm) for f in range(8) for s in (3163, 9241)
            for arm in ("none", "irrelevant", "frozen", "calibrated", "direct")}
assert len(a) == len(b) == 80
for rows in (a, b):
    assert {(r["family"], r["seed"], r["arm"]) for r in rows} == expected
fields = [field for field in a[0] if field != "milliseconds"]
assert len(fields) == 11
assert all(x[field] == y[field] for x, y in zip(a, b) for field in fields)
cal = list(csv.DictReader((folder / "fragment-calibration-v3.tsv").open(), delimiter="\t"))
assert len(cal) == 2
assert all(cal[0][field] == cal[1][field] for field in ("families", "evaluations", "statistics"))
print("80/80 rows, 880/880 non-timing fields and calibration replay exactly")
```

## Interpretation and limits

The v2 result remains evidence for transfer on fresh samples of its same
development families. This v3 reconstruction does not extend that result to
the rational and exponential outer parents declared here. Within these fixed
budgets, neither relevant fragments, calibrated action priorities nor direct
recursive proposals add a numerically recovered signal candidate, even under
the external oracle diagnostic. Extra common-fit work is measurable without
an observed signal gain.

The mechanism stays opt-in. The result supports no default change, broad
unseen-structure transfer claim or external competition ranking. Three
preselected motifs, two new outer structures, two sample seeds, anonymous
units and one fixed budget are a narrow synthetic panel. The repeat checks
implementation determinism under this environment; it does not add families
or independent statistical evidence. As the original source and raw rows are
unavailable, the recovered historical aggregate and this reconstructed run
must remain distinct. Any further search-control change requires a separately
declared study on new tasks; none is part of this recovery.


## Current-parent integration and complexity refactor

The current branch incorporates the independently checked parent `2e54e95d`.
The frozen study source above remains the source of the original measurements.
A later extraction found excessive nesting in its combined case loop
(cognitive 42, cyclomatic 18). The maintained runner now delegates one
family/seed case to a helper, explicitly returning online memory to the next
case. It retains the original initialization, arm rotation, data, budgets,
assertions and output order. No complexity exception or policy was added.

All three study versions were executed before and after this refactor:
240/240 rows and 2,640/2,640 emitted non-time values agree, as do complete
calibration statistics. The v3 run also reproduces both original raw TSVs
above. The [integration evidence](../../../ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1641/README.md)
retains every before/after raw run, the failing native hotspot report,
source identities and the passing post-refactor reports. These integration
runs do not replace the historical timings or establish a new transfer gain.
