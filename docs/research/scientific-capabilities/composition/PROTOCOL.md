# Compositional candidates: frozen investigation protocol

Declared 2026-12-10 before implementation and scoring, base main `53abf8c`.
This is a constructed mechanism study, not a competition ranking. Target
expressions are used only by the data generator and external scorer.

## Questions and named components

1. A research-only `BalancedFormulaResearch` compares the current recursive
   schedule with independent operator/subtree scheduling, with and without
   inheritance of fitted parameter values. It reuses `ScientificFormulaFit`;
   no separate fitter, protected operator, target template or public record change.
2. `ProjectedResponseCandidates` estimates local linear gradients from fitting
   observations, forms their outer products and proposes short elementary links
   of the resulting directions. This tests single-index structure discovery
   beyond the current two-coordinate composed path. It implements the existing
   fitting-only provider and cannot access validation labels.

The development variants may be revised, but every revision and negative result
is retained. Before confirmation, source and the selected mode are frozen in a
commit; confirmation results cannot tune that source. An approach is exposed as
an optional production provider only if repeated useful gains occur on more than
one structural family. Existing defaults stay unchanged.

## Work and architecture

Java 25, local Maven, cached dependencies, strict existing compiler executions.
Shared fitting limits per call: 768 candidates, 63 nodes, depth 12, 12 parameters,
20 iterations, 20,000,000 AST-node evaluations, population 32, six generations,
seed 4721. The ordinary portfolio is identical in compared arms. The provider
has independent bounded preprocessing: at most 64 sampled rows, 32 neighbors,
two gradient directions, 512 screened proposals and 2,000,000 node evaluations.
At most 32 proposals reach the common fitter. These extra costs are measured and
reported, never hidden inside an equal-AST-budget claim. Cancellation and zero
common allowance stop preprocessing. All results retain full wall time,
candidate/refit/node counters and preprocessing diagnostics.

## Development and controls

Seeds 12011 and 12037; 144 observations and separate 256-row interpolation and
256-row extrapolation sets. Standard independent coordinates are uniform in
[-1,1]; extrapolation uses [-1.4,1.4]. Nonlinear signal families:

- `weighted_sine3`: `0.4+1.3*sin(1.7a-0.8b+0.6c+0.2)`.
- `weighted_cosine4`: `-0.2+0.9*cos(1.1a+0.7b-0.4c+0.5d)`.
- `weighted_tanh5`: `0.3+1.4*tanh(0.8a-0.6b+0.4c+0.9d-0.3e)`.
- `exp_sine3`: `0.2+1.1*exp(sin(1.2a-0.5b+0.7c))`.
- `root_affine4`: `-0.3+1.7*sqrt(3+0.8a-0.5b+0.4c+0.3d)`.
- `log_affine3`: `0.5+1.2*log(3+0.9a-0.7b+0.5c)`.

Controls: affine response, independent Gaussian noise, duplicated/correlated
columns, an irrelevant fifth input, scaled/translated axes, and a logarithmic
law finite on observed rows but undefined on part of the extrapolation set.
The original six-family recursive panel and seeds 1949/3911/7177 are historical
regression data, not fresh evidence. Known-structure fits, where useful, are
diagnostic-only and cannot count as discoveries.

## Confirmation, fixed before results

Seeds 19001 and 19009. New structural combinations use:

- `sqrt_tanh3`: `0.1+1.6*sqrt(2+tanh(1.1a-0.7b+0.4c))`.
- `exp_cosine4`: `-0.4+1.2*exp(cos(0.9a-0.6b+0.8c+0.3d))`.
- `log_cosh5`: `0.3+0.8*log(2+cos(0.5a-0.4b+0.7c+0.6d-0.3e))`.
- `sine_root3`: `-0.1+1.3*sin(sqrt(4+0.6a-0.5b+0.8c))`.

Same row counts and intervals; also affine/noise controls and one omitted-input
condition. Final candidate source is frozen before this panel is first scored.
Signals are evaluated both clean and with independent Gaussian observation noise
of standard deviation 0.01 times the clean observation standard deviation.
External target values remain noiseless. Seeds alone do not constitute new
structural families.

## Scoring and adoption

Primary recovery: maximum of interpolation and extrapolation NMSE <= 1e-3;
also report <= 1e-8, continuous errors and oracle coverage. Nonfinite predictions
are failures. Oracle coverage is evaluated only after selection and never guides
the algorithm. The chosen model is the ordinary discovery result. All wins,
losses, controls, invalid domains and termination reasons remain in raw TSVs.
Arms run in alternating order; timings on the shared machine are descriptive.
Repeat frozen confirmation and verify all non-time fields deterministically.

## Primary literature

- Kommenda et al., parameter identification and start-value sensitivity:
  https://link.springer.com/article/10.1007/s10710-019-09371-3
- Xia et al., local linear gradients and outer-product dimension reduction:
  https://www.stat.purdue.edu/~yuzhu/stat598m3/Papers/AdaptiveEstimation.pdf
- Udrescu et al., gradient signatures of graph modularity:
  https://proceedings.neurips.cc/paper_files/paper/2020/file/33a854e247155d590883b93bca53848a-Paper.pdf
- Dick, interval-aware variation (a motivation, not an implemented interval proof):
  https://arxiv.org/abs/1704.04998
- Zhu et al. (2026), AGOP representation recovery for multi-index polynomials:
  https://arxiv.org/abs/2605.15082

The implementation is a bounded local-linear proposal method, not a replication
of MAVE, AI Feynman, or the kernel-ridge theorem.

## Boundary elaboration before their first run

The declared units/correlated/constant-column controls use development seeds:
`scaled_axes` keeps the target `.4+1.3*sin(.7a-.4b+.3c+.2)` but supplies
`(1e6+100a, 1e-4b, 20+.01c)`; `duplicate_axis` adds a fourth copy of `a`
to weighted_sine3; `constant_axis` uses `.2+.9*cos(1.2a-.8b)` and a third
column fixed at seven. These are engineering boundary diagnoses, not fresh
confirmation structures. The research recursive comparison captures the exact
fit-only seed context once, invokes each bounded search once and uses the
existing `ModelValidation.rank` and comparator on the same folds. It does not
fit already-fitted models a second time. Base portfolio and extra search times
are reported separately; the shared base is measured once per data draw.
