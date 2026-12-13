#!/usr/bin/env bash
set -euo pipefail

# Resolve Java through the same PATH as the estimator. Fail before downloading
# or compiling when an inactive environment still supplies an older JDK.
python - <<'PY'
import re, subprocess
run = subprocess.run(['java', '-version'], capture_output=True, text=True, timeout=10, check=True)
match = re.search(r'version\s+"(\d+)', run.stderr + run.stdout)
if match is None or int(match.group(1)) < 25:
    raise SystemExit('Regelsuche requires Java 25 or newer on PATH.')
PY

# In-tree installs include uncommitted changes. A copied CAVA adapter must
# explicitly identify its patched checkout or a published immutable revision.
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
source_dir=${REGELSUCHE_SOURCE:-}
revision=${REGELSUCHE_REVISION:-}
if [[ -n "$revision" ]]; then
    if [[ -n "$source_dir" || ! "$revision" =~ ^[0-9a-f]{40}$ ]]; then
        echo 'Use REGELSUCHE_SOURCE or a full REGELSUCHE_REVISION commit, never both.' >&2
        exit 2
    fi
    source_dir="$work/source"
    git init -q "$source_dir"
    git -C "$source_dir" fetch -q --depth=1 \
        "${REGELSUCHE_REPOSITORY:-https://github.com/carstenartur/Regelsuche.git}" "$revision"
    git -C "$source_dir" checkout -q --detach FETCH_HEAD
    test "$(git -C "$source_dir" rev-parse HEAD)" = "$revision"
elif [[ -z "$source_dir" ]]; then
    source_dir=$(cd "$(dirname "$0")/../../../.." && pwd)
    if [[ ! "$0" -ef "$source_dir/research/srbench/algorithms/regelsuche/install.sh" ]]; then
        echo 'Set REGELSUCHE_SOURCE to the patched checkout or REGELSUCHE_REVISION to its commit.' >&2
        exit 2
    fi
fi
cli="$source_dir/regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/cli/EquationFitCli.java"
supports_cv_validation() {
    # This is a source-compatibility guard; runtime qualification remains separate.
    # Retain the historical direct facade path, or require both mode mappings
    # together with the shared configured-validation entry used by current CLIs.
    { grep -Fq 'RepeatedEquationValidation.fitStable(' "$cli" &&
      grep -Fq 'RepeatedEquationValidation.fitRegularized(' "$cli"; } ||
    { grep -Eq 'case[[:space:]]+CV_STABLE[[:space:]]*->[[:space:]]*RepeatedEquationValidation[.]Mode[.]STABLE[[:space:]]*;' "$cli" &&
      grep -Eq 'case[[:space:]]+CV_REGULARIZED[[:space:]]*->[[:space:]]*RepeatedEquationValidation[.]Mode[.]REGULARIZED[[:space:]]*;' "$cli" &&
      grep -Eq 'RegelsucheDiscovery[.]validateConfiguredEquations[[:space:]]*[(]' "$cli"; }
}
if ! grep -q -- '--profile' "$cli" || ! grep -q -- '--selection' "$cli" ||
        ! grep -q 'CV_SYMBOLIC' "$cli" || ! grep -q 'CV_STABLE' "$cli" ||
        ! grep -q 'CV_REGULARIZED' "$cli" || ! grep -Fq 'CV_MODEL_' "$cli" ||
        ! supports_cv_validation; then
    echo 'The selected SDK lacks SRBench profiles, refit stability checks or regularized models.' >&2
    exit 2
fi

# Stage a fresh classpath so an earlier SDK or dependency cannot win a wildcard lookup.
prefix=${CONDA_PREFIX:-${VIRTUAL_ENV:-}}
if [[ -z "$prefix" ]]; then
    echo 'Activate the benchmark conda environment or Python virtual environment first.' >&2
    exit 2
fi
dest="$prefix/share/regelsuche"
maven=${REGELSUCHE_MAVEN:-mvn}
maven_args=(-B -ntp)
if [[ -n "${REGELSUCHE_MAVEN_REPO:-}" ]]; then
    maven_args+=("-Dmaven.repo.local=$REGELSUCHE_MAVEN_REPO")
fi
if [[ "${REGELSUCHE_OFFLINE:-0}" == 1 ]]; then
    maven_args+=(-o)
fi
(
    cd "$source_dir"
    "$maven" "${maven_args[@]}" -pl regelsuche-discovery-sdk -am -DskipTests=true \
        -DincludeScope=runtime -DoutputDirectory="$work/lib" package \
        org.apache.maven.plugins:maven-dependency-plugin:3.8.1:copy-dependencies
)
sdk="$source_dir/regelsuche-discovery-sdk"
version=$(python -c 'import sys, xml.etree.ElementTree as ET
print(ET.parse(sys.argv[1]).findtext("{*}parent/{*}version"))' "$sdk/pom.xml")
cp "$sdk/target/regelsuche-discovery-sdk-$version.jar" "$work/lib/"
py_lib=${REGELSUCHE_PYTHON_DIR:-$(python -c 'import sysconfig; print(sysconfig.get_path("purelib"))')}
mkdir -p "$dest" "$py_lib"
rm -f -- "$dest"/*.jar
cp "$work/lib/"*.jar "$dest/"
cp "$source_dir/scripts/erbench/equations.py" "$py_lib/regelsuche_srbench_equations.py"
# srbf imports the same estimator source that CAVA loads as its method module.
cp "$source_dir/research/srbench/experiment/methods/regelsuche/regressor.py" \
    "$py_lib/regelsuche_srbench_regressor.py"
python "$source_dir/research/srbench/installation.py" record \
    --source "$source_dir" --prefix "$prefix" --python-dir "$py_lib"
