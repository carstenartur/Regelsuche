# Fernprognose nach einem Präfix von 25 Werten

Diese zusätzliche Auswertung wurde nach dem Zehn-Werte-Vergleich und vor dem Zusammenführen der Fernprognosen mit den Referenzwerten festgelegt. Sie verwendet alle 1.000 Fälle desselben Panels und die unveränderten konkurrierenden Modellfamilien.

* Die Eingabe des Prognoseprogramms enthält ausschließlich anonyme Fallkennung, ersten Index und 25 Präfixwerte. Die 1.000 Zeilen sind durch SHA-256 `e6ac6df3079235b70c2ed900a789452cb45f229b76754a498affa00726a92e36` festgelegt. Der Programmaufruf erhält weder OEIS-Kennung noch Referenzdaten.
* Beide Verfahren prognostizieren die Positionen 64, 128 und 256, jeweils einsbasiert ab dem ersten Präfixwert. Bei erstem Index k entspricht das den Indizes k+63, k+127 und k+255. Eine Position zählt nur bei exakter Ganzzahlgleichheit als Treffer. Enthaltung und fehlende Referenz werden getrennt gezählt.
* Der Referenzprozess bekommt das Panel und den Identitätsnachweis. Er validiert Index und Präfix, bevor ein Fernwert für eine Folge verwendet wird. Die Referenzsuche erfolgt für alle 1.000 Fälle unabhängig von den Vorhersagen. Für jede der drei Positionen werden die vorhandenen Referenzen, richtige und falsche Prognosen sowie Enthaltungen je Verfahren ausgewiesen. Zusätzlich werden die Umstufungen zwischen den Verfahren gezählt.
* Die Auswertung berichtet die Treffer für alle drei Positionen gemeinsam auf der Teilmenge mit drei verfügbaren Referenzen. Ein falscher Wert in einer der drei Prognosen zählt als Fehler. Bei fehlender Prognose und keinem belegten Fehler wird eine Enthaltung gezählt. Die Verfügbarkeit eines öffentlichen Fernwerts kann mit der Art der Folge zusammenhängen. Eine Wiederanpassung auf diese Fernwerte ist nicht Teil des Versuchs.

## Ergebnis

| Position | Verfügbare Referenzen | Bisher richtig / falsch / Enthaltung | Mit Ziffernregeln richtig / falsch / Enthaltung |
|---|---:|---:|---:|
| 64 | 744 | 49 / 4 / 691 | 50 / 4 / 690 |
| 128 | 556 | 45 / 2 / 509 | 46 / 2 / 508 |
| 256 | 526 | 40 / 2 / 484 | 41 / 2 / 483 |
| Alle drei Positionen gemeinsam | 526 | 39 / 3 / 484 | 40 / 3 / 483 |

Der zusätzliche Treffer an allen drei Positionen ist dieselbe Folge A004505 (anonymer Fall hold0177). Der Zugewinn auf zehn zurückgehaltenen Werten hält hier bis zur 256. Position. Der Test liefert damit eine weitere bestätigte Instanz der in der Entwicklung bekannten ternären übertragslosen Addition. Für die übrigen 474 Fälle war ein gemeinsamer Vergleich aller drei Positionen anhand des fixierten Datenstands nicht möglich.

Alle 1.000 Präfixe samt Startindex passen zum ursprünglichen Katalogeintrag. Bei 578 Fällen enthielt die eingefrorene Git-Revision zusätzlich eine OEIS-b-Datei mit Größenangabe und SHA-256. Alle 578 Dateien konnten gegen ihre gespeicherten Kennungen verifiziert werden. Zuerst wurden die im Katalog gespeicherten Folgenwerte verwendet, danach die exakt indizierten b-Dateien. So decken der Katalog und die b-Dateien an Position 64 jeweils 411 und 333 Fälle ab, an Position 128 jeweils 3 und 553 und an Position 256 die b-Dateien allein 526. [Aggregierte Ergebnisse](long-results.json) · [Alle 3.000 Einzelentscheidungen](long-decisions.tsv) · [Eingefrorene Modellprognosen](long-forecasts.tsv.gz) · [Referenzherkunft und fehlende Positionen](long-reference-manifest.tsv.gz) · [OEIS-Originalrevision](https://github.com/oeis/oeisdata/tree/bad7b4f6390ba97a8a74ae5622c6dd7da5606216)

Die Referenzwerte stammen aus dem Datenexport der OEIS Foundation Inc. und ihrer Mitwirkenden. Die dafür geltenden Bedingungen sind im [Lizenztext der Originalrevision](https://github.com/oeis/oeisdata/blob/bad7b4f6390ba97a8a74ae5622c6dd7da5606216/LICENSE) aufgeführt (CC BY-SA 4.0). Ein zweiter Parser prüfte die 3.000 Werte und Lücken anhand der Originalobjekte. Eine Wiederholung aus dem geprüften Cache ergab byteidentische Referenz- und Manifestdateien.

Zur Reproduktion aus der Repository-Wurzel die Klassen und das 1.000er-Panel entsprechend dem Hauptbericht herstellen. `cp` enthält den dort angegebenen Java-Klassenpfad, `PANEL` das Panel und `OEIS` den Git-Objektspeicher der angegebenen Revision. Vor dem Zugriff auf die Fernreferenzen wird die Vorhersage allein aus den Präfixen erzeugt. Der Scorer prüft ihren festgehaltenen Hash.

```sh
study=docs/research/tm-oeis/radix
mkdir -p "$OUT/long"
java -Xmx256m --class-path "$cp" "$study/LongForecasts.java" "$PANEL/inputs.tsv" "$OUT/long/predictions.tsv"
python3 "$study/long_references.py" --panel "$PANEL" --oeis "$OEIS" --cache "$OUT/long/lfs" --output "$OUT/long"
python3 "$study/long_score.py" "$OUT/long/predictions.tsv" "$OUT/long/long-references.tsv" \
    --manifest "$OUT/long/long-reference-manifest.tsv" --decisions "$OUT/long/decisions.tsv" > "$OUT/long/results.json"
cmp "$study/long-results.json" "$OUT/long/results.json"
cmp "$study/long-decisions.tsv" "$OUT/long/decisions.tsv"
```
