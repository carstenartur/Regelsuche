#!/usr/bin/env bash
# Use the existing source-bound SDK installation; no second solver or Java bridge.
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
bash "$root/research/srbench/algorithms/regelsuche/install.sh"
