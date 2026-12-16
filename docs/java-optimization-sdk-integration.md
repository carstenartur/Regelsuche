# Regelsuche SDK integration contract for source adapters

The Java optimization facade is an additive module of the existing Regelsuche
SDK, with the same parent version, BOM, API policy and search implementation.
`regelsuche-discovery-sdk` remains the facade for user-defined discovery domains;
`regelsuche-optimization-sdk` supplies concrete Java numeric policies and their
independent checker on top of `JointPlanSearch`. It is not a separate product or
search engine. A standalone `all` JAR is one packaging of the same module and
runtime closure, not a fork of that SDK. Sandbox owns JDT extraction, source
emission, preview/apply/undo and source/environment freshness.

## Values versus source evaluations

These methods have the same value DAG but different operation traces:

```java
int shared(int x) {
    int sum = x + 1;
    return sum + sum;
}
int repeated(int x) {
    return (x + 1) + (x + 1);
}
```

Expanding outputs into expression trees cannot recover whether a source
operation ran once and its local value was reused. The source adapter therefore
provides every ordered operation occurrence, including duplicates and dead
operations. `SourceEvaluationTrace.fromPlan` remains a synthetic tree-trace
convenience; it is not a substitute for extracting an actual source trace.

The SDK checks the type, supported domain, safety and operand availability of
**each occurrence** and requires coverage of every operation in the value DAG.
It must not compare actual evaluation counts to counts from expanded outputs.
Original costs, runtime obligations and evidence hashes retain the entire
ordered occurrence list; that list is never deduplicated by the coverage check.

A shortened trace can describe another valid source program. Its independent
verification is not authorization to reuse evidence for the original program.
`reverify(originalRequest, candidate, token)` must bind the candidate to the
unaltered original trace, source assumptions and checker revision. The SDK
cannot prove that an adapter supplied a faithful trace of Java source it never
receives. The adapter must recheck source/environment freshness before applying.

## Evidence revisions

The authoritative revision identifiers are `SemanticChecker.REVISION` in
[`SemanticChecker.java`](../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/SemanticChecker.java)
and `JavaCandidateGenerator.REVISION` in
[`JavaCandidateGenerator.java`](../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/JavaCandidateGenerator.java).
[`ComputationOptimizer`](../regelsuche-optimization-sdk/src/main/java/de/regelsuche/sdk/optimization/ComputationOptimizer.java)
writes both into `VerificationEvidence`. Its `reverify` path recomputes the proof
and compares the complete evidence and runtime obligations before replaying an
optional search derivation. A changed revision or another changed binding makes
the previous candidate inadmissible for that request.

