# Recursive search interaction after portable closure

## Decision

The observed loss is a real quality regression of an explicitly enabled, bounded
search policy. It is not evidence that native evaluation or the common fitter
became numerically incorrect. Retaining portable closure is defensible under the
current specification **only with the regression made explicit**, no claim of
unchanged optional-search results, and no default activation of recursive search.
There is no sufficiently justified one-line correction that guarantees the
historical success while using all newly portable seeds at the same work budget.

The cause is now supported by a one-case controlled diagnostic, rather than only
inferred from source inspection. Restoring the historical seed list while keeping
the current common fitter recovers the exact historical successful expression
and its recorded external errors. This restoration is a diagnostic ablation;
its historical expression list must not enter production.

## Source and existing evidence

Compared source: main `53abf8c` / historical composition worktree
`21caae2f713a53c6d9869579545f6763aa7a9888`, integrated source at `1f1e9b0`
(production freeze `fbe8472`). The pipeline and recursive implementation have no
diff against main. The common-fitter change extracts the existing structural
preparation without changing the optimization arithmetic.

Existing integrated reference evidence is in:

- `docs/research/scientific-capabilities/integration/projection-integrated.tsv`
- `docs/research/scientific-capabilities/composition/review-1/results/corrected-projection-references-run1.tsv`

All 72 changed non-time fields belong to the recursive arm; the stronger shared
and shared-plus-projection arms retain their reported results. The only previous
recursive threshold success, family 13 / seed 19009 / noise 1, changes:

| Measure | Historical | Integrated |
| --- | ---: | ---: |
| Selected interior NMSE | 0.0000151927826643 | 0.000925623146523 |
| Selected extended-box NMSE | 0.0000383655267556 | 0.00396528432930 |
| Best available max NMSE | 0.0000383655267556 | 0.00351640968056 |
| Recorded candidates across stages | 619 | 371 |
| Recorded refits | 363 | 124 |
| Common node evaluations | 19,999,999 | 19,999,999 |
| Termination | EVALUATION_LIMIT | EVALUATION_LIMIT |

The lost success is therefore not solely a final ranking problem: the earlier
accurate candidate is absent from the integrated candidate pool.

## Mechanism in the existing code

1. `EquationCandidatePipeline.seeds` (lines 40–46 at this source) reads every
   `EquationModel.archiveFormula`, sorts by operation count, removes identical
   trees and truncates to `min(256, 2 * maxPopulation)`. It neither ranks seeds by
   fit quality nor reserves an independent evolution budget.
2. Portable closure constructs `SparseAdditiveSearch` columns and
   `LinkedAdditiveSearch` models as real `ScientificFormula` trees. These models
   were already generated and fitted, but previously their opaque callbacks
   made `archiveFormula()` empty. They now participate in seed selection.
3. `RecursiveFormulaSearch.run` (lines 84–107) refits the entire seed list and
   input terminals before mutation. The initial survivors become mutation
   parents. Refits, survivor competition and all later mutations share the same
   work ledger. Generation quotas count candidates, not estimated fitting work.
4. More and different parents therefore change both the initial cost and the
   cost/trajectory of later mutations. Merely keeping every old seed does not
   preserve every old descendant under a finite budget.

The mutation unary array remains SIN/COS/TANH/EXP/LOG/SQRT/ABS. It does not iterate
`Op.values()`. Adding atan/sign is not a hidden expansion of that array.

## Small controlled diagnostic

No Maven qualification or full study panel was rerun. Two small standalone
probes were compiled with Java 25, `-Xlint:all -Werror`, against the existing
qualified classes. The probes and transcripts are in:

`/workspace/scratch/d2add24f6e2d-recovery/recursive-interaction-probe/`

`RecursiveSeedProbe` recreates only the exposed loss case, performs the unchanged
native discovery, captures the provider's fit-only seed snapshot and returns no
proposals. It runs once against each existing worktree. Both callbacks receive
108 fitting rows.

