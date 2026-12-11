#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 1 ]]; then
  echo 'Usage: run.sh OUTPUT_DIRECTORY' >&2
  exit 2
fi
repo_root="$(cd -- "$(dirname -- "$0")/../../../.." && pwd)"
mkdir -p -- "$1"
output="$(cd -- "$1" && pwd)"
cd -- "$repo_root"
maven_args=(-B -o '-P!product-reactor' -pl regelsuche-math-algorithms -am
  -Dtest=FairProviderBudgetTest,EquationCandidatePipelineTest,ScientificFormulaFitTest,RecursiveFormulaSearchTest
  -Dsurefire.failIfNoSpecifiedTests=false)
if [[ -n "${MAVEN_REPO_LOCAL:-}" ]]; then
  maven_args+=("-Dmaven.repo.local=$MAVEN_REPO_LOCAL")
fi
"${MVN:-mvn}" "${maven_args[@]}" test > "$output/qualification.log" 2>&1
classpath="$(python3 - <<'PY'
import xml.etree.ElementTree as ET
root = ET.parse('regelsuche-math-algorithms/target/surefire-reports/TEST-de.regelsuche.math.algorithms.scientific.FairProviderBudgetTest.xml').getroot()
print(next(p.attrib['value'] for p in root.find('properties') if p.attrib['name'] == 'java.class.path'))
PY
)"
study_classes="$repo_root/regelsuche-math-algorithms/target/portfolio-study"
mkdir -p -- "$study_classes"
"${JAVA_HOME:+$JAVA_HOME/bin/}javac" -Xlint:all -Werror -cp "$classpath" -d "$study_classes" \
  docs/research/validated-strategies/portfolio/PortfolioBudgetStudy.java
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -cp "$study_classes:$classpath" \
  de.regelsuche.math.algorithms.scientific.PortfolioBudgetStudy "$output"
python3 docs/research/validated-strategies/portfolio/select.py "$output"
