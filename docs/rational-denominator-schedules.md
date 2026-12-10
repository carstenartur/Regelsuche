# Checked common polynomial denominators

`RationalDenominatorSdk` acquires and executes a shared inversion plan for two
monic univariate denominators that are the square and cube of the same
polynomial. The mathematical implementation is in
`de.regelsuche.math.algorithms.polynomial.RationalDenominatorSearch`.

The source coefficients and runtime arithmetic belong to
`(Z/mZ)[u]/(u^2 + 1)` for an explicit integer `m > 1`. A coefficient is the
immutable pair `real + imaginary*u`. Real polynomials use zero imaginary
components. Arrays contain ascending coefficients and a literal leading one.
This carries both ordinary Horner coefficient arrays and quadratic-extension
arrays without converting their integers to floating point.

## Acquisition and exact proof

For source denominators `A` and `B`, acquisition reuses
`RationalDenominatorReduction.discover`. Its monic division proposes `H=B/A`
and checks the polynomial identities `A=H^2` and `B=H^3`.

The final verifier calls `RationalDenominatorReduction.verify` with the
original coefficient arrays and modulus. This reconstructs the square and
cube directly from the candidate base. The verifier then replays the execution
schedule as integer exponents of `H(x)`. Proposal construction and final replay
share one work, storage, time and cancellation budget.

`RationalDenominatorPlan` is an externally constructible candidate. Its source
record binds the exact arrays and modulus. A replay against a different source
returns `SOURCE_MISMATCH`. Only a successful replay creates
`RationalDenominatorSearch.Verified`, whose constructor is private. The source,
base coefficients, instruction list and output list are immutable.

Every scalar in the source modulus, both source coefficient arrays, the
retained candidate source, the common base and the evaluation point must
have the exact runtime class `BigInteger`. A subclass returns
`UNSUPPORTED_INTEGER_TYPE` with no verified plan or execution output, before
any overridable numeric method or source equality comparison can use it.
Checking a separately supplied candidate source matters even when it compares
equal to the expected source: execution retains that candidate source.

The regression includes a concrete rejected forgery: a `BigInteger` subclass
stores `3` but overrides `mod(...)` to return `2`. Without the type check,
canonicalization could prove the base `H=x+2`, while later Horner evaluation
used the stored `3` and computed `H=x+3`. At `x=1` modulo `11`, this produced
the successful but incorrect reciprocal pair `[9,5]` instead of `[5,9]`.
The exact-class boundary prevents both this inconsistent arithmetic and
numeric subclasses whose apparent value changes after verification.

The standard acquired schedule is available through
`verified.certificate().steps()` and `.outputs()`.

| Slot | Operation | Exponent of H(x) |
| --- | --- | --- |
| 0 | Evaluate the retained base polynomial by Horner | 1 |
| 1 | `Invert(0)` | -1 |
| 2 | `Square(1)` | -2 |
| 3 | `Multiply(1, 2)` | -3 |

The outputs are slots `[2,3]`, in the same order as the square and cube source
denominators. The independent replay also accepts different valid schedules
with one inversion. Each instruction must refer to an earlier slot, and the
final exponents must be exactly `-2` and `-3`. The replay uses checked signed
64-bit exponents and reports `SCHEDULE_EXPONENT_LIMIT` if that representation
is exhausted.

## Java SDK use

```java
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorReduction.Coefficient;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorSearch.Request;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import de.regelsuche.sdk.optimization.polynomial.RationalDenominatorSdk;
import java.math.BigInteger;
import java.util.List;

// (x + 2)^2 and (x + 2)^3, over modulus 11.
var source = new Request(
    List.of(c(4), c(4), c(1)),
    List.of(c(8), c(12), c(6), c(1)),
    BigInteger.valueOf(11));
var acquired = RationalDenominatorSdk.search(
    source, OptimizationBudget.DEFAULT, () -> false);
var verified = acquired.verified().orElseThrow();
var certificate = verified.certificate();

// The retained polynomial and slot instructions can drive source generation.
var baseCoefficients = certificate.commonBase().denominator();
var instructions = certificate.steps();
var outputSlots = certificate.outputs();

// At x=1, inverses of 9 and 27 modulo 11 are 5 and 9.
var execution = RationalDenominatorSdk.evaluate(
    verified, c(1), OptimizationBudget.DEFAULT, () -> false);
var reciprocalDenominators = execution.values().orElseThrow();

static Coefficient c(long value) {
    return new Coefficient(BigInteger.valueOf(value), BigInteger.ZERO);
}
```

