# Rekursive Ausdrucksbäume und inverse Zielpfade

Stand 21. Dezember 2026. Der neue optionale Anbieter `inverse-tree` ergänzt den [vorigen Versuchsstand](../extrapolation-20261221/README.md) auf Basis von #1770. Die Standardkonfiguration bleibt unverändert.

## Was schon existierte

| Aufgabe | Bestand | Ergänzung |
|---|---|---|
| Ausdrucksbäume | RecursiveFormulaSearch kombiniert und beschneidet Teilbäume. RecursiveStructureCandidates, NestedDecompositionCandidates und RecursiveDenominatorCandidates untersuchen spezielle Grammatiken. | Zwei rekursiv aufgebaute Koordinaten werden gemeinsam mit einem quadratischen inneren Ausdruck und mehreren äußeren Operationen geschätzt. |
| Umkehrung | BidirectionalResponsePath und BidirectionalEquationCandidates kennen reversible Schritte. Verschachtelte Verfahren verwenden auch inverse trigonometrische Funktionen. | Derselbe innere Löser bearbeitet das ursprüngliche Ziel und rekursiv transformierte Ziele, auch nach Entfernen eines bekannten variablen Faktors oder Summanden. |
| Äquivalenz | EqualitySaturation und NativeScalarRules im E-Graph-Modul, EquationRewriteEngine und StableFormulaCandidates. | Für dieselben Koeffizienten entstehen eine ausmultiplizierte Summe, eine balancierte Summe und zwei Horner-Formen. Der Anbieter vergleicht Tiefe und Operationszahl und prüft die numerische Auswertung. |

## Funktionsweise

Für y = z · tanh(h(x)) kann die Suche zuerst durch z teilen und dann den Areastangens hyperbolicus anwenden. Das setzt z ≠ 0 und |y/z| < 1 voraus. Invertiert wird jeweils eine vermutete äußere Operation. Die gesamte Abbildung von mehreren Eingängen auf einen Wert braucht keine Umkehrfunktion. Bei Sinus wird nur der Hauptzweig geprüft. Nahe Sättigung kann die Umkehrung kleine Messfehler stark vergrößern.

Die Suche nutzt ausschließlich interne Anpassungszeilen. Ab 24 Zeilen dienen 16 verteilte Zeilen zum Schätzen. Die Identität sowie höchstens zwei Schritte aus Logarithmus, artanh, Tangens und Arkussinus bilden die Zielpfade. Als ersten Schritt darf die Suche auch eine Eingangsspalte subtrahieren oder durch sie teilen oder mit ihr multiplizieren. Nicht endliche Ergebnisse, unzulässige Zweige und zu kleine Faktoren werden in der Stichprobe verworfen.

Aus bis zu acht Eingängen entstehen Koordinaten u und v durch maximal zwei Anwendungen von log, sqrt, sin, cos, exp oder Kehrwert. Ein QR-Löser schätzt a + b·u + c·v + d·u·v + e·u² + f·v². Eine eigene Näherung setzt Koeffizienten unter 1e-11 im Betrag auf null. Bei Misserfolg bleiben die vollständigen Koeffizienten verfügbar. Die Umklammerungen gelten jeweils für denselben Koeffizientensatz. Bei Gleitkommazahlen können sie unterschiedlich runden. Der erste im Originalmaßstab auf allen Anpassungszeilen und mit FormulaRangeProbe akzeptierte Kandidat wird weitergereicht. Die Grammatik ist begrenzt und die Reihenfolge kann bei knappen Budgets das Ergebnis beeinflussen.

## Paarvergleich

Die Referenz ist das bisherige Forschungsportfolio einschließlich rekursiver Nenner. Die Variante schaltet die neue Suche vor AdaptiveBranchCandidates. Beide verwenden jeweils 20 Millionen Einheiten für Erzeugung und Anpassung, Tiefe 12, 63 Knoten, zwölf Parameter, 20 Iterationen und eine kooperative Frist von 30 Sekunden. Die neue Suche erhält höchstens vier Millionen der Erzeugungseinheiten. Separate Auswahldiagnosen laufen anschließend. Das begrenzt die Arbeit, garantiert aber keine identische Laufzeit.

Erst nach der Auswahl werden externe Werte gelesen. Ein Treffer verlangt an jedem externen Punkt eine endliche Vorhersage mit absolutem Fehler höchstens 1e-8 + 1e-6 · |y|. Die beiden Auswahlregeln sind die bisherige sparsame Wahl und die interne Validierungswertung aus ExtrapolationAudit. Die 536 Referenzläufe für frühere Daten stammen aus dem vorigen Paarvergleich. Die 91 neuen Referenzen und alle 627 Varianten wurden für diese Untersuchung berechnet.

