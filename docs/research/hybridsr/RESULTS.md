# Measured bidirectional comparison

The first run of the [predeclared protocol](PROTOCOL.md) completed on 11 December
2026 with Java 25 and Maven 3.9.16. All 72 rows are retained in [results.tsv](results.tsv).
Source files are bound by [source-manifest.sha256](source-manifest.sha256).
The starting main commit was `a8e5c76dda156efc530580a981d3a97019b64188`.

## Selected and available solutions

| Arm | Selected signal recovery | Available signal recovery | Provider preprocessing units, all 24 draws | Observed seconds, all 24 draws |
|---|---:|---:|---:|---:|
| native | 16/20 | 16/20 | 0 | 12.730 |
| forward | 16/20 | 16/20 | 5,770,458 | 11.645 |
| bidirectional | 20/20 | 20/20 | 7,346,943 | 11.714 |

A signal is recovered only when normalized squared error is at most `1e-10`
on both fresh interpolation and fresh extrapolation observations. No coefficients
are refitted to either external set. The bidirectional provider gains four of the
20 signal draws and loses none, a 20 percentage point increase on this targeted
panel. Both seeds of `EXP_RATIO_SHIFT` and `EXP_SINE_SHIFT` account for all gains.
The zero-backward-depth ablation gains no signal draw. All three arms retain
2/2 affine controls and recover 0/2 independent-noise controls.

The native ratio-plus-shift candidates were already close: their extrapolation
NMSEs were about `1.36e-9` and `7.91e-9`, above the fixed `1e-10` threshold. The
exponential-sine-plus-shift errors were about `9.34e-6` and `4.35e-6`. Bidirectional
reconstruction reduces both families to errors near binary64 rounding on the
external observations. This is numerical recovery, not an algebraic identity
proof or a global equality/domain certificate.

## Interpretation and limits

The comparison includes the existing nested-coordinate, shared-expression and
translated-response algorithms, rather than a deliberately weak linear baseline.
The optional common-fitter ceilings and the forward grammar are equal in the
forward-only and bidirectional arms. Bidirectional preprocessing consumes more
work: 7,346,943 measured units rather than 5,770,458 over the 24 draws. Native
preprocessing has no new-provider units; the native search itself is not free.

The timings come from one ordered local run with native first, forward second,
and bidirectional third for each draw. JVM warm-up, caching and concurrent work
are not controlled. The timing differences establish no speed advantage. Native
search, QR, normalization and hashing are not all charged as formula-node units;
those operations have explicit size limits. No equal CPU-time competitiveness
claim follows from the equal configured ceilings.

The ten signal families were chosen to test reversible paths and were exposed
while designing this capability. Their fresh measurement draws do not constitute
an unseen external benchmark. The panel is noise-free except for its independent
noise controls; it does not establish recovery in measurement noise. No SRBench,
LLM-SRBench or ERBench ranking is inferred, and the published HybridSR scores are
not assigned to this implementation. The provider remains an explicit option.

## Checks

Seven core tests and one SDK test passed before the panel. They verify reversible
branches, undefined input-dependent inverses, exponent underflow rejection,
independent extrapolation, shared fitting seeds, portable replay, deterministic
bounded output, invalid limits, context immutability, cancellation and retention
of the ordinary two holdouts. The study is a further passing Maven test, with
all three arms in one process. Production and test scientific sources compile
under the repository's strict Java compiler configuration.
