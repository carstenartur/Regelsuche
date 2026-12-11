# Exact planar Darboux discovery through the platform

The opt-in `darboux-planar@v1` domain accepts an exact rational planar vector
field and searches a declared finite polynomial space. It runs through the
ordinary discovery catalog, CLI, SDK and host-enabled domain workbench. Its
portable evidence keeps the whole request and every retained certificate,
including a complete empty result and an incomplete partial basis.

The mathematical implementation remains in `regelsuche-math-algorithms`.
`DarbouxWorkflow` in `regelsuche-discovery` composes that implementation;
`DarbouxDomainProvider` and `DarbouxDiscovery` in the SDK adapt the existing
platform interfaces. No second polynomial solver or eliminator is introduced.
This research capability remains opt-in. The `v1` transport identifies a wire
format; it does not assert broad empirical qualification or promotion of a
discovered rule into production.

## Run the supplied exact field

The complete input is [darboux-oscillator.json](darboux-oscillator.json).
It declares `x'=y`, `y'=-x`, degree two, and a first-integral search. The result
contains `p=x²+y²` and `q=0`, with the independently checked identity
`D(p)=q p`. This is a polynomial identity in that supplied field.

With a built Regelsuche distribution, execute from the checkout root, replacing
`/path/to/regelsuche` with the unpacked distribution directory:

```bash
/path/to/regelsuche/bin/regelsuche domains list \
  de.regelsuche.sdk.discovery.DarbouxDomainProvider
/path/to/regelsuche/bin/regelsuche domains run \
  de.regelsuche.sdk.discovery.DarbouxDomainProvider \
  darboux-planar@v1 oscillator \
  docs/discovery/darboux-oscillator.json oscillator-evidence.json tiny
```

The headless SDK entry uses the same arguments without `domains`:

```bash
java -cp "/path/to/regelsuche/lib/*" \
  de.regelsuche.sdk.discovery.cli.DiscoveryCli run \
  de.regelsuche.sdk.discovery.DarbouxDomainProvider \
  darboux-planar@v1 oscillator \
  docs/discovery/darboux-oscillator.json oscillator-evidence-sdk.json tiny
```

The CLI never overwrites an existing evidence file. The oscillator exits with
code `0` (`CONFIRMED`). A bounded run with a resource stop, or a complete search
without certificates, exits with code `4` (`INCONCLUSIVE`) and still exports
the entire domain payload. Inspect `domainEvidence.properties.darbouxRun`
for the mathematical result; the ordinary platform outcome alone does not
describe search completeness.

The workbench uses the existing **Eigene Discovery-Domänen** section. The host
enables this provider when starting the distribution:

```bash
JAVA_OPTS=-Dregelsuche.discovery.providers=de.regelsuche.sdk.discovery.DarbouxDomainProvider \
  /path/to/regelsuche/bin/regelsuche serve --port 8080
```

Choose `darboux-planar@v1`, paste the example JSON, and select `tiny` or `small`.
The provider ID is `regelsuche-darboux-planar`. The host allowlist and observed
provider artifact hash remain part of the ordinary catalog path. JSON input
cannot load classes or activate another provider.

## Typed SDK access

The exact request can be constructed from the existing polynomial types or
decoded using the closed input codec:

```java
import de.regelsuche.discovery.darboux.DarbouxJson;
import de.regelsuche.sdk.discovery.DarbouxDiscovery;
import de.regelsuche.sdk.discovery.DiscoveryBudgets;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import java.nio.file.Files;
import java.nio.file.Path;

var input = DarbouxJson.decodeRequest(Files.readString(
    Path.of("docs/discovery/darboux-oscillator.json")));
var run = RegelsucheDiscovery.forDomain(DarbouxDiscovery.domain())
    .campaign("exact-oscillator")
    .seed("field-1", input, "caller-declared-rational-field")
    .budget(DiscoveryBudgets.tiny())
    .run();
var mathematical = DarbouxDiscovery.evidence(run);
System.out.println(mathematical.result().status());
System.out.println(mathematical.result().work());
System.out.println(mathematical.certificates());
run.writeEvidence(Path.of("typed-oscillator-evidence.json"));
```

