#!/usr/bin/env bash
# Smoke test dispatch decisions in separate JVMs using a boundary fixture.
set -euo pipefail
base=$(realpath "$1")
dir=$(realpath "$2")
root=$(realpath -m "$3")
mkdir "$root"
cd "$(dirname "$0")"
export PYTHONDONTWRITEBYTECODE=1
python3 populate.py "$base" "$dir" "$root/fixture"
sha=$(basename "$root"/fixture/*.class .class)
vm=$("$J28/bin/java" -XshowSettings:properties -version 2>&1 | awk '/java.runtime.version =/ {print $3}')
printf 'bytes,build_calls,stored_calls,vm,sha256\n4096,10,5,%s,%s\n' "$vm" "$sha" >"$root/test.csv"
check() {
  local result
  result=$(bash auto.sh "$base" "$dir" "$root/test.csv" "$root/cache" "$1" "$2")
  echo "$1 $2 $result"
  [[ ${result%% *} == "$3" ]]
}
check 4096 9 packed
test ! -e "$root/cache"
check 2048 100 packed-unmeasured
check 4096 10 vector-built
check 4096 4 packed
check 4096 5 vector-stored
# Only corrupt the fixture link, never a user cache.
rm "$root/cache/$sha.class"
echo invalid >"$root/cache/$sha.class"
check 4096 10 packed-fallback
