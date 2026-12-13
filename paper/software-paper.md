# Regelsuche: inspectable symbolic search and checked computation plans for Java

**Software report draft, 13 December 2026.** Project author: Carsten Hammer
([software metadata](../CITATION.cff)). This report describes a bounded software
contribution and its executable examples. It has not been submitted to or
accepted by a journal. The broader [methods manuscript](manuscript.md) retains
its separate `FOUNDATION` status and pending claims.

## Summary

Regelsuche is an MIT-licensed Java platform for exploring symbolic
transformations, constructing computation plans and fitting explicit formulas
to numerical observations. Its central software concern is making the relation
between a proposed result and the evidence supporting that result accessible
to callers. A rewrite records its selected steps; a supported computation
optimization can be checked against its source; a numerical model carries
validation measures and distinct execution/export representations.

The software exposes libraries and SDK facades in addition to a workbench.
This report focuses on three published-API workflows: registering and replaying
a symbolic rule, independently checking a synthesized pair-reduction plan, and
finding a numerical formula from observations. The accompanying
[standalone Maven project](../reproduction/software/) depends on release
**0.5.5**, rather than on classes from a development checkout. Development fixes
made after that release do not become properties of the released artifact.

## Need and relation to existing software

A Java research application may need more than the final expression: which
transformation was applied, which arithmetic semantics were preserved, whether
the proposed plan was independently checked, and whether a formula exported to
another runtime still represents the fitted model. Regelsuche makes these
questions explicit at its symbolic-search and computation-plan boundaries.
The intended users are researchers constructing bounded symbolic experiments
and Java developers embedding checked mathematical transformations.

SymPy is a broad computer algebra system with a substantial Python ecosystem
and an extensible symbolic architecture [Meurer et al., 2017]. Regelsuche's
selected Java workflows do not establish equivalent coverage in integration,
solving, special functions, matrices or mathematical domains. For a general
computer-algebra task, SymPy remains a directly relevant established option.
PySR addresses numerical symbolic regression using an evolutionary search and
a Julia backend [Cranmer, 2023]. It is a relevant empirical baseline for formula
discovery; it is not an interchangeable implementation of Regelsuche's exact
source-plan verification contracts. The evidence below therefore supports
specific use cases, not a universal ranking of these packages.

## Design and verification boundaries

The Maven modules separate expression and mathematical infrastructure from
discovery/search services, SDK adapters and the application. SDK facades map
public inputs and budgets to shared implementations. The workbench is an
application consumer, so a supported mathematical capability need not require
launching the web interface. The [architecture description](../docs/architecture.md)
and [capability reference](../docs/mathematical-capabilities.md) document the
module responsibilities and their current limits.

For symbolic rewriting, a rule matches an expression and proposes a new one.
A retained step can be replayed and compared with its reported result. Replay
establishes execution consistency; it does not independently prove every
author-supplied rule valid. The first example exposes this distinction by
printing `proof=AUTHOR_SUPPLIED_IDENTITY` and rejecting a nonmatching input.

For exact pair reduction, the source describes an integer polynomial over
rows with indices `i < j`. Search normalizes the polynomial and constructs a
plan using row moments. The checker independently reconstructs the source
relationship; the evaluator consumes the checked plan. In the example,

\[
\sum_{i<j}(a_i-a_j)^2
  = n\sum_i a_i^2 - \left(\sum_i a_i\right)^2.
\]

The equality reduces a direct quadratic pair loop to a fixed number of
accumulators over the rows. The example uses exact integers. Its guarantee
does not authorize floating-point reassociation, Java counter changes, or
source transformations with unverified effects. Those obligations belong to
the source adapter. The supported fragment and the independent checker are
described in the [finite-series contract](../regelsuche-optimization-sdk/FINITE_SERIES.md).

For numerical discovery, candidate fitting, validation and model selection
are distinct from exact mathematical verification. The example supplies
observations only; a separately implemented generator evaluates three points
that did not enter fitting or selection. Small error on those points is a
numerical control, not a proof over all real inputs. Native evaluation,
archive serialization and an external symbolic expression also have different
contracts: algebraic simplification can change floating-point evaluation,
guards or singularities. The project keeps these representations explicit
instead of inferring interchangeability from a displayed formula.

## Executable validation

