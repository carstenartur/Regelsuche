#!/usr/bin/env bash
set -euo pipefail
base=$(realpath "$1")
dir=$(realpath "$2")
profile=$(realpath "$3")
root=$(realpath -m "$4")
bytes=$5
calls=$6
cd "$(dirname "$0")"
export PYTHONDONTWRITEBYTECODE=1
# Use a hard link named by the locally calibrated bytecode digest.
sha=$(awk -F, 'NR==2 {print $5}' "$profile")
[[ $sha =~ ^[0-9a-f]{64}$ ]] || exit 2
file="$root/$sha.class"
"$J28/bin/java" --add-modules jdk.incubator.vector -cp "$dir/client:$dir:$base/classes" qualification.Adaptive "$profile" "$bytes" "$calls" "$file" "$base" "$dir" "$root"