The following is a source snapshot checked on **13 December 2026**, at Regelsuche
[`f7f57246bfe2d676bea578476c8393296b8643f1`](https://github.com/carstenartur/Regelsuche/commit/f7f57246bfe2d676bea578476c8393296b8643f1).
For another checkout, read its source constants and emitted evidence.

| Source constant | Value at the recorded commit |
| --- | --- |
| `SemanticChecker.REVISION` | `java-numeric-independent/v16-explicit-binary-fields` |
| `JavaCandidateGenerator.REVISION` | `java-core-algebra-proposals/v16-explicit-binary-fields` |

## Congruence inside a positive modular reduction

The modular domain can propose removing same-modulus inner reductions through
addition, subtraction and multiplication while retaining the enclosing positive
reduction. For example, `((x*x mod n)*x mod n + 4) mod n` can become
`(x*x*x + 4) mod n`. This is a generic arithmetic law; the SDK receives no source
algorithm name or desired target. Proposals replace the complete reducing
expression so other normalized outputs remain observable.

The independent checker compares products and ordered additive operands in the
same residue ring. It interns shallow, modulus-specific atom identities, without
distributing products of sums. Its existing node, depth, atom and affine-exponent
bounds still apply. A different modulus stays opaque, exponent/modulus positions
are not treated as values in the outer residue ring, and a bare congruent value
cannot replace a normalized output. The Java facade still checks every original
and candidate intermediate's magnitude and totality, then applies the unchanged
runtime cost gate; congruence alone does not authorize an optimization.

## Distribution qualification

[`MavenOptimizationSdkDistributionTest`](../maven-build-contract/src/test/java/de/regelsuche/build/MavenOptimizationSdkDistributionTest.java)
owns the two real builds, fresh
standalone consumers, source/provenance checks and byte comparisons. It is enabled
by the existing `sdk-release` profile. The
[existing CI workflow](../.github/workflows/gradle.yml) enables that profile in
the required `optimization-sdk-distribution` job. It runs in parallel with the
complete product verification, on the same event revision (including the PR test
merge), and uses the normal Maven qualification below. `Checkout-local ciCheck`
rejects a failed, cancelled or skipped SDK job; the showcase event requires it too.
The product job still runs its complete `full,web-workbench-image` verification.
For a focused qualification, run from a clean committed checkout with Java 25:

```sh
mvn --batch-mode --no-transfer-progress -Psdk-release -pl maven-build-contract \
  -Dtest=MavenOptimizationSdkDistributionTest,MavenOptimizationSdkBuildIsolationTest test
```

The test calls the normal SDK Maven reactor and the existing production packager,
not a replacement build or numerical test framework. That nested reactor excludes
the build-contract module, so it cannot recursively call this test. Every original
SDK test must run without failures, errors or skips in each clean build. Each
clean build uses a separate local clone of the bound commit and tree, so its
`clean` phase cannot remove or overwrite evidence from the calling Maven reactor.
Ignored build outputs are absent from both new checkouts. Each
packager invocation compiles and runs the real standalone consumer in a fresh
directory. Output hashes, source identity, manifest and complete distribution
bytes are checked by JUnit. Only after all checks pass is a success receipt written.
The companion `MavenOptimizationSdkBuildIsolationTest` remains in the first phase
and verifies that a nested clean cannot delete the calling reactor's evidence.
Both profile-enabled test classes are selected explicitly in the independent job.

The profile schedules the first build, second build and final comparison in three
mandatory Surefire executions. Each retains the inherited 600-second fork limit;
an empty phase selection fails. Neither full build nor its tests are reduced.
The common run record binds a fresh nonce to the actual Maven launcher process
and start time. All phases require the same clean Git revision and tree, toolchain
paths, and hashes of every actual tracked input file. Input bytes are checked
before and after each build. Completed phase receipts bind the entire retained
distribution and SDK test-report inventories. A later Maven invocation, missing
or interrupted phase, changed file, or reused receipt cannot complete the run.
Existing logs and receipts are never overwritten. Select both complete classes as
shown above; invoking only a later phase is not a qualification or resume command.
This remains a Git-based, opt-in SDK qualification. The ordinary `-Pfull` source
archive build does not activate it or acquire a new Git dependency.
The [phase scheduling qualification](qa/sdk-reproducibility-phases-20261212/qualification.json)
retains the original timeout diagnosis, thirteen small contract checks and the
five real Maven scheduling controls. These controls do not replace the two full
SDK builds on the final source in CI.

Evidence is retained beneath
`maven-build-contract/target/surefire-reports/sdk-distribution-*/` and is included
in the `optimization-sdk-distribution` artifact, including reports from a failed
qualification. Each run creates a fresh evidence directory;
old receipts cannot qualify a partial or failed execution. A profile-disabled
invocation does not count as distribution acceptance. The exact checked-out commit
is recorded, including a CI merge commit when that is the checkout being tested.

The separation addresses a measured serial cost. Successful CI run
[`49809154020`](https://github.com/carstenartur/Regelsuche/actions/runs/49809154020)
recorded 433.6 and 434.3 seconds for the two clean SDK builds in the product job,
about 14.5 minutes together. Running those same builds independently removes that
work from the product job's serial path. This is a scheduling change, not a
measured end-to-end speedup or a reduction in test coverage. Hosted runs on the
changed workflow must establish the resulting wall-clock time.

## Historical qualification records

The earlier combined implementation used checker `java-numeric-independent/v8`
and generator `java-core-algebra-proposals/v5` for established premises, typed
shift transport and modular arithmetic congruence. Its preceding feature branches
used checker v7 and generator v4. These identifiers describe those earlier
implementations; evidence from them does not match the later source snapshot above.

The source-sharing regression tests were executed by Maven in CI run
[`37339028975`](https://github.com/carstenartur/Regelsuche/actions/runs/37339028975)
on [`7a9e0495326bb82b5d75cdea149a01726675aa29`](https://github.com/carstenartur/Regelsuche/commit/7a9e0495326bb82b5d75cdea149a01726675aa29):
both shared-value positive cases failed; the missing-operation negative passed.
The SDK suite contained 50 tests, two failures and no errors or skips. This
pre-fix record keeps its original source and outcome.

The first successful source-bound builds on
[`a2c069f298e2`](https://github.com/carstenartur/Regelsuche/commit/a2c069f298e2)
executed 51 SDK tests
per build and produced identical complete distributions. However, introducing a
third workflow violated the then-applicable two-workflow governance test. The
additional workflow was removed. Its successful SDK tests remain evidence for
that source; the complete repository contract failed at that stage.

An earlier Sandbox integration embedded the `b99787c55af6` artifact. The warning
that those bytes could not qualify later SDK sources belongs to that integration
stage. The dependency selected by the later consumer is recorded below. A new
SDK/adapter combination requires qualification of its actual bytes, provenance
and source adapter together.

## Sandbox dependency snapshot — 13 December 2026

Read at Sandbox
[`8aebc210b09f30553c0831bbcf2df09d3de272bc`](https://github.com/carstenartur/sandbox/commit/8aebc210b09f30553c0831bbcf2df09d3de272bc),
the [qualification receipt](https://github.com/carstenartur/sandbox/blob/8aebc210b09f30553c0831bbcf2df09d3de272bc/sandbox_math_cleanup/lib/qualification.json)
selects the following published runtime. The
[parent POM](https://github.com/carstenartur/sandbox/blob/8aebc210b09f30553c0831bbcf2df09d3de272bc/pom.xml)
sets `regelsuche.version` to the same version; the
[cleanup POM](https://github.com/carstenartur/sandbox/blob/8aebc210b09f30553c0831bbcf2df09d3de272bc/sandbox_math_cleanup/pom.xml)
uses that dependency and embeds its runtime closure.

| Receipt field | Value at the recorded Sandbox commit |
| --- | --- |
| Artifact | `io.github.carstenartur:regelsuche-optimization-sdk:0.5.5` |
| Distribution | Maven Central |
| Regelsuche source revision | `817dbfd6dac52b7efb2db48ab205a69b4472de54` |
| Regelsuche source tree | `136cbdbda4dbf0aef24a768299beb72b0322802a` |
| SDK JAR SHA-256 | `5055f8b42a6e413babae1ab0f53b1ebab4d14470eba700321a2e9ee0f000df66` |

[`SdkBootstrap`](https://github.com/carstenartur/sandbox/blob/8aebc210b09f30553c0831bbcf2df09d3de272bc/qa/regelsuche-sdk-bootstrap/src/main/java/org/sandbox/bootstrap/SdkBootstrap.java)
reads this receipt, validates its artifact inventory and verifies the hashes of
the selected JARs and POMs. The
[consumer admission reference](https://github.com/carstenartur/sandbox/blob/8aebc210b09f30553c0831bbcf2df09d3de272bc/sandbox_math_cleanup/GENERIC_CHECKED_PLANS.md)
records which checked SDK families have ordinary Java extraction and Apply support,
and which require a separate source contract. Updating the dependency alone does
not admit another family.

This snapshot establishes the declared consumer dependency and its enforcement
path. It does not record a new run of the distribution or end-to-end consumer
qualification, or qualify a later Regelsuche checkout. For another Sandbox
revision, read its
[qualification receipt](https://github.com/carstenartur/sandbox/blob/main/sandbox_math_cleanup/lib/qualification.json)
and the matching source and test evidence at that revision.
