# Mehrdimensionale exakte Gleichungen aus Beobachtungen

Die zusätzliche SDK-Option erzeugte auf 187 externen ERBench-Ziehungen dieselben ausgewählten Formeln wie das vorherige Profil. Diese 187 umfassen 118 schon untersuchte, 64 unselektierte neue und fünf nach Eingabewerten zugelassene neue Matrizen. Auf 48 separat generierten Funktionskontrollen stiegen strenge symbolische Identitäten von 6 auf 29. Beide Java-Profile extrapolierten auf 41/48 Kontrollgittern numerisch richtig. Die Verbesserung betrifft die exakte Darstellung bekannter niedriggradiger Modellklassen. Ein zusätzlicher externer Wettbewerbstreffer wurde in dieser Untersuchung nicht beobachtet.

## Modell und Prüfung

Für die zusätzliche Modellbasis werden höchstens sechs variierende dyadische Koordinaten unter den ersten 16 Spalten betrachtet. Die gemeinsame affine Basis wird einmal geprüft. Pro unabhängig variierendem Koordinatenpaar folgen die affine Ebene, ein reines Produkt mit Achsenabschnitt, die Ebene mit Interaktion und die vollständige quadratische Basis. Wiederholte Basen werden entfernt. Insgesamt sind höchstens 61 Ansätze möglich. Ein mindestens zweidimensionaler Fit-Support schließt kollineare Koordinatenpaare aus.

Die Rechnung verwendet den bestehenden modularen rationalen Nullraumalgorithmus auf bis zu 24 gleichmäßig ausgewählten Fit-Zeilen. Die Zielspalte muss die einzige freie Spalte sein. Zu den rangbestimmenden Stützstellen muss mindestens eine weitere verschiedene Stützstelle hinzukommen. Jede rekonstruierte Formel wird punktweise mit unabhängiger rationaler Arithmetik über die gesamte interne Fit-Gruppe und beide zurückgehaltenen Gruppen geprüft. Zähler und Nenner der reduzierten Koeffizienten dürfen höchstens 53 Bits belegen. In der Suche gelten 150.000 modulare Arbeitseinheiten je Basis und fünf Millionen je Suchaufruf. Das Modell muss mindestens zwei verschiedene Eingabekoordinaten verwenden. Feste Budgets, Spaltenreihenfolge, Rang und Beobachtungsbereich beschränken die möglichen Funde. Die reguläre SDK-Modellwahl kann aus den geprüften Kandidaten weiterhin eine kürzere numerische Formel auswählen. [Vorab festgelegtes Protokoll](multivariate-exact-protocol.md)

## ERBench

Die Tabelleneinträge geben je Arm drei Anzahlen an, als Original-Recovery, strenge symbolische Identität und strenge numerische Extrapolation. Recovery erlaubt auch einen konstanten Skalierungsfaktor oder Versatz. Für die separate numerische Prüfung muss jeder externe Punkt die Toleranz $10^{-8} + 10^{-6}|y|$ erfüllen. Die Modelle sehen nur anonymisierte Trainingsmatrizen. Erreicht die symbolische Prüfung ihr Zeitlimit, bleibt die Gleichheit unbestätigt. Die Spalte `diagnostic` hält solche Fälle fest. Mehrere Arme mit demselben eingefrorenen Ausdruck derselben Matrix erhalten dasselbe einmal berechnete Originalergebnis. Die Zeile für den geschichteten Versuch bezieht sich auf die fünf zugelassenen Matrizen aus 192 geprüften Ziehungen. [Originalmetrik](https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark/blob/95bf15c27de68c3f170ca6140d2e4a811c60344f/src/metrics.py)

| Panel | Ziehungen | SDK bisher | SDK erweitert | NumPy OLS | SymPy exakt affin |
|---|---:|---:|---:|---:|---:|
| [Bekannter Pilot](multivariate-exact/pilot.tsv) | 16 | 2 / 2 / 4 | 2 / 2 / 4 | 0 / 0 / 0 | 0 / 0 / 0 |
| [Bekanntes Folgepanel](multivariate-exact/transfer.tsv) | 48 | 6 / 6 / 18 | 6 / 6 / 18 | 0 / 0 / 4 | 0 / 0 / 0 |
| [Zweites früheres Folgepanel](multivariate-exact/fresh.tsv) | 48 | 3 / 3 / 9 | 3 / 3 / 9 | 0 / 0 / 0 | 0 / 0 / 0 |
| [Früheres Eignungspanel](multivariate-exact/eligible.tsv) | 6 | 0 / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 0 |
| [Neue unselektierte Gruppen](multivariate-exact/next.tsv) | 64 | 4 / 4 / 9 | 4 / 4 / 9 | 0 / 0 / 2 | 0 / 0 / 0 |
| [Neues Eignungspanel](multivariate-exact/stratified.tsv) | 5 | 2 / 2 / 3 | 2 / 2 / 3 | 0 / 0 / 0 | 0 / 0 / 0 |

