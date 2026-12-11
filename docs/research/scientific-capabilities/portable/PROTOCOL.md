# Portable dictionary qualification protocol

Frozen before production mutation on 2026-12-10, baseline main `53abf8c` through
planning commit `79b9b80`.

This is a numerical compatibility study, not a discovery-gain benchmark. The
standalone `PortableDictionaryNativeReplay` test-source program captures 36 rows:
one fixed-dictionary capture plus four sparse fits and four ordinary discovery
calls for each of 1, 2, 4 and 6 input dimensions. Each case uses 160 fit rows.
Targets cover polynomial interactions, atan/sign, harmonic/Gaussian terms and
independent random noise. All seeds, expressions and sizes are in the runner;
they do not change between baseline and modified code.

Each fingerprint includes ordered native expressions, family, complexity and
fitted-parameter counts, all 83 native predictions per model, and every ranking
score. Dictionary fingerprints also include the original fit-fold column values
and scales. Predictions use 64 new independent ordinary/extrapolation points and
19 repeated-coordinate special values: signed zeros, smallest subnormal/normal,
small and huge magnitudes, infinities and NaN. NaN payload/sign is canonicalized;
all other binary64 bits are preserved. No time value enters a fingerprint.

Record `baseline.tsv` before changing production sources, and `modified.tsv`
afterward using the identical runner. Require exact equality of every row. The
fixture is qualification evidence on the recorded Java runtime, not a universal
cross-platform bit guarantee for `Math` functions.

Permanent tests separately exercise direct, portable-round-trip and prepared-plan
execution, conservative domain screening, portability of every retained native
dictionary feature and delivery of typed fit-only seeds. They retain signed-zero
and nonfinite regression cases independently of the captured hashes.

Run the relevant existing tests and changed tests with Java 25/local Maven and
the existing strict production/test compile executions. Compile the standalone
replay source explicitly with `-Xlint:all -Werror` because it is a research runner,
not an ordinary `*Test` class. Record source hashes, commands and complete output.

No additional term, target template, default flag or ranking formula is planned.
The operator language and portable reuse become more capable; if enabled existing
typed-only options now see new seeds, that is an intentional capability change
and not covered by the ordinary-profile numerical parity claim.
