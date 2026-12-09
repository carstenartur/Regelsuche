# Candidate availability and selection on fresh ERBench families

The [protocol](protocol.md) fixes the public sample, budgets and criteria. The baseline uses the existing recombination search. The expanded profile adds the new generators and uses the same selector. The external test labels are first read by the separate audit after both fits have finished.

## Reproduction

Use Java 25, Maven and the Python dependencies in the [ERBench guide](../erbench/README.md#reproduktion-unter-linux-mit-java-25). Set `src` to a clean upstream checkout at revision `95bf15c27de68c3f170ca6140d2e4a811c60344f` and `work` to a new directory. Run from the repository root on Linux.

```sh
set -eu
export OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1 SYMPY_GROUND_TYPES=python
python3 scripts/erbench/prepare.py "$src" "$work/panel" --split holdout --skip-families 912 --families 64
mvn -B -ntp -pl regelsuche-discovery-sdk -am test-compile
classes=$(python3 -c 'from pathlib import Path; print(":".join(str(p.resolve()) for p in [*Path(".").glob("*/target/classes"),Path("regelsuche-discovery-sdk/target/test-classes")]))')
for arm in recombined expanded; do
  python3 scripts/erbench/fit.py "$work/panel/train" "$work/$arm.tsv" "$arm" \
    --seconds 45 --java-classpath "$classes" --portfolio "$work/$arm-portfolio"
done
python3 docs/research/expanded-candidates/audit.py "$src" "$work" --workers 4
```

The two model tables record the selected expressions, per-fit status, timings and training hashes. Each portfolio directory contains the original rank order and the exact selected-row marker. The audit emits three tables.

- `availability.tsv` records one row per draw and arm. `passing` counts distinct passing expressions. `passing_unique` restricts that count to expressions absent from the other arm. The selected rank and family come from the Java marker, including when a duplicate has a higher rank.
- `candidates.tsv.gz` retains one row per valid normalized expression and arm, its multiplicity, first occurrence, selection status and numerical outcome. The first occurrence represents that expression and can belong to a different generator from the selected occurrence.
- `scores.tsv` records the selected expression's strict numerical extrapolation and upstream symbolic recovery. For identical submitted models within a draw the audit reuses a single symbolic assessment. Inspect the diagnostic column for any timeouts before interpreting the recovery counts.
