#!/usr/bin/env bash
# Run from a fresh output directory with Linux, Python 3.9+ and JDK 25.
# bash /path/to/architecture-flow/run.sh /path/to/old-checkout /path/to/full [first-CPU]
# Old sources at 52ed095fdffba08ec3ef3031e8200c528177847d (same package as 18bd7f0).
# Build both trees first with mvn -B -pl regelsuche-math-algorithms -am compile,
# or export BEFORE_CP and AFTER_CP with absolute classpaths for their compiled classes.
set -euo pipefail
here=$(realpath "$(dirname "$0")")
old=$(realpath "${1:?Pass the baseline checkout}")
full=$(realpath "${2:?Pass the folder with data/, results.csv and formulas.csv}")
first=${3:-0}
package=regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific

classpath() {
    local module paths=()
    for module in core measurement-core egraph search validation math-algorithms; do
        paths+=("$1/regelsuche-$module/target/classes")
    done
    local IFS=:
    echo "${paths[*]}"
}

python3 - "$full/data" "$first" <<'PY'
from hashlib import sha256
import os
from pathlib import Path
import sys

first = int(sys.argv[2])
if not set(range(first, first + 3)) <= os.sched_getaffinity(0):
    raise SystemExit('Specify the first of three available consecutive CPU IDs')
digest = sha256()
for path in sorted(Path(sys.argv[1]).glob('*.csv')):
    digest.update(path.name.encode() + b'\0' + sha256(path.read_bytes()).digest())
if digest.hexdigest() != 'c4fd0d7e225297c1e0c2cbe7c95157f4b8fe02eab002378f8882d781ad5299db':
    raise SystemExit('Expected the original 41 normalized CSV files')
PY

before_cp=${BEFORE_CP:-$(classpath "$old")}
after_cp=${AFTER_CP:-$(classpath "$(realpath "$here/../../..")")}
mkdir before after
mkdir before/{generated,classes,rs} after/{classes,rs}
python3 "$here/baseline/adapt.py" "$old/$package" before/generated
javac -cp "$before_cp" -d before/classes before/generated/*.java "$here/baseline/Full.java"
javac -cp "$after_cp" -d after/classes "$here/TraceProbe.java"

run_arm() (
    cd "$1"
    ln -s "$full/data" data
    export CP="$PWD/classes:$2"
    pids=()
    for i in 0 1 2; do
        taskset -c "$((first + i))" python3 "$here/run.py" "$i" 3 "$3" >"w$i" &
        pids+=("$!")
    done
    failed=0
    for pid in "${pids[@]}"; do wait "$pid" || failed=1; done
    exit "$failed"
)

run_arm before "$before_cp" Full
run_arm after "$after_cp" TraceProbe
python3 "$here/compare.py" --reference "$full"
