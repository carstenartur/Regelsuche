# Struktursuche mit gelernten Teilformeln

Die Struktursuche ist eine optionale Phase im gemeinsamen Java-Kern. Sie verarbeitet Messmatrizen und Zielwerte. Die Namen der Aufgaben, Referenzformeln und die Urteile eines Auswerters gehören nicht zu ihren Eingaben.

## Einmaliges Training und Verwendung

```java
var terms = SubtermPrior.train(2_000_000, 289036L);
var operators = GraphPrior.train(2_000_000, 0x6a09e667f3bcc909L);
var plan = GraphPlan.standard(operators)
        .withNeutralStart()
        .withStructure(new StructurePlan(terms, 40));
var search = ScientificSearch.builder()
        .profile(SearchProfile.SYMBOLIC_REGRESSION)
        .graph(plan)
        .cpuBudget(java.time.Duration.ofMillis(120))
        .build();
var discovery = search.discover(x, y);
```

Beide Modelle sind nach dem Training unveränderlich und zwischen Aufrufen teilbar. `SubtermPrior.empty()` deaktiviert die gelernte Bewertung. Die übrigen Strukturverfahren bleiben bei einem positiven Anteil verfügbar. Der reguläre Suchplan hat den Anteil null.

Bei `discover` wird die gewählte Graphsuche mit positiver Strukturquote nach den initialen Kandidaten vor den weiteren Suchfamilien eingeplant. Bei begrenzter Zeit stehen ihr höchstens ein Drittel der dann verfügbaren Zeit zu. Der neue Kandidat wird für die normale Validierung zurückgehalten und beeinflusst die Erzeugung durch andere Anbieter nicht. Graphsuche und Komposition berücksichtigen die Obergrenze für die Komposition beim Erzeugungsaufwand. Die anderen Anbieter haben eigene Arbeitszähler. Die Zeitgrenze gilt gemeinsam.

## Einbindung in ein bestehendes Portfolio

```java
var extra = GraphPlan.standard(GraphPrior.empty())
        .withStructure(new StructurePlan(terms, 100));
var proposal = ScientificSearch.builder().graph(extra)
        .cpuBudget(java.time.Duration.ofNanos(availableNanos))
        .build().graphProposal(x, y);
```

Bei `graphProposal` bezieht sich die Quote direkt auf das verfügbare Graphbudget. Der Aufrufer berücksichtigt die Kosten aller vorangegangenen Schritte und lässt Platz für die Übernahme. 100 wählt ausschließlich die neue Phase. Bei 40 erhält sie bis zu 40 Prozent der verbleibenden Zeit und des Erzeugungsaufwands. Findet die Phase beim Anpassen keinen geeigneten Kandidaten, können die bisherigen Strategien den Rest nutzen. Ein Fehlschlag auf den Bestätigungsdaten führt zu keinem weiteren Versuch. Bei einer leeren oder verspäteten Antwort bleibt der letzte rechtzeitige Kandidat erhalten. Das Zeitlimit ist kooperativ. Auch für die verworfenen Versuche fällt CPU-Zeit an.

## Suchverfahren

1. `SubtermPrior` erzeugt zu einem synthetischen Programm ein Paar aus einem inneren Ausdruck und einem alternativen Ausdruck am selben Eingang. Aus den Messwerten, der Reihenfolge von Werten und Beträgen sowie bedingten Korrelationen lernt es eine Priorität. Ein künstlicher Gegenkandidat kann eine mathematisch brauchbare Alternative darstellen. Der Score dient nur der Auswahl.
2. `StructuralCoordinates` vergleicht bei zwei bis sechs Eingängen Ersetzungen eines Spaltenpaars durch einen arithmetischen Ausdruck. CODEC bewertet über Zielränge und nächste Nachbarn, wie gut im reduzierten Raum die funktionale Abhängigkeit erhalten bleibt. Nach jeder gewählten Ersetzung schrumpft die Matrix um eine Spalte. Die Auswahl verwendet höchstens 48 Anpassungszeilen.
3. Lokale quadratische Näherungen an bis zu sieben Punkten liefern Ableitungen. Die Gradientenrichtung und die Abweichungen von den Bedingungen \(F_{ij}=0\) für additive und \(F F_{ij}=F_i F_j\) für multiplikative Trennung beeinflussen die Bewertung. Die Suche schätzt diese Größen auf jeder Reduktionsstufe erneut. Knapp besetzte und verrauschte Daten können dabei irreführen.
4. Die erste Erweiterung einer gewählten Koordinate lässt die ersetzten Variablen weg. Anschließend werden alle Eingänge wieder zugelassen. Zu ausgewählten Paaren \(u,v\) werden etwa \(u+f(v)\) und \(u-vx_i\) gebildet. Eine gemeinsame Wertetabelle sucht ergänzende Zweige. Die gezielte Paarphase begrenzt die Länge der Tabellenabfragen, um bei vielen gleichen Werten weiterhin Fortschritt zu machen.
5. Die Phasen teilen sich Zeit und Arbeit. Sobald eine Diagonale der Paarsuche ab der fünften weniger als acht neue Knoten liefert, kann die rekursive Erweiterung früher beginnen. Auch die Zahl der Zweige und der Tabellenplatz sind begrenzt. Das Verfahren ist unvollständig.

Der Suchraum wird durch die Operatorvorgaben weiter eingeschränkt. Kandidaten werden zunächst anhand von bis zu zwölf Werten geprüft. Vor der Bestätigung ist die Auswahl fixiert. Wie die vorherige Graphsuche verlangt die Struktursuche sehr genaue Übereinstimmung. Sie ist primär für deterministische Messungen ausgelegt.

## Diagnose

`StructureTrace` protokolliert auf Wunsch pro Aufruf die tatsächlich erzeugten Knoten, ihre direkten Vorgänger und die für die Weiterverfolgung ausgewählten Ausdrücke. Die Auswertung der Referenzbäume erfolgt außerhalb des Kerns nach Abschluss der Suche. Eine andere Klammerung oder algebraische Umformung kann dieselbe Funktion liefern. Maßgeblich für die Recovery bleibt die symbolische Bewertung der endgültigen Antwort.

Die private Messanordnung prüft die eigenständige Graphstufe im bestehenden Portfolio. Sie misst keinen kompletten Neustart der Methode `discover`. Die frühere Ausführung einer Stufe und die Nachsuche bei erhaltenem Altbestand sind getrennte Versuche.

## Hintergrund

- [Kahlmeyer et al., Dimension Reduction for Symbolic Regression](https://arxiv.org/abs/2506.19537)
- [Odena et al., BUSTLE](https://openreview.net/forum?id=yHeg4PbFHh)
- [Tenachi et al., Recursive Structure Discovery as an Inductive Bias for Symbolic Regression](https://arxiv.org/abs/2612.43955)

Die Java-Verfahren sind eigenständige Umsetzungen der Grundideen. Für die Ableitungen wird eine lokale Regression verwendet. Die aus den Veröffentlichungen bekannten Messwerte beziehen sich auf andere Versuche.
