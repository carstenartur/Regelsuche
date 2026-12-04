# General cross-domain discovery

## Authorized objective

Carsten asked to implement all promising approaches in the preceding assessment of
openai/math. The scope is observation and information synthesis (149/119), binary
signals (076), certified approximations (325), constrained sampling and topology
design (115/131/178), recursive families (229), potential-class decisions (090),
local spectral and compressed-state certificates (269/265), and more general
operator structure discovery (379). Existing implementations must be reused.

The requested result is general source-driven methods, independent certificates,
and reproducible comparisons on multiple inputs. Application names, example
hashes, preselected answers, or uncharged learning do not determine search output.

## Architecture and decisions

Extend the mathematical algorithms and typed optimization SDK in Java 25. Reuse
ExactRational, CertificateWork, IterationLimits, and existing independent checkers.
No additional runtime dependency is planned. Every search has work, retained-cell,
candidate, time and cancellation limits; a stop is not a mathematical negative.

Each new proof states the exact source, domain, assumptions and quantifiers. Finite
exhaustion can certify completeness only in its declared finite class. A family
certificate contains an algebraic induction or a checked convergent tail, rather
than extrapolating finite samples. Statements inspired by manuscripts do not
silently assume those manuscripts' strongest unverified claims.

Four isolated branches keep changes independently reviewable and below 10,000
added lines each. Their APIs share existing budget and arithmetic contracts, not
new mutable global state. Root integrates common documentation and strict compiler
includes after implementation. Maven commands must work from an ordinary checkout.

## Alternatives considered

Copying whole asymptotic manuscript algorithms would entail very large constants
and unimplemented analytic dependencies. More hand-crafted demonstrations would
not satisfy the request for general discovery. The chosen approach implements
useful general search/certificate contracts, including genuinely infinite families
where an explicit proof template is available, and records the remaining theorem
boundaries. This is the implementation decision following the user's authorization.

## Acceptance

- General inputs, explicit search classes, independent source-bound verification.
- Mutated-source and mutated-certificate rejection; budget stops remain open.
- At least two structurally different examples or an exhaustive independent small
  reference per capability; no examples embedded as production answers.
- Strict compilation for new production and test code; local Maven verification.
- SDK reachability and runnable external examples; method and comparison costs
  stated separately from any unmeasured runtime or asymptotic claim.
- Updated research strategy entries and capability documentation for each PR.

## Scientific boundaries

No claim to implement general quasipolynomial trace reconstruction, full strongly
polynomial LP, unrestricted #SAT speedups, arbitrary PEPS contraction in polynomial
time, or a full Laughlin/Haldane proof. New family checks prove their documented
mathematical contracts; applying a separate physical reconstruction theorem remains
explicitly conditional unless that bridge is itself verified.
