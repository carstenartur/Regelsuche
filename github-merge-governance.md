# GitHub merge governance

Regelsuche keeps test semantics in the checkout, but GitHub still has one
important platform responsibility: the default branch must not accept an
ordinary merge unless the checkout-owned verification result for that pull
request is green.

The intended platform policy is versioned in
[`config/github-merge-governance-policy.json`](../config/github-merge-governance-policy.json).
The checkout verifies the parts that can be derived from repository content in
`MavenWorkflowSemanticsContractTest`. From the repository root:

```bash
mvn -B -ntp -pl maven-build-contract -am \
  -Dtest=MavenWorkflowSemanticsContractTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

This focused source-contract check does not query or change GitHub's live
protection rules.

<a id="required-default-branch-policy"></a>

## Intended default-branch ruleset policy

The versioned policy declares the following intended invariants for the `main`
ruleset. They are not a statement of the effective live merge requirements:

- required status context: `Checkout-local ciCheck`;
- required-check provider: GitHub Actions integration id `15368`;
- required status checks use the strict/up-to-date policy;
- routine merges have no bypass actors;
- `current_user_can_bypass` is `never` in ordinary operation;
- zero approving reviews are required for the single-maintainer workflow;
- unresolved review threads still block merge.

The repository may additionally require coverage, CodeQL and code-quality gates.
Those platform checks complement `ciCheck`; they do not replace or redefine its
checkout-owned test semantics.

## Check-name isolation

The central workflow also receives the historical `create` event used by the
one-attempt proof-carrying showcase authority. A `create` event must never
publish a skipped or authority-specific check under the required merge context.

Therefore `.github/workflows/gradle.yml` deliberately names the job differently
by event:

- ordinary push, pull request and manual CI: `Checkout-local ciCheck`;
- branch-create authority path: `Showcase train-freeze authority v1`.

This distinction is checked from the checkout. It prevents an unrelated branch
creation from replacing a successful required check on the same commit with a
later skipped check of the same name.

The v1 showcase authority is already consumed. Keeping the historical create
adapter does not authorize a rerun; the Java authority contract still rejects a
recreated or repeated authority attempt. A future showcase version requires a
separately reviewed authority contract.

<a id="remote-ruleset-audit"></a>

## Effective branch-protection audit

GitHub [combines applicable rulesets with classic branch protection](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-rulesets/about-rulesets);
the most restrictive requirement applies. Inspect both layers for `main` and the
actual merging identity. A ruleset requiring zero approving reviews does not
override a classic rule requiring an approval. A difference from the intended
policy must be reported; it does not authorize weakening live protection.

These settings are mutable platform state and cannot be proven from a plain
checkout. Before merge, verify in GitHub that:

1. the required context is exactly `Checkout-local ciCheck`;
2. the provider is GitHub Actions integration `15368`;
3. strict/up-to-date required checks are enabled;
4. all applicable rulesets and classic branch protection have been checked for
   the merging identity's bypass permissions, including the classic
   [administrator exception](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-protected-branches/about-protected-branches);
5. a pending or failed `Checkout-local ciCheck` blocks merge;
6. moving `main` makes an out-of-date pull request update before merge;
7. the effective approving-review count and unresolved-thread requirements are
   met by the actual GitHub review state; independent source reviews and
   `COMMENTED` reviews are not approving reviews.

A successful ordinary REST merge request, even with an expected head SHA and no
explicit bypass option, does not prove that no administrator or other permission
exception was used. Record CI/source qualification, GitHub approving reviews,
effective protection and the merge result separately.

Do not add another workflow merely to manufacture a required status name. The
current CI product command is:

```bash
mvn -B -ntp -Pfull,sdk-release,web-workbench-image verify
```

The required `Checkout-local ciCheck` result also requires the separate Maven
authorities declared in the central workflow, including isolated JMH, SymPy,
Git-free verification and the applicable scientific profiles, followed by the
coverage and collection steps. The product command alone does not replace those
jobs. [Testing](testing.md) describes the current commands and boundaries.
The retained workflow filename `gradle.yml` and required check name do not imply
a Gradle invocation. GitHub Actions provisions and connects these checkout-owned
decisions; it does not supply a second definition of success.

## Compare a failed Dependabot run

From a trusted checkout, use Bash, jq and an authenticated GitHub CLI with read
access to Actions and pull requests. Copy the numeric run ID from the failed
Actions URL in `carstenartur/Regelsuche` and replace `RUN_ID` below.

```bash
bash scripts/compare-dependabot-run.sh RUN_ID
```

The command compares failed job and step names with the same workflow on the
recorded base commit and branch. It lists failures shared by both runs and
those seen on just one side. Inspect the logs to establish the cause.
A missing base run or incomplete failure details leave the comparison
inconclusive. The command only reads metadata and has no effect on merge checks.
