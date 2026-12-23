#!/usr/bin/env bash
# No downloads, source rewriting, classpath dependencies or annotation processors.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
repo=$(cd "$here/../../../.." && pwd)
codec=$(cd "${1:?supply JavaReedSolomon checkout}" && pwd)
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cd "$repo"
sources=()
while read -r blob file; do
    if [[ $(git hash-object --no-filters "$codec/$file") != "$blob" ]]; then
        echo "Unexpected upstream source: $file" >&2
        exit 1
    fi
    sources+=("$codec/$file")
done < "$here/upstream.blobs"
[[ ${#sources[@]} == 17 ]]
echo "Verified 17 pinned upstream blobs"
math=regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/iteration
javac_cmd=(java -m jdk.compiler/com.sun.tools.javac.Main -proc:none -d "$out")
"${javac_cmd[@]}" "${sources[@]}"
"${javac_cmd[@]}" -cp "$out" -Xlint:all -Werror "$here"/*.java \
    regelsuche-core/src/main/java/de/regelsuche/ast/iteration/TableXorReduction.java \
    "$math"/{TableXorLoopInterchange,TableXorPacking,PackedParityPlan,SharedByteXor}.java
shift
if (( $# == 0 )); then
    java -cp "$out" CheckDiscovery "$codec/src/main/java/com/backblaze/erasure"
else
    java -cp "$out" Suggest "$@"
fi
