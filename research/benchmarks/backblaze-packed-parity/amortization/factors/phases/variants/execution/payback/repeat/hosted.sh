#!/usr/bin/env bash
# GitHub-hosted Ubuntu. Only the private copy of perf receives CAP_PERFMON.
set -euo pipefail
export LC_ALL=C
here=$(cd "$(dirname "$0")" && pwd)
out=${RUNNER_TEMP:?}/parity-output
mkdir -p "$out"
cd "$here"
if [[ $1 == probe ]]; then
  {
    uname -smr
    lscpu | grep -Ei 'model name|vendor id|hypervisor vendor|architecture|cpu\(s\):' || true
    cat /proc/sys/kernel/perf_event_paranoid
    ls /sys/bus/event_source/devices || true
  } | tee "$out/host.txt"
  gcc -O2 -Wall -Wextra -Werror counters.c -o "$RUNNER_TEMP/probe"
  "$RUNNER_TEMP/probe" | tee "$out/probe.csv" || test "${PIPESTATUS[0]}" = 1
  if ! perf --version; then
    sudo apt-get -qq update
    sudo apt-get -qq install -y --no-install-recommends linux-tools-generic
    bin=$(find -L /usr/lib/linux-tools* -name perf -type f | sort -V | tail -1)
    test -x "$bin"
    dirname "$bin" >> "$GITHUB_PATH"
    export PATH="$(dirname "$bin"):$PATH"
  fi
  perf --version | tee -a "$out/host.txt"
  # Never change perf_event_paranoid or run the benchmark JVM as root.
  if ! perf stat -e cycles:u -- true 2>"$out/unprivileged.txt"; then
    cat "$out/unprivileged.txt"
    src=$(command -v perf)
    file -L "$src"
    if ! file -L "$src" | grep -q ELF; then
      src=$(find -L /usr/lib/linux-tools* -type f -name perf | sort -V | tail -1)
    fi
    echo "Using system perf binary $src"
    test -x "$src"
    install -d -m 700 "$RUNNER_TEMP/pmu-bin"
    exe="$RUNNER_TEMP/pmu-bin/perf"
    sudo install -m 755 -o root -g root "$src" "$exe"
    sudo setcap cap_perfmon=ep "$exe"
    getcap "$exe"
    echo "$RUNNER_TEMP/pmu-bin" >> "$GITHUB_PATH"
    export PATH="$RUNNER_TEMP/pmu-bin:$PATH"
  fi
  events=""
  for event in cycles instructions cache-misses; do
    if perf stat -x, -e "$event:u" -- python3 -c 'sum(range(2000000))' 2>"$out/$event.txt" &&
       grep -Eq '^[1-9][0-9]*,' "$out/$event.txt"; then
      events="${events:+$events,}$event:u"
    fi
    cat "$out/$event.txt"
  done
  if [[ $events != cycles:u* ]]; then
    echo "NO_HARDWARE_CYCLES: no positive user-mode cycles on this VM" | tee "$out/status.txt" >> "$GITHUB_STEP_SUMMARY"
    echo "NO_HARDWARE_CYCLES"
    echo "supported=false" >> "$GITHUB_OUTPUT"
    exit 0
  fi
  echo "EVENTS=$events" >> "$GITHUB_ENV"
  echo "supported=true" >> "$GITHUB_OUTPUT"
  exit 0
fi
[[ $1 == measure ]]
work=$(mktemp -d)
export J25=$JAVA_HOME J28=$JAVA_HOME
if [[ ${MEASURE_JDK:-25} == 28 ]]; then
  python3 ea.py "$work/ea.tar.gz" | tee "$out/archive.txt"
  mkdir "$work/ea"
  tar -xzf "$work/ea.tar.gz" -C "$work/ea" --strip-components=1
  export J28=$work/ea
fi
"$J28/bin/java" -version 2>&1 | tee "$out/java.txt"
lib=$work/lib
mkdir "$lib"
for item in org/openjdk/jmh/jmh-core/1.37/jmh-core-1.37 org/openjdk/jmh/jmh-generator-annprocess/1.37/jmh-generator-annprocess-1.37 org/apache/commons/commons-math3/3.6.1/commons-math3-3.6.1 net/sf/jopt-simple/jopt-simple/5.0.4/jopt-simple-5.0.4; do
  dest="$lib/${item##*/}.jar"
  curl -fsSL --retry 2 "https://repo.maven.apache.org/maven2/$item.jar" -o "$dest" ||
    curl -fsSL --retry 4 "https://maven-central.storage-download.googleapis.com/maven2/$item.jar" -o "$dest"
done
git init -q "$work/bb"
git -C "$work/bb" fetch -q --depth=1 https://github.com/Backblaze/JavaReedSolomon.git d3c481dc69471e0c47ff6f67f33d53bde941675e
git -C "$work/bb" checkout -q --detach FETCH_HEAD
bash ../../../../longrun/prepare.sh "$work/bb" "$lib" "$work/base"
bash ../../build.sh "$work/base" "$lib" "$work/fixed"
export CPUS=$(python3 -c 'import os; print(",".join(map(str, sorted(os.sched_getaffinity(0))[:2])))')
# perf 7 ARM can fail resolving its implicit Default group (#slots).
# Give only eventless stat probes a real event. Explicit JMH lists pass through.
export REAL_PERF=$(command -v perf)
mkdir "$work/bin"
cat > "$work/bin/perf" <<'WRAPPER'
#!/usr/bin/env bash
set -eu
if [[ $1 == stat && " $* " != *" -e "* && " $* " != *" --event "* ]]; then
  shift
  exec "$REAL_PERF" stat -e cycles:u "$@"
fi
exec "$REAL_PERF" "$@"
WRAPPER
chmod +x "$work/bin/perf"
export PATH="$work/bin:$PATH"
perf stat -- true
BYTES=4096 bash perfnorm.sh "$work/base" "$lib" "$work/fixed" "$out/jmh"

python3 - "$out/jmh/perfnorm.json" <<'PYOUT'
import json,sys
for r in json.load(open(sys.argv[1])):
    for k,m in [('wall',r['primaryMetric']),*r['secondaryMetrics'].items()]:
        print('RESULT',r['params']['variant'],k,m['scoreUnit'],json.dumps(m.get('rawData',[]),separators=(',',':')))
PYOUT