Die beiden Java-Profile gaben für jede der 187 externen Matrizen byteidentische Ausdrücke zurück. Die hier gemessenen Unterschiede zwischen den beiden Java-Laufzeiten stammen somit aus der Suche und den Laufbedingungen. Im unselektierten 64er-Panel erfüllten sechs Trainingsmatrizen das vorab bestimmte zweidimensionale Eignungskriterium. Die Ergebnisquoten beziehen sich dort auf alle 64. Der direkte exakte affine Fit lieferte einen Ausdruck für eine Ziehung von OEIS 942. Dieser passte zu sämtlichen Trainingswerten und bestand die externe Extrapolation nicht. Alle 192 geplanten Ziehungen der neuen Schichtung wurden erzeugt. Davon schieden 174 wegen der Zielwerte und 13 weitere wegen zu weniger geeigneter Koordinaten aus. Die fünf übrigen verteilen sich auf OEIS 907, 965, 1807 und 1872. Beide Ziehungen von OEIS 965 gelangen dem vorhandenen univariaten Verfahren exakt. Eine Ziehung von OEIS 1807 bestand zusätzlich die numerische Prüfung. Der unabhängige exakte affine Fit enthielt sich bei allen fünf Aufgaben, und die gewöhnliche lineare Regression extrapolierte bei keiner richtig. [Alle 192 Entscheidungen mit Trainingsprüfsumme](multivariate-exact/eligibility.tsv)

## Unabhängige Funktionskontrollen

Für jede Modellklasse wurden zwölf kontrollierte Aufgaben mit wechselnden Spaltenpositionen und Koeffizienten erzeugt. Die vier Klassen verwenden dieselben zwölf vorab festgelegten Seeds und sind somit über die Koordinatendesigns gepaart. Insgesamt gibt es 48 Aufgaben auf zwölf unterschiedlichen Designs. Die Trainingskoordinaten liegen zwischen −21 und 21, die externen Koordinaten zwischen 30 und 69, jeweils in Dreierschritten. Die Kontrollen außerhalb der Basis bestehen aus sechs Gesetzen mit Dreiwegeprodukt sowie sechs affinen Gesetzen mit deterministisch gestörten Trainingsbeobachtungen und ungestörten externen Zielen. Die ausgewählten Ausdrücke des vollständigen SDK-Portfolios werden anhand desselben Referenzgesetzes geprüft. Das bedeutet, dass weiterhin auch ein zuvor vorhandenes numerisches Modell eine Aufgabe lösen kann.

| Panel | Ziehungen | SDK bisher | SDK erweitert | NumPy OLS | SymPy exakt affin |
|---|---:|---:|---:|---:|---:|
| Affin | 12 | 4 / 4 / 12 | 8 / 8 / 12 | 0 / 0 / 12 | 12 / 12 / 12 |
| Bilinear | 12 | 2 / 2 / 12 | 10 / 10 / 12 | 0 / 0 / 0 | 0 / 0 / 0 |
| Quadratisch | 12 | 0 / 0 / 11 | 11 / 11 / 11 | 0 / 0 / 0 | 0 / 0 / 0 |
| Dreiwegeprodukt oder gestört | 12 | 0 / 0 / 6 | 0 / 0 / 6 | 0 / 0 / 0 | 0 / 0 / 0 |
| [Alle Simulationen](multivariate-exact/simulation.tsv) | 48 | 6 / 6 / 41 | 29 / 29 / 41 | 0 / 0 / 12 | 12 / 12 / 12 |

Insgesamt stieg die Zahl symbolischer Identitäten um 23 ohne Verlust. Es wurden 29 andere Formeln ausgewählt. Auf rein affinen Daten fand die unabhängige exakte Referenz alle zwölf Identitäten. Die SDK-Auswahl bevorzugte auf vier dieser Aufgaben eine streng numerisch zutreffende Dezimaldarstellung. Den größten Gewinn erzielten die beiden Klassen mit Produkten und Quadraten. In einer der zwölf quadratischen Aufgaben verfehlte das ausgewählte Modell auch den numerischen Grenzwert. Die sechs erfolgreichen numerischen Außenkontrollen waren Dreiwegeprodukte. Keine der sechs gestörten Aufgaben bestand die externe Prüfung. Die gewöhnliche lineare Regression genügte für die numerische Extrapolation der zwölf affinen Aufgaben. Im Vergleich zur nahezu kostenlosen affinen Referenz ist das größere Portfolio vor allem für nichtlineare Strukturen relevant. [Alle generierten Aufgaben, Referenzen und Koordinatenbereiche](../../../scripts/erbench/multivariate_controls.py)

