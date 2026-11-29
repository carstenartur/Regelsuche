#!/usr/bin/env bash
set -euo pipefail
study_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
repository=$(git -C "$study_dir" rev-parse --show-toplevel)
java_bin=${BIO_JAVA_HOME:+$BIO_JAVA_HOME/bin/}
dependency_root=${BIO_DEPENDENCY_ROOT:-$HOME/.m2/repository}
jackson=${BIO_JACKSON_CLASSPATH:-$dependency_root/com/fasterxml/jackson/core/jackson-annotations/2.22/jackson-annotations-2.22.jar:$dependency_root/com/fasterxml/jackson/core/jackson-core/2.22.4/jackson-core-2.22.4.jar:$dependency_root/com/fasterxml/jackson/core/jackson-databind/2.22.4/jackson-databind-2.22.4.jar}
build_dir=$(mktemp -d "${TMPDIR:-/tmp}/regelsuche-biology.XXXXXX")
trap 'rm -rf -- "$build_dir"' EXIT
sourcepath="$repository/regelsuche-core/src/main/java:$repository/regelsuche-math-algorithms/src/main/java:$repository/regelsuche-optimization-sdk/src/main/java:$repository/regelsuche-validation/src/main/java:$repository/regelsuche-search/src/main/java:$repository/regelsuche-egraph/src/main/java:$repository/regelsuche-plugin-api/src/main/java"
# Existing dependencies have serial/try warnings; do not modify library sources for this study.
"${java_bin}javac" --release 25 -encoding UTF-8 -Xlint:all,-serial,-try -Werror -cp "$jackson" -sourcepath "$sourcepath" -d "$build_dir" "$study_dir/BiologyStudy.java"
# The new consumer itself must pass the complete warning gate.
"${java_bin}javac" --release 25 -encoding UTF-8 -Xlint:all -Werror -cp "$build_dir:$jackson" -sourcepath "" -d "$build_dir" "$study_dir/BiologyStudy.java"
"${java_bin}java" -cp "$build_dir:$jackson" BiologyStudy "$study_dir/models.json" "$study_dir/results.json" "$(git -C "$repository" rev-parse HEAD)"
BIO_TEST_JAVA="${java_bin}java" BIO_TEST_CLASSPATH="$build_dir:$jackson" python "$study_dir/verify_biology.py"
