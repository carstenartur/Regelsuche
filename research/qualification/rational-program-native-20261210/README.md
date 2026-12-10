# Rational Program Discovery: aktuelle lokale Qualifikation

Der sauber getestete Source-Stand ist `73a6a5016b36eb863ac60466c240a0a921a3fb55`,
Tree `6fa697cb86ba7c0d5d0cac447a434737259ee434`. Derselbe Tree ist als
Commit `e441ce138af3d2be915e494c12819cde31680c53` veröffentlicht, mit den Parents
`fab0c437f7a1c4dd997ddde37d9f4d7938094aff` und
`9d247c6ff2410c092ae78c690974f10a71ac75b2`. Die tatsächlichen lokalen Messungen
bleiben dem lokalen Commit zugeordnet; die Veröffentlichung ist kein neuer
Testlauf. Er enthält die Transport-Aufteilung
von D, die unveränderte rationale Zählung als eigenen Helper, die kleinen
Kosten- und Testhelper-Ports sowie main bis `7f5020e3`.

## Getrennte tatsächliche Läufe

| Getesteter Commit | Unveränderte Auswahl | Frische native Hotspot-Entscheidung |
| --- | --- | --- |
| `e3934982` | 23 Tests grün; 21 Module; 36.292 s | FAILED: `ProgramPlanCosts.cost`, kognitiv 35 / zyklomatisch 20 |
| `73a6a501` | 23 Tests grün; 21 Module; gemeldete Maven-Zeit 01:06 min | PASSED: 17 aktuelle Hotspot-Identitäten; keine Verletzung |

Beide Testläufe: Rational 7, Program 9, CLI 1, Workbench 6; jeweils keine
Failures, Errors oder Skips. Der Strategie-Codeverweischeck auf `73a6a501`
beendete sich ebenfalls erfolgreich. Seine leere Originalausgabe ist erhalten.

Die vorherige erfolglose Offline-Vorbereitung mit dem unvollständigen Standardcache
ist gesondert abgelegt. Dort fehlte `maven-failsafe-plugin:3.5.4`; die ausgewählten
Tests wurden in diesem Versuch nicht ausgeführt. Beide tatsächlichen Testläufe
verwendeten den vollständigen `m2-gf8`-Cache, ohne `install`.

## Aktuelle Methodenwerte aus dem nativen JDT-AST-Extractor

| Methode | Kognitive Komplexität | Zyklomatische Komplexität |
| --- | ---: | ---: |
| `ProgramPlanTransport.check` | 2 | 3 |
| `ProgramPlanTransport.region` | 5 | 6 |
| `ProgramPlanTransport.rational` | 2 | 3 |
| `ProgramPlanCosts.cost` | 5 | 6 |
| `RationalProgramPlans.cost` mit `CertificateWork` | 1 | 2 |
| Gemeinsamer Scalar-/Scratch-Testeinstieg | 0 | 1 |
| Unveränderter Scalar-Orakelkörper als Helper | 22 | 8 |
| Unveränderter Scratch-Orakelkörper als Helper | 12 | 6 |

Die Kostenbuchung erfolgt weiterhin einmal im Dispatcher und anschließend in den
unveränderten Familienkörpern. Der Rational-Zweig delegiert vor `concat` an die
bestehende `RationalProgramPlans.cost`-Implementierung. Die beiden bisherigen
Orakelkörper werden weiterhin in derselben Reihenfolge aus demselben Test
aufgerufen. Grenzwerte, Baselines, Policy und Assertions wurden nicht geändert.

## Reproduktion und Beleggrenzen

`verification.json` enthält die genauen Aufrufe, Source-Trees, Ergebnisse und
SHA-256-Werte der unkomprimierten Originale und ihrer Gzip-Dateien.
`product-source-manifest.json` bindet die aktuellen Produktdateien an Git-Blobs.
`tooling/` dokumentiert den wiederverwendeten offiziellen Extractor v0.1.10,
seine unveränderten Quellen, JDT/ECJ 3.41.0 und den nativen Runner. Diese
Tooling-Dokumentation enthält auch separat gekennzeichnete D-Messungen; die
E-Ergebnisse stehen ausschließlich unter `runs/` und in `verification.json`.

Die aktuelle Complexity-Messung entstand neu aus diesem Checkout. Der originale
Report-Main und die unveränderte Policy trafen die Hotspot-Entscheidung.
Das ist kein Anspruch, der vollständige Gradle-/AI-knowledge-Lifecycle oder
sämtliche Repository-Tests seien gelaufen. Die vier ausgewählten Testsuiten,
frische native Messung und Strategieprüfung sind die vereinbarten Gates.

Alle Maven- und nativen Aufrufe hatten ein äußeres 300-s-Limit. Der Maven-Prozess
und die nativen JVMs waren auf 768 MiB Heap begrenzt; die Strategieprüfung hatte
120 s. Die Gates liefen nacheinander, ohne parallel gestarteten unabhängigen
Build. Alle Prozesse wurden vor der Belegerstellung beendet.

`sha256.txt` prüft die exakten abgelegten Dateien. Die Vorläufe wurden weder
überschrieben noch dem finalen Commit zugerechnet. Die aufgezeichnete lokale Qualifikation führte keine Remote-Mutation aus.

## Rekonstruierbare rote und grüne Quellen

`source-history.json` unterscheidet den ursprünglichen E-Stand, den tatsächlich
rot gemessenen Stand `e3934982` und den tatsächlich grün gemessenen Stand
`73a6a501`. Die beiden kleinen vollständigen, verlustfrei komprimierten Git-Diffs unter
`source-diffs/`
rekonstruieren ihre exakten Trees einschließlich der geerbten Main-Integration.
Sie enthalten keine umetikettierten Messungen.

Der Start-Tree `244e8b21ca9434df90df2a2bf68ee4431e2294d4` ist über den
veröffentlichten ursprünglichen E-Commit
`fab0c437f7a1c4dd997ddde37d9f4d7938094aff` erreichbar. Der erste Patch erzeugt
den roten Tree `c746b78dbd902660b0ae571a58f51af54aacf4f9`; der zweite erzeugt
den grünen Tree `6fa697cb86ba7c0d5d0cac447a434737259ee434`.

```bash
python3 research/qualification/rational-program-native-20261210/verify-source-diffs.py /path/to/Regelsuche
```

Der Prüfer verwendet einen separaten temporären Git-Index. Er vergleicht jeden
rekonstruierten Tree und wendet beide Patches anschließend rückwärts an. Weder
Arbeitsbaum noch Branch oder normaler Index werden geändert. Es wird keine JVM
gestartet und keine neue fachliche Qualifikation behauptet.

Diese Belege liegen auf einem separaten Qualifikationsbranch auf Basis des
bereits geprüften E-Commits. Der E-Featuretree bleibt ohne diese umfangreichen
Belege. `source-history.json`, `verification.json` und das Produkt-Quellenmanifest
enthalten die bestätigte Zuordnung des lokalen Commits `73a6a501` zum
veröffentlichten Commit `e441ce13` mit identischem Tree.
