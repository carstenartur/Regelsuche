set -euo pipefail
CP=:frozen
export CP
for panel in "$@"; do
 mkdir -p results/$panel
 find $panel -name '*.train' |sort |sed 's/\.train$//'|awk '{print $0"\t"$0".train\t"$0".external"}' >$panel.list
 split -n r/4 -d $panel.list results/$panel/jobs
 for a in improved robust; do for f in results/$panel/jobs??; do echo "$a $f"; done; done |xargs -P8 -n2 bash -c 'java -XX:-UsePerfData -XX:ActiveProcessorCount=1 -Xmx420m -XX:+UseSerialGC -cp "classes$CP" AffineRun "$1" standard <"$2" >"$2.$1" 2>"$2.$1.log"' _
 date; wc -l results/$panel/*.{improved,robust}
done
