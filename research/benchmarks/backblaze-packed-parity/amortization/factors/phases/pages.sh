#!/usr/bin/env bash
set -euo pipefail
out=$(realpath "$1")
cd "$(dirname "$0")"
cp="$out/classes"
mkdir "$out/probe"
gcc -O2 -shared -fPIC -I"$J25/include" -I"$J25/include/linux" ../../economics/usage.c -o "$out/probe/libusage.so"
sed 's/private static native void snapshot/static native void snapshot/' ../../economics/Pages.java > "$out/probe/Pages.java"
sed -e '/static { System.loadLibrary/a\    static { System.loadLibrary("usage"); }\n    private final long[] before=new long[4], after=new long[4];' \
    -e '/long ns;$/a\            before[2]=after[2]=-1; Pages.snapshot(before);' \
    -e '/cpu = CPU.getCurrentThreadCpuTime()-cpu;/i\            Pages.snapshot(after); if(before[2]<0 || after[2]<before[2]) throw new AssertionError();' \
    -e "s/append(post).append/append(post).append(',').append(after[2]-before[2]).append(',').append(after[3]-before[3]).append/" ../Factors.java > "$out/probe/Factors.java"
"$J25/bin/javac" --release 25 -cp "$cp" -d "$out/probe" "$out/probe/"*.java
for i in {0..7}; do
  for k in 0 1; do
    opts=()
    mode=demand
    if (( (i+k)%2 )); then opts=(-XX:+AlwaysPreTouch); mode=touch; fi
    echo "$mode-$i" >&2
    taskset -c 1,2 "$J25/bin/java" --enable-native-access=ALL-UNNAMED -Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC "${opts[@]}" -Djava.library.path="$out/probe:$cp" -cp "$out/probe:$cp" qualification.Factors "$i" tiered "$cp/load" repeat > "$out/$mode-$i.csv"
  done
done
