# Adaptive domain witness protocol

Declared before implementation and result execution on 10 December 2026.

## Hypothesis

When a typed formula's interval enclosure is inconclusive, interval-guided subdivision can find narrow undefined regions that 1024 fixed random probes miss. Only an actually evaluated nonfinite prediction is grounds for a new heuristic rejection. Failure to find a witness is not evidence that the whole domain is valid.

## Fixed mechanism panel

Use Java `Random(20261210)` to generate 64 offsets uniformly in `[0.1, 0.9]`, independently of the selector's `Random(41871)`. For each offset c, inspect the interval `[0, 1]` and four formulas: `sqrt((x-c)^2 - 1e-20)`, `1/(x-c)`, `sqrt((x-c)^2 + 1e-20)`, and `sqrt((x-c)^2)`. The first two have a representable nonfinite point at x=c; the latter two are valid controls. Add deterministic correlated-expression, multivariable, zero-width and extreme-range unit cases.

Compare detection by the old 1024 deterministic probes (including endpoints) and the bounded adaptive search. Record all 256 rows, the actual witness and its replayed value, checked method and elapsed time. No response targets or external benchmark scores guide this screen. These deliberately constructed cases test a mechanism; they do not estimate the prevalence of such failures in real datasets.

## Limits fixed in advance

256 examined boxes, maximum depth 64, same typed-tree depth and operation limits as existing interval screening. Preserve the existing selector's finite-probe baseline, near-exact NMSE threshold and tenfold validation-quality safeguard. Report any missed invalid region and any invalid witness on a valid control.

## Historical diagnostic declared after the mechanism run

The cached 34-case public ERBench panel from the previous adaptive study is available. After freezing the implementation, compare old and new guarded selection on exactly the same `shared` candidate ranking for each case. The driver receives training binaries only, saves both selected expressions and their input hashes, and external targets are opened only after this file is fixed. Count every case including abstentions. Report any changed selections, numerical hits, nonfinite predictions and errors; unchanged selections imply no new predictive gain on this historical panel. This is a retrospective diagnostic, not fresh validation. No parameter tuning follows it in this change.

## Research basis

The existing implementation already uses conservative interval arithmetic. The extension independently applies bounded counterexample search; it does not reproduce an SMT solver or claim a formal proof. Relevant prior primary work: Iwo Błądek and Krzysztof Krawiec, *Counterexample-Driven Genetic Programming for Symbolic Regression With Formal Constraints*, IEEE Transactions on Evolutionary Computation 27(5), 2023, [author manuscript](https://www.cs.put.poznan.pl/ibladek/publications/2023_IEEE_CDSR.pdf). Newer structure-uncertainty literature is reviewed separately; uncertainty bands are not substituted for this finite-domain check.
