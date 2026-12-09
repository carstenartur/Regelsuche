#!/usr/bin/env bash
set -euo pipefail

# The upstream image runs this script in its activated base environment.
revision=baea77640bc16cffa9809b93668ac769f0098efa
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
source_repo=${REGELSUCHE_REPOSITORY:-https://github.com/carstenartur/Regelsuche.git}
git init -q "$work/source"
git -C "$work/source" fetch -q --depth=1 "$source_repo" "$revision"
git -C "$work/source" checkout -q --detach FETCH_HEAD
test "$(git -C "$work/source" rev-parse HEAD)" = "$revision"
(
  cd "$work/source"
  mvn -B -ntp -pl regelsuche-discovery-sdk -am -Dmaven.test.skip=true \
      -DincludeScope=runtime package dependency:copy-dependencies
)
sdk="$work/source/regelsuche-discovery-sdk/target"
dest="${CONDA_PREFIX:?activate the SRBench environment first}/share/regelsuche"
mkdir -p "$dest"
cp "$sdk"/dependency/*.jar "$dest/"
cp "$sdk"/regelsuche-discovery-sdk-[0-9]*.jar "$dest/"
py_lib=${REGELSUCHE_PYTHON_DIR:-$(python -c 'import sysconfig; print(sysconfig.get_path("purelib"))')}
mkdir -p "$py_lib"
cp "$work/source/scripts/erbench/equations.py" "$py_lib/regelsuche_srbench_equations.py"
