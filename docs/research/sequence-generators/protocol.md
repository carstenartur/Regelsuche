# Prospective transfer comparison for integer sequence discovery

The evaluator fixes this design before seeing any results from the Java generator search. The generator author receives only the input and result contract. Freeze both the cases and their source bytes before the first run. No answers, OEIS metadata, cues about the model family or previously scored cases reach any learner.

## Populations

Use OEIS Git revision `bad7b4f6390ba97a8a74ae5622c6dd7da5606216`. Keep the existing 15 official development entries and the single delayed Fibonacci counterexample as a separate regression result. For the new panel use the following four preselected groups plus a deterministic sample.

| Group | Entries |
| --- | --- |
| Digital and self-similar | A000120, A002487, A014577, A020985, A035263 |
| Partition and product | A000009, A000219, A000700, A000712, A000726 |
| Arithmetic sets | A001248, A001358, A005117, A030513, A046386 |
| Other recurrences and combinatorics | A000073, A000110, A000129, A000670, A000931 |

The named groups test transfer to different entries. Period doubling, Rudin–Shapiro and some integer divisor counts or product exponents were explored in the preliminary study. For a broader comparison also take the first 24 distinct A-numbers (excluding the above and earlier panel) obtained from the first four bytes (big-endian unsigned) of SHA-256 of the UTF-8 string `regelsuche-sequence-transfer-v1/{i}`, i starting at zero, modulo 20000 plus one. This sample is from the first 20000 IDs, not all OEIS. Keep missing, dead or short entries visible as ineligible; never replace them. Use the first 70 published %S/%T/%U numbers with the original %O offset, no b-files. Use anonymous case labels when fitting.

## Fit, prediction and comparisons

- Primary: first 14 observations, six-step rollout. Secondary: first 64, six-step rollout for entries that publish enough terms. Denominators and groups are reported separately. Each algorithm sees exactly the same named split as its comparators. Predictions are frozen before reading the answer file.
- Baseline: `discoverPolynomialRecurrence` on just the input values and true first index, order ≤2, degree in n ≤2, no parameter, 100 million work units and a 32768-bit limit. Use its one selected model without refitting on answers.
- Generator search: digit automata, Euler products and positive-integer filters; four trailing values for internal validation, 2000000 work units per generator family, 4096 magnitude bits. Preserve all compatible models and record their predictions. Primary combined policy keeps the baseline when it predicts all six terms, otherwise accepts only a common six-term forecast from the successfully forecasting generator models. Report number of distinct conflicting forecasts, budget stops and coverage. Count a complete wrong rollout as wrong even if its first five terms are correct.
- External recurrence comparator: use the actual Sage package ore_algebra.guess on the same values (shift relative to the start of the sequence), order ≤2 and polynomial degree ≤2, with its validation rules. A timeout or predictor singularity has its own reason. No training on partial holdouts. Pin the software revision. Time process startup separately where feasible and identify access to CPU/cache before quoting performance. Report wall time and peak resident memory for each complete process including runtime, as well as exact counts. Memory numbers are process totals.
- Controls: Keep the old delayed Fibonacci case. Generate 10000 pseudo-random bitstrings of length 20 with Python Random(20261206). Use getrandbits(1) per position in row order, fit 14 and predict six. Report false forecasts and abstentions, never mix these controls into the OEIS denominator.
- Publish inputs, answers, mapping, reference bytes' Git blob IDs, source-code revision, forecast outcomes and local Maven/Python commands. Changes to the protocol or implementation prompted by seeing evaluation results must be disclosed and kept out of the first measurement.