The standalone example project requires JDK 25 and Maven 3.9.9 or newer in
the 3.x line. `mvn verify` compiles with all Java warnings enabled and treated
as errors, then executes all three programs. It does not build the Regelsuche
reactor or install unpublished snapshots.

| Workflow | Positive control | Countercheck or scope control |
| --- | --- | --- |
| Rule plugin | Service loading and replay of `x + 0 -> x` | `x + 1` is rejected; plugin authorship is identified as the identity's source. |
| Checked pair reduction | Independent verification and result 54 for `[2,-1,5]` | A changed source is rejected; 364 small sequences agree with a direct pair loop; large integers remain exact. |
| Numerical discovery | 160 constructed observations of `-7.25*x2*sqrt(x0)/x1` | Internal validation accounting and finite errors are checked; three unused points must agree within `1e-10`. |

The [verification script](../reproduction/software/verify.py) retains the
Maven log, tool versions, input hashes, process status and observed assertions
in a machine-readable receipt. A failure remains a failed receipt. Automated
execution in project CI is additional reproducibility evidence; it does not
constitute an independent third-party study. The
[external evaluation protocol](../docs/external-evaluation.md) supplies a
separate record for such a study and for first-use observations.

These are API and installation controls. The 364 pair cases are not a runtime
benchmark; the single discovery family was selected to teach the API and is
not a randomly drawn test of general symbolic-regression performance.

## Research use and empirical limits

The repository retains larger source-bound experiments. Its
[evidence map](../docs/research/product-readiness.md) links those records and
keeps official results, internal comparisons and submission status distinct.
Two concrete optimized sequence programs were accepted in the external LODA
program repository in [pull request 417](https://github.com/loda-lang/loda-programs/pull/417).
That is evidence of two accepted program contributions; it is not evidence of
broad external adoption of the Java SDK.

The public ERBench record concerns an earlier submitted executable. A later
internal 768-case-per-arm comparison increased recovery from 161 to 304 cases,
but retained nonfinite/extreme-error and export/timeout concerns and the
decision `NOT_QUALIFIED`. Subsequent source fixes and small regression tests
do not retroactively qualify that experiment or create a new official score.
The Silverbox v2 technical report describes lower retained segment errors
than v1, with a physically motivated model and its own protocol. A submitted
update is not equivalent to curator acceptance. Neither result establishes
an unrestricted advantage over all competitors.

The reported polynomial comparison with SymPy is also limited to its declared
fragment. The supported cases, operation counts, wall time, CPU time and
memory must be read together. A local wall-time or expression-size gain cannot
justify a broad performance or feature-parity claim.

## Availability and maintenance

Source, tagged releases, issues and pull requests are public at
[carstenartur/Regelsuche](https://github.com/carstenartur/Regelsuche). Release
artifacts use the Maven group `io.github.carstenartur`; the example POM imports
the versioned BOM. [CONTRIBUTING.md](../CONTRIBUTING.md) explains contribution
and verification expectations, and [CITATION.cff](../CITATION.cff) provides
software citation metadata. Cite the actual release or immutable commit used
for an experiment, together with the corresponding evidence package.

The concise [entry documentation](../docs/start-here.md),
[tutorials](../docs/tutorials/README.md), API references and explanation pages
serve different reading tasks. Historical reports remain tied to their
original sources and protocols. Research conclusions change through new
evidence, rather than by updating a version string in an old report.

## Remaining evaluation and publication work

No independent participant results are asserted here. First-use usability,
independent artifact reproduction and external architectural assessment need
actual reviewers and retained observations. A journal submission additionally
needs the author's final review, venue-specific metadata, contribution and
tool-use disclosures, and editorial review. This draft and its automated
checks do not supply those human attestations. The broader methods paper must
complete its own registered empirical claims before promoting them.

## References

- Meurer, A. et al. (2017). *SymPy: symbolic computing in Python*.
  PeerJ Computer Science 3:e103. <https://doi.org/10.7717/peerj-cs.103>.
- Cranmer, M. (2023). *Interpretable Machine Learning for Science with PySR
  and SymbolicRegression.jl*. arXiv:2305.01582v3.
  <https://doi.org/10.48550/arXiv.2305.01582>.
- Hammer, C. (2026). *Regelsuche*. Release 0.5.5.
  <https://github.com/carstenartur/Regelsuche/releases/tag/v0.5.5>.

Machine-readable entries: [software-paper.bib](software-paper.bib).
