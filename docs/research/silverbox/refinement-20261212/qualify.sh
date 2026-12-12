#!/usr/bin/env bash
# From the repository root, with Java 25, Maven, NumPy and SciPy.
set -euo pipefail

mat="${1:?usage: qualify.sh SNLS80mV.mat OUTPUT_DIRECTORY}"
out="${2:?usage: qualify.sh SNLS80mV.mat OUTPUT_DIRECTORY}"
mkdir -p "$out"
out="$(cd "$out" && pwd)"
if [[ -e "$out/models.tsv" ]]; then
    echo 'Refusing to overwrite an existing recorded-data result; use a new directory.' >&2
    exit 2
fi
study='docs/research/silverbox/refinement-20261212'
python "$study/prepare_training.py" "$mat" "$out/training.bin" > "$out/data-manifest.json"
{
    git rev-parse HEAD
    git rev-parse 'HEAD^{tree}'
    git status --porcelain
    sha256sum "$study/PROTOCOL.md" "$study/prepare_training.py" "$study/qualify.sh" \
        regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PolynomialFeedback.java \
        regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PolynomialFeedbackRefinement.java \
        regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PolynomialFeedbackSelection.java \
        regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/RegelsucheDiscovery.java \
        regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/SilverboxRefinementStudyTest.java
} > "$out/source-manifest.txt"
{
    uname -sm
    awk -F ': ' '/model name/ {print $2; exit}' /proc/cpuinfo
    java -version 2>&1
} > "$out/platform.txt"
maven_command="${MAVEN_COMMAND:-mvn}"
"$maven_command" -B -ntp -pl regelsuche-discovery-sdk -am test \
    -Dtest=SilverboxRefinementStudyTest -Dsurefire.failIfNoSpecifiedTests=false \
    -DsilverboxTraining="$out/training.bin" \
    -DsilverboxRefinementReport="$out/models.tsv" 2>&1 | tee "$out/training.log"
sha256sum "$out/models.tsv" "$out/training.bin" > "$out/result-sha256.txt"
