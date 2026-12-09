# Disclosed scorer correction before the final holdout

This page records the superseded **v1** run and the corrections made before the
primary **v2** freeze. The [current report](README.md) identifies the primary source
and reports the replacement experiment. The original v1 evidence is retained unscored.

The solver and original harness remain frozen at
`cb38d23b3a47fbbc7046c22624b262dd8cbd164b`. The original build/source manifest,
fitted choices, ordered portfolios, diagnostics and native prediction vectors
are not replaced. This correction runs from a separate checkout based on that
exact commit. The final 34 public draws had not been generated when the
correction was reviewed.

That initial run was subsequently superseded without a completed real score
table. Required CI structural refactors and these scorer corrections must be
present in the source used for the primary comparison. The retained initial
fits/native artifacts are explicitly unscored evidence; the rerun ledger records
the replacement source freeze and uses the same registered inputs. The fresh
panel remains unopened until the replacement source and equivalence gates pass.

## Why scoring stopped

The original control scoring invocation exited with a Python `TypeError` before
writing complete score tables. Both the noise branch and the existing imported
symbolic helper construct a result dictionary with an explicit `diagnostic`
field. The new fit rows already contain a fit diagnostic, causing a duplicate
keyword argument. The adapter now passes a copy without that field to either
scoring branch and retains its unchanged value separately as `fit_diagnostic`.
The imported organizer wrapper and its mathematical criteria are unchanged.

Independent review also reproduced an arithmetic error using only constructed
values: NumPy's binary64 median of two finite training responses `1e308` can
overflow before the original code widens the subtraction. An infinite response
scale then hides a large error. The corrected scorer widens the training values
before computing their median. The registered scale, strict tolerance and extreme
threshold are unchanged. Authoritative selected RMSE and extreme outcomes use
the retained Java prediction vectors with this corrected calculation.

The frozen Java per-candidate `scaled_rmse` remains an auxiliary field. Its
binary64 response-scale subtraction can overflow for extreme finite training
values. It is not consumed for authoritative selected RMSE/extreme outcomes or
candidate availability. Availability uses the separately computed native strict
tolerance outcome. No frozen Java source, class or numerical prediction changed.

## Separate provenance and complete evidence

When a scorer is corrected after a source freeze, `scorer-correction.json` records the original and
corrected evaluator hashes, original frozen source identity, correction commit,
reason and original failed log. Its file map includes both evaluator versions,
the corrected packer, regression tests and the exact patch. The executing
evaluator checks its own hash against this record; the original source freeze is
still verified independently. The final evidence archive includes and verifies
all these files.

When the corrected scorer is already part of a new source freeze, no post-freeze
correction record is needed. The input manifest binds the actual evaluator,
packer, study helper and the unchanged historical scoring, expression, matrix and
preparation helpers to that source freeze. Every differing runtime source requires
a matching file in a reviewed correction record. The executing runtime must match
the input manifest; portable verification checks the same source bindings.

The independent `scoring-inputs.json` binds the fit freeze, native freeze and any
applicable correction record to the exact external matrix hashes and the scoring manifest.
It also retains any `failed/**` partial outputs and `logs/**` worker evidence,
without modifying the original fit freeze. Input and native file sets are checked
before and after scoring. Portable archives retain the full scoring manifest and
the matrix hashes; matrices remain regenerable from the pinned public source.

Capture timing is stated explicitly. For the controls, external hashes were first
captured after native replay and the original scoring abort, before the corrected
scoring attempt. They are not represented as a pre-native freeze. Each later
panel records its actual capture phase and UTC time. No fitting process receives
these scoring inputs.

`availability_complete` means that no retained candidate lacks native
reconstruction. It must be read with `fit_status`; an empty failed fit is not a
successful complete search. The actual-main equivalence gate compares choices
and entire ordered expression/family portfolios. It does not claim bit-identical
native predictions between the two separate baseline runs.

## Commands

After completing native evaluation and installing any applicable post-freeze correction provenance:

```bash
python docs/research/adaptive-erbench/pack.py freeze-inputs PANEL UPSTREAM \
  --phase after-native-before-corrected-symbolic-scoring
python docs/research/adaptive-erbench/evaluate.py UPSTREAM PANEL --workers 3
python docs/research/adaptive-erbench/pack.py create PANEL PANEL.tar.xz
python docs/research/adaptive-erbench/pack.py verify PANEL.tar.xz
```

Constructed regressions and integrity checks run with
`python -m unittest test_evidence test_scorer` from this directory. They cover
both diagnostic branches, the finite `1e308` overflow example, changed external
matrices, unlisted native evidence, missing archive manifests and correction
hash/source bindings. These tests contain no final ERBench labels.
