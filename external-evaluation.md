# Independent reproduction and first-use evaluation

**Status: NOT_COLLECTED.** The package is ready to run; this page contains no
invented participant observations, external endorsements or usability scores.
An automated project-local run is recorded separately from an independent
person's assessment.

## Choose the question

| Evaluation | Starting point | Evidence to return |
| --- | --- | --- |
| Released installation and API behavior | [Standalone Maven consumer](../reproduction/software/) copied outside a checkout, JDK 25, Maven 3.x | Unedited Maven log, generated receipt, tool versions, any changes and failure messages. |
| First-time usability | [English entry](start-here.md), then one [tutorial](tutorials/README.md) without verbal guidance | Time to first useful result, failed steps, outside help, task outcome and interpretation of its guarantee. |
| Frozen autonomous-discovery artifact | [Independent reproduction contract](independent-reproduction.md) | Artifact identity and its versioned exact-byte/semantic receipt; the small examples cannot substitute for this contract. |
| Architectural assessment | [Architecture](architecture.md), source at a fixed commit and module tests | Reviewer's scope, inspected components, findings, unresolved risks and any independence/conflict statement. |

## Short first-use protocol

Before a session, record the release/tag and immutable documentation commit,
operating system, Java/Maven versions, previous Java and symbolic-computation
experience, and whether the person contributed to Regelsuche. Use a pseudonym
if the reviewer prefers. Keep installation/download time separate from task
time. Target times below are planning hypotheses, not measured promises.

1. **Read a trace (target 5 minutes).** Open the
   [recorded demo](https://carstenartur.github.io/Regelsuche/demos/recorded-discovery.html),
   identify one applied rule and explain what the recorded evidence establishes.
2. **Run a release (target 15 minutes).** Follow the Maven consumer README,
   execute `mvn verify`, then retain `python3 verify.py` output if Python is
   available. Record download or repository failures as failures, not exclusions.
3. **Find a guarantee's boundary (target 10 minutes).** Explain why the rule
   example rejects `x + 1`, why the pair checker rejects the changed source,
   and why three accurate numerical predictions do not prove an identity.
4. **Make a small change.** Change the pair input to `[0,0,3]`, predict the
   direct sum, and use the exact evaluator. Record the expected and actual 18.
   Note all documentation searches and help needed.

The facilitator must retain the first attempt, interventions, abandonment and
mistaken explanations. A later corrected explanation is additional data. Do
not erase the initial one or report only successful participants. The deeper
[domain-author protocol](java-sdk-human-dx.md) remains available for follow-up.

## Reviewer record

Copy this structure into a new result file; do not overwrite the template or a
prior attempt. Use `null` for facts not observed.

```json
{
  "status": "NOT_COLLECTED",
  "reviewer": null,
  "prior_project_contribution": null,
  "release": "0.5.5",
  "documentation_commit": null,
  "operating_system": null,
  "java_version": null,
  "maven_version": null,
  "installation_seconds": null,
  "attempts": [],
  "automated_receipt_sha256": null,
  "failures_and_help": [],
  "interpretation_in_reviewer_words": null,
  "consent_to_publish_record": false
}
```

A maintainer reviews submitted observations for completeness and asks before
publishing personal data. A reviewer's relationship to the project must remain
visible when interpreting independence. Automated agents may help collect logs
and inspect source; they are not external human participants.

## Ready-to-send invitation draft

> Would you try three small Regelsuche 0.5.5 examples from the public Maven
> artifacts, starting with the English instructions? We want to learn where
> installation and explanations fail for someone unfamiliar with the project.
> JDK 25 and Maven 3.x are required. Please keep failures and requests for help;
> a negative result is useful. The tasks and receipt format are in this page.
> We will ask before publishing any attributable observations.

This is a draft handoff. No invitation or publication submission is implied by
its presence in the repository.

## Publication preparation

The [software report](../paper/software-paper.md) supplies a bounded manuscript.
Before a venue submission, the author needs to approve the text and metadata,
choose the evaluated release, verify references and contribution statements,
and complete the venue's required disclosures. For example,
[JOSS submission guidance](https://joss.readthedocs.io/en/latest/submitting.html)
requires research use, open development, appropriate packaging/documentation,
and disclosure of AI tools and human review. Current automated checks cannot
assert that the author has reviewed every generated contribution. The
December 2026 preparation used ChatGPT for source inspection, proposed fixes,
test execution and drafting; a submission disclosure must describe the actual
full project scope and tools, confirmed by its author.
