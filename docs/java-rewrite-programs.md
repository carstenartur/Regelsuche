# Java-internal rewrite programs

Status: implemented foundation

Regelsuche can express combinations of existing transformation engines as
immutable, typed Java programs. Their rule sources can come from Java or the
supported [rule-file DSL](rule-files.md). Program composition retains the
existing search and transformation contracts.

## Architecture

Ordinary primitive and proof-expandable transformations follow the existing
search boundary:

```text
existing rule, move and macro engines
                 │
                 ▼
       RewriteProgram.Source
                 │
                 ▼
       canonical RewriteProgram AST
                 │
                 ▼
       RewriteProgramInterpreter
          │                 │
          │                 └── structured RewriteTraceEvent stream
          ▼
 ProgrammedTransformationEngine
                 │
                 ▼
existing best-first, beam, A*, MCTS and other SearchStrategy implementations
```

Every ordinary source remains a `TransformationEngine`. Existing rules therefore
do not have to be rewritten before they can participate in a program. The
adapter returns ordinary `Transformation` instances, so search, telemetry,
replay and evidence code retain their existing contracts.

Verifier-backed exact-theory operations use a second, deliberately narrower
path:

```text
verifier-owned candidate evidence
                 │
                 ▼
   BudgetedTransformationSource
                 │
                 ▼
   RewriteProgram.BudgetedSource
                 │
                 ▼
 executeBudgetedSource(explicit mathematical work)
                 │
                 ▼
BudgetedTransformationSourceProgramExecution
```

This path does not convert an exact solver operation into a primitive
`Transformation`. It remains top-level-only until mathematical path budgets are
defined for every composition node.

## Ordinary example

```java
import static de.regelsuche.search.program.RewritePrograms.*;
import de.regelsuche.search.program.RewriteProgram;

RewriteProgram safeAlgebra = prune(
    prioritize(
        require(
            firstApplicable(
                source(macroEngine),
                sequence(
                    source(normalizationEngine),
                    source(factorizationEngine)
                ),
                source(ordinaryRuleEngine)
            ),
            "equivalence preserving by construction",
            equivalencePreserving()
        ),
        "estimated cost, then rule id",
        byEstimatedCostThenRule()
    ),
    40,
    "search profile candidate budget"
).named("bounded-safe-algebra");

RewriteTraceCollector trace = new RewriteTraceCollector();
TransformationEngine engine = new ProgrammedTransformationEngine(
    safeAlgebra,
    RewriteTraceLevel.FULL,
    trace
);

SearchProblem problem = existingProblemWith(engine);
List<SearchState> states = new BestFirstSearchStrategy().search(problem);
```

The program remains ordinary Java: refactoring, type checking, navigation,
breakpoints and tests work without a custom parser or editor plugin.

Methods and engine objects select behavior. The remaining strings are a root
identity and human-readable descriptions, not names looked up to select a
procedure. The overloads without IDs build an immutable `RewritePrograms.Draft`;
`named(...)` materializes the existing IR with deterministic child-position IDs.
Reusing one draft at two positions does not create duplicate IDs. Existing
explicit-ID overloads remain available for persisted plans and source locations.
See [Type-safe Java integration](type-safe-java-integration.md) for migration.

Rule ordering also accepts actual objects:

```java
var ordering = preferRules(normalizationRule, factorizationRule);
```

Those arguments are `RewriteRule` objects, including plugin and learned rules.
Duplicate or missing identities are rejected; unlisted candidates are retained.
Text imports can resolve IDs with `RuleRegistry.requireRule(...)` before choosing
an order. The legacy `preferRuleOrder(List<String>)` is only an unchecked wire-ID
boundary, not the preferred Java entry point.

## Exact value ranges and conditional Java rules

`RuleValueRange` describes a nonempty interval of real values with exact
`ExactRational` endpoints. Java callers attach it directly to a `PatternExpr`;
they do not need to construct DSL declarations or comparison strings.

The following complete Java 25 example uses only the core API. It permits
addition-of-zero rewrites when the bound expression lies in `[0, 1/3)` and
returns ordinary transformations with their residual assumptions:

