#!/usr/bin/env bash
set -euo pipefail
d=research/benchmarks/dual-phase-anchors
mkdir -p results target/anchor-classes
java -version
mvn -B -ntp -pl regelsuche-math-algorithms -am -Dtest=AdaptiveInverseCandidatesTest -Dsurefire.failIfNoSpecifiedTests=false test
cp=$(find . -mindepth 3 -maxdepth 3 -type d -path '*/target/classes' |paste -sd:)
cp="$cp:$(find "$HOME/.m2/repository/com/fasterxml" -name '*.jar' |sort -r |paste -sd:)"
javac -proc:none -cp "$cp" -d target/anchor-classes "$d/AnchorStudy.java"
run_study() {
  java -XX:+UseSerialGC -XX:ActiveProcessorCount=1 -Xmx2g -cp "target/anchor-classes:$cp" AnchorStudy "$@"
}
for method in provider portfolio;do
  run_study "$method" > "results/families-$method.tsv"
  python3 "$d/report.py" "results/families-$method.tsv"
done
export PYTHONHASHSEED=0 OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1
python3 -m venv target/anchor-venv
py=target/anchor-venv/bin/python
"$py" -m pip install -q numpy==2.3.5 scipy==1.17.0 pandas==2.2.3 scikit-learn==1.8.0 sympy==1.14.0 tqdm==4.67.1 zss==1.2.0 six==1.17.0
revision=95bf15c27de68c3f170ca6140d2e4a811c60344f
mkdir -p target/author
curl -fsSL --retry 3 "https://huggingface.co/api/datasets/EquationDiscovery/Equation_Recovery_Benchmark/revision/$revision" -o target/metadata.json
"$py" - <<'PY'
import json,pathlib,subprocess
r=json.load(open("target/metadata.json"))
assert r["sha"]=="95bf15c27de68c3f170ca6140d2e4a811c60344f"
for row in r["siblings"]:
    name=row["rfilename"]
    if name=="train.csv" or (name.startswith("src/") and name.endswith(".py")):
        path=pathlib.Path("target/author")/name
        assert ".." not in path.parts
        path.parent.mkdir(parents=True,exist_ok=True)
        subprocess.run(["curl","-fsSL","--retry","3","https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark/resolve/"+r["sha"]+"/"+name,"-o",str(path)],check=True)
PY
"$py" "$d/panel.py" target/author
for method in provider portfolio;do
  run_study "$method" panel/ids > "results/history-$method.tsv"
  python3 "$d/report.py" "results/history-$method.tsv"
done
