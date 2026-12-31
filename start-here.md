# Regelsuche: start here

Regelsuche lets you inspect symbolic derivations, search for equations in
measurements and derive checked computation plans. Use the browser Workbench
for interactive exploration or the Java SDK for your own programs.

**Find a formula in your own data.** [Open Formellabor](https://carstenartur.github.io/Regelsuche/demos/Regelsuche-Formellabor.html#en) or start with
[a cooling curve](https://carstenartur.github.io/Regelsuche/demos/Regelsuche-Formellabor.html#en/cooling). Compare the fitted expressions before revealing the
final 12 readings. [Read about the two offline search methods](../browser/formellabor/README.md)
and the [full Java search](../browser/formellabor/README.md#vollständige-suche-auf-dem-eigenen-gerät).

**For a saved search trace,** [open the recorded demo](https://carstenartur.github.io/Regelsuche/demos/recorded-discovery.html).
You can inspect a retained search trace without installing Java. It is a
recording with historical evidence and SDK 0.5.2 output, not a live search or a
new 0.5.5 benchmark. [Provenance](demos/README.md).

Generative AI contributed substantially to this project, and independent
expert review of its mathematical manuscripts is pending.
See [AI use](ai-use.md).

## Choose a complete tutorial

| Goal | Tutorial | You finish with |
| --- | --- | --- |
| Understand a symbolic derivation | [Symbolic exploration](tutorials/symbolic-exploration.md) | A rule applied and replayed on an expression, with a rejected control input; a guide to Workbench paths |
| Fit an equation to data | [Equation discovery](tutorials/equation-discovery.md) | A selected model, validation information and predictions checked on unused points |
| Compute with a checked plan | [Checked Java plans](tutorials/checked-java-plans.md) | An independently verified exact pair reduction and comparison with direct calculation |

The executable Java paths use **SDK 0.5.5 from Maven Central**. Install **JDK 25**
and **Maven 3.9.9 or later in the 3.x line**, then follow the
[SDK quickstart](java-sdk-quickstart.md). That page includes the complete first
command, expected output and common setup errors. The SDK examples do not build
the Regelsuche application and do not require Docker or a database.

## Use the Workbench

The [project quickstart](../README.md#schnellstart) builds the published v0.5.5
source as a single Docker image and binds the demo to `127.0.0.1:8080`.
Follow [the English symbolic tutorial](tutorials/symbolic-exploration.md#explore-a-path-in-the-workbench)
for the first interaction; it preserves the German labels you will see on screen.
The [German setup guide](getting-started.md), [user workflows](user-workflows.md)
and [gallery](demo-gallery.md) describe further tasks.

## Know which result you have

A replay records what executed. An empirical check supports only its stated
samples and error criterion. An exact independent verifier establishes its
supported mathematical contract and assumptions. A formal proof needs an actual
successful proof backend for the bound obligation. Exhausting a budget is not
refutation, and finding no counterexample is not proof.

Equation discovery uses finite data and numerical model selection. A fitted
formula can extrapolate badly, encounter a domain error or differ from another
evaluator after export. Check the original model and its guards on the domain
where you will use it. Checked computation plans likewise do not authorize a
Java source rewrite until its effects, exceptions and numeric behavior have
been checked by the source adapter.

## Follow the right version

**Published software: 0.5.5. Development: 0.5.6-SNAPSHOT.** The
[current overview](discovery-status.md) maintains release, benchmark and
submission status. [API availability](mathematical-capabilities.md) distinguishes
software availability from the source revisions used in older experiments.
Use [the v0.5.5 sources](https://github.com/carstenartur/Regelsuche/tree/v0.5.5)
when inspecting the released libraries. A build of `main` can have a different
API or behavior.

For mathematical results, open the [research notes and preprints](https://carstenartur.github.io/Regelsuche/forschungsnotizen/),
including the existing [Jacobsthal note in English](https://carstenartur.github.io/Regelsuche/forschungsnotizen/jacobsthal/english.html).
The [documentation map](README.md#wo-was-liegt) explains how manuscripts,
software experiments and generated reports fit together. [Quality dashboards](quality-dashboards.md)
link the current CI runs and the last deployed test, coverage and performance reports.

The [research strategy index](research/strategies.md) links the actual trials
and their limitations. [Human usability validation](java-sdk-human-dx.md) and
[independent external reproduction](independent-reproduction.md) have separate
protocols; an automated check does not stand in for either.

[Public homepage](https://carstenartur.github.io/Regelsuche/) · [Documentation index](README.md) ·
[Deutscher Einstieg](getting-started.md).
