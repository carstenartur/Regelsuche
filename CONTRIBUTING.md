# Contributing to Regelsuche

Start with the [English overview](docs/start-here.md) and
[architecture](docs/architecture.md). Questions, reproducible bug reports and
small focused pull requests are welcome in the
[public issue tracker](https://github.com/carstenartur/Regelsuche/issues).
For a substantial mathematical or API change, explain the use case and the
intended boundary before expanding the implementation.

## Report a problem

Include the release or full commit, Java/Maven versions, operating system,
smallest input that reproduces the problem, exact command, expected result and
actual output. Keep timeout, invalid-input and nonfinite-result diagnostics.
For a numerical mismatch, state the arithmetic domain, units and evaluator;
an algebraically equivalent formula may execute differently in floating point.
Remove credentials and private data from logs before posting them.

Documentation issues are useful too: identify the page, the step that failed,
what you tried and the help you needed. A failed installation is valid feedback.
The [first-use protocol](docs/external-evaluation.md) offers a reproducible way
to record a longer attempt.

## Build and test a change

Use JDK 25 and Maven 3.9.9 or newer in the 3.x line. For a core change:

```bash
mvn --batch-mode --no-transfer-progress -pl regelsuche-core -am test
```

Select the changed module with `-pl`; `-am` adds its reactor dependencies.
For a bug fix, first demonstrate the behavior on a small counterexample and
add a regression check that fails for the defect. Run the affected tests with
normal compiler warnings and assertions. A skipped or unavailable backend
does not qualify its integration. The [testing guide](docs/testing.md) explains
the product, browser, container, solver and complete verification profiles.
CI should execute the required checks for the final integration revision.

Declare module dependencies and build changes in the Maven POMs. Architecture
checks read their production dependencies, including profile declarations;
test-only adapters do not create production edges. The
[remaining legacy build inputs](docs/maven-verification-migration.md#remaining-legacy-build-inputs)
explain why some Gradle files are still retained and what must migrate before
they can be removed.

External SDK changes should also be checked through an ordinary consumer,
without the application or unpublished reactor classes on its classpath.
The [three released examples](reproduction/software/) are a small starting
point; use a separately declared development version when testing new APIs.
Do not silently relabel those release 0.5.5 examples as a development test.

## Keep responsibilities and evidence clear

Mathematical algorithms and verifiers belong in the inner mathematical
modules; SDK, CLI and web adapters should share them. Follow the
[dependency rules](docs/dependency-rules.md). A search result and an
independently verified result are different contracts. Do not remove domain
guards, lower a qualification threshold or discard failing cases to make a
comparison pass.

For discovery, search, learning or checked computation plans, read
[AGENTS.md](AGENTS.md) and the [strategy index](docs/research/strategies.md).
An experimental change records its hypothesis, implementation, observation
and conclusion separately. A performance claim needs a declared baseline,
protocol, resource budget and retained evidence for the full denominator.
Keep old reports bound to their actual source revision. See the
[documentation conventions](docs/documentation-conventions.md) for generated
blocks, code references and the distinction between current status and history.

## Prepare a pull request

Keep one coherent change per PR. State the problem, the resulting behavior,
the actual verification command and outcome, and any remaining limits. Include
relevant documentation and review comments in the same change. Source moves
should preserve serialization and public behavior unless the PR explicitly
changes them. Do not bypass repository checks or review requirements.

Release versions are repository-wide state. Follow
[release operations](docs/release-operations.md); do not change one module or
a previously published tag independently. Cite software using
[CITATION.cff](CITATION.cff) and the release or immutable commit actually used.
Contributions use the repository's [MIT license](LICENSE).
