# Rekursive Teilbäume mit unbekannten Koeffizienten · 21. Dezember 2026

Ausgangspunkt ist #1770 (`49faa73cf27e73a3e1aa548ff884762f396db39a`). Die Option `recursive-branches` ist im Mathematikkern implementiert und über die Java-Konfiguration und CLI verfügbar. Der Standard bleibt unverändert.

## Einordnung

| Vorhandene Komponente | Bereits vorhandener Ansatz |
|---|---|
| RecursiveFormulaSearch | Mutation, Beschneidung und Rekombination portabler Teilbäume |
| ScientificFormulaFit und CenteredLeastSquares | Gemeinsame numerische Anpassung innerer Parameter, Profilierung äußerer Gewichte und spaltenpivotierte QR-Zerlegung |
| InnerCoordinateSearch, NestedSeparableFits, SharedCoordinateSearch | Suche nach inneren Skalen, separierbaren Blöcken und wiederkehrenden Koordinaten |
| CoupledSubtreeCandidates | Gewichtete Summen und Produkte zweier fest transformierter Zweige |
| FormulaRangeProbe | Prüfung verschobener Randpunkte vor der gemeinsamen Anpassung |

Die Ergänzung erzeugt gezielt neue Verzweigungen, in denen eine bereits angepasste Funktion als Eingabe wieder auftritt. Beispielhaft kann die Suche für zwei innere Blöcke A und B die Antwort als gewichtete Summe von A, B, C und D beschreiben, wobei C = cos(A · x) und D = tanh(C · z) gelten.

1. Eine lineare Regression ordnet Eingangskoordinaten, Quadrate und Kreuzprodukte nach ihrem Beitrag. Bei einer einzigen Achse kommt die dritte Potenz hinzu. Zwei Paare der führenden Merkmale bilden die inneren Blöcke. Beide dürfen ein Merkmal gemeinsam nutzen.
2. Die Suche kombiniert Sinus, Arkustangens und Tanh mit freien inneren Gewichten. Für die Antwort werden Identität und Hauptzweige der Umkehrungen von Tanh, Sinus und Exponentialfunktion geprüft. Gedämpfte Gauß-Newton-Schritte mit pivotierter QR-Zerlegung passen innere Gewichte, Amplituden und Konstante gemeinsam an.
3. Neue Zweige transformieren das Produkt einer Eingangsachse mit dem Wert eines früheren Zweigs. Die Auswahl bewertet den zusätzlich erklärten Restfehler. Bei der Ableitung werden Beiträge aller abhängigen Zweige zum jeweiligen Vorgänger zurückgeführt. Eine ergänzende Projektion schätzt die Gewichte zweier aufeinanderfolgender Erweiterungen gemeinsam, wenn die schrittweise Suche keine Formel liefert.
4. Eine Prüfung auf allen Anpassungspunkten und an verschobenen Randpunkten geht der Übergabe an die gemeinsame Pipeline voraus. Die Ausgabe ist ein portabler Ausdrucksbaum. Bei der nachträglichen Anpassung können wiederholte Parameter desselben Teilbaums unabhängig verändert werden.

Das Standardprofil verwendet höchstens 48 Zeilen für die Vorauswahl, 16 Zwischenmodelle, zwei zusätzliche Zweige und sechs Vorschläge. Der Java-Konstruktor erlaubt null bis drei Erweiterungen. Die Grammatik umfasst keine allgemeine Produkt- oder Quotientenzerlegung beliebiger Teilbäume. Insbesondere können schwache innere Terme bei der Merkmalsauswahl verloren gehen.

## Prüfplan

Die Referenz kombiniert `structure-reconstruction,recursive-structure,guarded-decomposition,nested-chains,coupled-subtrees` mit dem Suchprofil aus #1770. Die Kontrolle ergänzt die neue Quelle mit null Erweiterungen. Die vollständige Variante verwendet zwei. Die Obergrenzen bleiben bei 20 Millionen Generierungs- und 20 Millionen Anpassungseinheiten, 63 Knoten, zwölf Parametern, 20 Anpassungsschritten und einer kooperativen Frist von 30 Sekunden pro Aufruf. Pro JVM gelten 768 MiB maximaler Heap und ein aktiver Prozessor. Die tatsächliche Laufzeit wurde nicht verglichen.

Die gemeinsame Pipeline wählt `parsimonious().or(result::best)` vor dem Zugriff auf externe Prüfpunkte. Ein Treffer verlangt an jedem dieser Punkte eine endliche Vorhersage mit `abs(pred-y) <= 1e-8 + 1e-6 * abs(y)`. Die Fehlerkennzahl teilt die euklidische Fehlernorm durch die Zielnorm. Eine numerische Übereinstimmung belegt keine symbolische Identität. Die isolierten Vorschläge aus Probe.java erhalten jeweils das volle Generierungsbudget. In der gemeinsamen Suche steht der letzten Quelle nur der verbleibende Anteil zur Verfügung.

Die 444 historischen Problemfälle und die 24 komplexeren Konstruktionen aus #1770 dienen als bekannte Vergleichsdaten. Die 96 neuen ERBench-Ziehungen stammen aus 48 zuvor ungenutzten Strukturgruppen des [öffentlichen Trainingskorpus](https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark/tree/95bf15c27de68c3f170ca6140d2e4a811c60344f). Ein erneuter Generatorlauf bestätigte alle Eingaben und Zielwerte. Die synthetischen Familien verwenden getrennte Zufallsziehungen und Extrapolation entlang einer Eingangsachse. Mehrere Ziehungen einer Familie sind abhängig.

