# CLI-Auswahl und Ausgabe getrennt halten

Die lokale Nachprüfung beseitigt den konkreten Komplexitätsblocker von PR #1677,
ohne Suchverfahren, Ausgabe oder Qualitätsgrenzen zu ändern. Der gewählte native
Modellzustand wird unverändert weitergereicht. Die neue private `FitSelection`
hält dessen bisherigen symbolischen Rang und Kandidatenzähler getrennt vom
vollständigen CV-Poolindex.

`fit` koordiniert jetzt den normalen oder kreuzvalidierten Fit und die gemeinsame
Modellausgabe. Private Helfer übernehmen den jeweiligen Fit-Pfad sowie die
Ausgabe der Such- und Validierungsbelege. Der vollständige Kandidatenexport in
`printPool` bleibt unverändert. Auch die Reihenfolge der Diagnosefelder bleibt
erhalten.

## Ursprünglicher CI-Befund und frische Nachprüfung

Der ursprüngliche [Gradle-Job](https://github.com/carstenartur/Regelsuche/actions/runs/48960829676/job/150589776259)
meldete für `EquationFitCli.fit` einen neuen Hotspot mit kognitiver Komplexität 39
und zyklomatischer Komplexität 26. Der [abgerufene Fehlerausschnitt](evidence/original-ci-failure-excerpt.log)
ist getrennt von den anschließend lokal erzeugten Messungen gespeichert.

Die frische Messung verwendet die 37 unveränderten Core-Quellen des gepinnten
[Extractors v0.1.10](https://github.com/carstenartur/ai-knowledge-extractor/tree/b409bed957c31d63ce7b6ef37205890f0f0ebd9a),
seine JDT-Abhängigkeit 3.41.0 mit 19 Laufzeit-JARs und den unveränderten
`ComplexityHotspotReportMain` dieses Checkouts. Es wurden weder historische
Messwerte als aktuelle ausgegeben noch Grenzwerte, Baselines oder Ausnahmen
angepasst. Quellen- und Abhängigkeitshashes stehen in der
[Qualifikation](qualification.json).

| Methode | Kognitiv vorher | Zyklomatisch vorher | Kognitiv nachher | Zyklomatisch nachher |
|---|---:|---:|---:|---:|
| `fit` | 39 | 26 | 2 | 3 |
| `fitCrossValidated` | - | - | 8 | 14 |
| `fitConfigured` | - | - | 9 | 7 |
| `printValidationSearches` | - | - | 1 | 2 |
| `printValidation` | - | - | 3 | 4 |

Der vollständige Scan des sauberen Ausgangsstands
`fade1793dbf8525bb42a740ca65afd00f6188436` erfasst 36.618 Methoden und reproduziert
genau den einen CLI-Blocker. Nach der Methodenaufteilung erfasst der Scan 36.622
Methoden; der Hotspot-Gate besteht ohne Verletzung. Die übrigen gemessenen
Produktionsquellen und die Policy sind identisch.
[Vorher](evidence/hotspot-before.json) · [Nachher](evidence/hotspot-after.json) ·
[Vollständige Messung vorher](evidence/complexity-before.json.gz) ·
[Vollständige Messung nachher](evidence/complexity-after.json.gz).

Der veröffentlichte Extractor erfasst Methoden äußerer Typen; innere Klassen
werden durch seinen Standarddurchlauf nicht vollständig erfasst. Dieser
Vergleich erhält diesen Messvertrag. Er behauptet keinen darüber hinausgehenden
vollständigen Methoden-Audit und keinen bereits erfolgreichen neuen Hosted-CI-Lauf.

## Verhalten und Regressionen

**29 vorhandene Java-Kontrollen** für CLI, Provider, vollständigen CV-Pool und
wiederholte Validierung bestehen unter Java 25; die strikten Haupt- und
Testkompilierungen sind aktiv. Weitere **sechs Qualitätskontrollen** bestehen
einschließlich der Prüfung des frisch gemessenen gesamten Checkouts. Der
Qualitäts-Testlog enthält auch ausdrücklich erwartete negative Kontrollen;
seine abschließende Testbilanz hat keine Fehler oder Auslassungen.

Ein zusätzlicher Vorher-/Nachher-Lauf führt **49 reale CLI-Konfigurationen** auf
denselben konstruierten 18 Trainingszeilen aus. Er umfasst alle zehn
Auswahlregeln, gewöhnliche und konfigurierte Fits, eine tatsächliche
Providerkombination, vollständigen Export, ausdrücklich abgeschaltete Provider
sowie CV-Export ohne Diagnosefelder. Alle **4.003 Ausgabezeilen sind bytegleich**.
Der Originalcode wurde vor der Änderung separat kompiliert und für diesen
Vergleich aufbewahrt. Dies ist eine Verhaltenskontrolle, keine neue
Wettbewerbs- oder Qualitätsmessung der gefundenen Modelle.

[Vergleich je Aufruf](evidence/wire-comparison.json) ·
[Unveränderte vollständige Ausgaben](evidence/wire-outputs.json.gz) ·
[CLI-Replay-Treiber](evidence/CliWireReplay.java.txt) ·
[Java-Regressionen](evidence/regression-tests.log.gz) ·
[Qualitätskontrollen](evidence/hotspot-tests.log.gz).

## Reproduktion

Mit Java 25 aus dem Repository-Stamm:

```sh
mvn -B -ntp -P'!product-reactor' -pl regelsuche-discovery-sdk,regelsuche-quality -am test \
  -Dtest=EquationFitCliTest,EquationFitProviderCliTest,RepeatedEquationPoolTest,RepeatedEquationValidationTest,ConfiguredEquationValidationTest,ConfiguredProviderIntegrationTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Der [Extractor-Launcher](evidence/NativeComplexityMain.java.txt) ruft die
unveränderte `AiKnowledgeRunner.analyze`-Implementierung mit den bestehenden
Checkout-Grenzen auf. Er wird zusammen mit den gepinnten Core-Quellen und deren
Gradle-deklariertem JDT-Classpath mit `--release 17` kompiliert; die Ausführung
erfolgt auf demselben Java 25. Zwei Argumente sind Repository-Stamm und frisches
Ausgabeverzeichnis; ein drittes Argument misst nur die genannte relative
Quelldatei. Für den Gate zählt der vollständige Scan.

```sh
java -cp "$EXTRACTOR_CLASSES:$EXTRACTOR_DEPENDENCIES" \
  org.aiknowledge.core.NativeComplexityMain "$PWD" "$PWD/target/cli-complexity"
mvn -B -ntp -P'!product-reactor' -pl regelsuche-quality -am test \
  -Dtest=ComplexityHotspotsTest -Dsurefire.failIfNoSpecifiedTests=false \
  -Dregelsuche.complexityResult="$PWD/target/cli-complexity/complexity.json"
```

Alle gespeicherten Dateien sind über das [Manifest](manifest.json) gebunden.