## Kosten und Reproduktion

Der NumPy-Vergleich standardisiert die Eingaben und normiert die Zielwerte, bevor er einmal gewöhnliche kleinste Quadrate rechnet. Die unabhängige SymPy-Referenz rekonstruiert eine affine Gleichung mit bis zu sechs Spalten durch exakte Zeilenreduktion und prüft sämtliche angebotenen Trainingspunkte. Bei Rangmangel oder Widerspruch darf sie sich enthalten. Beide sind getrennte, günstigere Kontrollverfahren. Die Fit-Grenze je Aufgabe beträgt 45 Sekunden bei einem Kern. Start der Laufzeitumgebung und Aufwärmen sind in den Einzeltabellen separat erfasst. Die 118 bisherigen Ausdrücke des alten Java-Profils wurden aus dem vorherigen Versuch übernommen und gegen die identischen anonymen Eingabeprüfsummen validiert. Für alle neuen Ziehungen wurden alle vier Verfahren neu ausgeführt.

Median der Fitzeit in Millisekunden. In Klammern steht die Zahl gelieferter Ausdrücke im Verhältnis zu allen angebotenen Matrizen.

| Panel | SDK bisher | SDK erweitert | NumPy OLS | SymPy exakt affin |
|---|---:|---:|---:|---:|
| Bekannter Pilot | 433,53 (16/16) | 413,30 (16/16) | 0,42 (16/16) | 0,29 (0/16) |
| Bekanntes Folgepanel | 187,05 (48/48) | 185,47 (48/48) | 0,29 (48/48) | 0,19 (0/48) |
| Zweites früheres Folgepanel | 254,75 (48/48) | 281,11 (48/48) | 0,27 (48/48) | 0,14 (0/48) |
| Früheres Eignungspanel | 170,25 (6/6) | 179,63 (6/6) | 0,30 (6/6) | 0,85 (0/6) |
| Neue unselektierte Gruppen | 232,89 (64/64) | 233,84 (64/64) | 0,26 (64/64) | 0,28 (1/64) |
| Neues Eignungspanel | 268,23 (5/5) | 312,17 (5/5) | 0,27 (5/5) | 0,99 (0/5) |
| Simulationen | 148,60 (48/48) | 179,95 (48/48) | 0,38 (48/48) | 1,75 (12/48) |

Das Studienprotokoll wurde vor der Erzeugung der neuen Daten im lokalen Commit `70bbd4a3a577c978bf2f76412604ad660147a322` festgehalten. Die gemeinsame Bewertung identischer Ausdrücke wurde in `8b6c59201e3360745bbee9260a4bf586d6029a14` ergänzt. Implementierung, Auswahl, Vergleichsarme und Generator wurden vor der Datenerzeugung in `b89ef86294076666337d3367df28c2e7532e4fa2` eingefroren. Die älteren 118 Fälle lassen sich mit den [vorherigen Vorbereitungsschritten](exact-polynomial.md) wiederherstellen. Nach den Voraussetzungen der [ERBench-Auswertung](README.md) und dem Erzeugen des SDK-Klassenpfades werden die neuen Panels folgendermaßen reproduziert.

```sh
python scripts/erbench/prepare.py "$src" "$out/next" --skip-families 152 --families 32
python scripts/erbench/prepare.py "$src" "$out/panel" --skip-families 184 --families 96
python scripts/erbench/strata.py train "$out/panel/train" "$out/stratified" --multivariate
python scripts/erbench/multivariate_controls.py "$out/simulation"
for panel in pilot transfer fresh eligible next stratified simulation; do
  for solver in exact multi ols affine; do
    python scripts/erbench/fit.py "$out/$panel/train" "$out/$panel-$solver.tsv" "$solver" --java-classpath "$cp"
  done
done
python scripts/erbench/strata.py score "$out/panel/scoring" "$out/stratified/eligibility.tsv" "$out/stratified/scoring"
for panel in pilot transfer fresh eligible next stratified simulation; do
  python scripts/erbench/paired_score.py "$src" "$out/$panel/scoring" "$out/$panel-scored.tsv" \
    "$out/$panel-exact.tsv" "$out/$panel-multi.tsv" "$out/$panel-ols.tsv" "$out/$panel-affine.tsv"
done
```
