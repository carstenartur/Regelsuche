#!/usr/bin/env bash
# Run in a fresh directory without modifying an existing upstream checkout.
set -euo pipefail
note=$(cd "$(dirname "$0")" && pwd)
pin=f2f0c90ef8c36b236fac19b05d9eff248c012b10
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
cd "$work"
git init -q
git fetch --depth 1 https://github.com/anotb/erdos-687-log-gain.git "$pin"
git checkout -q --detach FETCH_HEAD
test "$(git rev-parse HEAD)" = "$pin"
cd survivors/quantitative
sha256sum --quiet -c verification/inputs.sha256
test "$(cat lean-toolchain)" = leanprover/lean4:v4.34.1
lean --version
cp "$note"/Relative{,Transfer,Count}.lean .
lean -DwarningAsError=true Relative.lean
lake exe cache get
lake env lean -DwarningAsError=true -o RelativeTransfer.olean RelativeTransfer.lean
lake build Solution
lake env lean Audit.lean
LEAN_PATH="$PWD" lake env lean -DwarningAsError=true RelativeCount.lean | tee relative.log
grep -Fx "'RelativeCount.relative' depends on axioms: [propext, Classical.choice, Quot.sound]" relative.log
