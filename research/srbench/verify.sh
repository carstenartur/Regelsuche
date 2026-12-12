#!/usr/bin/env bash
# Run with Java 25, Maven 3.9.9+, Python, numpy, sympy, pandas, scikit-learn,
# PyYAML, pytest and pytest-order in the active environment.
set -euo pipefail

root=$(cd "$(dirname "$0")/../.." && pwd)
adapter="$root/research/srbench"
dest=$(mktemp -d)
trap 'rm -rf "$dest"' EXIT
export GIT_LFS_SKIP_SMUDGE=1
benchmark=$(python - "$adapter/upstream.json" <<'PY'
import json, sys
print(json.load(open(sys.argv[1], encoding='utf-8'))['dev_commit'])
PY
)
git init -q "$dest/benchmark"
git -C "$dest/benchmark" fetch -q --depth=1 "${SRBENCH_REPOSITORY:-https://github.com/cavalab/srbench.git}" "$benchmark"
git -C "$dest/benchmark" checkout -q --detach FETCH_HEAD
test "$(git -C "$dest/benchmark" rev-parse HEAD)" = "$benchmark"
cp -r "$adapter/algorithms/regelsuche" "$dest/benchmark/algorithms/"
cp -r "$adapter/experiment/methods/regelsuche" "$dest/benchmark/experiment/methods/"
(cd "$dest/benchmark" && python scripts/check_method_layout.py)
export CONDA_PREFIX="$dest/prefix"
export REGELSUCHE_PYTHON_DIR="$dest/modules"
unset REGELSUCHE_CLASSPATH REGELSUCHE_REVISION
REGELSUCHE_SOURCE="$root" bash "$dest/benchmark/algorithms/regelsuche/install.sh"
export PYTHONPATH="$dest/benchmark/experiment:$REGELSUCHE_PYTHON_DIR"
python "$adapter/installation.py" check --prefix "$CONDA_PREFIX"
python -m pytest -q "$adapter/test_regressor.py" "$adapter/test_provider_catalog.py" "$adapter/test_native_export.py" \
  "$adapter/test_compare.py" "$adapter/test_surface_audit.py" \
  "$root/research/srbf/test_worker.py" "$root/research/srbf/test_export.py" "$root/research/srbf/test_provider_transport.py"
cd "$dest/benchmark/experiment"
python -m pytest -q test_algorithm.py test_evaluate_model.py --ml regelsuche
python "$adapter/run_examples.py" "${SRBENCH_RESULTS:-$root/target/srbench}"
