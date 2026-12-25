#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
repo=$(cd "$here/../../../../.." && pwd)
codec=$(cd "$1" && pwd)
lib=$(cd "$2" && pwd)
out=$(realpath -m "$3")
mkdir -p "$out/generated" "$out/classes"
cd "$repo"
(cd "$lib" && sha256sum -c "$here/../../amortization/factors/phases/jars.sha256")
sources=()
while read -r blob file; do
    [[ $(git hash-object --no-filters "$codec/$file") == "$blob" ]]
    sources+=("$codec/$file")
done < "$here/../upstream.blobs"
[[ ${#sources[@]} == 17 ]]
javac=(java --add-modules jdk.unsupported,java.management -m jdk.compiler/com.sun.tools.javac.Main -d "$out/classes")
sp=regelsuche-core/src/main/java:regelsuche-math-algorithms/src/main/java:regelsuche-optimization-sdk/src/main/java
"${javac[@]}" -proc:none -sourcepath "$sp" "${sources[@]}" "$here/../../PackedCodingLoop.java" \
    "$here/../LoopReader.java" "$here/../Discovery.java" "$here/Extract.java"
java -cp "$out/classes" Extract "$codec/src/main/java/com/backblaze/erasure/InputOutputByteTableCodingLoop.java" > "$out/descriptor"
python3 "$here/emit.py" "$out/descriptor" "$out/generated"
cp="$out/classes"
for jar in "$lib"/*.jar; do cp="$cp:$jar"; done
"${javac[@]}" --add-modules jdk.incubator.vector -cp "$cp" -processor org.openjdk.jmh.generators.BenchmarkProcessor \
    "$out/generated/"*.java "$here/Guarded.java" "$here/Study.java"
mapfile -t names < "$out/generated/names"
java --add-modules jdk.incubator.vector -cp "$cp" tuning.Study "${names[@]}"