Die 72 ersten neuen Konstruktionen halfen, die Zahl der zu prüfenden Kinder zu begrenzen. Die anschließenden 36 Konstruktionen zeigten die Schwäche der rein schrittweisen Erweiterung und motivierten die gemeinsame Projektion zweier Ebenen. Nur die letzten 24 Kaskaden wurden nach Festlegung dieser Erweiterung neu erzeugt. Die synthetischen Resultate sind auf ihre jeweilige Grammatik begrenzt.

## Numerische Treffer nach der Auswahl

| Testgruppe | Fälle | #1770 | Nur Koeffizientensuche | Mit rekursiven Erweiterungen |
|---|---:|---:|---:|---:|
| Historische Problemfälle | 444 | 6 | 6 | 6 |
| Neue ERBench-Ziehungen | 96 | 44 | 44 | 44 |
| Komplexere Formeln aus #1770 | 24 | 0 | 8 | 8 |
| Neue getrennte Eingangsblöcke | 8 | 0 | 5 | 7 |
| Gemeinsame Eingangsmerkmale | 8 | 0 | 1 | 2 |
| Zusätzlicher abhängiger Zweig | 8 | 0 | 0 | 6 |
| Zwei zusätzliche Zweige mit freien inneren Gewichten | 8 | 0 | 0 | 0 |
| Produkte zweier unbekannter Blöcke | 8 | 0 | 0 | 0 |
| Zusätzliche Verschiebung und Transformation | 8 | 0 | 0 | 0 |
| Trainingsrauschen mit Standardabweichung 0,0001 | 24 | 0 | 0 | 0 |
| Weitere Probe mit einem Kindzweig | 12 | 0 | 0 | 10 |
| Weitere Probe mit zwei parallelen Kindern | 12 | 0 | 0 | 10 |
| Weitere Probe mit Kind und Enkel | 12 | 0 | 0 | 2 |
| Abschließende neue Kaskaden | 24 | 0 | 0 | 2 |

Die 47 zusätzlichen Treffer entfallen ausschließlich auf synthetische Fälle. Davon liefert die gemeinsame Schätzung ohne Rekursion bereits 14, einschließlich aller acht Gewinne auf den 24 früher ungelösten Konstruktionen. Die rekursiven Erweiterungen ergänzen 33. Kein bisheriger Schwellentreffer geht verloren. Die Gruppen unterscheiden sich in Konstruktion und Schwierigkeit. Eine Gesamtquote würde die Leistung auf ERBench verzerrt darstellen.

Bei den 444 historischen Fällen liefert die neue Quelle isoliert in 14 Fällen Vorschläge und bei den 96 neuen ERBench-Ziehungen in zwei. Keiner dieser Vorschläge trifft auf den externen Prüfpunkten. Die ausgewählten relativen Fehler bleiben in beiden Gruppen unverändert. Bei den 444 gibt es weiterhin neun Fälle mit einer passenden Formel in der Rangliste und zwölf nicht endliche Fehlerwerte. Mit gemeinsamer Projektion entstehen in der letzten Stichprobe drei passende Rohvorschläge, zwei davon werden nach der gemeinsamen Suche ausgewählt.

**Grenzen und Kosten.** Bei 125 der 696 isolierten Suchen mit Erweiterungen wurde das Generierungsbudget ausgeschöpft. Zwei historische Fälle erreichten in allen drei Auswahlvarianten das Anpassungslimit. Kein gewerteter Lauf erreichte das Zeitlimit. Das mehrfache Auftreten innerer Koeffizienten im exportierten Baum kann das Parameterbudget überschreiten. Die Suche ist für die gezielte Untersuchung geeignet. Die Messung rechtfertigt keine Standardaktivierung und keine neue Wettbewerbseinreichung.

## Nachvollziehbarkeit

Die Referenzwerte der 444 und 24 früheren Fälle wurden aus dem vorherigen Lauf mit identischen Eingabe-Hashes übernommen. Die übrigen Referenzen wurden neu berechnet. Die schrittweise Suche wurde für die ersten 672 Fälle ausgeführt. Die letzte Stichprobe lief mit der endgültigen Implementierung. Die gemeinsame Projektion wird ausschließlich aufgerufen, wenn die schrittweise Suche nichts ausgibt. Alle 696 Fälle wurden mit der endgültigen Quelle isoliert geprüft. Für alle 66 Fälle mit Vorschlägen wurde die vollständige Auswahl mit dieser Quelle ausgeführt. Wo beide Quellen leer blieben, stimmten die vorherige Auswahl und die Referenz überein. Für die Kontrolle ohne Rekursion wurden 28 Fälle mit Vorschlägen neu ausgewählt. Die übrigen übernehmen die Referenz. Diese Abkürzung setzt voraus, dass eine leere letzte Quelle die Auswahl nicht durch Laufzeitverbrauch beeinflusst.

Für einen vollständigen Neuvergleich berechnet das Skript alle Varianten auf sämtlichen verfügbaren Fällen. JDK 25, Maven, Python 3.12, NumPy 2.3.5 und die Abhängigkeiten des verlinkten ERBench-Generators werden benötigt. ERBENCH bezeichnet das lokale Verzeichnis mit train.csv und src.

```sh
mvn -B -ntp -pl regelsuche-math-algorithms -am test-compile
python3 docs/research/recursive-branches-20261221/reproduce.py NEW_OUT "$ERBENCH"
```

NEW_OUT muss ein neuer Pfad sein. Ohne dritte Eingabe entfällt die private historische Teilmenge. Als optionales drittes Argument dient cases.tsv mit der Spalte id. In summary.tsv steht both für #1770, flat für die Kontrolle ohne Erweiterungen und recursive für die vollständige Variante. Die Spalten offered, raw und rawLimit stammen aus der isolierten Prüfung der zusätzlichen Quelle. Die Referenz enthält diese Quelle nicht. Alle Dateien mit Einzelergebnissen verbleiben lokal.
