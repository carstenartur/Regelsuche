# Product readiness after the 13 December audit

## Requested outcome

Address the weaknesses identified in the product, architecture, documentation
and scientific audit of main `4faea4f290b0d957e1b8fbeab8b09eb1dde7d996`.
Deliver reviewable changes and retain a truthful distinction between source
changes, measured results, external acceptance and independent reproduction.

## Requirements

1. Provide a working static homepage at the existing GitHub Pages root, with
   accessible English and German entry paths and links to the existing demo.
2. Make README a short product entry. Preserve detailed research evidence in
   subject pages and retain important historical anchors where practical.
3. Give release, development, benchmark and submission status one maintained
   current overview. Published software is 0.5.5; development is 0.5.6-SNAPSHOT.
   Silverbox v2 has been submitted, but curator acceptance is unconfirmed.
4. Provide complete English first-use paths for symbolic exploration, equation
   discovery and checked Java computation plans. Use an actual published
   release. Validate commands and expected results, not just prose.
5. Remove the concrete application package cycles found in the audit. Separate
   WebWorkbenchServer routing/application composition into cohesive units while
   preserving HTTP contracts, authentication and asynchronous behavior.
6. Consolidate execution and result capabilities where the existing code
   supports it: cooperative deadline/cancellation, completed-candidate retention,
   immutable configuration and truthful export/transport availability. Avoid
   duplicate mathematical implementations in SDK or web adapters.
7. Diagnose the actual remaining execution/export failures before changing
   numerical policy. Changes must preserve the exported model's meaning. Do not
   clamp errors, remove failed cases, tune on held-out targets or relax existing
   success thresholds to obtain a favorable qualification.
8. Prepare a bounded software paper and a runnable external reproduction and
   first-use package based on retained evidence. Never fabricate participants,
   peer review, external attestations, DOI metadata or curator decisions.
9. Integrate with the active Maven authority migration (#1704), without
   creating a competing build path. Preserve the published v0.5.5 artifacts.
10. Use focused tests for behavioral changes, check public links and metadata,
    and review changes independently before publication as scoped PRs.

## External completion boundaries

An external person must perform an independent reproduction and usability
session; a curator must accept a competition entry; a journal decides peer
review. This work supplies concrete materials and accurate status for those
steps. Sending invitations or submissions requires explicit recipient/action
authorization. Publicity and universal solver superiority are outcomes that
cannot be guaranteed by implementation.

## Constraints

- Java 25; Maven 3.9.9 or newer in the 3.x line.
- Main remains a protected integration branch; use scoped feature branches.
- No changes to historical experiment outputs or published release tags.
- No changes to scientific pass thresholds, failure denominators or test splits.
- No claim of independent external review from automated project checks.
- Prefer existing APIs and examples; do not introduce new dependencies for a
  static entry page or for document generation without a concrete need.
- Honor AGENTS.md strategy-index and source-reference maintenance rules.