| Seed observation | Historical classes | Integrated classes |
| --- | ---: | ---: |
| Seeds | 22 | 64 |
| Structurally fit-eligible | 22 | 61 |
| Parameter-limit rejection | 0 | 3 |
| Historical seeds retained | 22 | 22 |

All 22 historical seeds remain in the integrated list. Forty-two newly portable
seeds enter; the first appears at index 10. Historical indices 10–21 move to
indices 14,15,16,18,23,24,25,26,27,28,29,30. Consequently **truncation did not delete
an old seed in this case**. The mechanism is additional work and changed
survivors, not missing seed coverage.

`RecursiveBudgetProbe` then uses the current classes in both arms. One arm passes
the complete 64-seed snapshot; the other filters it to the captured historical
22 expressions, preserving order. Both use the same fitting data and unchanged
standard budget. This is diagnostic information unavailable to a general
production policy.

| Recursive engine result | All current seeds | Historical seeds / current fitter |
| --- | ---: | ---: |
| Initial proposals (seeds + terminals) | 67 | 25 |
| Initial node evaluations | 2,576,988 | 568,188 |
| First mutation generation nodes | 17,423,011 | 5,982,597 |
| Generations reached | 1 | 3 |
| Engine proposals | 124 | 372 |
| Total nodes | 19,999,999 | 19,999,999 |
| Exact historical selected expression present | No | Yes |

With the historical seeds the current fitter reconstructs exactly the earlier
expression, with interior NMSE `1.5192782664292798e-5` and extended-box NMSE
`3.8365526755598995e-5`. The unfiltered run does not reconstruct that expression.
The diagnostic does not rerun final validation/ranking; it establishes restored
candidate generation. It is not an independent confirmation or a new
performance improvement.

`diagnostic-summary.json` records both saved result rows, seed-index mapping,
stage counters, the exact-model match and SHA256 hashes of probe source,
transcripts and the compared compiled classes. The two compile logs are empty
on success and both probe processes exit zero.

## Compatibility and architectural recommendation

**No violated native/default numerical contract was found.** The pipeline
returns immediately when recursive search and providers are absent. The native
before/after evidence separately preserves 338,142 prediction values, model
metadata and ranks. The standard configuration still leaves recursive search
disabled. The new providers continue to receive fit-only data and portable
formulas through the shared mathematical boundary.

The intended expansion of reusable structure is nevertheless behaviorally
observable to opt-in consumers. Publication must state that this can worsen a
bounded optional search, even though evaluation and default discovery are
preserved. The existing portable README already distinguishes numerical
compatibility from optional-search quality; it should now link this measured
negative result rather than merely say that an experiment is needed.

Do not remove portable trees, parse model labels, hardcode this case, or silently
increase the fixed evaluation budget to recover one exposed success. Such
changes would obscure the cause or invalidate the existing comparison.

A small common structural preflight before seed retention is generally sensible
and would avoid spending candidate slots on the three parameter-ineligible
seeds here. It **does not address the demonstrated main mechanism**: all their
fits already reject before observation evaluation, whereas the new feasible
seeds produce different expensive parents. It should not be advertised as a
fix for this regression without a separate result.

A serious follow-up is an explicit, budgeted seed/evolution policy: retain
simple seeds and structural diversity, account for fit work per lineage, and
reserve measured work for mutation instead of allowing initial parent quality
to determine the entire trajectory. Representation availability and search
priority should be separate concepts. If exact legacy-candidate preservation
is a requirement, it needs a separately budgeted legacy lane with explicit
source provenance and a separately costed extended lane. Combining their
candidate sets still does not mathematically guarantee that a validation-based
selector always picks the better external model.

Those are new search policies, requiring frozen unseen-family comparisons. The
current exposed case should be a regression/control, not the tuning target.
No production edit is recommended solely from this diagnosis. Retain the
portable architecture and successful opt-in providers, disclose this bounded
search regression, and classify seed/evolution scheduling as an unresolved
quality/cost issue with an executable next experiment.
