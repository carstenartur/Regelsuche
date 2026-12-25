#!/usr/bin/env bash
# From this directory: bash initial.sh CODEC LIB OUTPUT JDK27 JDK28
set -euo pipefail
here=$(cd "$(dirname "$0")/.." && pwd)
codec=$(realpath "$1")
lib=$(realpath "$2")
root=$(realpath -m "$3")
mkdir "$root"
base=$PATH
for version in 27 28; do
    home=$4
    if [[ $version == 28 ]]; then home=$5; fi
    export JAVA_HOME=$(realpath "$home")
    export PATH="$JAVA_HOME/bin:$base"
    dir="$root/$version"
    java -version
    bash "$here/build.sh" "$codec" "$lib" "$dir"
    echo CompactPREFERRED > "$dir/winner"
    java -m jdk.compiler/com.sun.tools.javac.Main -proc:none -cp "$dir/classes" -d "$dir/classes" "$here/Audit.java"
    java --add-modules jdk.incubator.vector -cp "$dir/classes" tuning.Audit CompactPREFERRED
done
diff -r "$root/27/generated" "$root/28/generated"
for seed in 7801 7802 7803; do
    case $seed in
        7801) pair=Original,Packed,CompactPREFERRED ;;
        7802) pair=Packed,CompactPREFERRED,Original ;;
        7803) pair=CompactPREFERRED,Original,Packed ;;
    esac
    order="27 28"
    if [[ $seed == 7802 ]]; then order="28 27"; fi
    for version in $order; do
        home=$4
        if [[ $version == 28 ]]; then home=$5; fi
        export JAVA_HOME=$(realpath "$home")
        export PATH="$JAVA_HOME/bin:$base"
        dir="$root/$version"
        echo "$version warm $seed"
        java --add-modules jdk.incubator.vector -cp "$lib/*:$dir/classes" org.openjdk.jmh.Main tuning.Study \
            -t 1 -f 1 -wi 5 -w 400ms -i 6 -r 400ms -p name="$pair" -p seed="$seed" -foe true \
            -jvmArgsAppend '-Xms384m -Xmx384m -XX:ActiveProcessorCount=2' \
            -rf json -rff "$dir/warm$seed.json" >"$dir/warm$seed.log" 2>&1
    done
done
for version in 28 27; do
    home=$4
    if [[ $version == 28 ]]; then home=$5; fi
    export JAVA_HOME=$(realpath "$home")
    export PATH="$JAVA_HOME/bin:$base"
    echo "$version cold"
    bash "$here/cold.sh" "$lib" "$root/$version"
done
