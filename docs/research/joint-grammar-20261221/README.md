# Gemeinsame Blockgleichungen, Grammatiktransfer und Kandidatenauswahl

Stand 21. Dezember 2026. Vergleich zum [vorigen Forschungsstand](https://github.com/carstenartur/Regelsuche/blob/0c9d36efa6de832c5f5d218fd044be9c12858eca/docs/research/adaptive-inverse-20261221/README.md) auf Basis von #1770. Die Standardstrategie bleibt unverändert.

## Bestehende Implementierungen und Erweiterungen

| Aufgabe | Bestand | Ergänzung |
|---|---|---|
| Kandidaten erhalten | FittingFormulaArchive sammelt Kandidaten während der Anpassung. EquationCandidateBudget kann Anbietern vorab Anteile zuteilen. ExtrapolationAudit untersucht bis zu zwölf Alternativen. | FamilyShortlist vergleicht vor dem Kürzen alle Ranglisteneinträge und bildet anschließend eine familienweise Auswahl. |
| Strukturdiagnose | EquationSearchDiagnostics und frühere Stufenvergleiche zeigen Abbrüche und verfehlte Kandidaten. | diagnose.py rekonstruiert 444 Referenzen. analyze.py verbindet deren Strukturmerkmale nach der Anwendung aller Verfahren mit der ersten Stufe, in der ein externer Treffer fehlt. |
| Lernen von Teilbäumen | ScientificLawArchive, ScientificFragmentArchive und ScientificSearchMemory speichern Modelle, Fragmente und Erfahrungen mit Suchaktionen. | JointBlockCandidates lernt aus unabhängig geprüften Lösungen, welche vier Transformationen häufig zusammen in zwei Teilbäumen vorkommen. |
| Rückwärtsrechnung | BidirectionalResponsePath, AdaptiveInverseCandidates, CoupledSubtreeCandidates und RecursiveDenominatorCandidates decken einzelne Umkehrschritte, gekoppelte Terme und spezielle Brüche ab. | Für zwei unbekannte affine Blöcke löst der Anbieter ein gemeinsames lineares System. Produkte werden über eine Rangbedingung in zwei Faktoren zerlegt. |

### Auswahl nach Modellfamilien

Die Verluste sind die Quadratwurzeln des größeren normierten quadratischen Fehlers für den inneren und den äußeren Validierungsbereich. Der bisherige sparsame Kandidat bleibt erhalten. Bei einem Verlust bis 1e-12 wird er geschützt. Ansonsten wird der kleinste endliche Validierungsverlust gesucht. Die Auswahl wird also vor der Platzbegrenzung getroffen.

Für die ergänzende Liste gilt dieselbe Zulassungsschwelle wie zuvor, das Maximum aus 1e-10 und dem Vierfachen des Verlusts des bisherigen Kandidaten. Nach Sortierung nach Verlust und Entfernen gleicher Ausdruckstexte wird reihum aus Modellfamilien aufgefüllt. Je nach Familienzahl F beträgt das Limit min(32, max(12, 2F+1)). Einträge werden der ursprünglichen Rangliste nicht entnommen oder dort gelöscht. Die Auswahl kann weder Kandidaten vor ihrer Erzeugung schützen noch alle extern guten Formeln garantieren. Die Gruppierung nutzt model.family(), weil auch interne Suchverfahren teilnehmen. Ein Anbieter kann mehrere Familien liefern.

### Zwei unbekannte Teilbäume gemeinsam bestimmen

Die Grammatik umfasst A = a + b·u + c·v und B = 1 + d·s + e·t. Die konstante Eins fixiert die Skalierung. Ein Nenner ohne normierbaren konstanten Anteil ist dadurch ausgeschlossen. Die neun Transformationen sind Identität, Sinus, Kosinus, Logarithmus, Wurzel, Exponentialfunktion, Quadrat, Kehrwert und Sinus des Logarithmus. Die beiden Transformationspaare sind intern geordnet. Das ergibt 2.025 Kombinationen vor der Zuordnung zu den Eingabespalten. Ab vier Spalten werden vier verschiedene Spalten verlangt.

- Bei y = A/B folgt a + b·u + c·v − d·y·s − e·y·t = y. Alle fünf Parameter werden gleichzeitig mit pivotierter QR-Zerlegung bestimmt. Zusätzlich wird tanh(A/B) über artanh geprüft, wenn die Stichprobe das zulässt.
- Bei y = A·B werden zuerst neun Koeffizienten für das ausmultiplizierte Produkt bestimmt. Die drei Spalten der Koeffizientenmatrix müssen proportional sein. Die betragsgrößte Komponente der ersten Spalte dient als Pivot. Nicht faktorisierbare Ergebnisse werden verworfen.
- 16 über die Anpassungsdaten verteilte Zeilen liefern das lineare System. Erforderlich sind mindestens 24 Zeilen. Vor der Weitergabe muss der erste Treffer auf allen Anpassungszeilen in Vorwärtsrichtung die Toleranz 1e-10 + 1e-8 · |y| erfüllen und die Bereichsproben bestehen. Das Verfahren ist auf diese Strukturen und weitgehend rauschfreie Daten begrenzt.

### Lernen ohne Zugriff auf die Zielaufgaben

Für 24 getrennte Quellaufgaben wurde jeweils mit fester Grammatik und einer eigenen Obergrenze von 40 Millionen Erzeugungseinheiten gesucht. Die Vorhersagen wurden auf einer zweiten Partition derselben Quellaufgabe geprüft. Alle 24 lieferten eine bestätigte Regel. Vier Transformationskombinationen traten 12, 4, 4 und 4 Mal auf. Die Methode priorisiert Regeln, die aus mindestens zwei Quellaufgaben stammen. Sie überträgt weder Koeffizienten noch Spaltennummern noch Messwerte. Die feste und die gelernte Reihenfolge durchlaufen denselben Suchraum. Für jede Zielaufgabe gilt dasselbe Erzeugungslimit von 2,4 Millionen Einheiten für diesen Anbieter. Die Lernkosten kommen einmalig hinzu.

### Diagnose

Die 444 Fälle stammen aus 171 Strukturgruppen des [öffentlichen ERBench-Trainingskorpus](https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark/tree/95bf15c27de68c3f170ca6140d2e4a811c60344f). Beide Matrizen jedes Falls wurden mit dem fixierten Generator und den ursprünglichen Seeds neu erzeugt und anhand ihrer SHA-256-Werte geprüft. Die nachgerechneten Zielwerte stimmen innerhalb der angegebenen Toleranz mit den gespeicherten Werten überein. Die Referenzformeln und die externen Werte fließen nicht in die Modellwahl ein.

Die Diagnose erfasst Operationen im Syntaxbaum, Anzahl aktiver Variablen, verschachtelte Funktionsaufrufe und Verknüpfungen variablenabhängiger Teilausdrücke. Sie unterscheidet Treffer, Auswahlfehler, Verlust in der engeren Liste und Fehlen in der endgültigen Rangliste. Aus einem Fehlschlag allein lässt sich nicht ableiten, dass eine bestimmte Operation in Regelsuche fehlt. Algebraisch äquivalente Ausdrücke können verschiedene Syntaxbäume haben.

### Versuchsplan

Beide Portfolios verwenden je 20 Millionen Einheiten für Generierung und gemeinsame Anpassung, höchstens 63 Knoten, Tiefe zwölf, zwölf Parameter, 20 Iterationen und eine kooperative Suchfrist von 30 Sekunden. Im erweiterten Portfolio steht joint-blocks nach adaptive-inverse und vor adaptive-branches. Nachträgliche Diagnosen werden separat berechnet. Arbeitseinheiten garantieren keine identische Laufzeit.

Die interne Modellwahl wird vor dem Einlesen der externen Prüfdaten abgeschlossen. Ein numerischer Treffer verlangt an jedem externen Punkt eine endliche Vorhersage mit absolutem Fehler höchstens 1e-8 + 1e-6 · |y|. Die Auswahlverfahren auf derselben Rangliste benötigen keinen neuen Suchlauf. Der isolierte Vergleich zwischen fester und gelernter Reihenfolge verwendet dieselben internen Anpassungszeilen. Sein Ergebnis ist ein Rohvorschlag vor der gemeinsamen Anpassung.

### Zusätzlicher Versuch zur Reihenfolge

Auf den 96 neuen Fällen erzeugte die gelernte Blocksuche isoliert 48 extern korrekte Vorschläge, die feste Reihenfolge keinen. Im Portfolio mit spätem Aufruf kamen nur bei 15 Fällen Vorschläge an. Daher wurde nach dieser Auswertung eine zweite Variante ergänzt. Sie stellt die gelernte Blocksuche vor die übrigen Anbieter und begrenzt sie auf 120.000 Einheiten, also 0,6 Prozent des gesamten Erzeugungsbudgets. Unverbrauchte Einheiten bleiben für die folgende Suche verfügbar. Die Kosten des einmaligen Lernens sind separat zu berücksichtigen.

Die ersten 64 Aufgaben prüfen acht Familien einschließlich Rauschen und nicht gelernter Strukturen. Die nächsten 32 wurden nach Festlegung der Regeln mit neuen Koeffizienten, geänderten Rollen der Teilbäume und verschobenem Eingabebereich erzeugt. Nach der Entscheidung für das kleine Anfangsbudget kamen weitere 48 Aufgaben hinzu. Bei allen 144 synthetischen Fällen liegt mindestens eine Eingabespalte der externen Prüfung außerhalb des Trainingsintervalls. Sie sind unabhängig gezogen, enthalten aber bewusst Aufgaben aus der gelernten Grammatik. Die älteren 80 ERBench-Fälle und die zwei älteren synthetischen Sätze dienen als Regressionskontrollen.

### Was bei den 444 Fällen fehlt

Bei spätem Aufruf sind zehn Modelle korrekt gewählt. Ein weiterer korrekter Kandidat steht in der engeren Liste, wird aber intern schlechter bewertet. In 433 Fällen enthält schon die abschließende Rangliste keinen extern korrekten Kandidaten. Das schließt eine frühere Verwerfung während der Suche ausdrücklich ein. Die bisherige Suche ohne Blockverfahren liefert zehn korrekte Kandidaten in ihren Ranglisten. Alle drei zusätzlichen Treffer gegenüber der bisherigen Auswahl entstehen schon durch die neue Auswahl auf diesen unveränderten Listen. Der Beitrag der Familienquoten lässt sich daraus nicht isoliert ableiten, denn die endgültige Wahl erfolgt vor der Quotenverteilung.

| Merkmal der Referenz | Fälle | Davon ausgewählt und korrekt |
|---|---:|---:|
| Mindestens drei Verknüpfungen variablenabhängiger Teilausdrücke | 404 | 4 |
| Variabler Divisor | 323 | 4 |
| Operatorentiefe mindestens sechs | 247 | 5 |
| Mindestens zwei verschachtelte Funktionsaufrufe | 178 | 1 |
| Kosinus | 152 | 0 |

Die Zeilen überschneiden sich. Die isolierte Blocksuche löst hier mit beiden Reihenfolgen null Fälle. Bei der späten Kombination sinkt der Median des relativen L2-Fehlers über die jeweils endlichen Werte von 0,02080 auf 0,02070. Elf bzw. zehn Fehlerquotienten sind nicht endlich. Der geringe Unterschied und die Abhängigkeit innerhalb von 171 Gruppen sprechen gegen eine allgemeine Leistungsbehauptung.

### Gezielte Nachprüfung der drei verbesserten Aufgaben

Für jede der drei Referenzaufgaben wurden nachträglich acht neue Messreihen mit denselben Definitionsbereichen gezogen. Die Referenzwerte wurden nachgerechnet. Die frühere Validierung trifft 5, 3 und 4 von jeweils 8, die neue Auswahl 5, 4 und 6. Zusammen sind das 12 gegenüber 15 von 24 bei vier Gewinnen und einem Verlust. Auf 17 Ranglisten ist mindestens eine korrekte Lösung vorhanden. Mit und ohne vorgezogene Blocksuche ergeben sich hier dieselben Zählwerte. Alle 48 Läufe beendeten die Suche innerhalb der Frist. Die Aufgaben wurden gezielt anhand der drei Verbesserungen gewählt. Sie prüfen nur die Wiederholbarkeit auf neuen Stichproben derselben Aufgaben.

## Ergebnisse

Die Zahlen geben externe Treffer des jeweils intern gewählten Modells an. Die zweite Ergebnisspalte ändert nur die Auswahl. Die beiden letzten verwenden zusätzlich die gelernte Blocksuche.

| Prüfgruppe | Fälle | Bisher | Neue Auswahl | Spät, bis 2,4 Mio. | Früh, bis 120.000 |
|---|---:|---:|---:|---:|---:|
| Historische Problemfälle | 444 | 7 | 10 | 10 | 10 |
| Weitere frühere ERBench-Fälle | 80 | 33 | 33 | 33 | 33 |
| Ältere synthetische Familien | 72 | 48 | 48 | 48 | 48 |
| Ältere synthetische Kontrolle | 48 | 32 | 32 | 32 | 32 |
| Neue Familien | 64 | 3 | 3 | 10 | 24 |
| Weitere neue Familien | 32 | 3 | 3 | 8 | 25 |
| Spätere Kontrolle | 48 | 15 | 15 | 20 | 36 |

Die frühe Kombination gewinnt im wiederholten Vergleich 3 historische, 43 der ersten 96 neuen und 21 der späteren 48 Fälle. Sie verliert in diesen 788 Paaren keinen zuvor richtigen Fall. Die 24 gezielten Nachziehungen zeigen allerdings einen Verlust. Auf den ersten 96 neuen Fällen stammen 48 der 49 Treffer aus passenden Blockstrukturen, einer war bereits mit der bisherigen Suche lösbar. In der späteren Kontrolle löst die frühe Kombination alle 24 Produkte, Quotienten und tanh-Quotienten. Bei Summen (8/8), neu kombinierten Teilbäumen (4/8) und äußerem Kosinus (0/8) bleibt sie auf dem vorherigen Stand. Auf den acht verrauschten Aufgaben erzielt keine Variante einen strengen Treffer. Eine robuste Näherung bei Messrauschen war hier kein eigenes Optimierungsziel.

### Fristen und Wiederholungen

Die erste Serie hatte 35 von Fristen betroffene Aufgaben, davon zwölf beim bisherigen Portfolio, 17 beim späten gelernten und sechs beim späten festen Aufruf. Die betreffenden Aufgaben wurden in den jeweils beteiligten Vergleichsarmen mit identischer Frist wiederholt. Bei abgebrochenen oder erneut zeitbegrenzten Wiederholungen wurden die Läufe bis zum vollständigen Vergleich fortgesetzt. Bei der frühen Variante wurden sieben von 740 Läufen und einer der 48 weiteren Läufe wegen der Frist einzeln wiederholt. Je zwei erreichte Auswertungslimits in den drei großen Portfolios wurden beibehalten. Die wiederholten Läufe sind kein Beleg für Durchsatz unter festen Zeitvorgaben.

Im ersten Durchlauf lagen bisherige, späte und frühe Variante bei 7, 9 und 10 von 444, bei 6, 18 und 47 von 96 sowie bei 15, 20 und 36 von 48. Die frühe Variante traf in den älteren synthetischen Kontrollen zuerst 47 von 72 und 31 von 48. Alle Summen in der Haupttabelle verwenden die wiederholten Läufe unabhängig von einer Verbesserung.

### Reihenfolge und Budget getrennt betrachtet

Der nachträgliche Kreuzvergleich der 48 Kontrollfälle hält das Gesamtbudget konstant. Die letzte Spalte misst nur die mittleren verbrauchten Erzeugungseinheiten des Blockanbieters nach Wiederholung, keine Laufzeit.

| Gelernte Reihenfolge | Position | Obergrenze | Treffer | Mittlere Einheiten |
|---|---|---:|---:|---:|
| Nein | Früh | 120.000 | 15 | 119.915 |
| Ja | Spät | 120.000 | 20 | 22.156 |
| Ja | Spät | 2.400.000 | 20 | 323.931 |
| Ja | Früh | 120.000 | 36 | 72.074 |
| Ja | Früh | 2.400.000 | 36 | 1.211.993 |

**Empfehlung.** Wenn unabhängig geprüfte, strukturell verwandte Quellaufgaben vorliegen, zuerst die gelernte Blocksuche mit kleiner Obergrenze ausführen. Anschließend die rekursive und inverse Suche mit dem Restbudget fortsetzen und die vollständige Rangliste vor der Kürzung validieren. Die Strukturdiagnose bleibt eine nachgelagerte Prüfung. Für die 444 Fälle ist die neue Auswahl der belegte Vorteil. Die zusätzlichen Erfolge bei den synthetischen Familien rechtfertigen weder eine globale Umstellung noch eine Wettbewerbseinreichung. Als nächster Versuch bieten sich verschachtelte trigonometrische Funktionen mit mehreren möglichen Umkehrzweigen an. Die Häufigkeit von Kosinus allein belegt keine Ursache.

## Nachvollziehen

JDK 25, Maven, Python und NumPy werden benötigt. Für die Referenzprüfung und die zusätzlichen Stichproben werden außerdem die Abhängigkeiten des fixierten ERBench-Generators einschließlich pandas, SymPy, scikit-learn und tqdm benötigt. Die Java-Tests prüfen die mathematischen Komponenten, Abbruchbedingungen und die optionale Anbindung an CLI und Portfolio. Im lokalen Maven-Lauf bestanden 228 gezielt ausgewählte Tests. Der vollständige Build der neuen Forschungsversion wurde nicht ausgeführt.

Aus dem Repository startet der folgende Aufruf in einem leeren Verzeichnis die synthetischen Versuche. Für die vollständige Wiederholung vorher die vier Verzeichnisse `history`, `prior`, `families` und `blind` aus dem privaten Archiv in das Arbeitsverzeichnis kopieren und den absoluten Pfad zum ERBench-Verzeichnis mit `train.csv` und `src` als erstes Argument an das Skript übergeben.

```sh
mvn -B -ntp -pl regelsuche-math-algorithms -am test-compile
here="$PWD/docs/research/joint-grammar-20261221"
mkdir new-run && cd new-run
bash "$here/reproduce.sh"
```

Im entpackten Archiv genügen für die Neuberechnung der Tabellen aus den gespeicherten Läufen folgende Befehle. Die erste Prüfung sollte vor der Neuberechnung erfolgen. Bei einer erneuten Suche können die Zeitlimits zu abweichenden Ergebnissen führen. Wenn eine Wiederholung das Limit erneut erreicht, stoppt die Hauptauswertung.

```sh
sha256sum -c SHA256SUMS
python3 -B priority.py
python3 -B factorial_results.py
python3 -B redraw_results.py
```

`summary.tsv` und `pairs.tsv` enthalten die erste Gegenüberstellung. `diagnosis.tsv` und `structures.tsv` beschreiben den späten Aufruf. `priority.tsv` und `priority-pairs.tsv` ergänzen die frühe Ausführung. In diesen Dateien steht `paths` für das bisherige Portfolio, `joint` für die späte und `early` für die frühe gelernte Suche. `std` bezeichnet die sparsame Auswahl, `old` bzw. `val` die frühere Validierung und `family` die neue Auswahl. Die beiden Ergänzungsversuche stehen in `factorial-results.tsv` und `redraw-results.tsv`. Die Verzeichnisse `restart` und `first-retry` dokumentieren abgebrochene bzw. wiederholte Läufe und werden nicht als zusätzliche Fälle gezählt.
