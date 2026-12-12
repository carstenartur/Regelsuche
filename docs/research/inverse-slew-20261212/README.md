# Joint inverse-control schedules: rates, derivatives and robustness

## Current result: additional rate-qualified schedules, with explicit costs

The final v3 path combines whole-chain projections with one bounded active-face
proposal. On **eight newly frozen analytic pairs**, it constructs six schedules
that satisfy both the declared slew limits and the independent RMS threshold;
the independent-knot baseline satisfies both in zero of eight. The baseline
tracks all eight trajectories accurately, but violates the new actuator-rate
requirement. This is a gain in satisfying an additional physical constraint,
not a claim that the original method has become a faster or more accurate
unconstrained fitter. Both arms receive exactly the same prescribed samples,
derivatives, forcing, initial state, box, reference and scales in each pair.

Two v3 cases still reach the fixed resource limit and remain in the denominator.
The six qualified refined RMS values range from `8.1690e-7` to `2.9322e-6`,
below the unchanged `1e-4` threshold. These are manufactured analytic controls,
not external competition results or measured devices. The seeded
[confirmation protocol](protocol-face-confirmation.md) was fixed before the
active-face implementation; all [sixteen raw rows](confirmation-v3.csv) remain.

The cost is substantial. Across the eight cases, declared construction work is
14,509 units for the baseline and 16,199,461 for v3, including both exhausted
four-million-unit attempts. The respective medians are 1,816 and 1,286,529.
These are heterogeneous declared units, **not comparable FLOPs or a CPU ratio**:
v3 includes PAVA work, Gram inner products and bounded QR column-pair updates.
Wall-clock entries are uncalibrated single-run diagnostics. Rate-constrained
design remains optional and does not replace the independent default.

| Fixed cohort and scoring contract | Independent: rate + accuracy | Coupled v1 | Whole-chain v2 | Final v3 |
| --- | ---: | ---: | ---: | ---: |
| Original six analytic cases, development comparison | 3/6 | 3/6 | 3/6 | 4/6 |
| Original six clean-difference cases | 3/6 | 3/6 | 3/6 | 3/6 |
| Each six-case noisy-difference cohort | 0/6 | 0/6 | 0/6 | 0/6 |
| Three cases frozen before v2 | 0/3 | not run | 0/3 | 2/3 development replay |
| Eight cases frozen before v3 | 0/8 | not run | not run | 6/8 |
| Two acoustic-scale simulated cases | 1/2 | 1/2 | 1/2 | 1/2 |

Earlier cohorts informed development and are not relabelled fresh confirmation.
The [v3 original-cohort replay](results-v3.csv), [three-case development replay](development-v3.csv),
[v2 original-cohort output](results-v2.csv) and [negative v2 confirmation](confirmation-v2.csv)
are all retained. No tolerance, accuracy threshold or construction-work cap
was raised to obtain the additional successes.

## Question and retained first result

The new optional schedule projector joins all control knots under box, affine
and physical slew constraints. The frozen paired panel asks whether this
produces additional independently accurate, rate-qualified trajectories under
the same supplied information and limits. It does not identify an unknown
system or reproduce the acoustic scattering experiment.

The first implementation **did not add a successful main-panel pair**: both
arms qualified on three of six analytic cases, while the coupled solver
correctly retained resource-limit outcomes on the other three. This negative
result remains unchanged in [results-v1.csv](results-v1.csv), with exact source
and artifact hashes in [manifest-v1.json](manifest-v1.json).

| Main data mode, six cases per arm | Independent: returned / rate+accuracy | Coupled v1: returned / rate+accuracy |
| --- | ---: | ---: |
| Analytic derivatives | 6 / 3 | 3 / 3 |
| Clean finite differences | 6 / 3 | 3 / 3 |
| Noisy finite differences, sigma 1e-4 | 0 / 0 | 0 / 0 |
| Noisy finite differences, sigma 1e-3 | 0 / 0 | 0 / 0 |

