#!/usr/bin/env bash
# Explicitly check access and avoid writing zero-valued results for missing PMUs.
set -euo pipefail
out=$(realpath "$1")
lib=$(realpath "$2")
dir=$(realpath -m "$3")
mkdir "$dir"
cd "$(dirname "$0")"
gcc -O2 ../../../economics/probe.c -o "$dir/probe"
{
  uname -smr
  "$J25/bin/java" -version
  grep -m1 'model name' /proc/cpuinfo
  echo "requested cpus ${CPUS:-7,8}"
  if grep -qw hypervisor /proc/cpuinfo; then echo 'hypervisor flag present'; fi
  if command -v systemd-detect-virt >/dev/null; then systemd-detect-virt || true; fi
  if command -v perf >/dev/null; then perf --version; else echo 'perf unavailable'; fi
  "$dir/probe"
} > "$dir/probe.txt" 2>&1
cat "$dir/probe.txt"
if grep -q 'hypervisor flag present' "$dir/probe.txt" || [[ $(grep -c '^available$' "$dir/probe.txt" || true) != 3 ]] || ! command -v perf >/dev/null; then
  echo 'Physical-host counter run unavailable' >&2
  exit 2
fi
if command -v systemd-detect-virt >/dev/null && systemd-detect-virt --quiet; then exit 2; fi
perf stat -e cycles,ref-cycles,cache-misses -- true 2>"$dir/perf-check.txt"
if grep -Eq 'not supported|not counted' "$dir/perf-check.txt"; then exit 2; fi
for n in 28 32 48 64; do
  for arm in default packed; do
    taskset -c "${CPUS:-7,8}" "$J25/bin/java" -Djava.io.tmpdir="$dir" -cp "$out/bench:$out/classes:$lib/*" org.openjdk.jmh.Main qualification.Series.series -f 5 -wi 5 -i 6 -w 500ms -r 500ms -prof perfnorm:events=cycles,ref-cycles,cache-misses -p arm="$arm" -p calls="$n" -foe true -jvmArgs "-Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC" -rf json -rff "$dir/$n-$arm.json"
  done
done
