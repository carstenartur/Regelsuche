#!/usr/bin/env bash
set -euo pipefail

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
if ! grep -q -- '--profile' "$cli" || ! grep -q -- '--selection' "$cli" ||
        ! grep -q 'CV_SYMBOLIC' "$cli" || ! grep -q 'CV_STABLE' "$cli" ||
        ! grep -Fq 'RepeatedEquationValidation.fitStable(' "$cli" ||
        ! grep -q 'CV_REGULARIZED' "$cli" || ! grep -Fq 'RepeatedEquationValidation.fitRegularized(' "$cli" ||
        ! grep -Fq 'CV_MODEL_' "$cli"; then
    echo 'The selected SDK lacks SRBench profiles, refit stability checks or regularized models.' >&2
    exit 2
fi

# Stage a fresh classpath so an earlier SDK or dependency cannot win a wildcard lookup.
dest="${CONDA_PREFIX:?activate the SRBench environment first}/share/regelsuche"
(
    cd "$source_dir"
    mvn -B -ntp -pl regelsuche-discovery-sdk -am -Dmaven.test.skip=true \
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
