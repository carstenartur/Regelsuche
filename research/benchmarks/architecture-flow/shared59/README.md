# Wo die drei fehlenden Formeln verloren gingen

Der neue Plan erreicht auf allen drei Reihen die Genauigkeit der jeweils besten expliziten Referenz. Die neue Polynomsuche ergänzt den [Plan aus #1865](../series59/README.md) am Ende. Die drei bereits bekannten Problemfälle haben die Entwicklung motiviert. Der Versuch misst die Anpassung an sämtliche bekannten Werte. Ein unabhängiger Prognosetest steht aus.

| Reihe | RMSE bisher | RMSE neu und Referenz, gerundet | Baumknoten | Geteilte Knoten | Geteilte Operationen |
|---|---:|---:|---:|---:|---:|
| Boston | 2,225821 | 0,604186 | 3.689 | 1.414 | 934 |
| birthwt | 368,649905 | 294,314656 | 1.461 | 516 | 352 |
| survey | 4,075307 | 3,163062 | 1.001 | 396 | 258 |

### Was hat geholfen?

Der bisherige Plan wählt bis zu 96 Terme aus. Die Zusatzoperation passt vollständige Polynomräume auf zentrierten und skalierten Eingaben bis Grad fünf mittels QR an. Sie begrenzt die Basis auf 800 nichtkonstante Spalten und eine Million Spaltenwerte. Die Darstellung verwendet eine verschachtelte Hornerform. Jeder strukturell identische Teilbaum wird pro Eingabe einmal berechnet. Das verändert die Reihenfolge der Operationen innerhalb des erzeugten Ausdrucks nicht. Der Wechsel zur Hornerform selbst kann die Rundung ändern.

Im gleichen Lauf ergibt das Entfernen der neuen Stufe wieder die bisherigen Fehler innerhalb der Toleranz. Alle 59 bisherigen Siegerausdrücke sind vorhanden. Die folgenden Grenzen sind nachträgliche Filter für die neuen Vorschläge im Archiv, keine getrennten Zeitmessungen. Die frühere Knotengrenze der anderen Stufen bleibt bestehen.

| Suchraum gegen vier explizite Verfahren | Siege | Gleich | Verluste |
|---|---:|---:|---:|
| Ohne Zusatzstufe | 31 | 25 | 3 |
| Mit Zusatzstufe bis 1.024 Baumknoten | 31 | 26 | 2 |
| Bis 1.024 verschiedene Knoten einschließlich Blättern | 31 | 27 | 1 |
| Bis 1.024 verschiedene Rechenoperationen | 31 | 28 | 0 |

Die drei Verbesserungen erfordern größere Formeln als die jeweiligen früheren Sieger. Die Baumkosten der genauesten Lösungen sinken im Median von 177 auf 134 Operationen. Zwölf werden kleiner, sechs größer und 41 bleiben gleich groß. Bei gleichem Fehlerziel aus dem [Größenvergleich](simple.csv) kosten die kürzesten passenden Formeln im Median 94 gegenüber 59 Operationen bei der Referenz. Für beide Seiten mit gemeinsam genutzten Ausdrücken sind es je 54. Bei maximal 100 geteilten Operationen bleiben sieben Niederlagen, bei 300 keine. Die Strukturzählung in simple.py bezieht sich auf die gedruckten Ausdrücke beider Seiten.

### Sprache und Diagnose

```java
var flow = SearchFlow.parse("""
        search fit : Search := by
          budget 37000
          allow add subtract multiply divide power sin
          let z : Real := x0 + 1
          rule square (z : Real) : z * z = z ^ 2
          watch sin(z)
          offer z
          run polynomial 9000
        """);
var trace = new SearchTrace();
var leaders = trace.run(() -> flow.fit(x, y));
var decisions = trace.decisions();
var winner = leaders.bestKnown().orElseThrow().formula();
var replay = SearchFlow.parse(winner.searchSource());
```

Der [Messplan](SharedProbe.java) verwendet keine vorgegebenen Formeln. Das Beispiel zeigt die zusätzliche Syntax. Deklarationen stehen vor der Ausführung der Stufen. Beide Seiten der Regel werden unabhängig auf den Messwerten bewertet. Ein Gleichheitsbeweis ist damit nicht verbunden. Regeldateien und Suchprogramme verwenden dieselbe Kopfsyntax und den Ausdrucksparser des Kerns. Bedingte Regeln werden in der numerischen Suche abgewiesen. Plugin-Attribute und Makros bleiben Aufgabe des Plugins. Die Kurzform fit all wird im gleichen Compiler gelesen. Es wurde keine SDK-Methode ersetzt.

Für eingeschränkte Aufgaben wie ERBench kann der Aufrufer je Aufgabe die zulässigen Funktionen und Operationen über allow oder Java mit flow.withOperators(EnumSet.of(FormulaOperator.ADD, FormulaOperator.MULTIPLY)) angeben. Im SDK stehen allowedOperators, preferredOperators und allowedConstants bereit. Die symbolische Suche erhält die Einschränkung direkt. Bei anderen Erzeugern prüft das gemeinsame Archiv alle Ausgaben einschließlich Übernahmen und verweigert undurchsichtige Modelle. Diese Erzeuger können intern zusätzliche Operationen rechnen. Numerische Koeffizienten bleiben frei. Keine neue ERBench-Einreichung.

- **Entscheidung prüfen.** 25.078 Aufnahmen haben jeweils eine Abschlussentscheidung mit Sieger-ID. Die 12.134 Übernahmen aus den beiden Teilarchiven sind vollständig. Entscheidungen erhalten auch bei identischen Formeln eigene Ereignisse. decisions prüft Reihenfolge und Ergebnis und liefert RMSE- und Größendifferenzen. breakAt hält den Ereignisverlauf synchron fest.
- **Eine vermisste Formel prüfen.** diagnose wertet sie auf denselben Zeilen aus, vergleicht mit dem Archiv und zeigt alte und neue Zulässigkeit sowie tatsächlich beobachtete Ereignisse. Eine leere Historie beweist keine bestimmte Ablehnung. watch speist keine Formel ein. Für einen kontrollierten Gegenversuch kann offer sie einfügen. searchSource liefert für begrenzte portable Bäume ein Programm mit exakten Binärliteralen. Die drei neuen Sieger wurden nach Export und Einlesen auf allen Zeilen bitgleich nachgerechnet.
- **Den Modellraum prüfen.** Gegen die beste der elf Methoden verbleiben ein Sieg, 33 Gleichstände und 25 Niederlagen. Bei 20 davon erreicht die Referenz die Fehleruntergrenze aus identischen Eingaben mit unterschiedlichen Zielwerten. Bei fünf liegt auch sie darüber. Die nachträgliche [SVD-Projektion](projection.csv) erreicht in allen 25 Fällen den Fehler des besten Java-Polynoms bis zur Berichtstoleranz. Die Referenz bleibt darunter, auch bei zehnfach höherer und niedrigerer Rangschwelle. Das ist numerische Evidenz für eine Grenze dieser Basis. Der genaue Entstehungsweg einer nie erzeugten Alternative in anderen Modellklassen bleibt offen.

### Reproduktion

[Einzelergebnisse](details.csv), [Grenzen und Fehlerabstände](losses.csv), [Baum- und Kernelverfahren](models.csv). Plus bedeutet einen Vorteil für Regelsuche. Gleichstand gilt bei einer absoluten RMSE-Differenz bis 10⁻⁸ der Populationsstandardabweichung des Ziels. Für die endgültige Wahl zählt der ungerundete Fehler, bei Gleichheit die Baumoperationenzahl und dann die Reihenfolge.

Die [59 Tabellen](../series59/manifest) mit 6.041 Werten umfassen verschiedene Anwendungsgebiete einschließlich Sozialstatistik. Verwendet wurden die gespeicherten Kontrollläufe und Referenzen aus #1865 und ein neuer Lauf je Reihe unter denselben Grenzen. Maximal 45 Prozess-CPU-Sekunden je Reihe, davon 37 als kooperative Suchfrist der Java-Pläne, ein Kern, 710 MiB Heap, JDK 25. Gemessene Maxima einschließlich Java-Start und Export bisher 15,93 s, jetzt 15,52 s. Die elf Referenzen zusammen benötigten höchstens 20,93 s ohne Python-Start und Import. Keine Stufe erreichte ihre Frist. Die Messgrenzen eignen sich nicht für einen direkten Geschwindigkeitsvergleich.

Zur Wiederholung die [Anleitung und Versionen](../series59/README.md) mit diesem reproduce.sh und OLD_CP aus Commit 060f1053d6e89e8e19a75fa28ae4683960e8cc6d verwenden. Für die reine Nachrechnung im Messordner PYTHONPATH um die Verzeichnisse architecture-flow und series59 ergänzen und die letzten fünf Python-Aufrufe aus reproduce.sh ausführen. Die Projektion ist eine nachträgliche Diagnose und geht nicht in die Modellwahl ein.
