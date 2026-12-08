# Solver IR example artifacts

Generate the canonical example set with:

```bash
mvn -B -ntp -pl regelsuche-solver-ir -am verify
```

The generated directory `regelsuche-solver-ir/target/reports/solver-ir/` contains:

- one shared `obligation.json`;
- Search translation, result and atomic execution;
- exact polynomial-normal-form translation, result and atomic execution;
- one assumption-bound obligation;
- its rejected translation, unsupported result and atomic execution;
- a manifest binding the two successful backends to the same obligation.

The Solver IR tests validate the four document types against their Draft 2020-12 schemas, check the hash linkage between obligation, translation, result and execution, and compare all twelve published files with a fresh run.