Use `DarbouxDiscovery.domain(cancellationSupplier)` for caller cancellation.
Thread interruption also reaches the mathematical kernel and is not cleared.
`DarbouxDiscovery.discover(input, cancellationSupplier)` directly returns the
typed whole-run result. Existing low-level SDK entry signatures remain available.
Direct typed binding has no fabricated provider provenance. Use an enabled
catalog registration with `RegelsucheDiscovery.forRegistration(...)` when
host-observed provider provenance is required.

## What the request declares

| Operation | Exact domain and interpretation |
| --- | --- |
| `PRESCRIBED_COFACTOR` | A supplied `q` and a degree bound for `p`; returns a basis of the prescribed kernel, excluding constant polynomials. |
| `FIRST_INTEGRALS` | The prescription `q=0`, with the constant direction omitted. |
| `INVERSE_INTEGRATING_FACTORS` | The prescription `q=div(D)`; returns polynomial `V`, including valid constant directions. It does not return the reciprocal integrating factor. |
| `COFACTOR_GRID` | The declared finite rational coefficient grid, ordered variables, polynomial degree, singularity list and pruning mode. Completeness is restricted to that grid and degree. |

Each polynomial is a list of nonzero terms with `xPower`, `yPower` and a rational
`coefficient` string. The powers refer to the first and second declared ring
variables. Coefficients accept integers or fractions such as `"-2"` or `"1/3"`;
decimal and exponent syntax, numeric JSON coefficients, duplicate monomials,
duplicate keys, unknown fields, missing values, trailing JSON and class-name
type tags are rejected. Zero is represented by an empty term list. Variable
IDs have at most 64 ASCII letters, digits or underscores and start with a letter.

The kernel admits degrees one through eight, field/grid/point coefficients
up to 256 bits, prescribed cofactors up to 520 bits, at most 33 distinct grid
values including zero, and at most 32 distinct declared rational singularities.
Each supplied singularity is checked exactly when the search runs. Missing
singularities reduce pruning and do not imply that all singularities were found.
Non-grid operations require an empty grid and singularity list and `NONE`
pruning. Non-prescribed operations require an empty `prescribedCofactor`.

Request import is limited to 262,144 characters; evidence import is limited to
16,777,216 characters. Both reject excessive nesting and scalar lengths before
mathematical processing. Evidence export retains all kernel output; particularly
large exports can exceed the bounded convenience importer and should be handled
as artifacts or rerun with smaller declared mathematical limits.

## Work, identity validity and completeness

`limits.maximumWork`, `maximumTerms` and `timeoutMillis` are mathematical
limits. The portable request caps them at 50,000,000 work units, 1,000,000 terms
and 60,000 milliseconds; it rejects larger values instead of silently clamping
them. The existing kernel gives solving, RREF, normalization and the separate
`DarbouxVerifier` a single shared work/deadline allowance and accounts for
retained certificates in storage limits. There is no fresh verifier allowance
per polynomial. The adapter reports that kernel work as `mathematicalWork`.

The ordinary `DiscoveryBudget` counts graph states, successors and candidate
attempts. Those units cannot be converted into rational arithmetic work. This
adapter produces one state and one whole-run candidate and uses the mathematical
limits explicitly declared in the portable request. `tiny` does not replace
those mathematical limits. JSON parsing, serialization, hashing and all JVM
work are outside the kernel ledger; their input sizes are separately bounded.

Every certificate returned by the kernel has passed the independent residual
verifier against the original field. If a later operation reaches a work, time,
storage or cancellation boundary, those certificates remain valid and remain
in `darbouxRun`; the mathematical status and overall discovery outcome are
`INCONCLUSIVE`. A completed empty result records its original field, cofactor
or grid, degree, pruning, limits and work. It is an absence result only in that
declared finite domain, and supplies no identity for discovery to confirm.

