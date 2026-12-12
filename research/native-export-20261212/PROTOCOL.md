# Native export and numerical formula qualification

## Frozen scope before execution

Base source: `5b4f5dc4e9d69b2a1fa6cc2e3f657bbd38e9dbe7`. The separate adapter
catalog correction `52b393290` changes only the accepted `dynamic-sparse`
provider name. No public or private benchmark observations are used here.

The production defect under investigation is that native predictors and their
display expressions can execute different floating-point operations. In
particular, the coupled dictionary evaluates `log1p(abs(x))` but previously
printed `log(1+abs(x))`. Small positive arguments disappear in the latter.

The planned correction preserves the native function name in the display and
uses the real identity `log(1+z) = asinh(z*(1/2+1/(2*(1+z))))` for the official
expression export only when the argument is explicitly `abs(...)`. This
identity holds for all nonnegative finite z and does not divide a tiny z or
square a large z. It must not be used for a general argument below -1.

## Predetermined controls

1. Compare the old expansion, corrected export and native `log1p(abs(x))`
   for both signs of zero, every binary exponent from -1074 through 1023,
   both signs of those powers, values around 1, and the maximum finite double.
   Retain every point. Require matching finite masks and relative error no
   larger than 2e-14 against the native reference on nonzero finite results.
2. Verify that arbitrary signed `log1p(x)` keeps its original real domain;
   the special nonnegative rewrite must not be selected. Negative-domain,
   zero-denominator and overflow examples remain visible.
3. Exercise real coupled-dictionary fits on constructed training arrays and
   check that an executing log1p operation is described by log1p, not log(1+x).
4. Export and restore a selected native program through the SDK CLI and
   Python bridge. Compare the original and restored predictions bitwise on
   constructed affine, cancellation, finite-guard, root, log1p and log-product
   cases, including signed zeros and nonfinite values (canonicalized NaNs).
   A missing native program must be reported, never synthesized from display.
5. Classify formula transport before judging it. Pure ordered formulas can
   retain their typed operations. Finite guards, denominator-ULP guards,
   signed log products and unavailable native function aliases must stay
   explicitly separate; no erased guard is an equivalence certificate.
6. Preserve ordinary selection, candidate order and existing historical
   outputs except the specifically corrected coupled log1p spelling. Native
   export and replay are opt-in. The original frozen benchmark evidence is
   neither modified nor reclassified.

All new controls are bounded and use no external target to choose a model.
The native replay receives only a stored program and input rows, never fitting
targets. Cross-validation and provider integration must retain their existing
information and budget boundaries. The elapsed cost of extra JVM replay is
real prediction overhead and is not removed from an eventual benchmark.

## Decision limits

Passing these checks establishes a concrete small-argument export correction
and faithful transport of supported native programs. It does not establish
identity of an external judge with every Java predictor, eliminate legitimate
formula singularities, identify a law from constant training data, or improve
an ERBench rank. The earlier `NOT_QUALIFIED` remains unchanged.

A future full comparison must freeze all method/configuration/source hashes,
new family membership and seeds before any fit. It must evaluate every case,
retain finite-mask and decision disagreements independently, and run the actual
author expression pipeline. Native transport cannot replace that external
formula gate. A report that leaves guarded or opaque models unverified cannot
claim full export qualification.
