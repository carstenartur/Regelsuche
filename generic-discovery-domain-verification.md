# Generic discovery-domain verification

With JDK 25 and Maven 3.9.9 or newer in the 3.x series, run the checked-in
reference campaigns for expression rewriting and integer finite differences.

```sh
mvn -B -ntp -pl regelsuche-discovery -am \
  -Dtest=DomainDiscoveryEvidenceTest -Dsurefire.failIfNoSpecifiedTests=false test
```

Surefire runs each campaign twice. It validates the descriptor and report from
each run against their local Draft 2020-12 schemas, compares all four files
byte for byte, and publishes them under
`regelsuche-discovery/target/reports/domain-discovery/`. The regular Maven and
Git-free CI artifacts retain those files together with the test XML.

The verifier checks that the descriptor matches the copy in the report and
the seed names the same domain. The confirmed outcome must retain a candidate
and a certificate. Proof, external novelty, promotion and public evidence must
remain `NOT_EVALUATED`. Summary counts must match the retained states,
transitions and candidate attempts. State hashes must be unique and all five
resource roles must balance their configured, executed, skipped and remaining work.

For expression rewriting, the report must retain a canonical equivalence-trace
certificate, at least one rule and the stated formal-proof boundary. For the
sequence, it must retain a finite-difference witness of order two and the
holdout terms `[25,36]`. Negative tests exercise both schemas, the source
binding, state counts, resource balance, holdout, file inventory and exact bytes.

To replay a retained directory in place, add
`-Dregelsuche.genericDomains.compareArchive=/absolute/path/to/domain-discovery`
to the Maven command. This mode reads the supplied archive and compares it with
a fresh reference. A missing or additional file, a symbolic link, and a change
to the canonical bytes cause the test to fail.

The Gradle compatibility task `verifyGenericDiscoveryDomainsEvidence` runs
the same JUnit contract and publishes `regelsuche-discovery/build/reports/domain-discovery/`.
The original shell entry point still executes all domain tests, runs the
evidence producer again in a second Maven process and compares both archives.

```sh
bash scripts/run-generic-discovery-domains-verification.sh
```

The shell entry point writes the first archive and both Maven logs under
`build/reports/generic-discovery-domains-ci/` and the second archive under the
historical Gradle output path.
