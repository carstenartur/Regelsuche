#!/usr/bin/env bash
# Remove only the second pass. Keep the recursive grant and first-pass ceiling unchanged.
set -euo pipefail
mkdir -p ablation/classes
D=repo/regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific
sed '/^            affineSearch();$/d' "$D/ReversibleJoin.java" >ablation/ReversibleJoin.java
grep -q '^            affineSearch();$' "$D/ReversibleJoin.java"
javac -proc:none -cp "$CP" -d ablation/classes ablation/ReversibleJoin.java
