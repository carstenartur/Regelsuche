# Task 3 review round 1: correction and evidence plan

Declared before the review measurements and before correcting the provider.
Original completed evidence is commit `6a3c3b7`; original provider source was
frozen at `d380af6`. All original protocol, raw rows, summary, archive and hashes
remain unchanged. This directory contains supplementary evidence only.

## R2: missing model-complexity evidence

First rerun the six existing comparison panels with production source identical
to `6a3c3b7`: projection development, boundaries, confirmation, stronger
references, and balanced development/historical. The three study drivers emit a
separate line for the actually selected model's `EquationModel.complexity()` and
`fittedParameterCount()`. The former is the selection metric, not a count inferred
from display text; the latter retains `-1` for an unspecified count. An absent
model is recorded as complexity zero, parameter count minus one and expression
`none`. No search, selection, scoring, old TSV schema or measured time interval
changes. Join supplementary rows by panel/family/seed/noise/arm and check the
expression plus every original non-time field against the retained evidence.
The original repeated confirmation/reference rows share these same identities.

## R1: structural eligibility before shortlisting

Reproduce the review case with 96 rows and three uniform independent coordinates
from `Random(723)`, `y=log(3+x0-.7*x1+.4*x2)`, one candidate, six parameters and
zero fitting iterations. Assert a returned proposal actually produces a common
fitter model under this budget. Also test that a three-coordinate sine fixture
with only five allowed parameters returns no proposals and is not reported as
`PROPOSED`.

Copy only `ScientificFormulaFit.java` exactly from
`b7d9fce376f0821e241ee30847292f06f8213cee`, committing this shared dependency
separately. The provider will reuse `ScientificFormulaFit.assessStructure` with
the full fitting context's row/column counts and common budget before a proposal
can consume a screening/shortlist slot. No separate parameter counter, altered
link search, new operators, changed budgets, fitted target template or default
change. Rejecting infeasible candidates is a post-review correction, distinct
from the original source freeze.

Commit the correction and regression tests before rerunning confirmation and
the stronger-reference panel twice. Keep all original seeds, families, budgets,
ranking, noise and external scoring. Retain corrected raw rows, complexity
sidecars, full times, counters, all changes against original results and exact
non-time replay checks. This is corrected-source requalification on exposed
data, not fresh independent evidence. Do not tune from these reruns.

## R3: explicit protocol deviation

The original protocol promised an omitted-input confirmation condition, but
the driver did not implement it. Family 8 supplies three causal inputs plus two
irrelevant inputs; it omits no required input. Its results test irrelevant
columns only. The missing-causal-input condition remains **unperformed and
unresolved**. This round documents that deviation and adds no retrospective
negative-control arm. The original protocol is preserved verbatim.

## Execution and integration boundaries

Use the existing Java 25 offline Maven wrapper and cached dependencies. No
SDK/POM/strategy-index edits or external mutations. Root owns the strict-test
helper include and overall integration. Run focused regressions plus the
existing fitter/recursive/provider tests and the specified studies. Retain full
logs, source hashes and an executable read-only evidence analysis. Append exact
commands, outcomes and commits to the root task report for scoped re-review.
