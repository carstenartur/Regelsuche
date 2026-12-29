#!/usr/bin/env bash
set -euo pipefail
out=$(realpath "$1")
lib=$(realpath "$2")
cd "$(dirname "$0")"
work="$out/agent"
mkdir "$work"
cp="$out/grid:$out/bench:$out/classes:$lib/*"
"$J25/bin/javac" --release 25 -proc:none -cp "$cp" -d "$work" Footprint.java
echo 'Premain-Class: qualification.Footprint' > "$work/manifest"
"$J25/bin/jar" cfm "$work/agent.jar" "$work/manifest" -C "$work" qualification
echo variant,plan_bytes,cache_bytes,union_bytes,entries,full_entries,full_cache_bytes > "$out/footprint.csv"
for v in default old counts scratch cache all cold; do
  classes=$v
  case $v in default) classes=old;; cold) classes=all;; esac
  "$J25/bin/java" -Xms768m -Xmx768m -XX:ActiveProcessorCount=2 -XX:+UseG1GC --add-opens java.base/java.util.concurrent.atomic=ALL-UNNAMED -javaagent:"$work/agent.jar" -cp "$out/$classes:$cp:$work" qualification.Footprint "$v" >> "$out/footprint.csv"
done
