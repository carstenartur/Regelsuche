#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."

report="$PWD/build/reports/generic-discovery-domains-ci"
published="$PWD/regelsuche-discovery/build/reports/domain-discovery"
mkdir -p "$report"
maven=(mvn --batch-mode --no-transfer-progress -pl regelsuche-discovery -am -Dsurefire.failIfNoSpecifiedTests=false)
"${maven[@]}" '-Dtest=de.regelsuche.discovery.domain.*Test' \
  "-Dregelsuche.genericDomains.outputDirectory=$report/first-run" "$@" test 2>&1 | tee "$report/maven-first.log"
"${maven[@]}" -Dtest=DomainDiscoveryEvidenceTest \
  "-Dregelsuche.genericDomains.outputDirectory=$published" "$@" test 2>&1 | tee "$report/maven-second.log"
diff -ru "$report/first-run" "$published" | tee "$report/repeated-run-diff.log"
