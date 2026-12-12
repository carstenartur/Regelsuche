#!/usr/bin/env bash
# Executes an already reviewed and bound plan, without any fitting.
set -euo pipefail
loader="${1:?usage: evaluate.sh PINNED_AUTHOR_REPO DATA_CACHE OUTPUT_DIRECTORY}"
cache="${2:?usage: evaluate.sh PINNED_AUTHOR_REPO DATA_CACHE OUTPUT_DIRECTORY}"
out="${3:?usage: evaluate.sh PINNED_AUTHOR_REPO DATA_CACHE OUTPUT_DIRECTORY}"
loader="$(cd "$loader" && pwd)"
cache="$(cd "$cache" && pwd)"
out="$(cd "$out" && pwd)"
study='docs/research/silverbox/refinement-20261212'
python_command="${PYTHON_COMMAND:-python}"
maven_command="${MAVEN_COMMAND:-mvn}"
if [[ -e "$out/native-index.tsv" || -e "$out/results.json" ]]; then
    echo 'Refusing to overwrite an existing native or scored evaluation.' >&2
    exit 2
fi
"$python_command" "$study/official-evaluation/score_frozen.py" verify-binding \
    --loader "$loader" --cache "$cache" --output "$out"
"$python_command" docs/research/silverbox/prepare.py \
    "$cache/Silverbox/SilverboxFiles/SNLS80mV.mat" "$out/full-samples.bin"
"$maven_command" -B -ntp -pl regelsuche-discovery-sdk -am test \
    -Dtest=SilverboxFrozenEvaluationTest -Dsurefire.failIfNoSpecifiedTests=false \
    -DsilverboxFrozenModels="$PWD/$study/evidence/first/models.tsv" \
    -DsilverboxFrozenSamples="$out/full-samples.bin" \
    -DsilverboxFrozenOutput="$out" 2>&1 | tee "$out/native-evaluation.log"
"$python_command" "$study/official-evaluation/score_frozen.py" score \
    --loader "$loader" --cache "$cache" --output "$out" 2>&1 | tee "$out/author-scoring.log"
