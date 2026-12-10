# Protokoll: rekursive wissenschaftliche Formelkandidaten

Festgelegt am 2026-12-10, vor dem ersten Panel-Lauf. Der Quellstand dieses
Protokolls enthält auch `RecursiveFormulaStudyTest`; spätere Ergebnisberichte
nennen diesen Commit.

## Frage und Informationsgrenze

Untersucht wird, ob wiederholte Teilbaumänderungen bei gleichem Arbeitslimit
mehr verschachtelte Antworten erreichen als eine einmalige Erweiterung an der
Wurzel. Beide Arme laufen über den öffentlichen SDK-Aufruf. Sie erhalten die
gleichen Anpassungszeilen und dieselben portablen Anfangsformeln des bisherigen
Standardportfolios. Alle ausgegebenen Formeln werden durch denselben neuen
Anpasser und dieselben bisherigen Validierungsfolds geführt. Die interne
rekursive Auswahl verwendet ausschließlich Anpassungsfehler.

Der Vergleich ist eine synthetische Mechanismusprüfung. Weder ein offizielles
Benchmark-Ranking noch ein Vergleich mit PySR, einem Sprachmodell oder einer
anderen externen symbolischen Regression wird behauptet.

## Zwei Arme und identische Obergrenzen

- `one_step`: einmalige Anwendung der sieben unären Operationen und der vier
  binären Operationen mit Eingabespalten an den Anfangsformeln. Keine Weitergabe
  neu erzeugter Bäume an einen weiteren Erzeugungsschritt.
- `recursive`: gemeinsame Anpassung und wiederholte Mutation, Beschneidung,
  Operatoränderung und Rekombination beliebiger Teilbäume. Ein begrenztes Archiv
  bewahrt niedrige Anpassungsfehler und verschiedene Strukturen.

Beide verwenden 768 Vorschlagsversuche, höchstens 63 Knoten und Tiefe 12,
höchstens 12 Parameter und 20 numerische Schritte je Fit, insgesamt höchstens
20.000.000 Auswertungen von Formelbaumknoten, 32 Archivplätze und den Seed 4721.
Der rekursive Arm kann sechs Generationen ausführen. Beim einmaligen Arm ist
dieselbe Generationsobergrenze vorhanden, wird aber definitionsgemäß nicht
genutzt. Kandidaten-, Auswertungs- und Speicherobergrenzen bleiben gleich;
die tatsächlich verbrauchte Arbeit muss nicht gleich sein und wird vollständig
ausgewiesen. Die unveränderte Standardportfolio-Arbeit liegt außerhalb dieser
zusätzlichen Budgets und ist in beiden Armen gleich.

## Daten und Wertung

Je Familie werden die drei Seeds 1949, 3911 und 7177 verwendet. Die 120
Discovery-Beobachtungen haben unabhängig gleichverteilte Eingaben in
`[-1, 1]^3`. Weitere 512 externe Werte in `[-1.4, 1.4]^3` werden mit
`seed XOR 0x71a4d39` erzeugt und sind keinem Vorschlags- oder Auswahlverfahren
zugänglich.

| Kennung | Antwort |
| --- | --- |
| 0 | `exp(sin(1.2*a) + 0.4*b)` |
| 1 | `0.4 + 1.6*tanh(a + b*c)` |
| 2 | `-0.7 + 1.1*cos(a + log(2.2 + b*c))` |
| 3 | `1/(2.4 + sin(a+b)*cos(c))` |
| 4 | `0.3 + 1.2*a - 0.4*b + 0.9*c` — affine Kontrolle |
| 5 | unabhängiges standardnormalverteiltes Rauschen |

Primär zählt die reguläre SDK-Auswahl mit externem NMSE ≤ 1e-8 als Treffer.
Zusätzlich wird der kleinste externe Fehler im gesamten validierten Portfolio
ausgegeben; dieses nachträgliche Abdeckungsmaß entscheidet keine Vorhersage.
Nichtendliche Vorhersagen zählen als unendlicher Fehler. Alle Einzelzeilen,
Gewinne, Verluste und Nullbefunde bleiben erhalten.

Ein Aufwärmlauf je Arm verwendet nur die affine Kontrolle mit Seed 919 und
48 Zeilen. Die Armreihenfolge wechselt mit dem Seedindex. Die Wandzeit umfasst
den vollständigen SDK-Aufruf, nicht die anschließende externe Wertung.
Die Umgebung teilt Rechenzeit mit anderen Aufgaben; die Zeiten sind
Beobachtungen dieses Laufs und keine harte Latenzgarantie.

## Reproduktion

```bash
mvn -B -o -P!product-reactor -pl regelsuche-discovery-sdk -am \
  -Dtest=RecursiveFormulaStudyTest -Drecursive.study=true test
```

Java 25 und Maven 3.9.9 oder neuer aus der 3.x-Reihe sind erforderlich.
Ein vorhandener qualifizierter Abhängigkeitscache kann mit
`-Dmaven.repo.local=...` gewählt werden. Die Ausgabezeilen beginnen mit
`RECURSIVE_STUDY`; der Ergebnisbericht erhält eine unveränderte TSV-Kopie.
