# Domain-generic qualification verification

The complete `DOMAIN_GENERIC_DISCOVERY` qualification gate is repository-owned and executable from a plain checkout:

```bash
bash scripts/run-domain-generic-qualification-verification.sh
```

The command requires Java 25, Maven and Docker. It delegates to `mvn -B -ntp -Pfull verify` without host Gradle or Python. The Maven reactor retains the JUnit characterization and runs the existing qualification command in two separate fresh Java processes (each generating a complete tree with three clean runs), verifies their retained product bytes and requires identical paths, file types and bytes. The existing independent Python verifier runs on both trees inside the network-disabled Maven verification container with `jsonschema==4.25.1`.

The verifier checks:

- all root, per-run, per-domain and verification-receipt artifacts;
- the normative trust-boundary and consumer-verification documentation sections;
- fail-closed Draft 2020-12 schemas for profile catalog, qualification report and run receipt;
- the exact bounded `DOMAIN_GENERIC_DISCOVERY` claim without broadening `AUTONOMOUS_CAMPAIGN`;
- all fourteen required qualification checks and both qualified domains;
- confirmed candidates, certificate identities, shared resource roles and balanced accounting;
- representation-free lifecycle handoff;
- explicit `NOT_EVALUATED` boundaries for proof, external novelty, promotion and Public Evidence;
- byte identity across all three clean multi-domain runs;
- independently reconstructed clean-run fingerprints;
- profile-catalog, report and run content hashes;
- negative schema cases for autonomy/proof inflation, one-domain readiness, alternative claims, failed checks, alternative requirements, incomplete resources and refuted domains.

The two complete evidence trees and verifier logs are retained below:

```text
regelsuche-quality-aggregate/target/reports/maven-script-verification/
    domain-generic-qualification/
    domain-generic-qualification-repeat/
    domain-generic-qualification.generation.log
    domain-generic-qualification-repeat.generation.log
    verify-domain-generic-qualification.py.stdout.log
    verify-domain-generic-qualification.py.stderr.log
    domain-generic-qualification-repeat.stdout.log
    domain-generic-qualification-repeat.stderr.log
    verification.json
```

Each generation must finish successfully within ten minutes; failures retain separate process logs and abort admission. The Maven receipt binds both trees' file hashes and records both verifier executions. The old no-argument Python verifier remains compatible with its historical evidence path; the second Maven replay selects its separately copied tree with `--evidence-root`. The current GitHub CI uses Maven verification authority. The wrapper accepts no arguments; use the Maven command directly for custom Maven options.