`regelsuche.darboux-run/v1` binds the canonical request hash, full request,
search status, termination reason, work/counters, verification provenance and
all certificate polynomials/cofactors. Editing a field, degree, grid, pruning,
limit or result without updating the bound hashes fails import. Hashes establish
integrity, not authenticity or mathematical truth. Domain candidates can only
be constructed by executing this domain; imported claims cannot be handed to
its evaluator as already verified candidates.

For independently checking imported `D(p)=q p` identities, call
`DarbouxDiscovery.verifyIdentities(evidence, replayLimits, cancellation)`.
This is a new, explicit operation with a single allowance shared by the entire
certificate list. It records how many identities were checked before any stop.
It does not replay kernel enumeration, certify a completeness claim, authenticate
producer provenance, or prove that a claimed inverse-factor cofactor is the
field's divergence. Re-execute the bound request to check the full operation.
An exact identity in a fitted rational model does not establish that the model
describes measured physics; model estimation and held-out validation are separate.

## Scholarly attribution and measured evidence

L. G. S. Duarte, I. M. Fagundes, S. Martins and L. A. C. P. da Mota,
[*Prescribing the Cofactor: Computing Darboux Polynomials of Planar Polynomial
Vector Fields from Local Data at the Singularities*](https://arxiv.org/abs/2612.09890v1),
arXiv:2612.09890v1, 6 December 2026, is the source for `D(p)=q p` (equation 2),
the prescribed-cofactor linear solve (§5.1), local spectral restrictions
(Theorem 4.1), and the inverse-factor prescription (§5.4, Proposition 5.6).
The original shifted Newton-support result is Guillaume Chèze,
[*Darboux theory of integrability in the sparse case*](https://doi.org/10.1016/j.jde.2014.04.012),
*Journal of Differential Equations* 257(2), 601–609 (2014), Proposition 6,
§2.1; see the [primary preprint, pp. 7–8](https://www.math.univ-toulouse.fr/~cheze/cheze_darboux-jouanolou-sparse-web.pdf).

Regelsuche adapts those bounded ingredients using its existing exact polynomial
representation, RREF and independent verifier. The finite rational grid replaces
SCoPe's full Algorithm 5.2 face-family branching and closure. Automatic algebraic
singularity solving, irreducible factorization and global unbounded search are
absent. The typed workflow, canonical complete-run evidence, shared resource
accounting and platform adapters are Regelsuche integration contributions.

The earlier two-field paired comparison remains attached to its
[original measured result artifact at commit ac764857](https://github.com/carstenartur/Regelsuche/blob/ac764857d0144f09f69492a1dbadd8c612c30c1c/docs/research/scope-prescribed-cofactors/results.csv)
and [original report](https://github.com/carstenartur/Regelsuche/blob/ac764857d0144f09f69492a1dbadd8c612c30c1c/docs/research/scope-prescribed-cofactors/README.md).
This platform integration adds functional tests and makes no new timing,
competition-ranking, independent-replication or broad benchmark claim.

## Focused verification

```bash
mvn -P'!product-reactor' -pl regelsuche-discovery-sdk -am \
  -Dtest=DarbouxWorkflowTest,DarbouxDomainCliTest,DarbouxDiscoveryTest,DarbouxPolynomialsTest,ExactRrefObserverTest,ExactRrefSolverTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

The tests cover all four operations, the actual provider/CLI path and supplied
example, exact oscillator identity, changed field/degree/grid rejection,
complete empty results, preserved partial bases, shared replay limits,
cancellation, malformed input, and validly hashed false mathematical claims.
`DarbouxDomainWorkbenchTest` additionally covers the existing app workbench's
host-enabled selection and execution path.