Consumers handling a stored or externally supplied candidate call
`RationalDenominatorSdk.verify(expectedSource, candidate, budget, cancellation)`
to obtain the proof-issued executable plan. The consumer must also establish
that both original polynomials use the same evaluation variable and that its
runtime modulus equals the certificate's modulus.

The plan's `originalInversions()` count is the baseline obtained by separately
inverting the two denominator values. The executable plan uses one inversion,
one square and one multiplication after evaluating the common base. A caller
whose existing implementation already shares an inversion should compare
the complete original denominator evaluation with the generated program.

## Modulus inference and runtime guard

`RationalDenominatorSdk.inferAndSearch(square, cube, budget, cancellation)`
reuses the existing integer-residual inference method. It then verifies the
complete source-bound schedule under the proposed modulus in the same ledger.
The exact guard is
`verified.certificate().source().modulus()`.

For example, ascending arrays `[9,6,1]` and `[5,5,9,1]` produce the proposal
`m=22` and `H=x+3`. The residual GCD determines that modulus proposal. The
consumer must compare its actual modulus to `22` before using the plan.
`NO_MODULUS_PROPOSAL` retains the outcome when the bounded inference method
does not produce such a guard.

## Execution domain and failure behavior

Execution evaluates `H(x)` once and runs the retained instructions. In the
quadratic residue ring, the inverse of `a+b*u` is computed through its norm
`a^2+b^2`. If that norm is a unit modulo `m`, the returned value is
`(a-b*u)/(a^2+b^2)`. This works for composite moduli as well. In a commutative
ring, `H(x)`, `H(x)^2` and `H(x)^3` are units on the same input domain.

A non-unit value returns `NON_UNIT_COMMON_DENOMINATOR` with no output values.
All resource or cancellation stops likewise return an empty result. Every
successful output is a pair of exact canonical residue coefficients. A source
adapter can multiply the original numerator values by these reciprocals,
while preserving the surrounding caller's exception and input-domain behavior.

The exact polynomial and schedule proofs establish arithmetic equivalence on
that domain. End-to-end timing and allocation gains are measured separately
for the consumer and its concrete arithmetic backend.

## Resources and verification

The SDK maps `maximumWork`, `maximumStates` and `timeoutMillis` to the shared
`CertificateWork` accounting. The acquisition method proposes one fixed
schedule, so every valid SDK candidate budget admits its single proposal.
Storage accounting reserves source arrays, dense polynomial work, retained
base coefficients, schedule slots and replay scratch before allocation.

The existing modulus-inference stage charges its polynomial work and retains
its 16,384-bit intermediate inference bound. Modular polynomial arithmetic
charges the existing coefficient-operation count weighted by
`1 + 8*(1 + modulus.bitLength()/64)^2`. Source coefficients use the common
65,536-bit limit. The modulus satisfies `2*bitLength + 2 <= 65,536` so the
two-component residue products fit that arithmetic bound. Execution charges
Horner steps, schedule operations and the norm inversion to its own call
budget. The wall-clock bound is checked between arithmetic operations.

Generic tests cover real and quadratic coefficients, degree-five bases, a
127-bit modulus, composite-ring units, malformed denominators, altered source
bindings, alternative and corrupted schedules, exact budget boundaries,
bounded exponent replay and cancellation.

```bash
mvn -pl regelsuche-math-algorithms,regelsuche-optimization-sdk -am \
  -Dtest=RationalDenominatorReductionTest,RationalDenominatorSearchTest,RationalDenominatorBudgetTest,RationalDenominatorScalarSafetyTest,RationalDenominatorSdkTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```
