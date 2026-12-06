# Transfer auf 512 weitere OEIS-Folgen

Der veröffentlichte SDK-Sucher wurde auf 512 zuvor für diese Untersuchung unbenutzten OEIS-Einträgen geprüft. Er erhielt jeweils den tatsächlichen Startindex und 25 Werte. Ein Treffer erfordert, dass alle zehn vorhergesagten Werte mit dem zurückgehaltenen Abschnitt übereinstimmen. Die Auswahlregel, das SDK und die Vergleichsarme waren vor der Prognose festgelegt. [Vorabprotokoll](protocol.md)

| SDK-Arm | Richtig | Falsch | Enthaltung | Treffer unter allen 512 |
| --- | ---: | ---: | ---: | ---: |
| Bisheriges Portfolio mit Restklassen | 13 | 1 | 498 | 2,54 % |
| Mit verzögert gültigen linearen Rekurrenzen | 23 | 2 | 487 | 4,49 % |

Zehn frühere Enthaltungen wurden zu Treffern, eine zur falschen Prognose. Die übrigen 501 Entscheidungen waren in beiden Armen gleich (13 Treffer, ein Fehler, 487 Enthaltungen). Der Zuwachs beträgt 1,95 Prozentpunkte. Unter den elf neu abgegebenen Prognosen waren zehn richtig. Die Zahl der Enthaltungen im erweiterten Arm beträgt 95,12 % des Panels. [Messdaten und Dateiprüfsummen](results.json) · [Entscheidungen für alle 512 Fälle](cases.tsv)

Der neue Fehler betrifft A254706. Das SDK sagte zehn Nullen voraus. Die ersten fünf trafen zu, beim sechsten Glied war der Referenzwert 32. Beide Arme verfehlten außerdem A116371, wo sie zehn Vieren vorhersagten. Bereits beim dritten Glied steht in der Referenz eine Fünf. [A254706](https://oeis.org/A254706) · [A116371](https://oeis.org/A116371)

## Auswahl und Reichweite

Der eingefrorene Git-Stand verzeichnet 402.424 OEIS-Einträge. Ausgeschlossen wurden alle 10.000 IDs von TM-OEIS, die 512 IDs des früheren LODA-Panels und 77 in der bisherigen Forschungsdokumentation genannte IDs. Diese Listen überlappen. Zusammen entfielen 10.549 eindeutige IDs aus dem Auswahlrahmen. Die Reihenfolge der verbleibenden IDs wurde aus einem festen SHA-256-Schlüssel abgeleitet. [OEIS-Datensnapshot](https://github.com/oeis/oeisdata/tree/bad7b4f6390ba97a8a74ae5622c6dd7da5606216) · [LODA-Datensnapshot](https://github.com/loda-lang/loda-programs/tree/f1b383b2344ab03ae8f79f41289360a6bd4394bd) · [TM-OEIS-Datei](https://github.com/B0Gec/Diofantos/blob/f4811522bf85a2ab841a0424c75d7ab5d201ced9/julia/urb-and-dasco/OEIS_easy.txt)

Das Panel war nach 1.046 in dieser Reihenfolge geprüften Einträgen vollständig. Bei 488 fehlte die erforderliche Zahl von 35 veröffentlichten Werten oder der Eintrag war inaktiv. Bei 46 fand sich ein bis auf affine Wertetransformation und Indexverschiebung gleiches Fenster aus 21 Werten in einem der früheren Korpora. Kein weiterer Eintrag schied aufgrund einer solchen Übereinstimmung mit bereits ausgewählten neuen Fällen aus. Die Prüfung auf Gleichheit bis auf eine affine Transformation der Werte und eine Indexverschiebung verwendete ausschließlich die sichtbaren 25 Werte des neuen Falls. Danach wurden Eingabe, Referenz und Zuordnung der anonymen Kennungen getrennt eingefroren. Die Referenz blieb außerhalb des Java-Prozesses.

Auf dem leichteren TM-OEIS-Benchmark stieg die Trefferquote mit derselben Erweiterung von 17,64 % auf 24,14 % (+6,50 Prozentpunkte). Die Verbesserung überträgt sich auf die neuen Einträge in geringerem Umfang. Der aktuelle Versuch betrifft OEIS-Einträge mit mindestens 35 gelisteten ganzen Zahlen nach Ausschluss bekannter Präfixüberschneidungen. Andere mathematische Verwandtschaften können bestehen bleiben. Die angegebenen Daten belegen jeweils zehn weitere Werte. [Ergebnisse auf TM-OEIS](../delayed-recurrences.md)

## Reproduktion

Erforderlich sind Python 3.10 oder neuer, Git mit `--no-lazy-fetch`, Java 25 und Maven. `SDK` bezeichnet einen separaten Regelsuche-Checkout des öffentlichen Commits `b1435c80e9460fe1e26122691835ebbd39e52661`. `OEIS` und `LODA` bezeichnen lokale Git-Checkouts, die die oben angegebenen Commits enthalten. Im OEIS-Partial-Clone lädt `prepare` nur fehlende Referenzblobs der früheren Stichprobe und der gerade untersuchten Gruppe. `TM` bezeichnet die oben verlinkte Datei. Die Befehle werden im Projekt mit diesem Bericht ausgeführt. `OUTPUT` muss ein neuer Pfad sein.

```bash
runner="$PWD/docs/research/tm-oeis/independent-panel/run.py"
test "$(git -C "$SDK" rev-parse HEAD^{tree})" = 907d3934891d4d771fa91b68c77122c60c872c41
(cd "$SDK" && mvn -pl regelsuche-discovery-sdk -am test-compile)
classpath=$(find "$SDK" -type d \( -path '*/target/classes' -o -path '*/target/test-classes' \) | paste -sd: -)
python3 "$runner" prepare --tm "$TM" --oeis "$OEIS" --loda "$LODA" --sdk "$SDK" --output "$OUTPUT"
python3 "$runner" fit --classpath "$classpath" "$OUTPUT/inputs.tsv" "$OUTPUT/predictions.tsv"
python3 "$runner" score "$OUTPUT"
cmp "$OUTPUT/results.json" "$(dirname "$runner")/results.json"
cmp "$OUTPUT/cases.tsv" "$(dirname "$runner")/cases.tsv"
```
