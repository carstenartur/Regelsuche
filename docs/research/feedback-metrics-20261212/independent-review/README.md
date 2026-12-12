# Independent RMSE boundary review, 2026-12-12

This directory preserves the independent 84-case review of the proposed
`RootMeanSquareError` helper. It contains no production change and no official
benchmark evaluation. The helper is copied verbatim and bound to SHA-256
`515d93d0c0fa2491d9226c97ee4693c40d2c17c8d715a9130110a3243ba7cb74`.
The associated review bindings are in `source-bindings.json`.

The cases are exactly those in the initial independent Python/JShell probe:
20 adjacent values around its overflow counterexample for each sample count
2, 3, 4 and 8, followed by the exact overflow midpoint, its immediate input
neighbors and a repeated maximum finite residual. This replay compiles the
pinned source afresh and uses a small Java main instead of JShell. It records
all input bits, raw Java output and a Decimal oracle with 1200 digits computed
from the exact binary-double values.

The original exact-bit assertion failed in **eight cases**, each by **one
ULP**. Four are exact finite midpoint cases in the high-precision fallback;
four are ordinary fast-path cases below that fallback's threshold. All 84
finite/Infinity classifications agree with the independent oracle. The
original counterexample and the exact overflow tie are handled correctly.
This is evidence for the reviewed overflow fix, **not a claim of general
correct rounding** or an exhaustive floating-point proof.

The first saved replay is in `run-01/`. Its `java-raw.stdout.tsv` has all 84
unaltered Java results. `results.json` contains the exact input hex values,
1200-digit oracle values and signed ULP differences. `review.txt` preserves
the eight exact-bit mismatches instead of suppressing them.

Reproduce with JDK 25; select a new output directory on every run:

```sh
python3 reproduce.py \
  --java-home /workspace/scratch/743c18c2db2f/math-reach.4xbJwv/jdk25 \
  --output run-02
```

The runner rejects a changed helper source and refuses to replace an existing
output directory. Java source compilation uses `-Xlint:all -Werror`.
