#!/usr/bin/env bash
set -euo pipefail
out=$(realpath -m "$1")
mkdir "$out"
cd "$(dirname "$0")"
python3 resolution.py > "$out/resolution.txt"
gcc -O2 -shared -fPIC -I"$J25/include" -I"$J25/include/linux" probe.c -o "$out/libprobe.so"
"$J25/bin/javac" --release 21 -d "$out" Probe.java Update.java Timeline.java
cd "$out"
for j in "$J25" "$J27" "$J28" "$J21";do
  "$j/bin/java" -version 2>>versions.txt
  "$j/bin/java" --enable-native-access=ALL-UNNAMED -Djava.library.path=. Probe full >> samples.csv
done
for j in "$J21" "$J25" "$J27" "$J28"; do "$j/bin/java" Update >> update.csv;done
echo jdk,pass,wall_ns,cpu_ns,user_ns >timeline.csv
for j in "$J21" "$J25" "$J27" "$J28"; do "$j/bin/java" Timeline >> timeline.csv; done
