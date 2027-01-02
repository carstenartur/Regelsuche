#!/usr/bin/env bash
# Run in a fresh directory with an absolute CP for Regelsuche and dependencies.
set -euo pipefail
q=$(realpath "$(dirname "$0")")
(cd "$q" && sha256sum --quiet -c protocol.sha256)
if (( $# > 1 )) || [[ ${1:-matched} != matched ]]; then exit 2; fi
mkdir classes
javac -proc:none -Xlint:all,-path -Werror -cp "$CP" -d classes "$q/SelectionTrial.java"
python3 -B "$q/trial.py" generate "$@"
python3 -B "$q/trial.py" predict "$@"
python3 -B "$q/trial.py" score "$@"
