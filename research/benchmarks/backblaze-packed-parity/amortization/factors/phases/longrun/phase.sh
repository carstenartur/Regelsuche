#!/usr/bin/env bash
# Apply only allocation counters to the parent phase driver. Keep the two
# readings outside the codec timers. No JMH, JFR or GC profiler in this run.
set -euo pipefail
out=$(realpath "$1")
dir=$(realpath -m "$2")
mkdir "$dir"
cd "$(dirname "$0")"
sed -e 's/qualification_Locality/qualification_Factors/' -e 's/qualification_Payback/qualification_Factors/' ../../../economics/{chain,evict}.c > "$dir/helpers.c"
gcc -O2 -shared -fPIC -I"$J25/include" -I"$J25/include/linux" "$dir/helpers.c" -o "$dir/libfactors.so"
gcc -O2 -pthread ../../load.c -o "$dir/load"
sed -e '/long ns;$/a\            var alloc=(com.sun.management.ThreadMXBean)CPU; long before=alloc.getCurrentThreadAllocatedBytes();' \
    -e '/cpu = CPU.getCurrentThreadCpuTime()-cpu;/i\            long bytes=alloc.getCurrentThreadAllocatedBytes()-before; if (before<0 || bytes<0) throw new AssertionError();' \
    -e "s/append(post).append/append(post).append(',').append(bytes).append/" ../../Factors.java > "$dir/Factors.java"
"$J25/bin/javac" --release 25 -proc:none -cp "$out/classes" -d "$dir" "$dir/Factors.java"
echo fork,mode,phase,trial,n,pos,arm,ns,cpu,jit_ms,pre,post,bytes > "$dir/phase.csv"
for i in {0..7}; do
    taskset -c "${CPUS:-7,8}" "$J25/bin/java" --enable-native-access=ALL-UNNAMED -Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC -Djava.library.path="$dir" -cp "$dir:$out/classes" qualification.Factors "$i" tiered "$dir/load" repeat >> "$dir/phase.csv"
done
