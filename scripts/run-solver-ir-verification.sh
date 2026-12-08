#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/.."
mkdir -p build/logs
mvn --batch-mode --no-transfer-progress -pl regelsuche-solver-ir -am \
  "-Dregelsuche.solverIr.outputDirectory=$PWD/regelsuche-solver-ir/build/reports/solver-ir" \
  verify "$@" 2>&1 | tee build/logs/solver-ir-validation.log
