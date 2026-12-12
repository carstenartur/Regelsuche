# Separate the SDK reproducibility fork from build contracts

This follow-up builds on publication commit
`483f9032978f60c783c20cd892b0fb8b07580dd9`. The original source bundle,
manifests and qualification receipts continue to describe that frozen
publication. The follow-up changes test scheduling, with the original
600-second Surefire fork limit and all test assertions retained.

## Observed failure

[Product verification run 48904443263](https://github.com/carstenartur/Regelsuche/actions/runs/48904443263)
tested integration commit `b43f3ff1cb9bbaabbad3b79c7fc21287dea26687`.
Its SDK distribution check completed successfully in 580.947 seconds:
two clean SDK builds, 460 SDK tests per build, two fresh consumers, and
10 byte-identical distribution files. The 62 retained build-contract
suite times totalled 600.152 seconds, including 19.205 seconds outside
the distribution class. These suite times are not an exact measurement
of the fork's wall-clock lifetime. The timeout dump shows a subsequent
ordinary build-contract test still executing when the shared fork was
terminated; the complete product job failed.

The original artifact is `maven-full-reactor-verification`, artifact
`16585739941`, SHA-256
`9619bbf81cf9172f4ba8ce8c47958d9825f1cdf85ab7ba2ad1649dd2601a64c5`.

## Change

Only the two-clean-build method receives the JUnit tag
`sdk-distribution-reproducibility`. In the `sdk-release` profile,
`default-test` excludes that tag and a second Surefire execution selects
it. Both inherit the existing 600-second fork limit. A report suffix
retains both XML reports for the class. The ordinary packaging entry
point remains untagged. Method selection with `-Dtest` still applies in
addition to the tag filters.

This follows Surefire's documented
[fork reuse](https://maven.apache.org/surefire/maven-surefire-plugin/examples/fork-options-and-parallel-execution.html)
semantics: its default fork is reused across a module's test classes.
Separating the long reproducibility test gives it a separate bounded
process while retaining the other build contracts.

## Verification scope

A small executable probe copied the edited profile's actual group
partition into a standalone Maven project with Surefire 3.5.4 and JUnit
6.1.3. Six scenarios passed: the normal profile, each selected method,
the selected class, the inactive profile, and an unpartitioned negative
control. The normal profile executed each method exactly once in two
different JVM processes and retained both XML reports. The focused
invocations executed only the selected method. The negative control
executed both methods in the same process, confirming that the probe
distinguishes the original shared-fork arrangement.

The existing workflow and Maven page collector include both
`TEST-*.xml` files. The full product, Docker, and remaining CI authorities
must still pass on the follow-up integration; the probe is not a
replacement for those checks or evidence of any search-quality gain.