All twelve noisy cases per arm have a locally impossible affine row under
the declared box. Rate constraints cannot repair amplified second-derivative
noise. Clean finite differences meet the independent accuracy threshold in
four of six cases, versus six with consistent analytic derivatives; this is
an information comparison, not a learned denoising result. The coupled
resource limits are not claims of global infeasibility: the analytic fixtures
were manufactured from a known admissible schedule.

The constant acoustic-scale simulation qualifies in both arms. The variable
case is inaccurate and exceeds the declared slew limit with independent
construction; the coupled v1 method reaches its work limit. Both use a
manufactured lumped oscillator at acoustic time and displacement scales.
There are no measured devices, spatial propagation, delay model or hardware
commands. The 5% forcing mismatch produces main-case RMS values of about
0.0116–0.0397 among returned analytic schedules and about 3.6e-6 metres in the
constant acoustic-scale case. These exceed the respective target thresholds;
no robustness guarantee follows from nominal inverse construction.

## Fixed protocol and transparent correction

[protocol.md](protocol.md) was frozen before execution. The initial harness
stopped on the first refined rollout because 1025 observation points exceed
the unchanged `MultipleShooting.Segment` limit of 1024. No CSV was produced.
The retained [pre-outcome amendment](protocol-amendment-1.md) changes only the
second and mismatch grids to 1023 points; the first grid remains 513 and all
steps, thresholds, cases and budgets stay fixed. Production request refinement
now rejects grids beyond 1024 points before starting computation.

The complete original denominator is 48 main rows and four acoustic-scale
rows. Every failed schedule remains present with its status and blank rollout
fields. `max_affine_residual` on a failed design is the existing adapter's
completed-sample diagnostic, not a residual for an absent schedule.
`max_rate_excess` is positive adjacent control change minus rate times dt,
in control-increment units. Work counts are declared constraint evaluations,
forward attempts and RK4 steps; these have different costs and are not a
runtime ratio. `wall_nanos` is an uncalibrated single-run diagnostic.

## General follow-up motivated by the retained limit

Local pairwise projections on a long chain can propagate corrections slowly.
The separately frozen [block-projection confirmation protocol](protocol-block-confirmation.md)
introduced whole-chain monotone projections under the identical objective and
acceptance contract. This improved the general long-chain regression test but
did not add panel successes: the fresh three-case cohort remained 0/3 in v2.
The failure is retained, not omitted in favor of the later successful stage.

For every analytic fixture the generating damping and stiffness are explicit
linear functions inside the box and below the declared rates. They are never
provided to either construction arm. The [nineteen numerical witness checks](witnesses-v3.csv)
record zero box excess, zero rate excess and zero affine residual in the stated
binary64 evaluation, and accurate independent rollouts. Thus resource limits
on these analytic cases are numerical-search limitations, not evidence that
the requested rate contract is impossible. No such witness is asserted for
the noisy finite-difference inputs.

### General mathematical implementation

