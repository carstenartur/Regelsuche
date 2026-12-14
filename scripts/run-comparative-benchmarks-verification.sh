#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

if (( $# != 0 )); then
  echo 'This wrapper accepts no arguments. Run mvn -B -ntp -Pfull verify directly for custom Maven options.' >&2
  exit 2
fi

exec mvn -B -ntp -Pfull verify
