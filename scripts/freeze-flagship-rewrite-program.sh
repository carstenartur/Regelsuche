#!/usr/bin/env bash
set -euo pipefail

if [[ $# -ne 6 ]]; then
  cat >&2 <<'USAGE'
usage: scripts/freeze-flagship-rewrite-program.sh \
  <repository-commit> \
  <validation-private.json> \
  <final-test-private.json> \
  <preregistration.json> \
  <architecture-decision.json> \
  <public-output-directory>
USAGE
  exit 2
fi

repository_root=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd -P)
cd "$repository_root"

require_clean_commit() {
  local current status
  current=$(git rev-parse --verify HEAD)
  status=$(git status --porcelain --untracked-files=all)
  if [[ ! $1 =~ ^[0-9a-f]{40}$ || $1 != "$current" || -n "$status" ]]; then
    echo "flagship freeze requires the requested commit and a clean checkout" >&2
    exit 2
  fi
}

require_clean_commit "$1"
java scripts/FlagshipFreezeLauncher.java --validate "$@"
mvn -B -ntp -pl app -am -DskipTests package
require_clean_commit "$1"
exec java scripts/FlagshipFreezeLauncher.java --assemble "$@"