A complete upper or lower rate chain becomes a monotone cone after adding the
cumulative rate bounds and, for the upper chain, negating the control. Ordinary
pool-adjacent-violators projection, as described in Yeganova and Wilbur (2009),
[Section 2, DOI 10.1007/s10957-008-9477-0](https://doi.org/10.1007/s10957-008-9477-0),
handles each full chain. This is an independent implementation of ordinary
PAVA, not the paper's separate LPAV algorithm. Nonnegative edge multipliers
represent corrections as `A^T lambda`; their support is `lambda^T bounds`.
Prefix signs and the zero-sum normal condition are checked. Treating an
arbitrary vector as having finite support on an unbounded cone would be wrong.

After 64 outer cycles, problems with at most 256 scalar control coordinates
may make at most 128 bounded active-face proposals, using the existing
`CenteredLeastSquares` QR implementation. Face equations use `G = V V^T`,
`G c = b`, candidate `V^T c` and dual coefficients `-c`. Negative multipliers
release inequalities; a full-face dual blocking step can release a constraint
before introducing a violated one. Goldfarb and Idnani (1983),
[DOI 10.1007/BF02591962](https://doi.org/10.1007/BF02591962), provide dual
active-set background. This small, bounded proposal is Regelsuche's adaptation;
it does not implement their complete algorithm or factor-update machinery.
Cycling, rank dependence or exhausted proposals yield no candidate. The
original primal and numerical-duality checks still decide acceptance, and the
original iterative search retains its remaining budget if a proposal fails.

Dense proposals require a conservative cell reservation within the caller's
existing memory limit. When that memory is unavailable, the optional proposal
is skipped; the code does not increase the declared limit. Repeated faces,
projection cycles, floating-point failures and resource limits cannot become
an infeasibility certificate. Ill-conditioned Gram systems remain a limitation.

### What this does and does not establish

The shared source-to-derivative adapter prevents accidentally combining
unrelated analytic position, velocity and acceleration formulas. It does not
estimate derivatives from observations. The noise panel shows that raw second
differences can make every bounded affine problem locally impossible. Existing
weak-form identification and any fitted smoothing model need their own
information/validation contract before being offered as a remedy.

All recorded 5% forcing-mismatch checks remain outside the nominal accuracy
thresholds. Accepted nominal schedules are open-loop construction, not robust
feedback controllers. The variable acoustic-scale pilot still reaches the
construction limit despite its known feasible witness; no hardware integration
or acoustic scattering replication is claimed. Finite grid refinement exposes
some missed errors but provides no continuous error bound or global stability
proof. These limitations are preserved rather than hidden by changed gates.

## Reproduction

Tested with Temurin Java 25.0.5.1+2 and Maven 3.10.2. V1 was built from
`de6e0282afa4c461a2b4bb5057cb85a837e9ad97`; its driver and receipt are in
`8563291e`. Historical [v1 source snapshot](snapshot-v1.zip) and
[v2 source snapshot](snapshot-v2.zip) preserve the exact inspected bytes as
research data, accompanied by [v1](snapshot-v1-members.json) and
[v2](snapshot-v2-members.json) ZIP/member hashes. They contain no active copied
Java sources in the repository inventory. Extract only into an isolated
checkout of the stated base to replay the old stage.

The final source/protocol/output binding and independent replay check are in
[manifest-v3.json](manifest-v3.json). Run the current four opt-in study tests:

```sh
mvn -P'!product-reactor' -pl regelsuche-math-algorithms -am \
  -Dtest=InverseSlewStudyTest -Dregelsuche.inverse.slew.study=true \
  -Dregelsuche.inverse.slew.output=target/inverse-slew-replay.csv \
  -Dregelsuche.inverse.slew.confirmation.output=target/inverse-slew-development.csv \
  -Dregelsuche.inverse.slew.face.output=target/inverse-slew-confirmation.csv \
  -Dregelsuche.inverse.slew.witness.output=target/inverse-slew-witnesses.csv \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

The original opt-in test passed with all 52 rows. The final opt-in suite adds
the retained three-case development cohort, eight fresh pairs and nineteen
known feasibility witnesses. A separate replay reproduces every non-timing
field in the 74 comparison rows and all 19 witness rows exactly. The focused
implementation gate covers 44 tests in seven suites through the SDK; the four
opt-in study tests are separate. Checks include an independent active-set
oracle for 24 small convex quadratic programs applied to both the iterative
path and direct face proposals, 80 independent PAVA KKT checks,
derivative identities/domain failures, request-bound transport/replay,
resource/cancellation states and actual catalog/CLI composition. A finer
validation-grid negative control detects a deliberately inconsistent target
between coarse samples. Finite checks do not certify continuous error or
global stability. The historical six-case factor-52 forward-evaluation result
is a separate retained experiment and is not extended by this panel.

The genuine 65-knot, two-control SDK catalog case succeeds with only 64 outer
cycles and the same final trajectory gate, exercising the optional face path
through normal request transport. Insufficient-memory behavior, typed rejection
of foreign input axes and excessive derivative-tree depth, cancellation and
source-bound replay are covered. The independent external review additionally
compares 32 small QPs with SciPy SLSQP, including four executed face-proposal
paths; its source-bound receipt is retained separately by the integration review.
No external solver is a production dependency.