```java
import de.regelsuche.ast.BinaryOperator;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.transform.AstRewriteTransformationEngine;
import de.regelsuche.transform.ConditionalPatternRewriteRule;
import de.regelsuche.transform.PatternExpr;
import de.regelsuche.transform.RewriteKind;
import de.regelsuche.transform.RuleValueRange;
import java.math.BigInteger;
import java.util.List;

public final class RangeRuleExample {
    public static void main(String[] args) {
        PatternExpr x = PatternExpr.var("x");
        ExactRational oneThird = new ExactRational(
            BigInteger.ONE, BigInteger.valueOf(3));
        RuleValueRange range = RuleValueRange.closedOpen(
            ExactRational.ZERO, oneThird);

        var rule = new ConditionalPatternRewriteRule(
            "example.bounded_add_zero",
            PatternExpr.op(BinaryOperator.ADD, x, PatternExpr.num(0)),
            x,
            range.requirements(x),
            RewriteKind.NORMALIZE,
            false, // mayIncreaseComplexity
            0,     // estimatedCostDelta
            false  // equivalencePreservingByConstruction: unverified declaration
        );
        var engine = new AstRewriteTransformationEngine(List.of(rule));

        var concrete = engine.transform("1 / 4 + 0").getFirst();
        System.out.println(concrete.transformedExpression()); // 1 / 4
        System.out.println(concrete.assumptions());           // []
        System.out.println(engine.transform("1 / 3 + 0").isEmpty()); // true

        var symbolic = engine.transform("a + 0").getFirst();
        System.out.println(symbolic.transformedExpression()); // a
        System.out.println(symbolic.assumptions());
        // Retains real membership and both bounds for a.
    }
}
```

Save the block as `RangeRuleExample.java` in a Java 25 project that depends on
`regelsuche-core`. Its `AstRewriteTransformationEngine` can also be supplied
to the ordinary `RewritePrograms.source(...)` factory used above.

| Factory | Real interval |
| --- | --- |
| `closed(lower, upper)` | `[lower, upper]` |
| `open(lower, upper)` | `(lower, upper)` |
| `closedOpen(lower, upper)` | `[lower, upper)` |
| `openClosed(lower, upper)` | `(lower, upper]` |
| `atLeast(lower)` | `[lower, +∞)` |
| `greaterThan(lower)` | `(lower, +∞)` |
| `atMost(upper)` | `(−∞, upper]` |
| `lessThan(upper)` | `(−∞, upper)` |
| `unbounded()` | all real values |

Every finite-bound factory accepts `ExactRational` or exact integral `long`
arguments. For example, `RuleValueRange.closedOpen(0, 10)` needs no rational
construction. `contains(ExactRational)` and `contains(long)` test membership
exactly. Null endpoints, reversed bounds and empty intervals are rejected;
`closed(a, a)` is a valid singleton. There is no floating-point endpoint
conversion.

`requirements(expression)` returns immutable, deduplicated
`RequiredAssumptionTemplate` values in domain/lower/upper order. The real-domain
requirement is present even for `unbounded()`. A finite lower bound constrains
`expression - lower`; a finite upper bound constrains `upper - expression`.
Closed boundaries require `NON_NEGATIVE`, and open boundaries require
`POSITIVE`. Compound patterns can be constrained in the same way.

`ConditionalPatternRewriteRule` merges those requirements with inferred
nonzero denominator conditions. Exact false guards reject an application;
exact true guards are discharged. Unresolved guards remain on the returned
`Transformation`, including through ordinary program composition. All target
and condition placeholders must be bound by the source in the chosen
direction. `RequiredAssumptionTemplate` also supports explicit integer or
natural predicates, which constrain values without changing the arithmetic
operators to integer division or natural subtraction.

The example deliberately uses the eight-argument constructor and an explicit
`false` construction-equivalence flag. That flag is execution metadata, not a
proof result. Setting it to `true` is the caller's responsibility and requires
an independently established equivalence under the complete conditions. The
four-argument convenience constructor sets that flag to `true`; it does not
prove the equation. Rule-file declarations use `false` and remain unverified.
Exact real/rational guards do not establish Java overflow or IEEE-754
floating-point equivalence.

## Exact-theory example

```java
RewriteProgram.BudgetedSource exactPlan = budgetedSource(
    "verified-finite-plan",
    verifiedFinitePolynomialCandidateSource
);

BudgetedTransformationSourceProgramExecution execution =
    new RewriteProgramInterpreter().executeBudgetedSource(
        exactPlan,
        sourceExpression,
        availableMathematicalWorkUnits
    );
```

Here the string is an explicit trace identity; the source object selects the
operation. The explicit-ID overload also retains the precise `BudgetedSource`
return type required by this entry point.

The result preserves `CANDIDATES`, `NO_MATCH` and `BUDGET_INCONCLUSIVE` as
separate states. Each successful candidate reports zero primitive rewrites and
one evidence-bound exact-theory step.

## Canonical nodes

