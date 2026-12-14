# Lean-inspired rule declarations

## Intent and approved approach

The user approved implementing the preceding design discussion: typed rule
parameters, operational hypotheses, a distinction between an equation and its
search use, readable calculation traces, and targeted exchange with the existing
Lean backend. Java remains the implementation language and the current rule,
assumption, rewrite-program and solver models remain authoritative.

An independent Java DSL with an explicit supported Lean-inspired subset is the
chosen approach. Implementing the DSL inside Lean would add a mandatory runtime;
copying only punctuation would leave the current conditions-as-metadata gap.

## User-facing contract

```text
namespace Algebra
@[simp]
rule cancel_self (x : Real) (hx : x != 0) :
  x / x = 1
  direction: forward
end Algebra
```

* Support Real and its Unicode spelling. Reject unsupported binder types rather
  than reinterpret natural subtraction or integer division as real arithmetic.
* Explicit parameters are pattern variables. Reject duplicate parameters,
  undeclared expression names, unbound replacement parameters and hypotheses
  that cannot be instantiated in a selected rewrite direction.
* Compile supported comparisons into existing typed assumption templates.
  Reject known-false concrete guards, discharge exact concrete guards, and
  retain unresolved symbolic guards on the resulting transformation.
* Combine declared guards with existing denominator-definedness inference.
* Legacy rule blocks remain readable. Known declaration annotations retain
  their meaning; executable conditions are compiled and unknown conditions
  produce an error, never a silently unconditional rule.
* Namespaces qualify declarations; relative file imports are deterministic,
  bounded, preserve diagnostics, and reject cycles and duplicate identities.
* Attributes select ordinary tags/roles. Direction and priority remain search
  metadata, distinct from the equation and its evidence status.
* A declaration or generated Lean artifact is not a checked proof. The DSL
  cannot grant itself verified status by adding a property or attribute.
* Calculation output records actual ordered transformations and their residual
  assumptions. Broken chains are errors and unresolved conditions stay visible.
* Lean export uses the shared solver IR/backend. Unsupported semantics are
  explicit errors. Checking remains the existing prover's responsibility.
* Existing import/export, CLI validation and Java consumers use the same
  compiler. Round trips preserve parameters and hypotheses.

## Additional user requirement: Java value ranges

The user explicitly requires value ranges in Java code. Provide a typed core
API for real intervals with exact rational endpoints, open/closed boundaries,
one-sided bounds and an unbounded interval. It must compile to the same
RequiredAssumptionTemplate contracts used by DSL hypotheses, so Java callers
do not construct DSL strings. Reject empty/reversed intervals; test endpoints,
singleton intervals, rational fractions and retained symbolic constraints.

## Scope decisions

The first supported scalar language is real arithmetic. Full dependent types,
arbitrary Lean source imports, user-programmable parser macros, and a second
typeclass/tactic interpreter are outside this change. Local rule-file imports
do not download or execute code. Extra function/binder syntax is added only
where an existing semantic representation supports it.

## Verification

Use the existing Java 25 Maven reactor and cached dependencies. Demonstrate
zero-denominator and negative-domain rejections, retained symbolic conditions,
AST/prepared/egraph boundaries, condition-sensitive inventory fingerprints,
parser/import diagnostics, lossless export and solver-obligation preservation.
Keep benchmark capability claims separate: this change has no measured ERBench
or Silverbox performance claim.
