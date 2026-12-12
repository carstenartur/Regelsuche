# Darboux evidence validation follow-up

The run-evidence constructor now delegates to separate validators for overall
accounting, operation compatibility, spectral rank, spectral counters and source
binding. The declared degree, work, cell and transport limits remain unchanged.
This addresses the integration quality gate's constructor-complexity finding
without moving mathematical logic into the SDK or weakening validation.

The review also found a concrete accounting defect. Both child results could
claim `Long.MAX_VALUE` work while the enclosing result claimed zero: unchecked
addition wrapped the sum to `-2`, bypassing the total-work comparison. The new
regression failed before the correction; the focused failure is retained in
[failure-before.txt](failure-before.txt). Each child must now fit the original
request allowance, and the total is compared by subtraction without overflow.

A companion boundary control admits child work `11+6` at the declared limit
`17`, rejects an enclosing total of `16`, and rejects either child exceeding
`17`. The valid boundary round-trips through canonical JSON. Existing complete,
partial, cancelled, forged-identity, domain and CLI controls continue to run.

The [source manifest](source-sha256.txt) binds the modified validator and
regression. The [qualification](qualification.json) records 18 tests in four
suites, with no failures, errors or skips, under Java 25.0.5.1 and Maven 3.10.2.
The earlier mathematical mechanism measurements remain unchanged.

```bash
mvn -P'!product-reactor' -pl regelsuche-discovery-sdk -am -Dtest=DarbouxAnalysisWorkflowTest,DarbouxWorkflowTest,DarbouxAnalysisCliTest,DarbouxDomainCliTest -Dsurefire.failIfNoSpecifiedTests=false test
```