| Node | Semantics |
|---|---|
| `Source` | Invoke one existing ordinary `TransformationEngine`. |
| `BudgetedSource` | Invoke one exact-theory source only through the explicit top-level budgeted entry. It cannot yet be composed. |
| `Choice` | Evaluate every ordinary alternative and form a deterministic union. |
| `FirstApplicable` | Evaluate ordinary alternatives in order and retain the first non-empty result. |
| `Sequence` | Feed every ordinary candidate of one step into the next step. Multi-step paths become explicit macro-like transformations. |
| `Repeat` | Apply an ordinary body for a bounded number of iterations and retain every endpoint between the declared minimum and maximum. |
| `Require` | Hard semantic filter. Rejected candidates cannot reach search. |
| `Prioritize` | Soft ordering only. It must not add or remove candidates. |
| `Prune` | Explicit candidate truncation. An execution that actually truncates candidates is marked incomplete. |

The distinction between `Require`, `Prioritize` and `Prune` is intentional.
Soundness conditions must not be disguised as heuristics, and a candidate
budget must remain visible as a completeness limitation.

`ProgrammedTransformationEngine` remains restricted to the ordinary path. The
ordinary interpreter recursively preflights the complete tree and rejects any
contained `BudgetedSource` before invoking an ordinary or exact source. This
prevents hidden unlimited work, budget resets and partial side effects before a
later unsupported node is encountered.

## Determinism and composed transformations

Primitive transformations are ordered deterministically by rule id, output,
application key and rewrite kind before program combinators inspect them.
Duplicate paths are removed by output plus the complete sequence of application
keys.

A one-step ordinary candidate is returned unchanged. A multi-step ordinary
candidate is converted to one explicit transformation whose metadata contains:

- the ordered primitive rule ids;
- the combined application key;
- the saturated sum of estimated cost deltas;
- the conjunction of construction-time equivalence guarantees;
- normalized assumptions;
- contributing rule-pack and license identifiers.

This preserves the existing search boundary while retaining enough information
for replay and evidence.

An exact-theory candidate instead remains bound to its complete
`ExactTheoryTransition`, including source, result, theory-step ID, evidence hash,
assumptions, mathematical work and application key. Its content-addressed
program projection and mechanical-work ledger are validated independently of
ordinary transformation provenance.

## Tracing and debugging

Tracing for ordinary programs is observational: `OFF`, `SUMMARY` and `FULL`
execute the same program and produce the same candidates.

`SUMMARY` emits node entry/exit, selected alternatives and real pruning. `FULL`
additionally emits source candidates, rejected candidates, skipped alternatives
and repeat iterations. Every event contains:

- a monotonically increasing sequence number;
- node id and node kind;
- optional source file, line and column;
- input and optional output expression;
- primitive rule ids;
- candidate count, completeness and explanatory detail.

`RewriteTraceCollector` is a thread-safe in-memory sink. Other sinks can stream
the same events to NDJSON, the Web Workbench or an IDE debugger.

The first implementation traces ordinary program execution and generated
transformations. Exact AST positions, matcher bindings and failed structural
matches remain the responsibility of position-aware rule engines and the AST
Rule Radar. A later adapter can attach those events beneath the corresponding
`Source` event without changing the program model.

The isolated v1 exact-theory entry retains its complete source execution and
work ledger rather than projecting it into the ordinary trace model. A future
compositional execution model must add typed exact-theory trace events without
claiming primitive rule applications.

## Java version

The repository targets Java 25 LTS. Records, sealed interfaces and exhaustive
pattern matching for `switch` provide the language mechanisms needed for the
program AST and interpreter. Java 25 also provides final `ScopedValue`, but the
interpreter continues to pass context and trace sinks explicitly. No preview
feature is used.

The rewrite-program format is independent of the concrete JDK patch level and
remains compatible across the repository's Java 25 toolchain, runtime-image and
reproduction contracts.

## Rule declarations and future textual program composition

The [rule-file DSL](rule-files.md) already compiles typed real parameters,
named hypotheses and legacy conditions into ordinary conditional rules through
`RuleFileCompiler`. It reuses the existing expression and assumption contracts.
It does not parse the complete `RewriteProgram` composition language shown on
this page.

A future textual program parser should target `RewriteProgram` and its
interpreter. Java factories and textual composition can then share one
semantic implementation, with source locations attached at the parsing
boundary.

A textual program language must preserve the distinction between ordinary and budgeted
sources. Until compositional path budgets are implemented, it must not allow a
`BudgetedSource` below `Choice`, `FirstApplicable`, `Sequence`, `Repeat` or the
other ordinary combinators.
