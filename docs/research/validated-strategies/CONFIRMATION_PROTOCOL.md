# Log reconstruction versus the existing inverse-response search

Declared after reading calculus panel A, before scoring this panel B. Panel A
is retained unchanged. No provider grammar, ranking, integration rule, noise
setting or search limit is tuned for this follow-up.

## Reason for the extra comparison

Panel A's only additional clean recoveries were the two exp-quadratic draws,
found by both logarithmic methods. Regelsuche already has an opt-in
`withOuterFunctions()` path that fits inverse response links. A gain over the
standard profile alone therefore does not establish a useful new capability.
This confirmation compares against that existing path on new function families
and newly declared observations. It can veto production adoption of a redundant
provider. The derivative logarithmic arm already had the same clean coverage
and an additional noise loss in panel A; the derivative-free log-integral arm
is the candidate assessed here.

## Four unchanged methods

- `baseline`: standard profile, no optional provider.
- `existing_outer`: standard profile plus `withOuterFunctions()`; its existing
  default forward-search bound is used unchanged.
- `log_integral`: panel A's exact scalar logarithmic-integral provider and limits.
- `existing_plus_log`: existing_outer plus that same log-integral provider.

Every method receives the same observations and ordinary fit/interior/edge
split. The provider retains the2M inner/2M outer ceilings, all other finite
settings and seed6817 from A. The existing outer-function algorithm has its
own bounded dictionary/term search; its cost is not secretly included in the
provider-node counter. Report full call time and the available separate work
counters; this is not an equal-flop claim. No new selector is introduced.

## Fresh data, fixed before scores

Seeds4457 and10007, 96 observed abscissae in[0.4,2.4]. First seed: uniform grid;
second: bounded interior jitter of0.35 spacings, retained endpoints. As in A,
use separate input, observation-noise and control-noise RNG streams. Each
deterministic family has noise0 and Gaussian noise0.02 times its clean sample
standard deviation. Noise controls are independently sampled once per seed.

| Family | Response |
|---|---|
| exponential_cubic | 0.9*exp(0.11*x^3-0.27*x) |
| exponential_sine_linear | 1.2*exp(0.22*sin(0.8*x)+0.18*x) |
| positive_power_exponential | 0.75*x^1.6*exp(-0.28*x) |
| negative_exponential_quadratic | -1.3*exp(-0.12*x^2+0.16*x) |
| exponential_quadratic_sine | 1.1*exp(0.18*x^2+0.12*sin(x)) |
| exponential_root_linear | 0.6*exp(0.3*sqrt(x)+0.11*x) |
| exponential_control | 0.7*exp(-0.4*x) |
| noise_control | independent standard Gaussian noise |

This gives30 cases and120 method runs. External interpolation:201 interior
midpoints in[0.4,2.4]. External extrapolation:100 midpoints in[0.2,0.4] and101
in[2.4,3.2]. External labels are clean except independent noise controls.
Noise RNG salts match panel A but the seeds, domains and families are new.
Warm up each of these four methods once on the exponential control, seed1999.
Rotate method order by case index. The test property is
`-Dcalculus.study=true -Dcalculus.panel=confirmation`.

## Assessment

Record the same original-value errors, single-candidate oracle, finite counts,
selection alternatives, cost counters and time as A. A clean recovery needs
both external NMSEs<=1e-8; noisy prediction threshold<=1e-3 is secondary.
Material comparisons use the same factor-two criterion. Preserve all rows and
repeat unchanged; no tuning follows.

Adoption requires additional usefulness beyond the existing optional path or
a demonstrated bounded-cost/portability benefit that is stated separately.
If the existing path provides the same or better results more simply, keep
the new provider as a reproducible research prototype and expose only useful
reusable primitives. Broad competition superiority remains untested.
