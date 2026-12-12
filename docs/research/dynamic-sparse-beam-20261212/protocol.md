# Prospective correlated-support comparison

Frozen before running this new panel on 12 December 2026, after the first
dictionary panel and its separate diagnosis. It investigates the diagnosed
greedy-support bottleneck. Those earlier results remain unchanged under
`dynamic-sparse-20261212`, including original source snapshots. This is a new
targeted development experiment, not an independent competition benchmark.

## Mechanism and fixed alternatives

Compare native alone, the original one-path correlation heuristic, a one-wide
path with an eight-candidate shortlist ranked by actual QR refit error, and a
four-wide support beam with the same eight-candidate shortlist. Canonically
sorted support indices deduplicate permutation-equivalent trials. Fitting-only
residuals determine the shortlist; complete fitting-only QR loss determines
the retained supports. No external label, validation value or known target
formula enters provider selection. Every trial QR charges the same local
linear-algebra allowance before execution. Every emitted proposal uses the
same ordinary common fitter and validation.

The provider's old seven-argument Limits constructor and default name keep the
one-path mode. The beam is explicit in the typed canonical configuration. Its
legal maxima are 16 retained supports and 32 shortlisted extensions per
support/term. This panel fixes widths 1/1, 1/8 and 4/8 before inspecting outcomes.

## Data, budgets and selection

Six new fixed families are correlated affine, masked affine, correlated unary
sum, masked multiplicative powers, a composed exponential, and a shifted
multifrequency product as a negative class control. Exact definitions and input
correlations are in `DynamicSparseBeamStudyTest`. The masked affine mechanism
resembles the separate engineering control, so it is declared development data,
not an unseen family. Coefficients and domain differ from the original panel.

Two new seeds (111791,177127), noise levels 0/0.02 of training RMS, and growth
rounds 0/2 yield 48 cases for each of four arms, 192 searches total. The two
growth settings isolate support selection both without and with dictionary
growth. The two-term ceiling is intentional: it tests whether a bounded search
can retain the underlying sparse support in the presence of correlated proxies.
It is the same in all provider arms and is not an unlimited recovery claim.

Each search observes 96 rows from latent inputs independently uniform in
[-1.2,1.2]. Correlated/masked features are deterministic functions of those
latent inputs; the provider sees only the resulting three coordinates and
observations. Independent interpolation uses 128 rows in the same latent box;
extrapolation uses 128 rows with latent coordinates in [1.4,1.9]. External
targets are clean and scored only after discovery ends. Observed responses
receive independent Gaussian noise where enabled.

Use the same broad native reference as the original panel, including translated,
shared and nested coordinate laws. Do not weaken the native profile. The
global optional allowance is unchanged: 32 fit attempts, four million fitting
nodes, two million generation nodes, 255 nodes, depth 18, 24 parameters, four
fitting iterations, population 16, zero evolutionary generations, seed29221.
The dictionary has 96 rows, 256 columns, two sparse terms, 24 proposals and the
same two-million-node/twenty-million-linear-work ceilings for every arm.
Native work remains outside these optional ledgers.

Freeze `result.best()` before scoring. Report its maximum interpolation/
extrapolation NMSE, alongside explicitly labeled best raw-proposal, common-fit,
retained-provider and full-pool oracle errors. Recovery uses maximum NMSE
<=1e-10; approximation uses <=0.01. Count paired wins/ties/losses with errors
floored at 1e-10 and a 1% relative improvement threshold. Also retain proposals,
fit attempts/models, retained counts, separate work ledgers, QR trial counts,
wall time and selected formula. Include all negative effects and the frequency
control even when an arm fails. Do not modify the selector using these labels.

## Reproduction

```sh
mvn -P'!product-reactor' -pl regelsuche-math-algorithms -am \
  -Dtest=DynamicSparseBeamStudyTest \
  -Dregelsuche.dynamic.beam.output=/absolute/path/results.tsv \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

`source-sha256.txt` binds the implementation and protocol before the first run.
The base is the first provider implementation `e2abfcaa`; concurrent changes to
native formula portability are outside this frozen comparison.
