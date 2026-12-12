# Frozen dynamic-dictionary development comparison

Protocol frozen before the first panel execution on 12 December 2026. This is
an explicitly small development panel, not a held-out benchmark qualification.
The additive, signed-product and exponential-additive mechanisms were already
used to develop unit controls; they are not independent validation families.

## Data and comparison

The executable specification is `DynamicSparseEquationStudyTest`. Nine fixed
families, two seeds (39017, 87121) and two observation-noise levels (0, 0.02 of
the clean training RMS) produce 36 paired cases. The ninth family has independent
Gaussian labels as a negative control. No noise seeds, formulas, budgets or
selection rules may be changed after viewing these results without a new
protocol/version and retention of this run.

Each case has 96 observed rows in [0.5, 1.5]^2. The existing library creates its
ordinary fitting, interior and edge validation folds. Providers receive only
fitting rows. Independent 128-row interpolation and 128-row extrapolation
samples ([1.6, 2.0]^2) are used solely after `discoverWithEvidence` returns.
External labels never control archive contents, dictionary growth, grants or
choice of the selected model.

All seven arms use the existing broad native reference profile with translated,
shared and nested coordinate laws. Arms are native alone, bidirectional alone,
fixed dictionary (zero growth rounds), dynamic dictionary (two growth rounds),
bidirectional then dynamic under FAIR, that order under INTERACTIVE, and the
reverse order under INTERACTIVE. The native profile runs in every arm; its work
is outside the optional-provider ledgers. This is not equal total CPU work to
the native-only arm.

Each non-native arm receives the same global ceiling: 32 optional fit attempts,
4 million fitting-node evaluations, 2 million generation-node evaluations,
255-node/18-depth expressions, at most 24 fitted parameters, four fitting
iterations, population 16, zero evolutionary generations and fixed seed 29221.
The dictionary has at most 96 rows, 256 columns, four sparse terms, 24 proposals,
two growth rounds (zero in the ablation), two million generation-node operations
and a separate 20-million-unit dimension-based linear-algebra reservation.
The bidirectional provider uses its standard local limits. FAIR splits shared
allowances; INTERACTIVE uses ordered remaining-work shares and a fitting-only
archive. Local dictionary linear-algebra reservations have distinct units and
are reported separately; they are not silently added to node-evaluation counts.

## Frozen outcomes

The selected model is `result.best()`, fixed by the library's existing validation
ranking before external scoring. Report both external NMSEs, their maximum,
numeric recovery at maximum NMSE <= 1e-10 and approximation at <= 0.01. Numeric
recovery does not prove symbolic identity. The best external score over all
returned models is an explicitly labeled oracle-coverage diagnostic and cannot
replace selected-model results. Keep every family, noise setting, failure and
negative transfer in the raw table. Do not select a winning arm by external
labels for deployment.

Report paired wins, ties and losses using the maximum external NMSE, flooring
both arms at 1e-10 and requiring a 1% relative improvement to call a win/loss.
Also report exact-recovery and 1%-NMSE transitions, returned model counts,
separate work ledgers, dictionary rounds/columns, validation prediction counts,
wall time and selected formula. Wall time is descriptive for this shared host,
not evidence of a general speed improvement. Strong baseline wins remain in
the table. The panel only assesses these frozen limits, domains and seeds.

## Reproduction

```sh
mvn -P'!product-reactor' -pl regelsuche-math-algorithms -am \
  -Dtest=DynamicSparseEquationStudyTest \
  -Dregelsuche.dynamic.study.output=/absolute/path/results.tsv \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

`source-sha256.txt` records the implementation, tests and protocol at freeze.
