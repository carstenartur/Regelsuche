# English tutorials

Each tutorial uses the same [standalone Maven project](../../reproduction/software/)
and published **Regelsuche 0.5.5** artifacts. Start with JDK 25 and Maven 3.9.9
or newer in the 3.x line. You can run all three examples with `mvn verify`
inside that project, or follow one workflow below.

| Your first task | Tutorial | What the result means |
| --- | --- | --- |
| Apply and replay a symbolic rule | [Symbolic exploration](symbolic-exploration.md) | The author-supplied rule matched and its retained step replayed. |
| Fit a formula to observations | [Equation discovery](equation-discovery.md) | Numerical validation and unused-point checks passed for the constructed example. |
| Obtain and check an exact computation plan | [Checked Java plans](checked-java-plans.md) | A source-bound mathematical checker accepted the plan; direct-loop counterchecks also passed. |

For installation options, use the [Maven quickstart](../java-sdk-quickstart.md).
For API availability and supported mathematical fragments, use the
[capability reference](../mathematical-capabilities.md). The
[architecture](../architecture.md) explains responsibilities, and the
[evidence map](../research/product-readiness.md) explains which broader claims
the retained experiments support.
