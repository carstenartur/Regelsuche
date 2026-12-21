#!/usr/bin/env bash
set -euo pipefail
out=$(realpath "$1")
cd "$(dirname "$0")"

gcc -O2 -shared -fPIC -I"$J25/include" -I"$J25/include/linux" usage.c -o "$out/libusage.so"
"$J25/bin/javac" --release 25 -cp "$out" -d "$out" Pages.java
echo jdk,fork,touch,trial,arm,wall,cpu,user,user_us,sys_us,minor,major > "$out/pages.csv"
jdks=("$J25" "$J27" "$J28")
for fork in 0 1 2; do
  for i in 0 1 2; do
    java=${jdks[$(((fork+i)%3))]}/bin/java
    for j in 0 1; do
      touch=$(((fork+i+j)%2))
      flag=-XX:-AlwaysPreTouch
      if [[ $touch == 1 ]]; then flag=-XX:+AlwaysPreTouch; fi
      "$java" --enable-native-access=ALL-UNNAMED -Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC "$flag" -Djava.library.path="$out" -cp "$out" qualification.Pages "$fork" "$touch" >> "$out/pages.csv"
    done
  done
done
