# Product evidence and scientific claim boundaries

Assessment date: **13 December 2026**. For the maintained release/development
overview use [discovery-status.md](../discovery-status.md). This page maps
claims to their evidence; it does not replace the results or qualification
decisions of any experiment. Historical report links below are fixed to the
inspected source snapshot; each report retains its own evaluated revision.

## What each record establishes

| Record | Supported statement | Boundary |
| --- | --- | --- |
| [Standalone released examples](../../reproduction/software/) | Three API workflows have executable assertions against 0.5.5. Their receipt records whether a particular run passed. | Installation/API controls; no broad performance or independent adoption claim. |
| [Internal ERBench confirmation](https://github.com/carstenartur/Regelsuche/blob/4faea4f290b0d957e1b8fbeab8b09eb1dde7d996/docs/research/erbench/confirmation-20261212/completed/RESULTS.md) | 161/768 to 304/768 recovered cases in the retained paired comparison. | `NOT_QUALIFIED`; new extremes, nonfinite results and other gates remain in the denominator. This is not a new official submission result. |
| [Native/author follow-up](https://github.com/carstenartur/Regelsuche/blob/4faea4f290b0d957e1b8fbeab8b09eb1dde7d996/docs/research/erbench/native-author-followup-20261212/RESULTS.md) | Separate native and author-runtime accounting exposes timeouts and representation differences. | Native transport agreement does not prove equivalent behavior in the external author evaluator. |
| [Silverbox v2 report](https://github.com/carstenartur/Regelsuche/blob/4faea4f290b0d957e1b8fbeab8b09eb1dde7d996/docs/research/silverbox/technical-report-v2.md) | Retained errors improve over the reported v1 on all three segments under the documented protocol. | Physically motivated model, bounded comparison; submission and curator acceptance are different states. |
| [Silverbox submission record](https://github.com/carstenartur/Regelsuche/blob/4faea4f290b0d957e1b8fbeab8b09eb1dde7d996/docs/research/silverbox/submission-v2.md) | The update has its own prepared material and submission history. | The v1 report DOI does not automatically identify v2. |
| [Polynomial runtime comparison](https://github.com/carstenartur/Regelsuche/blob/4faea4f290b0d957e1b8fbeab8b09eb1dde7d996/docs/research/polynomial-runtime-2026-11-24/README.md) | Declared cases, supported fragment and separate operation/time/memory measures. | No general SymPy replacement or overall resource advantage follows. |
| [LODA PR 417](https://github.com/loda-lang/loda-programs/pull/417) | Two optimized sequence programs were accepted upstream. | Two concrete contributions, not SDK adoption across a user community. |
| [External evaluation protocol](../external-evaluation.md) | A new reviewer can run bounded tasks and retain an attributable receipt. | Participant results and external attestation are `NOT_COLLECTED` until someone actually performs them. |
| [Bounded software report](../../paper/software-paper.md) | Need, design, executable examples, related work and limits are assembled. | Draft; no journal submission, acceptance or human review is implied. |
| [Methods paper foundation](../../paper/README.md) | Existing claim registry and frozen artifact contracts remain available. | Pending methods-paper studies remain pending. |

## Evidence levels

1. **Implementation:** a capability exists in source at a named revision.
2. **Executable control:** specified behavior was observed with retained input,
   command and output, including negative cases.
3. **Comparative experiment:** a frozen protocol, baseline, complete denominator
   and resource accounting support a bounded comparison.
4. **External reproduction or acceptance:** another party ran the artifact or
   accepted a contribution, with an attributable record and stated scope.

These levels are different kinds of evidence, not an automatic promotion
ladder. A thousand unit tests do not become a comparative study. A successful
build of a benchmark framework does not become a solver score. An accepted
program does not establish a general theorem about the search algorithm.

## Conditions for stronger claims

An ERBench improvement needs a new source-bound evaluation after the execution
and export fixes, preserving all failures and frozen limits. Known-panel
diagnostics can explain defects; an independent fresh qualification is required
for a stronger generalization or entry decision. The historical qualification
cannot be changed by documentation edits.

A stronger product-usability claim needs observed first-use attempts with
installation time, help, failures and task completion recorded. Architectural
tests establish the dependency properties they inspect; an external expert
judgment still requires a reviewer. Software publication needs the author's
review and the selected venue's process. See the
[external protocol](../external-evaluation.md) for a concrete executable handoff.
