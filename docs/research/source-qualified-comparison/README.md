# Vorhersagen und Gesetzeshypothesen auf denselben 111 Physikumstellungen

Die Untersuchung verwendet alle 111 LSR-Transform-Aufgaben der festgelegten [Datenrevision](https://huggingface.co/datasets/pkuHaowei/llm-srbench/tree/f4101e201952bb35cab8332b6dcf337b6df02aa8), Trainingsziehung 41871 und für alle Verfahren exakt dieselben drei Gruppen anonymisierter Zeilen. Die Hauptmessung vergleicht Regelsuche und PySR unter der gleichen im [Protokoll](protocol.md) festgelegten Auswahlregel. Alle Kandidaten wurden vor der externen Bewertung festgeschrieben. Der Git-Blob des Protokolls ist `ff785a96aa62b70a480bf0ed23cbe984cca8bf84`. Die 111 Zeilenlisten beider Java-Läufe stimmen bytegenau mit denen des PySR-Laufs überein (SHA-256 `600510ae3fc436993b4b68e43dc3ddc00435bea859257a5d8d7798cc89ced5c0`). Die externen Ziele und Referenzformeln gehen erst in die Bewertung ein.

## Vergleich mit gemeinsamer Modellauswahl

| Verfahren | Numerisch bestanden | Exakt identisch | Zusätzlich proportional | Summierte Such- und Auswahlzeit | Median je Aufgabe |
| --- | ---: | ---: | ---: | ---: | ---: |
| [Regelsuche, breites Profil](broad-shared.tsv) | 77/111 | 11 | 14 | 72,15 s | 0,543 s |
| [Regelsuche, zusätzlich Koordinatensuche](coordinate-shared.tsv) | 79/111 | 9 | 13 | 55,55 s | 0,438 s |
| [PySR 1.5.9, 12.000 Fitnessauswertungen](pysr.tsv) | 1/111 | 0 | 1 | 169,11 s | 1,287 s |

Die Solver nutzen ihr jeweiliges Suchverfahren und dieselbe Auswahlregel für ihre erzeugten Formeln. Bei einem Gleichstand nach Anwendung der numerischen Untergrenze entscheidet die Länge der Darstellung ohne Leerraum, dann ihre lexikografische Reihenfolge. Unterschiedliche interne Formeldarstellungen beeinflussen solche Gleichstände. Ein numerischer Treffer erfordert auf jedem externen Punkt höchstens 10 % relativen Fehler. Die exakte Kategorie verlangt algebraische Gleichheit unter den dokumentierten Vorzeichenannahmen auf dem gemeinsamen Definitionsbereich. Ein zusätzlicher konstanter Faktor erhält eine eigene Spalte. Die Zeiten enthalten Fit und Auswahl, beim ersten PySR-Fit auch die Suchkompilierung. Einmalige Installation und Import sowie die nachgelagerte Algebra sind ausgenommen. Die Messreihen liefen unter wechselnder Last. Insbesondere lässt sich aus der kürzeren Zeit des erweiterten Profils kein Beschleunigungsfaktor ableiten.

Auf jeder zehnten sortierten Aufgabe wurden zusätzlich 120.000 PySR-Fitnessauswertungen eingesetzt. Auf genau diesen zwölf Aufgaben lösen die beiden Java-Profile je 8/12, PySR bei kleinem Budget 0/12 und im [größeren Lauf](pysr-sensitivity.tsv) 1/12 (136,54 s summiert). Die Entwicklung kannte die öffentlichen Aufgabentypen. Die Fitnessobergrenze von PySR und das begrenzte Kandidateninventar von Regelsuche messen unterschiedliche Arbeit. Der Versuch erlaubt eine Aussage zu diesen konkreten Einstellungen.

## Welche Formel gibt das SDK als Gesetz aus?

[Der SDK-Aufruf](../../java-discovery-sdk.md#vorhersage-und-einfaches-gesetz-am-selben-messpunkt-vergleichen) zeigt den regulären Validierungsgewinner und seine sparsame Alternative gemeinsam. Die einfache Alternative muss auf beiden Trainings-Validierungsgruppen den gepaarten Ein-Standardfehler-Vergleich bestehen. Dieselben Trainingsläufe wie oben liefern diese zusätzlichen Auswahlen. Ein übereinstimmendes Modell darf beide Rollen einnehmen.

| Profil und SDK-Auswahl | Numerisch bestanden | Identität | Zusätzlich proportional |
| --- | ---: | ---: | ---: |
| [Breit, reguläre Vorhersage](broad-regular.tsv) | 76 | 20 | 24 |
| [Breit, einfache Gesetzeshypothese](broad-law.tsv) | 73 | 25 | 24 |
| [Zusätzliche Koordinaten, reguläre Vorhersage](coordinate-regular.tsv) | 80 | 15 | 17 |
| [Zusätzliche Koordinaten, einfache Gesetzeshypothese](coordinate-law.tsv) | 76 | 19 | 18 |

Die sparsame Auswahl gewinnt in beiden Profilen algebraische Identitäten und verliert numerische Treffer. Die separat veröffentlichte [relative SDK-Auswahl auf allen 240 Aufgaben](https://github.com/carstenartur/Regelsuche/blob/b57e8388d11220c847df182d8409bc8aea317561/docs/research/composed-coordinate-laws.md) besitzt eine andere Entscheidungsregel. Ein erreichbarer Messpunkt mit disjunkten Vorhersageintervallen kann zwischen zwei ausgewählten Hypothesen unterscheiden. Liefert der Versuch einen mit beiden Modellen unvereinbaren Wert, bleiben beide Hypothesen unbestätigt.

[SRHarness](https://arxiv.org/abs/2609.35501) berichtet 72,97 % symbolische Genauigkeit auf seinem anonymisierten Transform-Protokoll mit DeepSeek. [PTB-Search](https://arxiv.org/abs/2607.04108) berichtet 77,0 % Acc0.1 auf dem offiziellen Split mit 239 Aufgaben. Die Zahlen stammen aus den Veröffentlichungen und verwenden deren Bewertung. Das [PTB-Repository](https://github.com/panli0/ptb-search/tree/29be7a711171e46a1d10aa728549fb2465f6acf8) kündigt die Freigabe von Code und Ergebnissen an.

## Reproduktion

Java 25 und Maven für die beiden SDK-Profile einsetzen. Das breite Profil und die PySR-Läufe lassen sich direkt mit diesem Stand wiederholen. Das optionale Profil `coordinate` benötigt zusätzlich die Suchoption aus [PR #1498](https://github.com/carstenartur/Regelsuche/pull/1498). Solange beide Änderungen separat vorliegen, in einem lokalen Checkout dieses Vergleichs zuerst `git fetch origin pull/1498/head` und `git merge --no-edit FETCH_HEAD` ausführen. Die Auswertung der archivierten Modelle benötigt die zusätzliche Suchoption nicht. Die [Vorbereitung](../transform-symbolic-comparison.md#reproduktion) installiert PySR 1.5.9, SymPy und PyArrow und erzeugt die gepinnten Daten für Seed 41871. Die folgenden Aufrufe laufen vom Projektstamm, sobald `daten` auf das Verzeichnis mit den Verzeichnissen `train` und `id` sowie der Datei `manifest.tsv` und `quelle` auf die geprüften Parquet-Dateien zeigt.

```bash
arbeit="$PWD/target/source-qualified"
for profil in modulated coordinate; do
  arm=broad
  if [ "$profil" = coordinate ]; then arm=coordinate; fi
  mvn -pl regelsuche-discovery-sdk -am test -Dtest=ScientificSharedSelectionTest \
    -Dsurefire.failIfNoSpecifiedTests=false "-DscientificSharedData=$daten" \
    "-DscientificSharedProfile=$profil" "-DscientificSharedOutput=$arbeit/$arm"
done
for arm in pysr pysr-sensitivity; do
  option=()
  if [ "$arm" = pysr-sensitivity ]; then option=(--sensitivity); fi
  python scripts/compare-scientific-pysr.py --shared-selection "${option[@]}" \
    --train "$daten/train" --folds "$arbeit/broad/folds.tsv" \
    --work "$arbeit/cache-$arm" --out "$arbeit/$arm.tsv"
done
for arm in broad coordinate pysr pysr-sensitivity; do
  python scripts/audit-source-qualified-comparison.py --arm "$arm" \
    --source "$quelle" --draw "$daten" --work "$arbeit" --out "$arbeit/audit"
done
```

Die [eingefrorenen Modelltabellen](frozen-models.tar.gz) enthalten die ursprünglichen Ausdrücke, die nativen PySR-Formeln und die Java-Bestehensentscheidungen. Die SHA-256-Werte der zugehörigen Modelltabellen stehen in jeder Auditdatei. Für ein reines Nachrechnen aus dem Archiv die Dateien unter `arbeit` entpacken und die identische `broad/folds.tsv` nach `coordinate/folds.tsv` kopieren. Erst dann den letzten Auswertungsblock ausführen. Die nativen PySR-Validierungsmetriken werden aus den gespeicherten Formeln erneut berechnet.