| Gruppe | Bisherige Auswahl vorher → nachher | Validierung vorher → nachher |
|---|---:|---:|
| Historische Problemfälle, 171 Strukturgruppen | 6 → 7 von 444 | 7 → 8 von 444 |
| Wiederverwendete ERBench-Stichprobe, 40 Gruppen | 31 → 31 von 80 | 33 → 33 von 80 |
| Letzte unbenutzte Gruppe im reservierten Teilkorpus | 3 → 3 von 3 | 3 → 3 von 3 |
| Frühere tiefe Nenner | 12 → 12 von 12 | 12 → 12 von 12 |
| Gezielte synthetische Familien | 14 → 45 von 56 | 14 → 45 von 56 |
| Nach Festschreibung erzeugte Kontrollfamilien | 16 → 31 von 32 | 16 → 31 von 32 |

Ein Kontrolllauf erreichte die Zeitgrenze. Ohne Wiederholung wären es 30 von 32. Die Wiederholung mit gleicher Frist und unverändertem Modell ist separat gespeichert. Kein vorheriger Treffer ging verloren. Zwei historische Läufe je Variante erreichten das Auswertungslimit. Die historischen Fälle sind eine vorselektierte schwierige Teilmenge. Drei Ziehungen einer einzigen neuen Struktur erlauben keine breite Aussage über ERBench.

### Was den Unterschied erklärt

Im isolierten Vergleich auf den 88 neuen synthetischen Fällen treffen die Rohformeln ohne Umkehrung 8-mal, mit Umkehrung 56-mal und mit zusätzlichen Umformungen ebenfalls 56-mal. Auch mit Tiefe 10 bleiben die beiden letzten Werte gleich. In allen 627 Fällen bleibt die Menge externer Rohformeltreffer beim Zuschalten der Umformungen identisch. Beim neuen historischen Treffer sinkt die Tiefe der Rohformel von neun auf sieben.

| Synthetische Familie | Gesamtsuche vorher → nachher, jeweils acht Fälle |
|---|---:|
| Direkte Produkte | 8 → 8 |
| Eine äußere Funktion | 1 → 8 |
| Zwei äußere Funktionen | 0 → 8 |
| Faktor oder Summand | 0 → 8 |
| Gemeinsamer Teilausdruck | 0 → 8 |
| Sinus über mehrere Zweige | 5 → 5 |
| Rauschen mit Standardabweichung 0,0001 | 0 → 0 |
| atan nach tanh | 0 → 8 |
| Sinus geteilt durch eine Variable | 0 → 7 |
| Tief verschachtelter Eingang | 8 → 8 |
| Gaußfunktion in drei Variablen | 8 → 8 |

Historisch erreichten 340 von 444 isolierten Suchen die Erzeugungsgrenze. 71 Rohformeln trafen sämtliche Trainingspunkte, nur eine auch sämtliche externen Punkte. Im Gesamtverfahren kamen 73 Vorschläge an. Die Zahl der Fälle mit einer richtigen Formel in der Rangliste stieg von neun auf zehn. Der Median des endlichen relativen L2-Fehlers bei der bisherigen Auswahl sank von 0,02095 auf 0,02043. Nicht endliche Fehler gingen von zwölf auf elf zurück. Einzelne Fehler stiegen.

Der zusätzliche Treffer nutzt eine lokal fast lineare Annäherung an einen Sinusterm. Die Referenz wurde auf allen 256 Punkten nachgerechnet. Eine Verschiebung der ersten Koordinate um 0,1 gegenüber der Intervallmitte verletzt die Toleranz bei allen drei geprüften Werten der zweiten Koordinate. Bei zwölf frischen Ziehungen derselben Aufgabe mit erneuter Suche lösen beide Varianten dieselben acht Fälle. Diese gezielte Nachprüfung ist keine unabhängige Familie. Der zusätzliche numerische Treffer belegt keine symbolische Identität.

### Entscheidung und Reproduktion

Optional für vermutete umkehrbare Ketten einsetzen. Kein belastbarer Anlass für eine Änderung der Voreinstellung oder eine neue Wettbewerbseinreichung. Besonders interessant ist als nächster Schritt die Prüfung alternativer äußerer Teilbäume über einen größeren zulässigen Bereich.

JDK 25, Maven, Python mit NumPy und die Abhängigkeiten des [fixierten ERBench-Generators](https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark/tree/95bf15c27de68c3f170ca6140d2e4a811c60344f) werden benötigt. ERBENCH bezeichnet das Verzeichnis mit train.csv und src. In einem leeren Arbeitsordner erzeugt das Skript die 91 neuen Fälle. Für die vollständige Auswertung die sechs vorbereiteten Eingabeordner laws, independent, confirm, history, prior und safety aus den privaten Nachweisen in einen sonst leeren Arbeitsordner übernehmen.

```sh
mvn -B -ntp -pl regelsuche-math-algorithms -am test-compile
here="$PWD/docs/research/inverse-tree-20261221"
mkdir new-run && cd new-run
bash "$here/reproduce.sh" "$ERBENCH"
```

Die Dateien mit Einzelwerten bleiben privat. Im Nachweisarchiv erstellt `python analyze.py` aus den gespeicherten Läufen pairs.tsv und summary.tsv. Die Spalten forward, expanded und tree beziehen sich auf den isolierten Rohvorschlag. std und val bezeichnen die beiden Auswahlen im Portfolio. Die Zusatzprüfung steht separat unter repeat.
