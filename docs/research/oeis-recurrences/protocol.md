# Preregistered OEIS prefix experiment

Frozen before fitting or scoring. Source: [OEIS Foundation's export](https://github.com/oeis/oeisdata/tree/bad7b4f6390ba97a8a74ae5622c6dd7da5606216), revision `bad7b4f6390ba97a8a74ae5622c6dd7da5606216`. Baseline Regelsuche revision `2d05c3144626765734687440f4ec2dc96627635c`.

**Question.** On deliberately varied public examples, can the same bounded SDK search infer low-order polynomial-coefficient recurrences from an integer prefix and forecast the entire unseen suffix? Selection is purposive; no population rate or novelty estimate is intended. Classes below describe selection, not ground truth for existence of a recurrence. Family names were known when designing the study; the SDK receives numbers only.

| Slot | Split | Source | Family |
|---|---|---|---|
| q11 | development | A000108 | Catalan numbers; known worked example |
| q03 | near control | A000984 | central binomial coefficients; related to Catalan by a linear factor |
| q17 | transfer | A001006 | Motzkin paths |
| q06 | transfer | A001850 | central Delannoy paths |
| q25 | transfer | A000085 | involutions |
| q09 | transfer | A000166 | derangements |
| q22 | transfer | A005258 | Apéry binomial sums for zeta(2) |
| q13 | transfer | A000172 | Franel binomial sums |
| q04 | transfer | A000142 | factorials |
| q20 | positive control | A000045 | Fibonacci, constant coefficients |
| q01 | positive control | A000330 | square pyramidal numbers, polynomial in the index |
| q15 | challenge | A001181 | Baxter permutations |
| q08 | negative expectation | A000040 | primes |
| q24 | negative expectation | A000041 | partition numbers |
| q12 | negative expectation | A010060 | Thue–Morse |
| q19 | adversarial control | synthetic | Fibonacci prefix and next two terms, then add one to each remaining term |

Use the first 14 terms starting at the first official offset from field %O and forecast the next six in one unassisted rollout. Use %S/%T/%U in the pinned export, supplemented by a revision-matched b-file only if fewer than 20 terms are available. If unavailable, report a missing observation without substitution. Do not use formulas, entry names, IDs, relatives, held-out values, or external search during discovery. A000217 and the A135311 research family are excluded. Related families remain grouped for interpretation (lattice paths; permutation counts; binomial sums); seven transfer entries provide seven examples, not seven independent random draws. The adversarial control and ordinary Fibonacci intentionally share a prefix and test non-identifiability.

For each anonymous prefix, fit each arm once. (1) Existing constant-coefficient recurrence finder, maximum order four (a stronger order ceiling than the tested new search). (2) Exact finite differences, stop at first constant row through degree four. (3) New public SDK, maximum order two, index degree two, parameter degree zero, parameter zero, 100,000,000 work units and 32,768 bits as the arithmetic ceiling. No holdout-guided selection, per-entry retuning, learning from earlier cases or fallback after seeing answers. All arms receive the same data. Freeze the predicted values and model descriptors for every arm before opening the answer resource. Record per-arm work for the new SDK; units are implementation specific. Report EXACT (6/6 in sequence), WRONG (complete forecast with at least one wrong term), ABSTAIN (no complete forecast) and missing source rows separately. A wrong declaration on a negative/control is a false positive. Report numerator and denominator by split and the first error, including the number of initial correct steps. A finite exact forecast establishes the measured suffix only.
