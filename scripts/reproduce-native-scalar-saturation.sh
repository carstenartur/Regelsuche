#!/usr/bin/env bash
set -euo pipefail

if [[ $# -lt 2 || ( "$2" != "--host-only" && "$2" != "--with-container" ) ]]; then
    echo "Usage: $0 <new evidence directory> --host-only|--with-container [Maven options]" >&2
    exit 2
fi
if [[ "$2" == "--with-container" ]]; then
    cat >&2 <<'MAVEN_REPRODUCTION'
The legacy scalar container entry point is retired. Run its Maven replacement:
  mvn -B -ntp -Pnative-scalar-reproduction -pl regelsuche-release -am verify
NativeScalarReproductionIT compares two independent Maven source builds and the
pinned Dockerfile.native-scalar worker, including the actual independent SymPy
reference and the complete canonical file set. Reports are written under:
  regelsuche-release/target/reports/native-scalar-reproduction/
MAVEN_REPRODUCTION
    exit 2
fi
output=$(realpath -m "$1")
mode=$2
shift 2
root=$(git rev-parse --show-toplevel)
revision=$(git -C "$root" rev-parse --verify HEAD)
mkdir -p "$(dirname "$output")"
mkdir "$output"
diagnostics=${REGELSUCHE_RUN_SCALAR_DIAGNOSTICS:-0}
if [[ "$diagnostics" == 1 ]]; then
    mkdir "$output/diagnostics"
fi
source_area=$(mktemp -d)
trap 'rm -rf "$source_area"' EXIT
# Both candidate sources are independently extracted before their Maven builds.
for name in first second; do
    checkout="$source_area/$name"
    mkdir "$checkout"
    git -C "$root" archive --format=tar "$revision" | tar -xf - -C "$checkout"
done
for name in first second; do
    checkout="$source_area/$name"
    (
        cd "$checkout"
        # Reproduce through the Maven reactor, not an additional Gradle host driver.
        # The runtime classpath is generated from this clean, unpacked source tree.
        REGELSUCHE_PREPARATION_REVISION="$revision" mvn -B -ntp -pl regelsuche-benchmarks -am "$@" \
            -DskipTests package \
            org.apache.maven.plugins:maven-dependency-plugin:3.8.1:build-classpath \
            -DincludeScope=runtime -Dmdep.outputFile=target/native-scalar-runtime-classpath.txt
        runtime_classpath=$(cat regelsuche-benchmarks/target/native-scalar-runtime-classpath.txt)
        [[ -n "$runtime_classpath" ]]
        REGELSUCHE_PREPARATION_REVISION="$revision" java \
            -cp "regelsuche-benchmarks/target/classes:$runtime_classpath" \
            de.regelsuche.benchmarks.ComparativeBenchmarkMain --native-scalar-comparison \
            scripts/sympy_rule_reference/reference.py "$revision" "$output/$name"
        if [[ "$diagnostics" == 1 ]]; then
            java -cp "regelsuche-benchmarks/target/classes:$runtime_classpath" \
                de.regelsuche.benchmarks.ComparativeBenchmarkMain --native-scalar-diagnostics \
                "$revision" "$output/diagnostics/$name.json"
        fi
    ) > "$output/$name.log" 2>&1
done
diff -qr "$output/first" "$output/second"
printf '%s\n' "$revision" > "$output/source-revision.txt"
(cd "$output/first" && find . -type f -print0 | sort -z | xargs -0 sha256sum) > "$output/checksums.txt"
printf 'source=%s scope=%s canonical-files=%s\n' "$revision" "$mode" "$(wc -l < "$output/checksums.txt")"
