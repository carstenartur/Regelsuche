#!/usr/bin/env bash
# Run from the repository root with Java 25, Maven and the official Python loader installed.
set -euo pipefail

out="${1:-$PWD/target/silverbox-qualification}"
mkdir -p "$out/Silverbox"
out="$(cd "$out" && pwd)"
archive="$out/Silverbox/SilverboxFiles.zip"
if [[ ! -s "$archive" ]]; then
    curl --fail --location --silent --show-error --retry 2 \
        'https://drive.usercontent.google.com/download?id=17iS-6oBUUgrmiAcrZoG9S5sOaljZnDSy&export=download&confirm=t' \
        -o "$archive.part"
    mv "$archive.part" "$archive"
fi
echo "2398dda503ac4c30f46c7a1ba09d8a8864d001cc71bbeb59f207a054cc592d8c  $archive" | sha256sum -c
unzip -o -q "$archive" -d "$out/Silverbox"
mat="$out/Silverbox/SilverboxFiles/SNLS80mV.mat"
study="docs/research/silverbox"
python "$study/prepare.py" "$mat" "$out/samples.bin"
{
    uname -sm
    awk -F ': ' '/model name/ {print $2; exit}' /proc/cpuinfo
    awk '/MemTotal/ {print $1, $2, $3}' /proc/meminfo
    java -version 2>&1
} | tee "$out/training-platform.txt"
mvn -B -ntp -pl regelsuche-discovery-sdk -am test \
    -Dtest=SilverboxStudyTest -Dsurefire.failIfNoSpecifiedTests=false \
    -DsilverboxSamples="$out/samples.bin" -DsilverboxReport="$out/models.tsv" | tee "$out/training.log"
python "$study/official_score.py" --cache "$out" "$out/models.tsv" | tee "$out/scores.txt"
python "$study/replay.py" "$mat" "$out/models.tsv"
