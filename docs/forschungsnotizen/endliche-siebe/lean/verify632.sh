#!/usr/bin/env bash
# Linux, Lean 4.33.1 with the matching leanc. No checkout files are changed.
set -euo pipefail
cd "$(dirname "$0")"
lean --version
build=$(mktemp -d)
trap 'rm -rf -- "$build"' EXIT
export LEAN_PATH="$build"
lean -o "$build/Sieve632.olean" -c "$build/Sieve632.c" Sieve632.lean
leanc -DLEAN_EXPORTING -O3 -fPIC -shared "$build/Sieve632.c" -o "$build/libSieve632.so"
opts=(-Dinterpreter.prefer_native=true --plugin="$build/libSieve632.so")
lean "${opts[@]}" -o "$build/Bridge632.olean" Bridge632.lean
lean "${opts[@]}" Blocks632.lean
