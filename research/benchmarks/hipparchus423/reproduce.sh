#!/bin/bash
# Linux, JDK 25, curl, git, tar, Python 3, util-linux. No writes in checkout.
set -euo pipefail
here=$(realpath "$(dirname "$0")")
root=$(realpath "$here/../../..")
work=$(mktemp -d)
echo "Results and temporary builds: $work"
cd "$work"
mkdir lib results finalbench
cp "$here/"{*.sh,*.py,*.java,lib.sha256} .
for artifact in org/openjdk/jmh/jmh-core/1.37/jmh-core-1.37 \
    org/openjdk/jmh/jmh-generator-annprocess/1.37/jmh-generator-annprocess-1.37 \
    net/sf/jopt-simple/jopt-simple/5.0.4/jopt-simple-5.0.4 \
    org/apache/commons/commons-math3/3.6.1/commons-math3-3.6.1; do
    curl -fsSL "https://repo.maven.apache.org/maven2/$artifact.jar" -o "lib/${artifact##*/}.jar"
done
sha256sum -c lib.sha256
for b in develop issue-423; do
    ref=774838889ecd00afb812c400ead761df77a6acf1
    if [[ $b == issue-423 ]]; then ref=c97d8553a0ceba45d9cb40b129e9b37dd94ade23; fi
    curl -fsSL "https://codeload.github.com/Hipparchus-Math/hipparchus/tar.gz/$ref" -o "$b.tar.gz"
    tar xzf "$b.tar.gz" "hipparchus-$ref/hipparchus-core/src/main/java"
    find "hipparchus-$ref/hipparchus-core/src/main/java" -name '*.java' > "$b.list"
    javac -d "$b" @"$b.list"
done
javac -Xlint:all -Werror -d finalbench "$root/regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/series/TaylorPlan.java"
javac -proc:full -cp 'lib/*:develop:finalbench' -d finalbench ./*.java
mkdir tmp-setup
bash setup.sh
bash run.sh series develop issue-423
bash scaling.sh develop issue-423
bash footprint.sh
for b in issue-423 develop; do
    java -XX:ActiveProcessorCount=1 -XX:+UseSerialGC -Xmx2g -cp "finalbench:$b:lib/*" study.Verify > "results/$b-final.txt"
done
python3 check.py results/*-final.txt | tee results/accuracy.log
python3 kepler.py results/*-final.txt | tee results/physical.log
python3 summarize.py
