#!/usr/bin/env bash
set -euo pipefail
base=$(realpath "$1")
dir=$(realpath "$2")
cd "$(dirname "$0")"
"$J28/bin/javac" --add-modules jdk.incubator.vector -proc:none -cp "$dir:$base/classes" -d "$dir/client" Adaptive.java
