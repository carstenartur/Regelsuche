#!/usr/bin/env bash
# Usage: bash reproduce.sh CODEC JMH_LIB JDK27 JDK28 NEW_OUTPUT
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
codec=$(realpath "$1")
lib=$(realpath "$2")
j27=$(realpath "$3")
j28=$(realpath "$4")
mkdir "$5"
cd "$5"
ln -s "$j27" j27
ln -s "$j28" j28
ln -s "$lib" lib
mkdir life
cp "$here/"{*.py,*.java,warm.sh,record.sh,zoom.sh,checkpoints.sh} life/
for v in 27 28;do
    PATH="$PWD/j$v/bin:$PATH" bash "$here/../build.sh" "$codec" "$lib" "$PWD/v78/$v"
    j$v/bin/javac -proc:none -cp "v78/$v/classes" -d "v78/$v/classes" "$here/../Audit.java"
    j$v/bin/java --add-modules jdk.incubator.vector -cp "v78/$v/classes" tuning.Audit CompactPREFERRED
done
diff -r v78/27/generated v78/28/generated
bash life/warm.sh
bash life/record.sh
bash life/zoom.sh
cp "$here/../Cold.java" life/
bash life/checkpoints.sh
cd life
python3 analyze.py --extract
python3 diagnostics.py --extract
python3 zoom.py --extract
python3 check.py --extract
python3 charts.py
