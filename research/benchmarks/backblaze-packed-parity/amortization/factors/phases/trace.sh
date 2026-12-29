#!/usr/bin/env bash
set -euo pipefail
out=$(realpath -m "$2")
bb=$(realpath "$1")
cd "$(dirname "$0")"
mkdir "$out"
# Share the pinned upstream, native helpers, classes and VM layout of the parent.
sed '/^modes=/,$d' ../run.sh > "$out/setup"
(cd ..; sed '/^cd /d' "$out/setup" | bash -s -- "$bb" "$out/classes")
cp="$out/classes"
sed -e '/long ns;$/a\            Trace.Arm event = Trace.begin(condition,trial,n,arm);' \
    -e '/cpu = CPU.getCurrentThreadCpuTime()-cpu;/i\            event.commit();' \
    -e 's/if (condition.equals("flush") || condition.equals("sham"))/if ((trial<0 || !Boolean.getBoolean("plain")) \&\& (condition.equals("flush") || condition.equals("sham")))/' \
    ../Factors.java > "$out/Factors.java"
"$J25/bin/javac" --release 25 -cp "$cp" -d "$out" "$out/Factors.java" Trace.java
for i in {0..7}; do
  for k in 0 1 2; do
    modes=(original trace plain)
    mode=${modes[$(((i+k)%3))]}
    dest="$out/$mode-$i"
    opts=(-cp "$cp" qualification.Factors "$i" tiered "$cp/load" repeat)
    if [[ $mode != original ]]; then
      opts=("-Xlog:jit+compilation=debug:file=$dest.log:uptimemillis" "-Dplain=$([[ $mode == plain ]] && echo true || echo false)" -cp "$out:$cp" qualification.Trace "$i" "$cp/load" "$dest.jfr")
    fi
    echo "$dest" >&2
    taskset -c 1,2 "$J25/bin/java" --enable-native-access=ALL-UNNAMED -Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC -Djava.library.path="$cp" "${opts[@]}" > "$dest.csv"
  done
done
