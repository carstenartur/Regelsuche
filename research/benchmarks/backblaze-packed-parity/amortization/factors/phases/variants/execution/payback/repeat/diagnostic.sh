#!/usr/bin/env bash
# Linux only. Same kernel and alternating order as Life, bracketed by worker samples.
set -euo pipefail
base=$(realpath "$1")
lib=$(realpath "$2")
dir=$(realpath "$3")
dest=$(realpath -m "$4")
mkdir "$dest"
cd "$(dirname "$0")"
cp="$dir:$base/classes:$lib/*"
"$J28/bin/javac" --add-modules jdk.incubator.vector -cp "$cp" -processor org.openjdk.jmh.generators.BenchmarkProcessor -h "$dest" -d "$dest" Worker.java
gcc -O2 -Wall -Wextra -Werror -fPIC -shared -I"$dest" -I"$J28/include" -I"$J28/include/linux" worker.c -o "$dest/worker.so"
python3 ../cached.py "$base" "$dir" "$dest/cache" > "$dest/build"
cache=$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["folder"])' "$dest/build")
for b in 20 21; do
  taskset -c "${CPUS:-7,8}" "$J28/bin/java" --add-modules jdk.incubator.vector -Djava.io.tmpdir="$dest" -cp "$dest:$cache:$cp" org.openjdk.jmh.Main qualification.Worker.measure -foe true -p block="$b" -jvmArgs "--add-modules=jdk.incubator.vector --enable-native-access=ALL-UNNAMED -Xms256m -Xmx256m -XX:ActiveProcessorCount=2 -XX:+UseG1GC -Ddiagnostic.lib=$dest/worker.so -Ddiagnostic.dir=$dest" -rf json -rff "$dest/$b.json" >"$dest/$b.log"
done
